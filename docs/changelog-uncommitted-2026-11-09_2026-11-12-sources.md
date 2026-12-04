# Основания ченжлога незакоммиченных изменений

Снимок рабочего дерева: 12 ноября 2026, 08:49 Europe/Kiev. Период: последние 72 часа, с 9 ноября 08:49 до 12 ноября 08:49.

## Как определён период

- Проверены `git diff HEAD`, список новых файлов через `git ls-files --others --exclude-standard`, даты файлов и соответствующий код.
- Последний коммит — `e6f2543f`, 7 ноября. Staged-изменений на момент проверки нет. Опубликованный месячный ченжлог не использовался как доказательство новых функций.
- Git не хранит время отдельных незакоммиченных правок. Отбор по времени относится к файлам, а не к каждому hunk: свежая дата файла не доказывает, что весь его diff сделан за 72 часа.
- В инвентаризации `src`, `scripts` и `proguard-recoin.pro`: 129 существующих изменённых/новых файлов с датой внутри периода, 75 с более ранней датой, 4 удалённых файла без доступной даты изменения рабочего файла.
- Зависимые ассеты включены в описание соответствующей свежей функции, даже если при копировании сохранилось старое время: например, WAV-файлы новых звуков имеют дату 3 января.
- Удаление BacktrackTest и отключение WorldLightning подтверждены свежим изменением ModuleRepository от 10 ноября; замена старых шейдеров Atmosphere — свежим кодом Atmosphere и нового pipeline от 9 ноября.
- Полная инвентаризация сохранена в `build/changelog-worktree-inventory.json`. Ченжлог описывает наличие изменений в коде, а не факт опубликованного релиза.

## Сопоставление пунктов и кода

| Пункт | Подтверждение в рабочем дереве |
| --- | --- |
| HitColor | `src/main/java/ru/recoin/implement/features/modules/render/HitColor.java`; `common/util/render/pipeline/HitColorRenderLayers.java`; `mixins/EquipmentRendererMixin.java`, `mixins/OverlayTextureMixin.java`; регистрация в `ModuleRepository.java` |
| Песочные часы | `implement/features/modules/render/TargetESP.java`: новый вариант и регистрация эффекта; новый `render/esp/HourglassTargetESP.java` |
| Восемь пресетов Atmosphere и настройки | `render/Atmosphere.java`; новые `render/atmosphere/SystemAtmosphereSettings.java`, `SystemAtmosphereFrame.java`, `AtmosphereWorld.java`, `AtmosphereUniforms.java`; `common/util/render/pipeline/AtmospherePipeline.java`; новые `assets/minecraft/atmosphere/systemdlc` и `shaders/core/system_atmosphere` |
| Питер, Ария, позы Питера и Figura | `render/cosmetics/Cosmetics.java`; `render/custommodels/CustomPlayerModelRenderer.java`; новые `FiguraModel.java`, `FiguraPlayerModelRenderer.java`, ассеты `assets/minecraft/cosmetics/figura`; `licenses/SystemDLCModels.md` |
| WIN/LOSE и индикатор употребления предмета | `implement/features/draggables/TargetHud.java`; флаги `targetWinLose`, `targetEating` в `render/Hud.java`; настройки в `screens/hud/HudEditorOverlay.java` |
| AirStuck | `movement/AirStuck.java`: новые `releaseInterval`, `improveCriticals`, `oldPosition`, удержание/освобождение обновлений цели; корректировки Aura, AttackHandler и BackTrack |
| Wall Bypass | `combat/Aura.java`, новый `combat/killaura/attack/ShardWallBypass.java`; настройка `wallBypassFullBlocksOnly` |
| Sounds | `misc/Sounds.java`: список вырос с 3 до 18 вариантов, добавлен `toggleWaveFile`; `api/system/sound/SoundManager.java` и WAV-ассеты |
| UseTracker | `render/PotionTracker.java`: visible name `UseTracker`, новый вывод эффектов; новый `common/util/item/UseTrackerText.java`; `CooldownReadyNotifier.java`, `Hud.java`, `HudEditorOverlay.java` |
| MediaPlayer | `implement/features/draggables/MediaPlayer.java`: поколение обложек, привязка ответа Windows к приложению/треку/исполнителю, кэш раздельных ответов, смещение текста на 250 мс |
| Notifications | `implement/features/draggables/Notifications.java`: многострочный текст, шрифты сегментов и размеры уведомлений |
| ServerHelper HUD | `implement/features/draggables/ServerHelperBinds.java`: размер иконки 7 → 8, выравнивание по пикселям и flush до/после предмета |
| ProjectilePrediction | `render/ProjectilePrediction.java`: регистрация `splashRadius`, столкновение зелий с живыми сущностями, отображение колец при прицеливании/попадании |
| Порядок TargetESP / JumpCircle | `render/TargetESP.java`, `render/JumpCircle.java`, `mixins/GameRendererMixin.java`: отложенная отрисовка после эффектов мира, сохранение/восстановление проекции и очистка состояния |
| Туман WorldTweaks | `render/WorldTweaks.java`: отключение обычного fog при активной Atmosphere, новый вызов drawFog и закрытие pipeline |
| NoSlow / Grim All | `movement/NoSlow.java`: `isGrimAllEatingHurt`, обработка hurtTime/еды, сброс очереди и фазы при смене мира/активации |
| Краш комнаты | `screens/mainmenu/RoomGuiRenderer.java`: запись сгруппирована по RenderLayer, не используются завершённые VertexConsumer; воспроизведение и проверка описаны в `docs/crash-fixes-2026-11-11.md` |
| Перетаскивание ClickGUI | `screens/menu/MenuScreen.java`: вызов только действительного drag DropdownMenuComponent, удалены лишние пустые callback |
| Экран загрузки | `common/util/render/LoadingScreenRenderer.java`: заголовок, три стадии точек, атлас Inter Bold |
| Профиль | `com/adl/nativeprotect/User.java`, `core/client/UserProfile.java`, `core/Main.java`, `common/util/other/StringUtil.java` |
| Сборка, JNA и records | `proguard-recoin.pro`, `scripts/proguard.init.gradle`, `scripts/run-proguard.ps1`, `scripts/test-proguard.ps1` и `scripts/proguard-test`; JNA имена и члены records сохраняются |
| Проверки | `docs/crash-audit-2026-11-12.md` и `build/proguard/audit-summary.json`: отдельно приведены хеши полного и последующего направленного прогонов, ограничения и пропущенные интеграции |
| Кандидат на обход CrystalAura | `combat/crystalaura/CrystalAuraRenderer.java`: три отдельных присваивания в Tween.force вместо цепочки; `docs/crash-fixes-2026-11-11.md`; метод 26 байт, локально проверен C1. Исправление после внешнего протектора НЕ подтверждено |

