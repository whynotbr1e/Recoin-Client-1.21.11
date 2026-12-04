# Основания дневного ченжлога: 12 ноября 2026

Период: календарное 12 ноября, Europe/Kiev. Это отдельный дневной список, а не сокращённая копия обзора за 72 часа.

## Метод

Проверены изменённые и новые файлы из `git diff HEAD` и `git ls-files --others --exclude-standard`; для дневного отбора использована дата `LastWriteTime` файлов. Последний коммит — `e6f2543f` от 7 ноября. Git не хранит время отдельных незакоммиченных hunks, поэтому свежая дата файла сама по себе не доказывает дату всего diff.

Для отделения старых изменений использована сохранённая утренняя инвентаризация `build/changelog-worktree-inventory.json`, предыдущие прочитанные версии кода и перечень старых пунктов. В частности:

- В ModuleRepository сегодня добавлены AutoExp и Saturation вместо Contrast; старые HitColor, удаление WorldLightning и BacktrackTest в дневной список не перенесены.
- В TargetESP сегодня добавлены виды призраков 4–8 и их параметры. «Песочные часы» и отложенная отрисовка относятся к прежним правкам и здесь не объявлены новыми.
- В Atmosphere сегодня добавлено северное сияние, а не повторно все восемь прежних пресетов.
- Модели Питера/Арии, WIN/LOSE и еда в TargetHUD, новые звуки, исправление обложек MediaPlayer, AirStuck и NoSlow из предыдущего обзора не включены.
- Дневная инвентаризация сохранена в `build/changelog-2026-11-12-inventory.json`.

## Сопоставление с кодом

Пути ниже относительно `src/main/java/ru/recoin/`, если не указан другой корень.

