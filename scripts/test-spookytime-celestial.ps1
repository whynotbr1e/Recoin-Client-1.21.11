param(
    [string]$JdkBin = 'C:/Program Files/Java/jdk-21/bin',
    [string]$TracePath
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot
$classesPath = Join-Path $projectRoot '.codex-tmp/celestial-spooky/checks'
$originalJar = Join-Path $projectRoot 'celestial-deobf/celestial-sources/libs/celestial-client-remapped.jar'
if (-not (Test-Path -LiteralPath $originalJar)) { throw "Original Celestial jar is required: $originalJar" }
New-Item -ItemType Directory -Path $classesPath -Force | Out-Null
$exports = @(
    '--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED',
    '--add-exports=java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED'
)
$sources = @(
    (Join-Path $projectRoot 'src/main/java/ru/recoin/implement/features/modules/combat/killaura/rotation/angle/SpookyTimeCelestialMath.java'),
    (Join-Path $projectRoot 'scripts/tests/SpookyTimeCelestialChecks.java'),
    (Join-Path $projectRoot 'scripts/tests/SpookyTimeCelestialReplayChecks.java')
)
& (Join-Path $JdkBin 'javac.exe') @exports -encoding UTF-8 -d $classesPath @sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JdkBin 'java.exe') @exports '--add-opens=java.base/java.lang=ALL-UNNAMED' -cp $classesPath ru.recoin.implement.features.modules.combat.killaura.rotation.angle.SpookyTimeCelestialChecks $originalJar
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
if ($TracePath) {
    & (Join-Path $JdkBin 'java.exe') -cp $classesPath ru.recoin.implement.features.modules.combat.killaura.rotation.angle.SpookyTimeCelestialReplayChecks $TracePath
}
exit $LASTEXITCODE
