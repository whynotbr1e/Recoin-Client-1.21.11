# Changelog Recoin DLC

Период: 11 октября — 1 ноября 2026. Первый коммит за период появился 15 октября, с 11 по 14 октября коммитов нет.

Всего 36 коммитов (из них 26 рабочих и 10 merge) и большой блок незакоммиченных правок.

**Как составлено.** У многих коммитов сообщения вроде `dsadsa`, поэтому описания взяты из кода: классы, настройки, тексты описаний модулей. Это не проверка в игре. Пункты с пометкой «(по коду)» описаны только по названиям и настройкам, поведение не подтверждено. В крупных коммитах мелкие правки перечислены не построчно.

---

## Незакоммичено (рабочая копия на 1 ноября)

### Новое
- **Котик в главном меню** (`MenuCat`). Ходит, прыгает по кнопкам, тыкает их лапой (только визуально, кнопки не срабатывают), смотрит на курсор, по клику мурлычет и пускает сердечки.
- **MusicPulse.** Цвет темы, камера, северное сияние и рамка экрана качаются под бас системного звука. Захват через WASAPI loopback, только Windows.
- **Логотип можно дёргать** (`LogoToy`). В главном меню и над панелью инвентаря логотип тянется мышкой как резина и пружинит обратно.
- **Emotes.** Колесо эмоций: выбор и проигрывание анимаций своего персонажа. Набор анимаций лежит в `assets/minecraft/emotes`.
- **AutoSorter.** Раскладывает ресурсы по сундукам и шалкерам на базе, одинаковые предметы собираются в одном месте.
- **KineticLyrics.** Слова играющей песни появляются в мире вокруг игрока по 1–2 слова.
- **Экран статистики** (`StatsScreen`, `ClientStats`). Время в клиенте и в игре, запуски, удары, смерти, тотемы, эмоции, пройденная дистанция. Кнопка в главном меню.
- **Питомцы-косметика** (`WardrobePetController`, `WardrobePetModel`). 31 текстура: капибара, корги, аксолотль, мини-дракон, панда, пингвин, НЛО-дрон и другие.
- **TargetESP: режим нитей** (`ThreadsTargetESP`).
- **Булавы для CustomMace.** 10 новых моделей: Anchor, Bell, Brazier, Geode, Jester, Lollipop, Mushroom, Skull, Solar, Urchin.
- **Импорт моделей косметики.** `ImportedModelLoader` расширен: загрузка `.json` и `.bbmodel` с текстурами `.png`.
- **Гардероб косметики** (`cosmetics/wardrobe`).
- **Новые текстуры кругов** `circle_runes` и `circle_sigil`, вероятно для `JumpCircle` (по коду).

### Изменено
- **Медиаплеер: поиск текстов песен.** LRCLIB при перегрузке отвечает 429/5xx, раньше это считалось отсутствием текста. Теперь:
  - временные ошибки повторяются с паузой и учётом `Retry-After`;
  - «не найдено» и «сервис упал» различаются;
  - добавлены запасные источники NetEase (с таймингом) и lyrics.ovh (без тайминга);
  - добавлен общий кэш на 64 трека, плеер и KineticLyrics больше не дублируют запросы.
- **StreamerMode.** Подменённый ник теперь в цвет темы и жирный в ванильном тексте. В HUD-шрифте только цвет.
- **Вотермарка.** Логотип чита получил свечение по контуру.
- **Уведомления о подборе.** Донатные предметы (`don-item`, символы ★ и ✦ в названии) пишутся жирным.
- **HandsShader.** Убраны шейдеры «Голограмма» и «Лёд», сохранённый выбор сбрасывается автоматически.
- **Светлячки.** `FireFlyParticle` и `AmbientParticles` переработаны (по коду).
- **Прочие правки** без подтверждённого описания: `JumpCircle`, `Hud`, `HudEditorOverlay`, `DropdownMenuComponent`, `Fonts`, новый `WorldFontRenderer`, модель `newyear_sword`, шейдер `recoin_hand_effect`.

