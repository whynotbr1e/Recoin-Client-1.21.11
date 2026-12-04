param([string]$JdkBin = (Split-Path (Get-Command java -ErrorAction Stop).Source))

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot
$classesPath = Join-Path $projectRoot '.codex-tmp/site-api-checks'
New-Item -ItemType Directory -Path $classesPath -Force | Out-Null
$gradleCache = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { Join-Path $env:USERPROFILE '.gradle' }
$gson = Get-ChildItem -LiteralPath (Join-Path $gradleCache 'caches/modules-2/files-2.1/com.google.code.gson/gson') -Recurse -File -Filter 'gson-*.jar' |
    Where-Object { $_.Name -notmatch '(sources|javadoc)' } | Sort-Object FullName -Descending | Select-Object -First 1
if (-not $gson) { throw 'Gson not cached. Run Gradle compileJava first.' }
$sources = @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'src/main/java/ru/kotopushka/protection') -Recurse -Filter '*.java' | ForEach-Object FullName)
$sources += Join-Path $projectRoot 'src/main/java/ru/recoin/common/site/MarketClient.java'
$sources += Join-Path $projectRoot 'src/main/java/ru/recoin/common/site/IrcTags.java'
$sources += Join-Path $projectRoot 'scripts/tests/SiteApiChecks.java'
$sources += Join-Path $projectRoot 'scripts/tests/IrcTagsChecks.java'
& (Join-Path $JdkBin 'javac.exe') --release 21 -encoding UTF-8 -cp $gson.FullName -d $classesPath @sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JdkBin 'java.exe') -cp ($classesPath + ';' + $gson.FullName) SiteApiChecks
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JdkBin 'java.exe') -cp ($classesPath + ';' + $gson.FullName) IrcTagsChecks
exit $LASTEXITCODE