Пути в таблице, начинающиеся с `implement`, `common`, `core`, `api`, `mixins`, относятся к `src/main/java/ru/recoin/`.

## Более ранние незакоммиченные изменения, не выданные за последние 72 часа

| Область | Последняя дата файла | Причина исключения |
| --- | --- | --- |
| HandsShader, HandEffectRenderer, MaskDiffPipeline и связанные GLSL | 8 ноября | Выходят за период; присутствуют в общем незакоммиченном diff |
| ShaderESP, ShaderEspGlowPipeline, ShaderEspOutlinePipeline и GLSL | 8 ноября | Выходят за период; это отдельные ранние правки обводки/свечения |
| EntityESP, CameraTweaks, ShapeShaderRenderer и rounded-texture GLSL | 8 ноября | Не приписываются этому трёхдневному периоду |
| TargetHudFeedback | 8 ноября | Более ранняя вспомогательная часть; свежая интеграция WIN/LOSE в TargetHud от 9 ноября учтена |
| NoSlow event/mixin и RotationController | 8 ноября | Более ранние сопутствующие изменения; свежие изменения самого NoSlow от 9 ноября включены |
| CS2-ножи, KnifeMesh, KnifeViewRenderer, текстуры/меши и импортёр | 6 ноября | Не новые за выбранные 72 часа |
| AimAssist | 6 ноября | Более ранние незакоммиченные изменения |
| WayRepository, QuickLogger и текстура плаща | 7–8 ноября | Выходят за период |

`apps`, `sites`, `export` и ранее созданные документы не включены в пользовательский ченжлог Minecraft-клиента. Коммиты и уже опубликованные функции из месячного обзора не добавлялись повторно.

Не заявлялись: гарантированный обход античитов, рост урона от «Улучшить криты», исправление всех крашей внешнего протектора или успешная проверка всех сетевых сценариев.