---

## 31 октября

### `8b71b41c` NoEatAnimation, фрилук
- **NoEatAnimation.** Убирает покачивание еды и зелий при употреблении.
- **CameraTweaks.** Фрилук теперь без плавного F5.

### `3eef386e` Пользовательская косметика
- **Система своей косметики** (`cosmetics/custom`). Свои предметы из кубов и костей, воксельные шаблоны, импорт моделей.
- **Редактор косметики** (`CosmeticEditorScreen`).
- **Правки** (по коду): `WayRepository`, `MediaPlayer`, `MediaLyrics`, `ServerHelper`, `AutoWarden`, рендер частиц, `EntityESP`, `Contrast`, `Trails`, `AirStuck`, `CameraTweaks`, `FriendUtils`.

### `14b0bd07` Нейро-ротации, AutoBrew, AutoLooter, оптимизация рендера
- **Aura: режим `neuro`.** Ротации от рекуррентной сети, пакет `rotation/neuro`.
- **Aura: режим `Shard`.** Стохастические ротации с фазами ускорения, пакет `rotation/shard`.
- **AutoBrew.** Автоматическая варка зелий: стойки, рецепты, тайминги, настройка `Auto Invis`.
- **AutoLooter.** Автолут с каталогом предметов; настройки `Farm Anarchy`, `Save Anarchy`, `Skip Junk`, `Chests`.
- **BacktrackTest.** Задержка, максимальный отрыв, показ бокса.
- **Baritone для ботов.** Набор новых миксинов `mixins/baritone/*` (чанки, сеть, ввод, сущности).
- **Оптимизация интерфейса** (по коду): `DirectRectPipeline`, `RectBatchGate`, `HudLayer`, `GuiRendererRingPoolMixin`, `TextFitCache`.
- **Правки** (по коду): `BloodMesh`, `ProjectilePrediction`, `Render3DUtil`, `Aura`, `EntityESP`, `LightningTargetESP`, `TrailRenderer`, `AutoTotem`, `Winter`, `AuctionHelper`, `WardenHelper`.

---

## 27 октября

### `1d427fb4` Тыквенная булава, боты, baritone, HUD
- **Тыквенная булава** (косметика).
- **Тексты песен в медиаплеере** (`MediaLyrics`, настройки `Media Player Lyrics` и `Lyrics Delay`).
- **Панель ботов** сильно расширена (`BotsPanel`), добавлены экран подключения и `BotSessions`.
- **Статистика фарма** (`FarmStats`), отчёты в Telegram (`Отчёты фарма`, `Сообщать о смертях`).
- **Baritone.** Покачивание головы (`BaritoneHeadSway`), правки `PathExecutor` и `LookBehavior`.
- **Правки:** `AutoWarden`, `AutoMedka`, `ServerHelperBinds`, `Armor`, `ArmorPiece`, `TargetHud`, `KillEffect`, `Notifications`, `SeeInvisible` (руки невидимых).

### `fff89321` BackTrack, AirPlace, вход Microsoft
- **BackTrack** с настройкой задержки.
- **AirPlace** с настройкой дистанции.
- **Вход через Microsoft** в менеджере аккаунтов (`MicrosoftLogin`).
- **Футер главного меню** (`MenuFooter`).
- **AbilitiesFly.** Режимы, скорость, предупреждение о дамагере.
- **Speed.** Таймер, скорость таймера, паузы в жидкости и приседе.
- **AutoSprint и NoDelay.** Настройка `Обход DonutSMP`.
- **Правки:** `AttackHandler`, `MaceHelper`, `MaceUtil`, `PacketCriticals`, `Aura`, `Spider`, `NoSlow`.
- **Удалён** режим ротации `TestSmoothMode`.

---

## 26 октября

