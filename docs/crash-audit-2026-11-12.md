# Проверка JAR на сбои: 11–12 ноября 2026

Проверяемый новый JAR: `C:\Users\pc\Desktop\Recoin-DLC-1.21.11\build\libs\RecoinDLC-1.1-obfuscated.jar`.
SHA-256: `8A5E479838455F1EFDCD70DC2CC8DBC8015E17DAEAD8FBAE5732AF46627BCF17`.

Проверка выполнялась на Java 21 / Minecraft 1.21.11 / Fabric Loader 0.19.2 в изолированных профилях с отдельными мирами. Внешний AOT-протектор и Java 27-internal в эти прогоны не включались.

## Прогоны

| Прогон | Статус | SHA-256 |
| --- | --- | --- |
| Полный прогон без Sodium | completed | `E5CC5A7D0EF0320882F2F03EEF9814A9F2D5DA310376F5D1BC6D8BAEE30897A0` |
| Новый JAR: интерфейс и цели, Sodium + Mod Menu | completed | `8A5E479838455F1EFDCD70DC2CC8DBC8015E17DAEAD8FBAE5732AF46627BCF17` |

Полный прогон относится к предыдущему JAR. Сравнение классов с новым JAR: изменены только Tween.force и таблица строк Spark в том же CrystalAuraRenderer; байткод Spark совпадает. Новый метод force имеет 26 байт вместо 29, с отдельными присваиваниями вместо цепочки. Результат сравнения: build/proguard/audit-class-delta.txt и audit-spark-before/after.txt.

## Результаты по виду проверки

| Прогон | Проверка | Прошло | Ошибки | Пропущено |
| --- | --- | ---: | ---: | ---: |
| Полный прогон без Sodium | setting-schema | 865 | 0 | 0 |
| Полный прогон без Sodium | class-linkage | 1955 | 0 | 7 |
| Полный прогон без Sodium | screen | 11 | 0 | 1 |
| Полный прогон без Sodium | world-module | 1308 | 0 | 3 |
| Полный прогон без Sodium | menu-category | 6 | 0 | 0 |
| Новый JAR: интерфейс и цели, Sodium + Mod Menu | setting-schema | 865 | 0 | 0 |
| Новый JAR: интерфейс и цели, Sodium + Mod Menu | class-linkage | 1960 | 0 | 2 |
| Новый JAR: интерфейс и цели, Sodium + Mod Menu | screen | 11 | 0 | 1 |
| Новый JAR: интерфейс и цели, Sodium + Mod Menu | menu-category | 6 | 0 | 0 |
| Новый JAR: интерфейс и цели, Sodium + Mod Menu | menu-section | 8 | 0 | 0 |
| Новый JAR: интерфейс и цели, Sodium + Mod Menu | module-settings-ui | 133 | 0 | 9 |
| Новый JAR: интерфейс и цели, Sodium + Mod Menu | world-module | 420 | 0 | 0 |
| Новый JAR: интерфейс и цели, Sodium + Mod Menu | isolated-lifecycle | 1 | 0 | 0 |

## Покрытие и ограничения

- Инвентаризация: 178 зарегистрированных модулей, 865 настроек. Проверялись условия видимости, выбор режима и числовые диапазоны.
- Полный прогон: отдельное включение/выключение модулей, тики и кадры, альтернативы SelectSetting/BooleanSetting и границы ValueSetting. Настройки возвращались в исходное состояние.
- Второй прогон: категории и специальные разделы ClickGUI, окна настроек, combat/render-модули с тестовым игроком в кадре; MultiSelect-группы включены полностью, чтобы активировать отрисовку целей и эффекты мира. Это не перебор всех сочетаний настроек.
- HUD, HandsShader, ShaderESP, CrystalAura и остальные render/combat-модули присутствуют в подробном списке сценариев. Успех означает отсутствие сбоя в конкретном проверенном сценарии, а не подтверждение всей игровой логики.
- TelegramAPI и AnyDesk не активировались, чтобы не отправлять сообщения и не открывать удалённые соединения; SelfDestruct не активировался в общем прогоне, так как блокирует клиент и меняет остальные модули. Их классы/настройки включены в статическую проверку.
- ReconnectScreen не запускался: он автоматически соединяется с реальным сервером. Серверные аукционы, античиты, внешние сервисы, оплата и реальные аккаунты не проверялись.
- MCEF/Chromium не установлен: TVBrowser/TVKeyEvents не проверены с настоящим браузером. Отсутствующие необязательные интеграции выделены как пропуски, а не падения клиента.
- В raw-отчётах сохранены первоначальные результаты: отсутствие popup у намеренно скрытых модулей и отсутствие compile-only интеграций помечены классификацией в audit-summary.json.
- Падение Java 27-internal из hs_err_pid2856.log не считается исправленным до повторного запуска нового JAR через сторонний протектор.
- Отдельный сценарий CrystalAura подтвердил захват тестового игрока при отключённых условиях Pause. SelfDestruct прошёл включение и восстановление состояния клиента/HUD.
- Регрессия Tween: 100 000 вызовов и проверки completion callback в игровом smoke-тесте; отдельный процесс с TieredStopAtLevel=1 подтвердил C1-компиляцию нового метода (26 байт) и 200 000 вызовов, включая NaN, бесконечности и знаковый ноль. Лог: build/proguard/tween-c1-probe.log.

