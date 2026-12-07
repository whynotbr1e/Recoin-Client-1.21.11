param([string]$JdkBin = (Split-Path (Get-Command java -ErrorAction Stop).Source))
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot
$classesPath = Join-Path $projectRoot '.codex-tmp/base-assistant-checks'
New-Item -ItemType Directory -Path $classesPath -Force | Out-Null
& (Join-Path $JdkBin 'javac.exe') --release 21 -encoding UTF-8 -d $classesPath `
    (Join-Path $projectRoot 'src/main/java/ru/recoin/common/util/entity/PickaxeDurabilityGuard.java') `
    (Join-Path $projectRoot 'scripts/tests/BaseAssistantChecks.java')
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JdkBin 'java.exe') -cp $classesPath BaseAssistantChecks
exit $LASTEXITCODE