### `7d21485e` CrystalAura, AutoCart, AutoGApple
- **CrystalAura.** Ставит и взрывает кристаллы и якоря по цели, закрывается обсидианом, заходит в дыру, умеет жемчуг в дыру.
- **AutoCart.** По клавише ставит рельсу и ТНТ-вагонетку, поджигает огненным луком.
- **AutoGApple.** Сам ест золотое яблоко из левой руки при низком здоровье.
- **MovementHelper.** Прыжок или присед у края блока.
- **Новые режимы ротации:** `Shard Test` (`MimicalSmoothMode`), `Spooky Test`, `StepAngle`, `FrameStep`, легитная FunTime-ротация.
- **Команда `.tv`.** Создание, удаление, размер и адрес ТВ-экранов.
- **Боевые утилиты** `common/util/combat` (точки прицеливания, сглаживание, рейкаст).
- **NoSlow** сильно переработан, **AutoExtinguish** дополнен (`Aim`, `Batch`, `Through Walls`).

### `118100e1` Хотфикс
- Убран лишний символ в `TargetHud`.

---

## 25 октября

### `1d3b332a` Скрипты, ТВ, NeuroWalk, Scaffold
- **Система скриптов** (`common/script`). Загрузка, компиляция, проверка байткода, политика доступа, настройки и адаптеры к API клиента.
- **Команда `.script`:** `list`, `reload`, `toggle`, `settings`, `set`, `log`, `clear`, `status` и другие.
- **MCP-сервер для скриптов** (`common/script/mcp`): инструменты `scripts_list`, `script_read`, `script_write` и другие.
- **TVScreens.** Экраны-телевизоры в мире с браузером: YouTube, Google и любые сайты.
- **NeuroWalk.** Нейросетевая ходьба, команда `.walkai` (`train`, `stop`, `learn`, `run`, `status`, `log`, `list`).
- **Общая сессия.** Команда `.session` / `.share` (`start`, `stop`, `take`, `give`, `status`), проброс порта.
- **Scaffold.** Дальность установки, предикт, присед у края, подъём при прыжке, широкий мост, аварийный приоритет, визуализация.
- **CrystalOptimizer, NoSlotChange** (по коду).
- **ItemPhysics.** Физика выброшенных предметов.
- **AutoKeyFinder** вместо `KeyFinder`. Летит к цели, ищет вагонетки с сундуками, лутает, складывает в эндер-сундук и возвращается.
- **Режимы ротации:** `InstantSmoothMode`, `NeuroWalkSmoothMode`.
- **SwingAnimations** переработан: свинги, скорость, наклон, развороты по осям.

### `eb39e6c4` Новое главное меню, HudKit, AutoMedka
- **AutoMedka.** Фармит медный данж: разбивает вазы, лутает бочки и выгружает лут. Команда `.medka`.
- **Главное меню и менеджер аккаунтов переписаны** (`mainmenu/MenuKit`, `MenuDraw`).
- **Новый набор HUD** (`HudKit`), отдельные слоты брони (`ArmorPiece`).
- **`SafeFile`:** запись файлов через отдельный класс (по коду).
- **AutoWarden, KillEffect, LoadingScreen, EntityESP:** правки.
- **Удалено:** выбор обоев и видеофон меню (`WallpaperSelectorScreen`, `WallpaperStore`, `LoopingVideoTexture`), стили HUD `Card` и `Legacy` (добавлены 20 октября), `OpponentCooldowns`.

---

## 23 октября

### `b399bc1d` NoSlow
- **NoSlow** расширен, правки `ClientPlayNetworkHandlerMixin` и `WorldTweaks` (по коду).

---

## 22 октября

### `499190a6` InventoryLayout, ходьба для AutoWarden
- **InventoryLayout.** Раскладка инвентаря: прозрачность, подсветка чужих предметов, учёт названий.
- **HumanWalker, HumanMovementProfile.** Человекоподобная ходьба для фарма варденов.
- **AimAssist.** FOV, скорость и шум FunTime, сила от мышки.
- **Velocity, PotionWheelController, AutoAccept (фильтр по никам), NoDelay:** правки.
- **Казино и ChainsTargetESP:** большие правки (`CasinoPanel`, `ChainsTargetESP`).
- **Команда `.config`, `EventManager`, ZakoOpt:** правки (по коду).

