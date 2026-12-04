param([switch]$PrepareOnly, [switch]$TestLaunch)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$task = if ($PrepareOnly) { 'prepareRecoinProguard' } else { 'proguardRecoin' }
if ($PrepareOnly -and $TestLaunch) { throw 'PrepareOnly and TestLaunch cannot be combined.' }
$tasks = @($task)
if ($TestLaunch) { $tasks += 'prepareRecoinSmokeTest' }
Push-Location -LiteralPath $projectRoot
try {
    & (Join-Path $projectRoot 'gradlew.bat') --console=plain -I scripts/proguard.init.gradle @tasks
    if ($LASTEXITCODE -ne 0) { throw "ProGuard failed with exit code $LASTEXITCODE" }
    if ($TestLaunch) { & (Join-Path $PSScriptRoot 'test-proguard.ps1') }
} finally {
    Pop-Location
}
