param([string]$JdkBin = (Split-Path (Get-Command java -ErrorAction Stop).Source))
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot
$output = Join-Path $projectRoot '.codex-tmp/unhook-checks'
New-Item -ItemType Directory -Force -Path $output | Out-Null
& (Join-Path $JdkBin 'javac.exe') --release 21 -encoding UTF-8 -d $output `
    (Join-Path $projectRoot 'src/main/java/ru/recoin/implement/features/modules/misc/unhook/UnhookSession.java') `
    (Join-Path $projectRoot 'scripts/tests/UnhookChecks.java')
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JdkBin 'java.exe') -cp $output UnhookChecks
exit $LASTEXITCODE