---

## 21 октября

### `f144ce80` ProjectilePrediction, кровь, медиаплеер
- **MediaPlayer** переработан.
- **ProjectilePrediction, SkeletonESP, BlockOverlay, BloodKillEffect, BloodMesh:** переработка.
- **Режимы Aura:** убран движок `LegitAimAssistEngine` и режим `SpookyTimeOld`.
- **Мелкие правки:** `AutoTotem`, `AutoTrade`, `AncientFarmer`, `AuctionHelper`, `PotionTracker`, `FullBright`, `TelegramAPI`, `FileController`.

---

## 20 октября

- **`f92dfced` Меню.** Разделы Боты, Конфиги, Автобай и Косметика на общем `MenuKit`. Таблицы с действиями при наведении, карточка предмета с ценой в автобае, гардероб с категориями. Названия разделов переведены.
- **`a5c2e821` Discord RPC и StreamerMode.** Анимированная гифка в Discord RPC, скрытие номера анархии без лишних регулярных выражений, хуки в миксинах для новых модулей.
- **`9ef0eddc` Комбат и движение.** Сброс спринта режим `Ультра`, правки ауры и триггербота, `PitBike`, `AirStuck` (`Ground Stop`), `AntiBot`, `NoDelay`, `ProjectionUtil`.
- **`7076290c` Инвентарь.** Сортировка сундуков, команда `.inv` (просмотр брони и чар игрока рядом), команда `.itemdump`, подсветка шипов и отдачи.
- **`d6011259` HUD.** Новый THUD (HP вокруг головы, абсорбция, броня, компакт-стиль), вотермарка с логотипом, стили `Card` и `Legacy` для всех элементов (позже удалены).
- **`debe64f3` PlayerGlass.** Жидкое стекло на моделях игроков: преломление, блики, волны, радуга.
- **`edb18f46` Атмосфера.** Модуль `Ambience`: светлячки, брызги, следы на снегу и песке, две луны, живые облака, падающие звёзды, божьи лучи, туман в низинах, слоу-мо при убийстве. Новогодний режим `Atmosphere`: снег, гирлянда, сани Деда Мороза.
- **`92bac406` TargetESP.** Режимы: сакура, бабочки, светлячки, дракон, карты, цепи, пламя, снежинки, вода, гирлянда, новые черепа.
- **`49cb3207` Казино и новый год.** Скачки, кейсы с предметами, склад, апгрейдер, ракетка, новогодняя рулетка. Коллекция косметики: леденцовый меч, ёлочная булава, снежные крылья, Дед Мороз.
- **`3a1cb5ae` Хотфикс.** Снежные крылья перекрашены в насыщенный ледяной цвет, чтобы не путались с ангельскими.

---

## 18 октября

### `07b63bc4` Боты, ZakoOpt, большой пакет
- **ZakoOpt.** Пакет оптимизации с экраном настроек, бенчмарком и монитором. 46 функций:
  - блоки: `BlockEntityCache`, `BlockEntityEarlyCull`, `FarLeaves`, `FewerAllocations`, `LeafCull`, `LookupCaches`, `MicroOpts`, `MovingBlockCache`, `MovingBlockFlatLight`, `SignCache`;
  - сущности и предметы: `EntityAnimFreeze`, `EntityLod`, `ItemLod`, `ItemSingleCopy`, `ParallelModels`, `PlayerLod`, `RestingItems`, `StatePool`;
  - частицы: `ParallelParticles`, `ParticleLight`, `ParticleLod`, `ParticlePhysics`;
  - рендер: `CorePin`, `DisplayCull`, `FastBlit`, `FboShare`, `FrameFence`, `ImmediateRing`, `LazyClear`, `LunarMultiDraw`, `NoEntitySort`, `NoItemSort`, `OcclusionCull`, `OutlineSkip`, `RenderScale`, `RingZeroCopy`, `SkinAtlas`, `WriterCache`;
  - спавнеры: `SpawnerCull`, `SpawnerReplay`, `SpawnerTickCache`;
  - интерфейс: `BidiCache`, `GuiAnimatedItems`, `HudCache`, `PreparedTextCache`.