## Неразобранные ошибки

В завершённых сценариях не зафиксированы. Пропуски и ограничения перечислены выше.

## Зарегистрированные модули

| Модуль | Категория | Настроек | Сценариев в мире | Ошибки |
| --- | --- | ---: | ---: | ---: |
| AimAssist | COMBAT | 9 | 19 | 0 |
| AimBot | COMBAT | 7 | 12 | 0 |
| AntiBot | COMBAT | 1 | 4 | 0 |
| Attack Aura | COMBAT | 50 | 130 | 0 |
| AutoCart | COMBAT | 1 | 2 | 0 |
| AutoExplosion | COMBAT | 3 | 8 | 0 |
| AutoExtinguish | COMBAT | 4 | 10 | 0 |
| AutoGApple | COMBAT | 3 | 7 | 0 |
| AutoPotion | COMBAT | 2 | 4 | 0 |
| AutoSwap | COMBAT | 7 | 24 | 0 |
| AutoTotem | COMBAT | 11 | 22 | 0 |
| BackTrack | COMBAT | 4 | 10 | 0 |
| CrystalAura | COMBAT | 17 | 31 | 0 |
| CrystalOptimizer | COMBAT | 0 | 2 | 0 |
| Elytra Target | COMBAT | 5 | 10 | 0 |
| FastBow | COMBAT | 1 | 3 | 0 |
| HitBox | COMBAT | 3 | 5 | 0 |
| MaceHelper | COMBAT | 1 | 4 | 0 |
| No Server Rotation | COMBAT | 0 | 2 | 0 |
| NoFriendDamage | COMBAT | 0 | 2 | 0 |
| NoInteract | COMBAT | 0 | 2 | 0 |
| PacketCriticals | COMBAT | 1 | 6 | 0 |
| ShiftTap | COMBAT | 0 | 2 | 0 |
| SpearBoost | COMBAT | 0 | 2 | 0 |
| TargetPearl | COMBAT | 4 | 8 | 0 |
| TriggerBot | COMBAT | 5 | 16 | 0 |
| Velocity | COMBAT | 2 | 12 | 0 |
| WebTrap | COMBAT | 2 | 6 | 0 |
| ActionTracker | MISC | 0 | 1 | 0 |
| Anchor Farming | MISC | 6 | 7 | 0 |
| AncientFarmer | MISC | 1 | 2 | 0 |
| AncientXRay | MISC | 0 | 1 | 0 |
| AnyDesk | MISC | 4 | 0 | 0 |
| AppleFarm | MISC | 0 | 1 | 0 |
| AuctionRelist | MISC | 0 | 1 | 0 |
| AutoAccept | MISC | 5 | 5 | 0 |
| AutoAuth | MISC | 2 | 1 | 0 |
| AutoBuy | MISC | 9 | 13 | 0 |
| AutoDuel | MISC | 2 | 9 | 0 |
| AutoEnd | MISC | 7 | 6 | 0 |
| AutoInventory | MISC | 8 | 7 | 0 |
| AutoKeyFinder | MISC | 10 | 18 | 0 |
| AutoLeave | MISC | 3 | 4 | 0 |
| AutoLooter | MISC | 4 | 4 | 0 |
| AutoMedka | MISC | 10 | 7 | 0 |
| AutoMessage | MISC | 1 | 1 | 0 |
| AutoSell | MISC | 5 | 3 | 0 |
| AutoSorter | MISC | 7 | 10 | 0 |
| AutoTrade | MISC | 12 | 25 | 0 |
| AutoWarden | MISC | 10 | 7 | 0 |
| BaseFinder | MISC | 8 | 11 | 0 |
| BassBoost | MISC | 1 | 3 | 0 |
| ChatHelper | MISC | 3 | 4 | 0 |
| ClanUpgrade | MISC | 0 | 1 | 0 |
| ClickAction | MISC | 6 | 3 | 0 |
| ContainerStealer | MISC | 2 | 4 | 0 |
| CreeperFarm | MISC | 1 | 2 | 0 |
| ElytraHelper | MISC | 2 | 1 | 0 |
| Emotes | MISC | 4 | 4 | 0 |
| Free Cam | MISC | 4 | 6 | 0 |
| Health Bypass | MISC | 1 | 4 | 0 |
| InventoryManager | MISC | 6 | 3 | 0 |
| ItemScroller | MISC | 1 | 2 | 0 |
| LeaveTracker | MISC | 0 | 1 | 0 |
| LockSlot | MISC | 2 | 2 | 0 |
| MineHelper | MISC | 1 | 1 | 0 |
| NoSlotChange | MISC | 0 | 1 | 0 |
| PvPSafe | MISC | 0 | 1 | 0 |
| RPSpoofer | MISC | 0 | 1 | 0 |
| SelfDestruct | MISC | 1 | 1 | 0 |
| Server Joiner | MISC | 2 | 2 | 0 |
| ServerHelper | MISC | 32 | 10 | 0 |
| Sounds | MISC | 11 | 24 | 0 |
| TelegramAPI | MISC | 5 | 0 | 0 |
| AirJump | MOVEMENT | 1 | 2 | 0 |
| AirStuck | MOVEMENT | 8 | 12 | 0 |
| AutoFly | MOVEMENT | 0 | 1 | 0 |
| AutoJump | MOVEMENT | 1 | 2 | 0 |
| AutoSprint | MOVEMENT | 5 | 7 | 0 |
| Baritone | MOVEMENT | 12 | 17 | 0 |
| Blink | MOVEMENT | 2 | 4 | 0 |
| DragonFly | MOVEMENT | 1 | 3 | 0 |
| ElytraFly | MOVEMENT | 0 | 1 | 0 |
| ElytraMotion | MOVEMENT | 2 | 4 | 0 |
| FireWorkBooster | MOVEMENT | 22 | 20 | 0 |
| Fly | MOVEMENT | 3 | 7 | 0 |
| Grim Glide | MOVEMENT | 1 | 2 | 0 |
| Jesus | MOVEMENT | 6 | 9 | 0 |
| LongJump | MOVEMENT | 10 | 16 | 0 |
| MovementHelper | MOVEMENT | 3 | 5 | 0 |
| NoClip | MOVEMENT | 9 | 12 | 0 |
| NoFall | MOVEMENT | 1 | 2 | 0 |
| NoSlow | MOVEMENT | 2 | 14 | 0 |
| NoWeb | MOVEMENT | 1 | 3 | 0 |
| PITBIKE | MOVEMENT | 11 | 11 | 0 |
| Scaffold | MOVEMENT | 7 | 10 | 0 |
| ScreenWalk | MOVEMENT | 1 | 2 | 0 |
| Speed | MOVEMENT | 8 | 16 | 0 |
| Spider | MOVEMENT | 2 | 7 | 0 |
| Strafe | MOVEMENT | 2 | 3 | 0 |
| Timer | MOVEMENT | 0 | 1 | 0 |
| WaterSpeed | MOVEMENT | 2 | 3 | 0 |
| AirPlace | PLAYER | 1 | 3 | 0 |
| AntiAFK | PLAYER | 5 | 6 | 0 |
| AutoArmor | PLAYER | 0 | 1 | 0 |
| AutoBrew | PLAYER | 2 | 7 | 0 |
| AutoFarm | PLAYER | 27 | 46 | 0 |
| AutoFish | PLAYER | 0 | 1 | 0 |
| AutoRespawn | PLAYER | 0 | 1 | 0 |
| AutoTool | PLAYER | 0 | 1 | 0 |
| AutoUse | PLAYER | 1 | 1 | 0 |
| EnderChestPlus | PLAYER | 0 | 1 | 0 |
| FakePlayer | PLAYER | 1 | 2 | 0 |
| FastBreak | PLAYER | 0 | 1 | 0 |
| FastEXP | PLAYER | 1 | 2 | 0 |
| GodMode | PLAYER | 0 | 1 | 0 |
| InventoryLayout | PLAYER | 6 | 5 | 0 |
| ItemHelper | PLAYER | 6 | 1 | 0 |
| NoDelay | PLAYER | 2 | 2 | 0 |
| NoPush | PLAYER | 1 | 1 | 0 |
| Nuker | PLAYER | 4 | 6 | 0 |
| OpenWalls | PLAYER | 0 | 1 | 0 |
| PortalGui | PLAYER | 0 | 1 | 0 |
| StreamerMode | PLAYER | 3 | 3 | 0 |
| TapeMouse | PLAYER | 2 | 4 | 0 |
| Ambience | RENDER | 11 | 24 | 0 |
| Animations | RENDER | 5 | 10 | 0 |
| Arrows | RENDER | 6 | 10 | 0 |
| AspectRatio | RENDER | 2 | 20 | 0 |
| Atmosphere | RENDER | 19 | 42 | 0 |
| AuctionHelper | RENDER | 14 | 19 | 0 |
| BlockOverlay | RENDER | 8 | 28 | 0 |
| Box | RENDER | 1 | 2 | 0 |
| CameraTweaks | RENDER | 4 | 6 | 0 |
| ChinaHat | RENDER | 1 | 4 | 0 |
| Contrast | RENDER | 2 | 6 | 0 |
| CooldownHotbar | RENDER | 0 | 2 | 0 |
| Cosmetics | RENDER | 11 | 2 | 0 |
| CrossHair | RENDER | 5 | 10 | 0 |
| EntityESP | RENDER | 5 | 8 | 0 |
| FullBright | RENDER | 5 | 10 | 0 |
| HandsShader | RENDER | 20 | 50 | 0 |
| HealthHelper | RENDER | 2 | 2 | 0 |
| HitBubble | RENDER | 3 | 8 | 0 |
| HitColor | RENDER | 5 | 10 | 0 |
| HoldMyItems | RENDER | 0 | 2 | 0 |
| Interface | RENDER | 58 | 135 | 0 |
| ItemPhysics | RENDER | 0 | 2 | 0 |
| Items2D | RENDER | 0 | 2 | 0 |
| ItemSearcher | RENDER | 0 | 2 | 0 |
| JumpCircle | RENDER | 4 | 14 | 0 |
| KillEffect | RENDER | 12 | 23 | 0 |
| KineticLyrics | RENDER | 4 | 10 | 0 |
| MotionBlur | RENDER | 6 | 14 | 0 |
| MusicPulse | RENDER | 4 | 8 | 0 |
| NoEatAnimation | RENDER | 0 | 2 | 0 |
| NoRender | RENDER | 1 | 2 | 0 |
| Particles | RENDER | 8 | 2 | 0 |
| PenisESP | RENDER | 3 | 6 | 0 |
| PlayerGlass | RENDER | 10 | 17 | 0 |
| PotionTracker | RENDER | 2 | 6 | 0 |
| ProjectilePrediction | RENDER | 2 | 6 | 0 |
| Rain | RENDER | 16 | 38 | 0 |
| SeeInvisible | RENDER | 1 | 4 | 0 |
| ShaderESP | RENDER | 6 | 10 | 0 |
| ShulkerPreview | RENDER | 2 | 6 | 0 |
| SkeletonESP | RENDER | 1 | 2 | 0 |
| SwingAnimations | RENDER | 13 | 49 | 0 |
| TargetESP | RENDER | 5 | 56 | 0 |
| TotemEffect | RENDER | 3 | 8 | 0 |
| Trails | RENDER | 9 | 35 | 0 |
| TVScreens | RENDER | 9 | 19 | 0 |
| ViewModel | RENDER | 9 | 20 | 0 |
| WardenHelper | RENDER | 0 | 2 | 0 |
| WetWorld | RENDER | 0 | 2 | 0 |
| Winter | RENDER | 0 | 2 | 0 |
| WorldTweaks | RENDER | 19 | 64 | 0 |
| XRay | RENDER | 2 | 2 | 0 |
