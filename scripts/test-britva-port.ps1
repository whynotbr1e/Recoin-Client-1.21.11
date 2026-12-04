param([string]$JdkBin = (Split-Path (Get-Command java -ErrorAction Stop).Source))

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot
$classesPath = Join-Path $projectRoot '.codex-tmp/britva-checks'
New-Item -ItemType Directory -Path $classesPath -Force | Out-Null
$sources = @(
    (Join-Path $projectRoot 'src/main/java/ru/recoin/common/util/britva/MiningRoutePlanner.java'),
    (Join-Path $projectRoot 'src/main/java/ru/recoin/common/util/britva/MiningServerRules.java'),
    (Join-Path $projectRoot 'src/main/java/ru/recoin/common/util/britva/RotationNeuralNetwork.java'),
    (Join-Path $projectRoot 'src/main/java/ru/recoin/common/util/britva/RotationDataset.java'),
    (Join-Path $projectRoot 'src/main/java/ru/recoin/common/util/britva/RotationSample.java'),
    (Join-Path $projectRoot 'scripts/tests/BritvaPortChecks.java')
)
& (Join-Path $JdkBin 'javac.exe') --release 21 -encoding UTF-8 -d $classesPath @sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$testClasspath = $classesPath + [IO.Path]::PathSeparator + (Join-Path $projectRoot 'src/main/resources')
& (Join-Path $JdkBin 'java.exe') '-Dfile.encoding=UTF-8' '-Dstdout.encoding=UTF-8' -cp $testClasspath BritvaPortChecks
exit $LASTEXITCODE
