param(
    [string]$MinecraftHome = (Join-Path $env:APPDATA '.minecraft'),
    [string]$Version = 'Fabric 1.21.11',
    [switch]$Baseline,
    [switch]$Audit,
    [switch]$AuditUi,
    [switch]$AuditFocused,
    [switch]$AutoTotem,
    [switch]$AirStuck,
    [switch]$AutoEC,
    [switch]$Performance,
    [switch]$VisualBinds,
    [string]$Artifact,
    [string]$RuntimeSuffix,
    [switch]$StartOnly
)

$ErrorActionPreference = 'Stop'
if ($AuditUi) { $Audit = [switch]::new($true) }
if ($AuditFocused) { $Audit = [switch]::new($true) }
if ($AutoTotem) { $Audit = [switch]::new($true) }
if ($AirStuck) { $Audit = [switch]::new($true) }
if ($AutoEC) { $Audit = [switch]::new($true) }
if ($Performance) { $Audit = [switch]::new($true) }
if ($VisualBinds) { $Audit = [switch]::new($true) }
$projectRoot = Split-Path -Parent $PSScriptRoot
$versionDirectory = Join-Path $MinecraftHome "versions/$Version"
$metadata = Get-Content -LiteralPath (Join-Path $versionDirectory "$Version.json") -Raw | ConvertFrom-Json
$inputName = if ($Baseline) { 'RecoinDLC-1.1.jar' } else { 'RecoinDLC-1.1-obfuscated.jar' }
$inputJar = Join-Path $projectRoot "build/libs/$inputName"
if ($Artifact) { $inputJar = (Resolve-Path -LiteralPath $Artifact).Path }
$runtimeName = if ($Baseline) { 'runtime-baseline' } else { 'runtime' }
if ($Audit) { $runtimeName += '-audit' }
if ($AuditUi) { $runtimeName += '-ui' }
if ($AuditFocused) { $runtimeName += '-focused' }
if ($AutoTotem) { $runtimeName += '-autototem' }
if ($AirStuck) { $runtimeName += '-airstuck' }
if ($AutoEC) { $runtimeName += '-autoec' }
if ($Performance) { $runtimeName += '-performance' }
if ($VisualBinds) { $runtimeName += '-visual-binds' }
if ($RuntimeSuffix) {
    if ($RuntimeSuffix -notmatch '^[A-Za-z0-9-]+$') { throw 'RuntimeSuffix may contain letters, digits, and hyphens only.' }
    $runtimeName += '-' + $RuntimeSuffix
}
$runtime = Join-Path $projectRoot "build/proguard/$runtimeName"
$mods = Join-Path $runtime 'mods'
[void](New-Item -ItemType Directory -Path $mods -Force)
Copy-Item -LiteralPath $inputJar -Destination (Join-Path $mods 'RecoinDLC.jar') -Force
$helper = Join-Path $projectRoot 'build/proguard/smoke-helper.jar'
if (-not (Test-Path -LiteralPath $helper)) { throw 'Run prepareRecoinSmokeTest with scripts/proguard.init.gradle first.' }
Copy-Item -LiteralPath $helper -Destination (Join-Path $mods 'smoke-helper.jar') -Force
$expectedScreen = 'ru.recoin.implement.screens.mainmenu.RecoinMainMenuScreen'
$expectedRoom = 'ru.recoin.implement.screens.mainmenu.RoomScreen'
$expectedClientMenu = 'ru.recoin.implement.screens.menu.MenuScreen'
$expectedSearch = 'ru.recoin.implement.screens.menu.components.implement.other.SearchComponent'
$expectedCrystalAura = 'ru.recoin.implement.features.modules.combat.CrystalAura'
$expectedTween = 'ru.recoin.implement.features.modules.combat.crystalaura.CrystalAuraRenderer$Tween'
$expectedMacro = 'ru.recoin.api.repository.macro.Macro'
$expectedBotProfile = 'ru.recoin.common.util.bot.BotPreferences$Profile'
$moduleCallbacks = @{State='isState'; Toggle='setState'; Activate='activate'; Deactivate='deactivate'}
if (-not $Baseline) {
    $screenMapping = Select-String -LiteralPath (Join-Path $projectRoot 'build/proguard/mapping.txt') -Pattern '^ru\.recoin\.implement\.screens\.mainmenu\.RecoinMainMenuScreen -> (.+):$'
    if (-not $screenMapping) { throw 'Main-menu class is missing from the mapping.' }
    $expectedScreen = $screenMapping.Matches[0].Groups[1].Value
    $roomMapping = Select-String -LiteralPath (Join-Path $projectRoot 'build/proguard/mapping.txt') -Pattern '^ru\.recoin\.implement\.screens\.mainmenu\.RoomScreen -> (.+):$'
    if (-not $roomMapping) { throw 'Room-screen class is missing from the mapping.' }
    $expectedRoom = $roomMapping.Matches[0].Groups[1].Value
    $clientMenuMapping = Select-String -LiteralPath (Join-Path $projectRoot 'build/proguard/mapping.txt') -Pattern '^ru\.recoin\.implement\.screens\.menu\.MenuScreen -> (.+):$'
    $searchMapping = Select-String -LiteralPath (Join-Path $projectRoot 'build/proguard/mapping.txt') -Pattern '^ru\.recoin\.implement\.screens\.menu\.components\.implement\.other\.SearchComponent -> (.+):$'
    if (-not $clientMenuMapping -or -not $searchMapping) { throw 'GUI classes are missing from the mapping.' }
    $expectedClientMenu = $clientMenuMapping.Matches[0].Groups[1].Value
    $expectedSearch = $searchMapping.Matches[0].Groups[1].Value
    $crystalMapping = Select-String -LiteralPath (Join-Path $projectRoot 'build/proguard/mapping.txt') -Pattern '^ru\.recoin\.implement\.features\.modules\.combat\.CrystalAura -> (.+):$'
    if (-not $crystalMapping) { throw 'CrystalAura is missing from the mapping.' }
    $expectedCrystalAura = $crystalMapping.Matches[0].Groups[1].Value
    $tweenMapping = Select-String -LiteralPath (Join-Path $projectRoot 'build/proguard/mapping.txt') -Pattern '^ru\.recoin\.implement\.features\.modules\.combat\.crystalaura\.CrystalAuraRenderer\$Tween -> (.+):$'
    if (-not $tweenMapping) { throw 'CrystalAura tween is missing from the mapping.' }
    $expectedTween = $tweenMapping.Matches[0].Groups[1].Value
    $macroMapping = Select-String -LiteralPath (Join-Path $projectRoot 'build/proguard/mapping.txt') -Pattern '^ru\.recoin\.api\.repository\.macro\.Macro -> (.+):$'
    if (-not $macroMapping) { throw 'Macro record is missing from the mapping.' }
    $expectedMacro = $macroMapping.Matches[0].Groups[1].Value
    $botMapping = Select-String -LiteralPath (Join-Path $projectRoot 'build/proguard/mapping.txt') -Pattern '^ru\.recoin\.common\.util\.bot\.BotPreferences\$Profile -> (.+):$'
    if (-not $botMapping) { throw 'Bot profile is missing from the mapping.' }
    $expectedBotProfile = $botMapping.Matches[0].Groups[1].Value
    $moduleMapping = Select-String -LiteralPath (Join-Path $projectRoot 'build/proguard/mapping.txt') -Pattern '^ru\.recoin\.api\.feature\.module\.Module ->' -Context 0,65
    foreach ($entry in @($moduleCallbacks.GetEnumerator())) {
        $signature = if ($entry.Key -eq 'Toggle') { 'void setState\(boolean\)' } elseif ($entry.Key -eq 'State') { 'boolean isState\(\)' } else { 'void ' + $entry.Value + '\(\)' }
        $match = $moduleMapping.Context.PostContext | Select-String -Pattern ($signature + ' -> (\S+)') | Select-Object -First 1
        if (-not $match) { throw "Module callback missing: $($entry.Value)" }
        $moduleCallbacks[$entry.Key] = $match.Matches[0].Groups[1].Value
    }
}
$testProfile = Join-Path $runtime 'recoin'
[void](New-Item -ItemType Directory -Path $testProfile -Force)
$testRooms = 0..2 | ForEach-Object {
    @{
        floor = $_; size = @(8, 10, 6)[$_]
        floorTexture = @('oak_planks','birch_planks','dark_oak_planks')[$_]
        wallTexture = @('stone_bricks','bricks','quartz_block_side')[$_]
        placed = @(
            @{id='furn:table'; x=2; y=2; z=0},
            @{id='furn:fireplace'; x=3; y=1; z=0; off=$false},
            @{id='furn:tv'; x=4; y=1; z=0; off=$false},
            @{id='furn:bowl'; x=2; y=4; z=0; fill=1}
        )
        frames = @(
            @{id='window:rain'; side=1; along=2; row=1; closed=$false},
            @{id='window:snow'; side=0; along=1; row=1; closed=$true},
            @{id='window:painting_kebab'; side=2; along=2; row=1; closed=$false}
        )
        pets = @()
    }
}
$roomFixture = @{ floors = 3; rooms = @($testRooms); themes = @(); pets = @(); petInfo = @{}; seenTalks = @() } | ConvertTo-Json -Depth 6
[IO.File]::WriteAllText((Join-Path $testProfile 'room.json'),$roomFixture,[Text.UTF8Encoding]::new($false))
$gradleHome = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { Join-Path $env:USERPROFILE '.gradle' }
$properties = Get-Content -LiteralPath (Join-Path $projectRoot 'gradle.properties') -Raw
$fabricVersion = [regex]::Match($properties, '(?m)^fabric_version\s*=\s*(\S+)').Groups[1].Value
$fabricDirectory = Join-Path $gradleHome "caches/modules-2/files-2.1/net.fabricmc.fabric-api/fabric-api/$fabricVersion"
$fabricJar = Get-ChildItem -LiteralPath $fabricDirectory -Recurse -Filter '*.jar' | Where-Object { $_.Name -notmatch '-(sources|javadoc)\.jar$' } | Select-Object -First 1
if (-not $fabricJar) { throw 'Fabric API JAR is missing from the Gradle cache.' }
Copy-Item -LiteralPath $fabricJar.FullName -Destination (Join-Path $mods 'fabric-api.jar') -Force
$classpath = [Collections.Generic.List[string]]::new()
foreach ($library in $metadata.libraries) {
    $allowed = -not $library.rules
    foreach ($rule in $library.rules) {
        $matchesOs = -not $rule.os -or ((-not $rule.os.name -or $rule.os.name -eq 'windows') -and (-not $rule.os.arch -or $rule.os.arch -eq 'x86_64' -or $rule.os.arch -eq 'amd64'))
        if ($matchesOs) { $allowed = $rule.action -eq 'allow' }
    }
    if (-not $allowed) { continue }
    $relative = $library.downloads.artifact.path
    if (-not $relative) {
        $parts = $library.name.Split(':')
        $classifier = if ($parts.Length -gt 3) { '-' + $parts[3] } else { '' }
        $relative = $parts[0].Replace('.', '/') + '/' + $parts[1] + '/' + $parts[2] + '/' + $parts[1] + '-' + $parts[2] + $classifier + '.jar'
    }
    $path = Join-Path $MinecraftHome "libraries/$relative"
    if (-not (Test-Path -LiteralPath $path -PathType Leaf)) { throw "Missing launch library: $path" }
    $classpath.Add($path)
}
$minecraftJar = Join-Path $versionDirectory "$Version.jar"
$classpath.Add($minecraftJar)
$assetIndex = $metadata.assetIndex.id
$assets = Join-Path $MinecraftHome 'assets'
if (-not (Test-Path -LiteralPath (Join-Path $assets "indexes/$assetIndex.json"))) { throw "Missing assets index: $assetIndex" }
$runId = [Guid]::NewGuid().ToString('N')
if ($Audit) { & (Join-Path $PSScriptRoot 'prepare-audit.ps1') -Runtime $runtime -InputJar $inputJar -Baseline:$Baseline }
$launchArgs = @(
    '-Xms512m', '-Xmx3g', '-Dfabric.development=false', '-Dfabric.log.disableAnsi=true',
    ('-Drecoin.audit=' + $Audit.IsPresent.ToString().ToLowerInvariant()),
    ('-Drecoin.audit.ui=' + $AuditUi.IsPresent.ToString().ToLowerInvariant()),
    ('-Drecoin.audit.focused=' + $AuditFocused.IsPresent.ToString().ToLowerInvariant()),
    ('-Drecoin.audit.autototem=' + $AutoTotem.IsPresent.ToString().ToLowerInvariant()),
    ('-Drecoin.audit.airstuck=' + $AirStuck.IsPresent.ToString().ToLowerInvariant()),
    ('-Drecoin.audit.autoec=' + $AutoEC.IsPresent.ToString().ToLowerInvariant()),
    ('-Drecoin.audit.performance=' + $Performance.IsPresent.ToString().ToLowerInvariant()),
    ('-Drecoin.audit.visualBinds=' + $VisualBinds.IsPresent.ToString().ToLowerInvariant()),
    ('-Drecoin.smoke.expectedScreen=' + $expectedScreen),
    ('-Drecoin.smoke.expectedRoom=' + $expectedRoom),
    ('-Drecoin.smoke.expectedClientMenu=' + $expectedClientMenu),
    ('-Drecoin.smoke.expectedSearch=' + $expectedSearch),
    ('-Drecoin.smoke.expectedCrystalAura=' + $expectedCrystalAura),
    ('-Drecoin.smoke.expectedTween=' + $expectedTween),
    ('-Drecoin.smoke.expectedMacro=' + $expectedMacro),
    ('-Drecoin.smoke.expectedBotProfile=' + $expectedBotProfile),
    ('-Drecoin.smoke.moduleState=' + $moduleCallbacks.State),
    ('-Drecoin.smoke.moduleToggle=' + $moduleCallbacks.Toggle),
    ('-Drecoin.smoke.moduleActivate=' + $moduleCallbacks.Activate),
    ('-Drecoin.smoke.moduleDeactivate=' + $moduleCallbacks.Deactivate),
    ('-Drecoin.smoke.runId=' + $runId),
    ('-Djava.library.path=' + (Join-Path $versionDirectory 'natives')),
    ('-Dfabric.gameJarPath=' + $minecraftJar),
    '-cp', ($classpath -join ';'), 'net.fabricmc.loader.impl.launch.knot.KnotClient',
    '--username', 'ProguardTest', '--uuid', 'c5237a0ba35b3d81a1fd80f07736b6f9', '--accessToken', '0',
    '--version', '1.21.11', '--gameDir', $runtime, '--assetsDir', $assets, '--assetIndex', $assetIndex,
    '--width', '960', '--height', '600'
)
$argsFile = Join-Path $runtime 'launch.args'
$encodedArgs = $launchArgs | ForEach-Object { '"' + $_.Replace('\', '/').Replace('"', '\"') + '"' }
[IO.File]::WriteAllLines($argsFile, $encodedArgs, [Text.UTF8Encoding]::new($false))
$java = (Get-Command java.exe).Source
$javaw = Join-Path (Split-Path -Parent $java) 'javaw.exe'
$process = Start-Process -FilePath $javaw -ArgumentList ('@"' + $argsFile + '"') -WorkingDirectory $runtime -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $runtime 'stdout.log') -RedirectStandardError (Join-Path $runtime 'stderr.log')
$report = [ordered]@{
    pid = $process.Id
    input = $inputJar
    sha256 = (Get-FileHash -LiteralPath $inputJar -Algorithm SHA256).Hash
    runtime = $runtime
    version = $Version
    launchedAt = [DateTimeOffset]::Now.ToString('o')
    runId = $runId
}
$report | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $runtime 'launch-report.json') -Encoding UTF8
$report | ConvertTo-Json
if (-not $StartOnly) {
    if ($Audit) { throw 'Audit runs require -StartOnly; progress is written to audit-report.json.' }
    $resultFile = Join-Path $runtime 'smoke-result.json'
    $deadline = [DateTime]::UtcNow.AddSeconds(180)
    while ([DateTime]::UtcNow -lt $deadline) {
        if (Test-Path -LiteralPath $resultFile) {
            $result = Get-Content -LiteralPath $resultFile -Raw | ConvertFrom-Json
            if ($result.status -eq 'passed' -and $result.screen -eq $expectedScreen -and $result.runId -eq $runId -and $result.roomTestPassed -and $result.guiDragTestPassed -and $result.crystalAuraLifecycleTestPassed -and $result.jnaInteropTestPassed -and $result.crystalTweenTestPassed -and $result.macroJsonTestPassed -and $result.botProfileJsonTestPassed) {
                $result | ConvertTo-Json
                exit 0
            }
        }
        if ($process.HasExited) { throw "Minecraft exited before the startup test passed. See $runtime/stdout.log" }
        Start-Sleep -Seconds 1
        $process.Refresh()
    }
    Stop-Process -Id $process.Id -ErrorAction SilentlyContinue
    throw "Minecraft startup timed out. See $runtime/stdout.log"
}
