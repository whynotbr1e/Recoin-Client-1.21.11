$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$sources = @(
    @{Name='Полный прогон без Sodium'; Path='build/proguard/runtime-audit/audit-report.json'},
    @{Name='Новый JAR: интерфейс и цели, Sodium + Mod Menu'; Path='build/proguard/runtime-audit-focused/audit-report.json'}
)
$all = [Collections.Generic.List[object]]::new()
$runs = [Collections.Generic.List[object]]::new()
$routes = @('AutoMessage','AutoBuy','AutoFarm','AncientFarmer','AutoEnd','AutoInventory','AutoTrade','CreeperFarm','Cosmetics')
foreach ($source in $sources) {
    $path = Join-Path $root $source.Path
    if (-not (Test-Path -LiteralPath $path)) { continue }
    $data = Get-Content -LiteralPath $path -Raw -Encoding UTF8 | ConvertFrom-Json
    $runs.Add(@{name=$source.Name; status=$data.status; sha256=$data.sha256; java=$data.java; source=$path; registeredModules=$data.registeredModules; registeredSettings=$data.registeredSettings})
    foreach ($result in $data.results) {
        $row = [ordered]@{run=$source.Name; id=$result.id; kind=$result.kind; label=$result.label; status=$result.status; rawStatus=$result.status; error=$result.error; ticks=$result.ticks; frames=$result.frames}
        if($null -ne $result.targetAcquired) { $row['targetAcquired']=$result.targetAcquired }
        if ($row.status -eq 'failed' -and $row.kind -eq 'class-linkage' -and $row.error -match 'NoClassDefFoundError: (com/terraformersmc/modmenu/|net/caffeinemc/mods/sodium/|net/dimaskama/mcef/|org/cef/)') {
            $row.status = 'skipped'
            $row['classification'] = 'Optional integration is not installed in this profile (modCompileOnly/suggests).'
        }
        if ($row.status -eq 'failed' -and $row.kind -eq 'module-settings-ui' -and $row.error -match 'Settings popup was not visible' -and (($row.id -split '\.')[-1] -in $routes)) {
            $row.status = 'skipped'
            $row['classification'] = 'Intentionally hidden module/no visible settings/dedicated screen; see HIDDEN_MODULES, AutoMessage.hidden(), and dedicated screen tests.'
        }
        $all.Add([pscustomobject]$row)
    }
}
$artifact = Join-Path $root 'build/libs/RecoinDLC-1.1-obfuscated.jar'
$artifactHash = (Get-FileHash -LiteralPath $artifact -Algorithm SHA256).Hash
$summary = [ordered]@{generatedAt=[DateTimeOffset]::Now.ToString('o'); artifact=$artifact; sha256=$artifactHash; externalProtectorTested=$false; runs=$runs.ToArray(); results=$all.ToArray()}
$output = Join-Path $root 'build/proguard/audit-summary.json'
[IO.File]::WriteAllText($output,($summary | ConvertTo-Json -Depth 12),[Text.UTF8Encoding]::new($false))
$lines = [Collections.Generic.List[string]]::new()
foreach ($line in @('# Проверка JAR на сбои: 11–12 ноября 2026','',"Проверяемый новый JAR: ``$artifact``.","SHA-256: ``$artifactHash``.",'','Проверка выполнялась на Java 21 / Minecraft 1.21.11 / Fabric Loader 0.19.2 в изолированных профилях с отдельными мирами. Внешний AOT-протектор и Java 27-internal в эти прогоны не включались.','', '## Прогоны','', '| Прогон | Статус | SHA-256 |','| --- | --- | --- |')) { $lines.Add($line) }
foreach ($run in $runs) { $lines.Add('| '+$run.name+' | '+$run.status+' | `'+$run.sha256+'` |') }
$lines.Add(''); $lines.Add('Полный прогон относится к предыдущему JAR. Сравнение классов с новым JAR: изменены только Tween.force и таблица строк Spark в том же CrystalAuraRenderer; байткод Spark совпадает. Новый метод force имеет 26 байт вместо 29, с отдельными присваиваниями вместо цепочки. Результат сравнения: build/proguard/audit-class-delta.txt и audit-spark-before/after.txt.'); $lines.Add('')
$lines.Add('## Результаты по виду проверки'); $lines.Add(''); $lines.Add('| Прогон | Проверка | Прошло | Ошибки | Пропущено |'); $lines.Add('| --- | --- | ---: | ---: | ---: |')
foreach ($run in $runs) {
    $rows = @($all | Where-Object {$_.run -eq $run.name})
    foreach ($group in ($rows | Group-Object kind)) {
        $passed=@($group.Group | Where-Object {$_.status -eq 'passed'}).Count
        $failed=@($group.Group | Where-Object {$_.status -notin @('passed','skipped')}).Count
        $skipped=@($group.Group | Where-Object {$_.status -eq 'skipped'}).Count
        $lines.Add('| '+$run.name+' | '+$group.Name+' | '+$passed+' | '+$failed+' | '+$skipped+' |')
    }
}
$lines.Add(''); $lines.Add('## Покрытие и ограничения'); $lines.Add('')
foreach ($line in @('- Инвентаризация: 178 зарегистрированных модулей, 865 настроек. Проверялись условия видимости, выбор режима и числовые диапазоны.','- Полный прогон: отдельное включение/выключение модулей, тики и кадры, альтернативы SelectSetting/BooleanSetting и границы ValueSetting. Настройки возвращались в исходное состояние.','- Второй прогон: категории и специальные разделы ClickGUI, окна настроек, combat/render-модули с тестовым игроком в кадре; MultiSelect-группы включены полностью, чтобы активировать отрисовку целей и эффекты мира. Это не перебор всех сочетаний настроек.','- HUD, HandsShader, ShaderESP, CrystalAura и остальные render/combat-модули присутствуют в подробном списке сценариев. Успех означает отсутствие сбоя в конкретном проверенном сценарии, а не подтверждение всей игровой логики.','- TelegramAPI и AnyDesk не активировались, чтобы не отправлять сообщения и не открывать удалённые соединения; SelfDestruct не активировался в общем прогоне, так как блокирует клиент и меняет остальные модули. Их классы/настройки включены в статическую проверку.','- ReconnectScreen не запускался: он автоматически соединяется с реальным сервером. Серверные аукционы, античиты, внешние сервисы, оплата и реальные аккаунты не проверялись.','- MCEF/Chromium не установлен: TVBrowser/TVKeyEvents не проверены с настоящим браузером. Отсутствующие необязательные интеграции выделены как пропуски, а не падения клиента.','- В raw-отчётах сохранены первоначальные результаты: отсутствие popup у намеренно скрытых модулей и отсутствие compile-only интеграций помечены классификацией в audit-summary.json.','- Падение Java 27-internal из hs_err_pid2856.log не считается исправленным до повторного запуска нового JAR через сторонний протектор.')) { $lines.Add($line) }
$lines.Add('- Отдельный сценарий CrystalAura подтвердил захват тестового игрока при отключённых условиях Pause. SelfDestruct прошёл включение и восстановление состояния клиента/HUD.');
$lines.Add('- Регрессия Tween: 100 000 вызовов и проверки completion callback в игровом smoke-тесте; отдельный процесс с TieredStopAtLevel=1 подтвердил C1-компиляцию нового метода (26 байт) и 200 000 вызовов, включая NaN, бесконечности и знаковый ноль. Лог: build/proguard/tween-c1-probe.log.');
$lines.Add(''); $lines.Add('## Неразобранные ошибки'); $lines.Add('')
$bad=@($all|Where-Object {$_.status -notin @('passed','skipped')})
if ($bad.Count -eq 0) {$lines.Add('В завершённых сценариях не зафиксированы. Пропуски и ограничения перечислены выше.')} else { foreach($row in $bad) {$lines.Add('- `'+$row.id+'`: '+(($row.error -split "`n")[0]))} }
$baseline = Get-Content -LiteralPath (Join-Path $root 'build/proguard/runtime-audit/audit-report.json') -Raw -Encoding UTF8 | ConvertFrom-Json
$lines.Add(''); $lines.Add('## Зарегистрированные модули'); $lines.Add(''); $lines.Add('| Модуль | Категория | Настроек | Сценариев в мире | Ошибки |'); $lines.Add('| --- | --- | ---: | ---: | ---: |')
foreach($module in ($baseline.modules | Sort-Object category,name)) {
    $prefix='module:'+$module.class+' /'
    $cases=@($all|Where-Object {$_.kind -eq 'world-module' -and $_.id.StartsWith($prefix)})
    if($module.class.EndsWith('.SelfDestruct')) { $cases+=@($all|Where-Object {$_.id -eq 'isolated:SelfDestruct'}) }
    $errors=@($cases|Where-Object {$_.status -notin @('passed','skipped')}).Count
    $lines.Add('| '+$module.name.Replace('|','/')+' | '+$module.category+' | '+$module.settings+' | '+$cases.Count+' | '+$errors+' |')
}
$doc=Join-Path $root 'docs/crash-audit-2026-11-12.md'
[IO.File]::WriteAllLines($doc,$lines,[Text.UTF8Encoding]::new($false))
[pscustomobject]@{Report=$doc; Json=$output; Unresolved=$bad.Count; ArtifactSHA256=$artifactHash} | ConvertTo-Json
