# ProGuard для RecoinDLC-1.1.jar

Из корня проекта:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\run-proguard.ps1
```

Обрабатывается существующий `build/libs/RecoinDLC-1.1.jar`. Исходники не пересобираются. Результат: `build/libs/RecoinDLC-1.1-obfuscated.jar`, таблица переименований: `build/proguard/mapping.txt`. Оригинал сохраняется. В папку mods устанавливайте только один из этих двух JAR.

Конфиг: `proguard-recoin.pro`. Скрипт создаёт `build/proguard/libraries.pro` с путями к JDK, intermediary Minecraft и зависимостям. Нужны JDK 21, Gradle-кэш этого проекта и доступ к Maven при первом скачивании ProGuard 7.8.2. Флаг `-PrepareOnly` только подготавливает classpath.

Classpath анализа включает runtime-зависимости. Для анализа TDLight скрипт загружает ZXing, BlockHound, JSR305 и JCIP в отдельную конфигурацию ProGuard.

Для получения готового JAR используйте полный запуск скрипта: после ProGuard он возвращает без изменений записи `META-INF/versions/` из оригинала. Прямой запуск `.pro` в GUI пропускает этот обязательный шаг.

Переименовываются классы, поля и методы. Удаление и оптимизация отключены. Сохранены имена mixin-классов, аксессоров и инвокеров вместе с их членами, загрузочные точки входа Fabric, поля JSON-моделей и настроек с reflection, JNI, имена классов HUD-виджетов и интерфейс скриптов. GeckoLib и сторонние библиотеки исключены из переименования. Обработчики событий определяются по сохранённым аннотациям. Вложенные JAR, сервисы, access widener и игровые ресурсы проверяются на неизменность. Статистика и проверка сохранения mixins/аксессоров: `build/proguard/verification.json`.

Это обфускация имён, без шифрования строк и защиты нативного кода. Таблицу переименований храните отдельно от распространяемого JAR.

Проверка реального запуска после обработки:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\run-proguard.ps1 -TestLaunch
```

Для теста нужен установленный профиль `%APPDATA%/.minecraft/versions/Fabric 1.21.11` с библиотеками, assets и natives. Игра запускается с тестовым offline-профилем в отдельной папке `build/proguard/runtime`. Тестовый мод проверяет главное меню, затем открывает личную комнату с тремя этажами, разными текстурами, мебелью, каминами, телевизорами и окнами. Для каждого экрана требуются 60 стабильных тиков и минимум 30 отрисованных кадров. Результат записывается в `smoke-result.json`, затем игра штатно закрывается. Тестовые данные создаются только в отдельной папке запуска. Помощник не включается в распространяемый JAR. Хеш проверенного JAR записан в `launch-report.json` рядом с результатом. Тест не проверяет вход на сервер, все игровые модули и внешнюю AOT-обработку.

Для повторной проверки уже готового JAR:

Тест также вызывает обработчик drag в ClickGUI с тестовым компонентом поиска, выбрасывающим `UnsatisfiedLinkError` при лишнем вызове. Результат должен содержать `guiDragTestPassed: true`. Сторонний AOT/J9 в этой проверке не используется.

Дополнительно проверяется жизненный цикл CrystalAura без загруженного мира: получение зарегистрированного модуля, включение, явный вызов activate/deactivate и восстановление состояния. Результат содержит `crystalAuraLifecycleTestPassed` и `crystalAuraTestScope: without-world`. Это не проверка боевой логики с игроком, целью, кристаллами или якорями в мире.

```powershell
.\gradlew.bat --offline --console=plain -I scripts/proguard.init.gradle prepareRecoinSmokeTest verifyRecoinProguard
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\test-proguard.ps1
```

У `test-proguard.ps1` есть параметры `-MinecraftHome`, `-Version` и `-Baseline` (последний проверяет исходный JAR в отдельной папке).

Расширенный поиск сбоев:

```powershell
.\gradlew.bat --offline --console=plain -I scripts/proguard.init.gradle prepareRecoinSmokeTest
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\test-proguard.ps1 -Audit -StartOnly
```

Прогон создаёт отдельный профиль `build/proguard/runtime-audit`, мир `RecoinAudit` и постоянно обновляемый `audit-report.json`. Проверяются классы, зарегистрированные настройки, экраны/категории и модули с вариантами Select/Boolean и границами Value. Результат `status: completed` означает завершение очереди, а не отсутствие ошибок: смотрите отдельные строки `results`. После аварийного выхода повторный запуск продолжает очередь, отмечая прерванный сценарий. Тест не включает TelegramAPI, AnyDesk, SelfDestruct и автоматическое подключение к реальному серверу.

`-AuditUi -StartOnly` проверяет специальные разделы меню и окна настроек в отдельном профиле. `-AuditFocused -StartOnly` добавляет такие проверки и отдельный проход render/combat с тестовой целью и включёнными MultiSelect-группами; группа Pause очищается для активного сценария. Дополнительно проверяются захват цели CrystalAura и отдельное включение/восстановление SelfDestruct с HUD. Необязательные Sodium/Mod Menu можно положить в `build/proguard/runtime-audit-focused/mods` до запуска; MCEF требует отдельной установки и проверки. Помощник не входит в распространяемый JAR.

Итоговый документ и сводный JSON создаются командой `powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\write-audit-report.ps1`. Исходные отчёты сохраняются отдельно; известные случаи отсутствующих необязательных интеграций и popup у скрытых модулей классифицируются с указанием причины.

Дополнительные проверки: настоящий вызов `kernel32.GetCurrentProcessorNumber` через сохранённый JNA-интерфейс, чтение/запись JSON record `Macro` через Gson и 100 000 вызовов `CrystalAuraRenderer.Tween.force(double)`. Результат содержит `jnaInteropTestPassed`, `macroJsonTestPassed`, `crystalTweenTestPassed`. Члены Java records и имена JNA-интерфейсов/структур/callback сохраняются для совместимости с отражением и DLL. Классы records продолжают переименовываться.

Точечно подавлены сообщения о членах Minecraft, доступных после access widener/mixin-преобразований Fabric, полиморфных вызовах MethodHandle, отсутствующих Linux D-Bus и необязательных интеграциях ECJ с Ant/новыми JDK. Глобальное игнорирование предупреждений не включено.

Справочник параметров: [официальная документация ProGuard](https://www.guardsquare.com/manual/configuration/usage).