| Изменение | Основание |
| --- | --- |
| AutoExp, бросок по удержанию, поочерёдная починка и возврат брони | Новый `implement/features/modules/player/AutoExp.java`: throwKey, quickRepair, Session, stashedSlots, restoreNextArmor; регистрация в `api/feature/module/ModuleRepository.java` |
| Совместимость AutoArmor | `implement/features/modules/combat/AutoArmor.java`: выход из onTick при AutoExp.isManagingArmor() |
| Saturation вместо Contrast | Новые `implement/features/modules/render/Saturation.java`, `common/util/render/pipeline/SaturationPipeline.java`, GLSL `assets/minecraft/shaders/core/recoin_saturation.*`; регистрация в ModuleRepository и вызов из `mixins/GameRendererMixin.java` |
| 25 новых свингов | `implement/features/modules/render/SwingAnimations.java`: раньше «Мод 1»–«Мод 11», теперь IntStream 0–36; новый `render/swing/SwingPresets.java`; presetStrength, presetDuration, secondStrength, secondSpeed |
| Виды призраков 4–8 | `implement/features/modules/render/TargetESP.java`: Ghost Type расширен с трёх до восьми вариантов, ghostRadius/ghostSize/ghostSwingSpeed/ghostWorldTrails; новые `render/esp/DebudaGhostTargetESP.java`, `OrbitGhostTargetESP.java` |
| SkeletonESP: цвета и позы | `implement/features/modules/render/SkeletonESP.java`: customColor, boneColor, friendColor; новый построитель геометрии, ветви sneaking/swimming/gliding |
| Северное сияние | `render/atmosphere/SystemAtmosphereSettings.java`, `SystemAtmosphereFrame.java`, `render/Atmosphere.java`, `common/util/render/pipeline/AtmospherePipeline.java`; новый `assets/minecraft/shaders/core/system_atmosphere/mood_aurora.fsh`, обновлённый uniforms.json |
| Постоянные профили ботов | Новый `common/util/bot/BotPreferences.java`: Profile, known, remember, save, FILE config/recoin/bots.json; подключение в BotSessions |
| Автовход/регистрация, команда, reconnect | BotPreferences: autoLogin, autoReconnect, command, onChat, onDisconnect, tick; профиль не исполнялся при подготовке ченжлога |
| Настройки каждого бота | BotPreferences.modules, saveModule/applyModule; изменения `common/util/bot/BotBrain.java`, BotSessions.module; новый `implement/screens/menu/WardenSettingsScreen.java` |
| Меню ботов | `implement/screens/menu/BotsPanel.java`: сохранённый known, массовые connect/disconnect, вкладки, профили, уведомления, ModuleSettings |
| Режимы анархий и команда | `implement/features/modules/misc/AutoWarden.java`: режим «Одна анархия»/«Разные»; новый `common/util/warden/luxury/WardenProfiles.java`; `implement/features/commands/defaults/WardenCommand.java`: add, main, сохранение режима бота |
| Настройки сундуков и маршрутов | AutoWarden: «Открывать от» — оставшееся время таймера в секундах; «Сундуков за заход», подсветка, пакетное открытие, «Предпроверка путей»; новый WardenReachMap |
| Лут и сдача | AutoWarden: новые WardenLootFilter/WardenInventory, отдельный `implement/screens/menu/WardenLootScreen.java`; режим брать только список/всё кроме списка; двойной сундук/воронки; морковки из сундука/эндер-сундука |
| Выход с добычей и ожидание | AutoWarden: armed player threat, lootEscape, escapeDistance/ожидание; новый WardenSupport и `implement/screens/menu/WardenReconnectScreen.java` с таймером/отменой возврата |
| Невидимость, бегство, ожидание на краю | AutoWarden: useInvisibility, fleeWarden, armed player handling, edgeHide; добавленные названия/описания сопоставлены с прежней версией из HEAD |
| Боссбары отдельных сессий | Новый `common/util/warden/luxury/WardenBossBars.java`, `mixins/bot/BotBossBarHudMixin.java`; защита отсутствующих боссбаров и карты по ClientPlayNetworkHandler |
| AutoMedka | `implement/features/modules/misc/AutoMedka.java`: наследование WardenFarmBase вместо AutoWarden; новый общий WardenFarmBase; переиспользование supplyMemory/lootMemory. Фарм горшков уже существовал и не объявлен новым |
| Учёт добычи | `common/util/warden/FarmStats.java`: overload loot(String,int), использованная новая ветка подсчёта; не заявлялось появление статистики с нуля |
| ClickAction / Wind Charge | `implement/features/modules/misc/ClickAction.java`: windLatencySamples, ExplosionS2CPacket, расчёт момента прыжка, повторные попытки/КД, windChargeDebug с высотой/таймингом |
| NoDelay | `implement/features/modules/player/NoDelay.java`: новый jumpMode Standard/Instant, Instant по умолчанию и сброс jumpingCooldown; DonutSMP-настройка остаётся в Standard |
| HotKeys | `implement/features/draggables/HotKeys.java`: PREVIEW при пустом keysList только если открыт чат |
| Миграции конфигов | `api/file/impl/ModuleFile.java`: contrast → saturation, Strength → Насыщенность; «Вид 4 (Debuda)» → «Вид 4»; Jump Mode «Debuda» → «Instant» |
| CrystalAura: кандидат на обход | `combat/crystalaura/CrystalAuraRenderer.java`: три присваивания в force; описание и ограничения в `docs/crash-fixes-2026-11-11.md` |

## Технические работы сегодня

Утром расширены RecoinAudit/RecoinSmoke, добавлены TweenC1Probe и генератор отчёта. Подробности: `docs/crash-audit-2026-11-12.md`. Эти проверки относятся к записанным там хешам утренних JAR и не подтверждают вечерние изменения AutoExp/Saturation/ботов/AutoWarden. В рамках подготовки дневного ченжлога код модулей не запускался и сборка заново не тестировалась.

Не заявлялись: устранение всех фризов, подтверждённое исправление краша после внешнего протектора, гарантированный обход античитов или успешный полный сетевой цикл автофарма на сервере.