- **Боты.** Сессии-боты внутри клиента (`BotSession`, `BotBrain`), панель в меню, команда `.bot` (`connect`, `switch`, `remove`, `say`, `module`, `list`).
- **AutoExtinguish.** Тушит огонь вокруг места, где рядом умер игрок.
- **PortalGui.** Портал не закрывает меню, инвентарь и чат.
- **TotemEffect.** При сносе тотема из игрока вылетает призрак.
- **Северное сияние** (`AuroraSky`, настройки в `WorldTweaks`): цвета, яркость, скорость, высота, только ночью.
- **Режим ротации для Baritone** (`BaritoneSmoothMode`), `HudStyle`.
- **HUD и модули переработаны:** `Watermark`, `TargetHud`, `StaffList`, `Notifications`, `Potions`, `Armor`, `HotKeys`, `AutoCrystal` (`W-Tap`), `AutoTotem`, `TargetPearl`, `ScreenWalk`, `BlockOverlay`, `SkeletonESP`, `JumpCircle`, `WorldLightning`, `StyledBlurPipeline`.
- **Удалено:** `AttackEffect`, `HotBar`, `BossBars`, `ScoreBoard` как элементы HUD (удаление по итоговому состоянию кода, точный коммит для каждого не проверялся).

### `d9231e14` Режим RAKE
- **Новый режим ротации** `RakeDolboebSmoothMode`, правки `SpookyTimeSmoothMode` и `Aura`.

### `86db7cd1` Хотфикс RAKE
- Ограничен шаг по pitch, скорость и максимальный шаг подняты.

---

## 15 октября

### `3d195902` BassBoost, Bot, AutoFly
- **BassBoost.** Усиливает низкие частоты игровых звуков через OpenAL EFX.
- **AutoFly.** Включает `/fly` и `/flyspeed 10`, когда надеваешь элитры.
- **Bot** (модуль), **NoEatAnimation** (первая версия), **SkullTargetESP**.
- **Новый режим ротации** `EblanSmoothMode`.
- **Лог падений при запуске** (`StartupCrashLogger`).
- **HandsShader** упрощён, **MaceHelper** (`Быстрый доворот`), `AutoWarden`, `ClickAction`, `ServerHelper`, `ActionTracker`: правки.

---

## Хотфиксы и исправления

| Что | Где |
|---|---|
| Падение игры из-за `media-player-info` при зависшем сервисе медиа Windows: на Windows треки теперь читаются через процесс PowerShell | не закоммичено |
| Тексты песен пропадали при ошибках LRCLIB | не закоммичено |
| Сохранённый удалённый шейдер рук сбрасывается автоматически | не закоммичено |
| Фрилук работает без плавного F5 | `8b71b41c` |
| Лишний символ в `TargetHud` | `118100e1` |
| Флаг AutoSprint на SpookyTime: клиент только держит клавишу спринта, а не выставляет спринт сам | `9ef0eddc` |
| `BlockFinder`: удаление блок-сущностей при выгрузке чанка за O(1) вместо поиска по списку | `9ef0eddc` |
| Триггер `Staff` в AutoLeave учитывает активный стиль списка | `9ef0eddc` |
| Снежные крылья путались с ангельскими | `3a1cb5ae` |
| Настройка шага и скорости RAKE | `86db7cd1` |

Мелкие исправления внутри крупных коммитов (`14b0bd07`, `07b63bc4`, `eb39e6c4`, `f144ce80`, `499190a6`) в таблицу не вошли: сообщения этих коммитов ничего не описывают.
