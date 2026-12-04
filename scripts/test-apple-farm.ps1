param([string]$JdkBin = (Split-Path (Get-Command java -ErrorAction Stop).Source))

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot
$classesPath = Join-Path $projectRoot '.codex-tmp/apple-farm-checks'
New-Item -ItemType Directory -Path $classesPath -Force | Out-Null
$sources = @(
    (Join-Path $projectRoot 'src/main/java/ru/recoin/common/util/warden/AppleHarvestCycle.java'),
    (Join-Path $projectRoot 'scripts/tests/AppleFarmChecks.java')
)
& (Join-Path $JdkBin 'javac.exe') --release 21 -encoding UTF-8 -d $classesPath @sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JdkBin 'java.exe') -cp $classesPath AppleFarmChecks
exit $LASTEXITCODE
