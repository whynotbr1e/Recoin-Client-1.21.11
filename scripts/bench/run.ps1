param([string]$Results, [switch]$Extended, [switch]$Weak, [switch]$Warm, [switch]$LowPause)
if ($Warm) { $Weak = $true }
if ($Extended -and $Weak) { throw 'Choose one benchmark suite.' }
$ErrorActionPreference = 'Stop'
$previousJava = $env:JAVA_HOME
Push-Location (Split-Path (Split-Path $PSScriptRoot))
try {
    if (!$Results) {
        if (!$env:JAVA_HOME -and !(Get-Command java -ErrorAction SilentlyContinue)) {
            $jdk = Get-ChildItem "$HOME/.jdks" -Directory | Where-Object {
                $_.Name -match '^jdk-2[1-5]' -and (Test-Path "$($_.FullName)/bin/java.exe")
            } | Sort-Object Name -Descending | Select-Object -First 1
            if (!$jdk) { throw 'Set JAVA_HOME to a local JDK.' }
            $env:JAVA_HOME = $jdk.FullName
        }
        $id = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
        $Results = ".codex-tmp/stand$id"
        New-Item -ItemType Directory -Path "$Results/config" | Out-Null
        New-Item -ItemType File -Path "$Results/stand.flag" | Out-Null
        Copy-Item run/options.txt,run/mods -Destination $Results -Recurse
        foreach ($file in 'sodium-options.json','zakoopt.json') {
            if (Test-Path "run/config/$file") { Copy-Item "run/config/$file" "$Results/config" }
        }
        Write-Host "Benchmark directory $Results"
        $monitor = $null
        try {
            if (Get-Command nvidia-smi -ErrorAction SilentlyContinue) {
                $monitor = Start-Process nvidia-smi -WindowStyle Hidden -PassThru -RedirectStandardOutput "$Results/gpu.csv" -ArgumentList '--query-gpu=timestamp,utilization.gpu,power.draw,clocks.gr --format=csv,noheader,nounits -i 0 -lms 500'
            }
            $extra = @()
            if ($Extended) { $extra += '-PextendedBench' }
            if ($Weak) { $extra += '-PweakBench' }
            if ($Warm) { $extra += '-PwarmBench' }
            if ($LowPause) { $extra += '-PrecoinLowPause' }
            & .\gradlew.bat --offline --console=plain -I scripts/bench/stand.gradle "-PbenchId=$id" @extra runClient *> "$Results/client.log"
            if ($LASTEXITCODE) { throw "Benchmark failed. See $Results/client.log" }
        } finally {
            if ($monitor -and !$monitor.HasExited) { $monitor.Kill(); $monitor.WaitForExit() }
            # Incremental compilation can leave the nested JNA interface in the output.
            foreach ($class in 'Probe.class','Probe$Kernel.class') {
                $generated = Join-Path 'build/classes/java/main/ru/recoin/api/mods/zakoopt/bench' $class
                if (Test-Path -LiteralPath $generated) {
                    Move-Item -LiteralPath $generated -Destination $Results
                }
            }
            & .\gradlew.bat --offline --console=plain compileJava *> "$Results/restore.log"
            if ($LASTEXITCODE) { throw "Normal compilation failed. See $Results/restore.log" }
        }
    }

    $samples = @(
        if (Test-Path "$Results/gpu.csv") {
            foreach ($line in Get-Content "$Results/gpu.csv") {
                $fields = $line -split ', *'
                if ($fields.Length -ne 4 -or $fields[1] -notmatch '^\d+$') { continue }
                $stamp = [DateTimeOffset]::ParseExact($fields[0],'yyyy/MM/dd HH:mm:ss.fff',[cultureinfo]::InvariantCulture)
                [pscustomobject]@{Time=$stamp.ToUnixTimeMilliseconds(); Load=[int]$fields[1]}
            }
        }
    )
    $rows = foreach ($line in Get-Content "$Results/client.log") {
        if ($line -match 'PROBE START (\d+) (\d+) (\w+) (\d+x\d+) focused=(\w+)') {
            $start = [long]$Matches[2]
            $name = $Matches[3]
            $resolution = $Matches[4]
            $focus = $Matches[5]
        }
        if ($line -match 'PROBE END (\d+) (\d+) fps ([\d.]+) p99 ([\d.]+) cpu ([\d.]+) cpuMs ([\d.]+) entities (\d+)') {
            $end = [long]$Matches[2]
            $window = @($samples | Where-Object { $_.Time -gt ($start + 1000) -and $_.Time -lt $end })
            [pscustomobject]@{
                Scene=$name; Resolution=$resolution; Focused=$focus; FPS=[double]$Matches[3]
                P99ms=[double]$Matches[4]; CPUpercent=[double]$Matches[5]; CPUmsPerFrame=[double]$Matches[6]
                Entities=[int]$Matches[7]; GPUpercent=if ($window.Count) { [math]::Round(($window | Measure-Object Load -Average).Average,1) }
                Samples=$window.Count
            }
        }
    }
    $expected = if ($Extended -or $Warm) { 9 } else { 6 }
    if ($rows.Count -ne $expected) { throw "Incomplete run. See $Results/client.log" }
    if ($Weak) {
        $scenes = if ($Warm) { 'chat,warm1,warm2,warm3,tagsChat,repeat2,repeat3,tags,tagsChat60' }
                  else { 'chat,tagsChat,repeat2,repeat3,tags,tagsChat60' }
        $log = Get-Content "$Results/client.log" -Raw
        if ($log -notmatch 'PROBE AFFINITY (\d+)' -or
                [Convert]::ToString([long]$Matches[1], 2).Replace('0','').Length -ne 4 -or
                ($rows.Scene -join ',') -ne $scenes -or
                $rows.Focused -contains 'false') {
            throw "Check weak CPU test conditions in $Results/client.log"
        }
        foreach ($row in $rows) {
            if ($log -notmatch "PROBE TAIL $($row.Scene) frames=(\d+) over16=(\d+) p999=([\d.]+) max=([\d.]+)") {
                throw "Missing frame times for $($row.Scene)"
            }
            $row | Add-Member -NotePropertyMembers ([ordered]@{
                Frames=[int]$Matches[1]; Over16_67ms=[int]$Matches[2]
                P999ms=[double]$Matches[3]; MaxMs=[double]$Matches[4]
            })
        }
    }
    if ($Extended) {
        $log = Get-Content "$Results/client.log" -Raw
        $scenes = 'standing,fullChat,clickGui,searchAura,options,aura,auraEsp,visual25,reload'
        if (($rows.Scene -join ',') -ne $scenes -or $rows.Focused -contains 'false') {
            throw "Unexpected scenes or window out of focus. See $Results/client.log"
        }
        foreach ($check in 'VISUALS 25\b','CHECK searchAura .*screen=MenuScreen search=aura ',
                'CHECK clickGui .*screen=MenuScreen','CHECK options .*screen=OptionsScreen',
                'CHECK fullChat .*screen=ChatScreen','CHECK aura targetFrames=[1-9]',
                'CHECK auraEsp targetFrames=[1-9]', 'RELOAD ') {
            if ($log -notmatch "PROBE $check") { throw "Missing $check in $Results/client.log" }
        }
        foreach ($scene in 'aura','auraEsp') {
            $row = $rows | Where-Object Scene -eq $scene
            if ($log -match "PROBE CHECK $scene targetFrames=(\d+)") {
                $frames = [int]$Matches[1]
                if ($frames -lt 0.99 * 12 * $row.FPS) { throw "Target lost during $scene" }
                $row | Add-Member -NotePropertyName TargetFrames -NotePropertyValue $frames
            }
        }
        if ($log -notmatch 'PROBE CHECK visual25 .*worstNs=([1-9]\d*)') {
            throw 'Missing activation time'
        }
        $worst = [long]$Matches[1] / 1e6
        foreach ($row in $rows) {
            if (!$row.TargetFrames) { $row | Add-Member -NotePropertyName TargetFrames -NotePropertyValue $null }
            $row | Add-Member -NotePropertyName ActivationMaxMs -NotePropertyValue $(if ($row.Scene -eq 'visual25') { $worst })
        }
        Write-Host "Worst frame during activation (ms)" $worst
    }
    if ($Warm) {
        $pauses = foreach ($line in Get-Content "$Results/pauses.log") {
            if ($line -match '^\[(\d+)ms\].*Safepoint "([^"]+)".*Total: (\d+) ns') {
                $duration = [long]$Matches[3] / 1e6
                if ($duration -ge 1) {
                    [pscustomobject]@{End=[long]$Matches[1]; Start=[long]$Matches[1]-$duration
                        Duration=$duration; Reason=$Matches[2]}
                }
            }
        }
        $stalls = foreach ($line in Get-Content "$Results/client.log") {
            if ($line -match 'PROBE STALL (\w+) end=(\d+) ms=([\d.]+)') {
                $scene = $Matches[1]
                $end = [long]$Matches[2]
                $ms = [double]$Matches[3]
                $hits = @($pauses | Where-Object { $_.End -ge ($end - $ms - 1) -and $_.Start -le ($end + 1) })
                [pscustomobject]@{Scene=$scene; End=$end; FrameMs=$ms
                    Safepoints=($hits.Reason -join ','); PauseMs=($hits.Duration -join ',')}
            }
        }
        @($stalls) | Export-Csv "$Results/stalls.csv" -NoTypeInformation
    }
    $rows | Export-Csv "$Results/summary.csv"
    $rows | Format-Table -AutoSize
} finally {
    $env:JAVA_HOME = $previousJava
    Pop-Location
}
