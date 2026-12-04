param([string]$Runtime, [string]$InputJar, [switch]$Baseline)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$classes = [ordered]@{}
$current = $null
foreach ($line in [IO.File]::ReadLines((Join-Path $root 'build/proguard/mapping.txt'))) {
    if ($line -match '^([^ #].*) -> (.*):$') {
        $original = $Matches[1]
        $current = @{name=$(if ($Baseline) {$original} else {$Matches[2]}); methods=@{}; fields=@{}}
        $classes[$original] = $current
    } elseif ($current -and $line -match '^\s+(.+) -> (\S+)$') {
        $signature = $Matches[1]; $actual = $Matches[2]
        if ($signature -match '([^\s:]+)\(') {
            $member = $Matches[1]
            if ($Baseline) { $actual = $member }
            $current.methods[$member] = @($current.methods[$member]) + $actual | Where-Object { $_ } | Select-Object -Unique
        } else {
            $member = ($signature -split ' ')[-1]
            $current.fields[$member] = if ($Baseline) {$member} else {$actual}
        }
    }
}
if ($Baseline) {
    $present = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
    $archive = [IO.Compression.ZipFile]::OpenRead($InputJar)
    try {
        foreach ($entry in $archive.Entries) {
            if ($entry.FullName.StartsWith('ru/recoin/') -and $entry.FullName.EndsWith('.class')) {
                [void]$present.Add($entry.FullName.Substring(0, $entry.FullName.Length - 6).Replace('/', '.'))
            }
        }
    } finally { $archive.Dispose() }
    foreach ($name in @($classes.Keys)) {
        if ($name.StartsWith('ru.recoin.') -and -not $present.Contains($name)) { $classes.Remove($name) }
    }
    foreach ($name in $present) {
        if (-not $classes.Contains($name)) { $classes[$name] = @{name=$name; methods=@{}; fields=@{}} }
    }
}
$spec = @{classes=$classes; sha256=(Get-FileHash -LiteralPath $InputJar -Algorithm SHA256).Hash; artifact=$InputJar}
[IO.File]::WriteAllText((Join-Path $Runtime 'audit-spec.json'),($spec | ConvertTo-Json -Depth 10 -Compress),[Text.UTF8Encoding]::new($false))
$options = @('version:4671','renderDistance:4','simulationDistance:4','maxFps:60','enableVsync:false','pauseOnLostFocus:false','soundCategory_master:0.0','tutorialStep:none','onboardAccessibility:false')
if (-not (Test-Path -LiteralPath (Join-Path $Runtime 'options.txt'))) {
    [IO.File]::WriteAllLines((Join-Path $Runtime 'options.txt'),$options,[Text.UTF8Encoding]::new($false))
}
