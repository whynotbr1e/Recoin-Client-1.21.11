param([string]$JdkBin = (Split-Path (Get-Command java -ErrorAction Stop).Source))

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot
$classes = Join-Path $projectRoot '.codex-tmp/performance-checks'
New-Item -ItemType Directory -Path $classes -Force | Out-Null
$sources = @(
    (Join-Path $projectRoot 'src/main/java/ru/recoin/common/util/other/StaffRoleMatcher.java'),
    (Join-Path $projectRoot 'src/main/java/ru/recoin/common/util/other/StablePriorityOrder.java'),
    (Join-Path $projectRoot 'src/main/java/ru/recoin/common/util/other/MenuSearchQuery.java'),
    (Join-Path $projectRoot 'src/main/java/ru/recoin/api/system/font/GuiGlyphBuffer.java'),
    (Join-Path $projectRoot 'src/main/java/ru/recoin/common/util/render/FrameBatchOrder.java'),
    (Join-Path $projectRoot 'scripts/tests/FrameBatchOrderChecks.java'),
    (Join-Path $projectRoot 'scripts/tests/PerformanceChecks.java'),
    (Join-Path $projectRoot 'scripts/tests/GlyphBufferChecks.java')
)
& (Join-Path $JdkBin 'javac.exe') --release 21 -encoding UTF-8 -d $classes @sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JdkBin 'java.exe') -Xms128m -Xmx256m -cp $classes PerformanceChecks
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JdkBin 'java.exe') -Xms128m -Xmx256m -cp $classes GlyphBufferChecks
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JdkBin 'java.exe') -Xms128m -Xmx256m -cp $classes ru.recoin.common.util.render.FrameBatchOrderChecks
exit $LASTEXITCODE
