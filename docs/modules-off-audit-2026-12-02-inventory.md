# Инвентаризация фоновых методов Recoin DLC

Сборка из текущей рабочей копии. Java 21, Minecraft 1.21.11, Fabric, Sodium 0.8.12.

В таблицах JFR `self` означает метод верхнего кадра, tree = метод есть в стеке, nearest = первый кадр Recoin от вершины.

Вес аллокаций — оценка JFR в байтах. В рейтинг CPU включён jdk.ExecutionSample.

Фильтр требует, чтобы отсутствовали invokestatic, invokevirtual и invokeinterface во всём теле метода.

Статический список mixin’ов показывает точки входа, достижимые при своих условиях. applied означает наличие строки Mixin в журнале применения класса.

## Состояния профилей и функций ZakoOpt

```text
world-default start modules=185 enabled=[Sounds] window=1280x720 focus=true view=16 simulation=12
zako core_pin default=false configured=false on=false available=true blocked=zakoopt.blocked.cores_same
zako frame_fence default=true configured=true on=true available=true blocked=null
zako lunar_multidraw default=true configured=true on=false available=false blocked=null
zako lazy_clear default=true configured=true on=true available=true blocked=null
zako no_entity_sort default=true configured=true on=true available=true blocked=null
zako no_item_sort default=true configured=true on=true available=true blocked=null
zako skin_atlas default=true configured=true on=true available=true blocked=null
zako writer_cache default=true configured=true on=true available=true blocked=null
zako fbo_share default=true configured=true on=true available=true blocked=null
zako outline_skip default=true configured=true on=true available=true blocked=null
zako display_cull default=true configured=true on=true available=true blocked=null
zako immediate_ring default=true configured=true on=false available=false blocked=null
zako ring_zero_copy default=true configured=true on=false available=false blocked=null
zako fast_blit default=true configured=true on=true available=true blocked=null
zako render_scale default=false configured=false on=false available=true blocked=null
zako occlusion_cull default=false configured=false on=false available=true blocked=null
zako item_lod default=true configured=true on=true available=true blocked=null
zako item_single_copy default=false configured=false on=false available=true blocked=null
zako resting_items default=true configured=true on=true available=true blocked=null
zako parallel_models default=true configured=true on=true available=true blocked=null
zako state_pool default=true configured=true on=true available=true blocked=null
zako entity_lod default=true configured=true on=true available=true blocked=null
zako player_lod default=true configured=true on=true available=true blocked=null
zako entity_anim_freeze default=false configured=false on=false available=true blocked=null
zako spawner_cull default=true configured=true on=true available=true blocked=null
zako spawner_tick_cache default=true configured=true on=true available=true blocked=null
zako spawner_replay default=true configured=true on=true available=true blocked=null
zako leaf_cull default=true configured=true on=true available=true blocked=null
zako far_leaves default=false configured=false on=false available=true blocked=null
zako moving_block_flat_light default=true configured=true on=true available=true blocked=null
zako moving_block_cache default=true configured=true on=true available=true blocked=null
zako block_entity_cache default=true configured=true on=true available=true blocked=null
zako block_entity_early_cull default=true configured=true on=true available=true blocked=null
zako sign_cache default=true configured=true on=true available=true blocked=null
zako lookup_caches default=true configured=true on=true available=true blocked=null
zako micro_opts default=true configured=true on=true available=true blocked=null
zako fewer_allocations default=true configured=true on=true available=true blocked=null
zako particle_light default=true configured=true on=true available=true blocked=null
zako particle_physics default=true configured=true on=true available=true blocked=null
zako particle_lod default=true configured=true on=true available=true blocked=null
zako parallel_particles default=true configured=true on=true available=true blocked=null
zako hud_cache default=true configured=true on=true available=true blocked=null
zako gui_animated_items default=true configured=true on=true available=true blocked=null
zako bidi_cache default=true configured=true on=true available=true blocked=null
zako prepared_text_cache default=true configured=true on=true available=true blocked=null
world-default end fps=55.857142857142854 elapsed=30.0470547 enabled=[Sounds]
world-off start modules=185 enabled=[] window=1280x720 focus=true view=16 simulation=12
world-off end fps=59.310344827586206 elapsed=30.0115594 enabled=[]
title-off start modules=185 enabled=[] window=1280x720 focus=true view=16 simulation=12
title-off end fps=58.310344827586206 elapsed=30.0414859 enabled=[]
```

## world-default — подписки EventManager

```text
AttackEvent ru.recoin.common.script.ScriptRuntime#onAttack
AttackEvent ru.recoin.core.listener.impl.EventListener#onAttack
AttackEvent ru.recoin.implement.features.modules.misc.Sounds#onAttack
BlockBreakingEvent ru.recoin.common.script.ScriptRuntime#onBlockBreaking
BlockUpdateEvent ru.recoin.api.repository.box.BoxESPRepository#onBlockUpdate
BlockUpdateEvent ru.recoin.common.script.ScriptRuntime#onBlockUpdate
ChatCommandEvent ru.recoin.implement.features.commands.CommandDispatcher#onIrcTagClick
ChatEvent ru.recoin.common.script.ScriptRuntime#onChatSend
ChatEvent ru.recoin.implement.features.commands.CommandDispatcher#onChat
ChatEvent ru.recoin.implement.features.commands.navigation.NavCommandDispatcher#onChat
ClickSlotEvent ru.recoin.common.script.ScriptRuntime#onClickSlot
DrawEvent ru.recoin.api.repository.way.WayRepository#onDraw
DrawEvent ru.recoin.common.script.ScriptRuntime#onDraw
GlobalTickEvent ru.recoin.common.script.ScriptRuntime#onGlobalTick
GlobalTickEvent ru.recoin.core.listener.impl.EventListener#onGlobalTick
GlobalTickEvent ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController#onTick
InputEvent ru.recoin.common.script.ScriptRuntime#onInput
InputEvent ru.recoin.common.script.adapter.ScriptKeys#onInput
JumpEvent ru.recoin.common.script.ScriptRuntime#onJump
KeyEvent ru.recoin.api.feature.module.ModuleSwitcher#onKey
KeyEvent ru.recoin.api.repository.macro.MacroRepository#onKey
KeyEvent ru.recoin.common.script.ScriptRuntime#onKey
MotionEvent ru.recoin.common.script.ScriptRuntime#onMotion
MoveEvent ru.recoin.common.script.ScriptRuntime#onMove
PacketEvent ru.recoin.common.script.ScriptRuntime#onPacket
PacketEvent ru.recoin.core.listener.impl.EventListener#onPacket
PacketEvent ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController#onPacket
PacketEvent ru.recoin.implement.features.modules.misc.Sounds#onPacket
PlaceBlockEvent ru.recoin.common.script.ScriptRuntime#onPlace
PlayerVelocityStrafeEvent ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController#onPlayerVelocityStrafe
PostTickEvent ru.recoin.common.script.ScriptRuntime#onPostTick
SetScreenEvent ru.recoin.common.script.ScriptRuntime#onScreen
TabCompleteEvent ru.recoin.implement.features.commands.CommandDispatcher#onTabComplete
TabCompleteEvent ru.recoin.implement.features.commands.navigation.NavCommandDispatcher#onTabComplete
TickEvent ru.recoin.api.repository.rct.RCTRepository#onTick
TickEvent ru.recoin.common.script.ScriptRuntime#onTick
TickEvent ru.recoin.common.site.SiteService#onTick
TickEvent ru.recoin.core.listener.impl.EventListener#onTick
TickEvent ru.recoin.implement.features.modules.render.JumpCircle$JumpCircleFadeRenderer#onTick
UsingItemEvent ru.recoin.common.script.ScriptRuntime#onUsingItem
UsingItemEvent ru.recoin.core.listener.impl.EventListener#onUsingItemEvent
WorldLoadEvent ru.recoin.api.repository.box.BoxESPRepository#onWorldLoad
WorldLoadEvent ru.recoin.common.script.ScriptRuntime#onWorldLoad
WorldRenderEvent ru.recoin.api.repository.box.BoxESPRepository#onWorldRender
WorldRenderEvent ru.recoin.common.script.ScriptRuntime#onWorldRender
WorldRenderEvent ru.recoin.implement.features.modules.render.JumpCircle$JumpCircleFadeRenderer#onWorldRender
```

## world-default — сводка JFR по потокам

```text
event	thread	total	weight	owned	ownedWeight	ownSelf	ownSelfWeight
jdk.ExecutionSample	Download-1	12	0	0	0	0	0
jdk.ExecutionSample	ForkJoinPool.commonPool-worker-1	1	0	0	0	0	0
jdk.ExecutionSample	ForkJoinPool.commonPool-worker-2	1	0	0	0	0	0
jdk.ExecutionSample	ForkJoinPool.commonPool-worker-3	2	0	0	0	0	0
jdk.ExecutionSample	HttpClient-2-SelectorManager	1	0	0	0	0	0
jdk.ExecutionSample	IO-Worker-5	3	0	0	0	0	0
jdk.ExecutionSample	Netty Local IO #1	3	0	1	0	1	0
jdk.ExecutionSample	Netty Local IO #2	6	0	0	0	0	0
jdk.ExecutionSample	Recoin recording encoder	544	0	544	0	0	0
jdk.ExecutionSample	Render thread	329	0	114	0	21	0
jdk.ExecutionSample	Server thread	389	0	26	0	1	0
jdk.ExecutionSample	Sound engine	16	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-1	7	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-14	1	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-15	2	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-17	4	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-23	4	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-3	2	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-5	1	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-9	4	0	0	0	0	0
jdk.ExecutionSample	pool-5-thread-1	9	0	0	0	0	0
jdk.ExecutionSample	pool-5-thread-2	1	0	0	0	0	0
jdk.ExecutionSample	zakoopt-worker-1	2	0	2	0	1	0
jdk.ExecutionSample	zakoopt-worker-2	5	0	5	0	4	0
jdk.ExecutionSample	zakoopt-worker-3	3	0	2	0	1	0
jdk.ExecutionSample	zakoopt-worker-4	3	0	3	0	2	0
jdk.ExecutionSample	zakoopt-worker-5	2	0	2	0	2	0
jdk.ExecutionSample	zakoopt-worker-6	2	0	2	0	2	0
jdk.NativeMethodSample	ForkJoinPool.commonPool-worker-1	2	0	0	0	0	0
jdk.NativeMethodSample	ForkJoinPool.commonPool-worker-2	1	0	0	0	0	0
jdk.NativeMethodSample	ForkJoinPool.commonPool-worker-3	2	0	0	0	0	0
jdk.NativeMethodSample	HttpClient-1-SelectorManager	676	0	0	0	0	0
jdk.NativeMethodSample	HttpClient-2-SelectorManager	676	0	0	0	0	0
jdk.NativeMethodSample	HttpClient-3-SelectorManager	676	0	0	0	0	0
jdk.NativeMethodSample	IO-Worker-4	3	0	0	0	0	0
jdk.NativeMethodSample	IO-Worker-5	6	0	0	0	0	0
jdk.NativeMethodSample	JFR Periodic Tasks	21	0	0	0	0	0
jdk.NativeMethodSample	Recoin recording encoder	185	0	185	0	0	0
jdk.NativeMethodSample	Render thread	452	0	59	0	0	0
jdk.NativeMethodSample	Server thread	2	0	0	0	0	0
jdk.NativeMethodSample	Worker-Main-17	1	0	0	0	0	0
jdk.NativeMethodSample	pool-5-thread-2	1	0	0	0	0	0
jdk.ObjectAllocationSample	C1 CompilerThread0	4	28696	0	0	0	0
jdk.ObjectAllocationSample	C1 CompilerThread1	1	31136	0	0	0	0
jdk.ObjectAllocationSample	C1 CompilerThread2	1	16888	0	0	0	0
jdk.ObjectAllocationSample	C1 CompilerThread3	1	464	0	0	0	0
jdk.ObjectAllocationSample	Common-Cleaner	1	11536	0	0	0	0
jdk.ObjectAllocationSample	Discord-RPC	1	56216	1	56216	1	56216
jdk.ObjectAllocationSample	Download-1	180	29466448	0	0	0	0
jdk.ObjectAllocationSample	Download-2	1	1426304	0	0	0	0
jdk.ObjectAllocationSample	ForkJoinPool.commonPool-worker-1	17	8668248	0	0	0	0
jdk.ObjectAllocationSample	ForkJoinPool.commonPool-worker-2	8	4638040	0	0	0	0
jdk.ObjectAllocationSample	ForkJoinPool.commonPool-worker-3	9	8022112	0	0	0	0
jdk.ObjectAllocationSample	HttpClient-1-SelectorManager	10	4960	0	0	0	0
jdk.ObjectAllocationSample	HttpClient-2-SelectorManager	9	3032	0	0	0	0
jdk.ObjectAllocationSample	HttpClient-3-SelectorManager	7	3032	0	0	0	0
jdk.ObjectAllocationSample	IO-Worker-4	135	56212384	0	0	0	0
jdk.ObjectAllocationSample	IO-Worker-5	236	76309288	0	0	0	0
jdk.ObjectAllocationSample	JFR Periodic Tasks	7	111264	0	0	0	0
jdk.ObjectAllocationSample	JNA Cleaner	1	51024	0	0	0	0
jdk.ObjectAllocationSample	Java2D Disposer	12	1568	0	0	0	0
jdk.ObjectAllocationSample	Netty Local IO #1	509	86297696	132	1250920	34	263048
jdk.ObjectAllocationSample	Netty Local IO #2	526	39000224	4	56088	0	0
jdk.ObjectAllocationSample	Recoin recording encoder	2964	11275039360	2964	11275039360	1	1492448
jdk.ObjectAllocationSample	Recoin-Site	10	142520	2	141592	1	138384
jdk.ObjectAllocationSample	Render thread	580	5721616528	177	208780104	7	5867592
jdk.ObjectAllocationSample	Server thread	965	2645065048	2	2063512	0	0
jdk.ObjectAllocationSample	Sound engine	284	1633088	4	9032	0	0
jdk.ObjectAllocationSample	Worker-Main-1	235	163200944	0	0	0	0
jdk.ObjectAllocationSample	Worker-Main-14	6	303624480	0	0	0	0
jdk.ObjectAllocationSample	Worker-Main-15	1	156351960	0	0	0	0
jdk.ObjectAllocationSample	Worker-Main-17	178	175393264	0	0	0	0
jdk.ObjectAllocationSample	Worker-Main-23	323	214787160	0	0	0	0
jdk.ObjectAllocationSample	Worker-Main-3	5	234132968	0	0	0	0
jdk.ObjectAllocationSample	Worker-Main-5	3	201618200	0	0	0	0
jdk.ObjectAllocationSample	Worker-Main-9	242	199865256	0	0	0	0
jdk.ObjectAllocationSample	pool-5-thread-1	149	160615816	0	0	0	0
jdk.ObjectAllocationSample	pool-5-thread-2	11	4728496	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-1	38	131496	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-2	39	131496	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-3	42	135048	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-4	39	131720	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-5	39	134600	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-6	40	135688	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-7	39	135432	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-8	40	135880	0	0	0	0
```

## world-default — все методы, прошедшие фильтр и попавшие в JFR

```text
event	thread	class#method	JVM descriptor	self	tree	nearest	treeWeight	invokespecial	invokedynamic	source
jdk.NativeMethodSample	Render thread	ru.recoin.api.mods.zakoopt.gl.RealFence#create	()Lcom/mojang/blaze3d/buffers/GpuFence;	0	1	1	0	1	0	src/main/java/ru/recoin/api/mods/zakoopt/gl/RealFence.java:12
jdk.ObjectAllocationSample	Render thread	ru.recoin.api.mods.zakoopt.gl.FrameFence#create	()Lcom/mojang/blaze3d/buffers/GpuFence;	2	2	2	1116144	2	0	src/main/java/ru/recoin/api/mods/zakoopt/gl/FrameFence.java:26
```

## world-off — подписки EventManager

```text
AttackEvent ru.recoin.common.script.ScriptRuntime#onAttack
AttackEvent ru.recoin.core.listener.impl.EventListener#onAttack
BlockBreakingEvent ru.recoin.common.script.ScriptRuntime#onBlockBreaking
BlockUpdateEvent ru.recoin.api.repository.box.BoxESPRepository#onBlockUpdate
BlockUpdateEvent ru.recoin.common.script.ScriptRuntime#onBlockUpdate
ChatCommandEvent ru.recoin.implement.features.commands.CommandDispatcher#onIrcTagClick
ChatEvent ru.recoin.common.script.ScriptRuntime#onChatSend
ChatEvent ru.recoin.implement.features.commands.CommandDispatcher#onChat
ChatEvent ru.recoin.implement.features.commands.navigation.NavCommandDispatcher#onChat
ClickSlotEvent ru.recoin.common.script.ScriptRuntime#onClickSlot
DrawEvent ru.recoin.api.repository.way.WayRepository#onDraw
DrawEvent ru.recoin.common.script.ScriptRuntime#onDraw
GlobalTickEvent ru.recoin.common.script.ScriptRuntime#onGlobalTick
GlobalTickEvent ru.recoin.core.listener.impl.EventListener#onGlobalTick
GlobalTickEvent ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController#onTick
InputEvent ru.recoin.common.script.ScriptRuntime#onInput
InputEvent ru.recoin.common.script.adapter.ScriptKeys#onInput
JumpEvent ru.recoin.common.script.ScriptRuntime#onJump
KeyEvent ru.recoin.api.feature.module.ModuleSwitcher#onKey
KeyEvent ru.recoin.api.repository.macro.MacroRepository#onKey
KeyEvent ru.recoin.common.script.ScriptRuntime#onKey
MotionEvent ru.recoin.common.script.ScriptRuntime#onMotion
MoveEvent ru.recoin.common.script.ScriptRuntime#onMove
PacketEvent ru.recoin.common.script.ScriptRuntime#onPacket
PacketEvent ru.recoin.core.listener.impl.EventListener#onPacket
PacketEvent ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController#onPacket
PlaceBlockEvent ru.recoin.common.script.ScriptRuntime#onPlace
PlayerVelocityStrafeEvent ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController#onPlayerVelocityStrafe
PostTickEvent ru.recoin.common.script.ScriptRuntime#onPostTick
SetScreenEvent ru.recoin.common.script.ScriptRuntime#onScreen
TabCompleteEvent ru.recoin.implement.features.commands.CommandDispatcher#onTabComplete
TabCompleteEvent ru.recoin.implement.features.commands.navigation.NavCommandDispatcher#onTabComplete
TickEvent ru.recoin.api.repository.rct.RCTRepository#onTick
TickEvent ru.recoin.common.script.ScriptRuntime#onTick
TickEvent ru.recoin.common.site.SiteService#onTick
TickEvent ru.recoin.core.listener.impl.EventListener#onTick
TickEvent ru.recoin.implement.features.modules.render.JumpCircle$JumpCircleFadeRenderer#onTick
UsingItemEvent ru.recoin.common.script.ScriptRuntime#onUsingItem
UsingItemEvent ru.recoin.core.listener.impl.EventListener#onUsingItemEvent
WorldLoadEvent ru.recoin.api.repository.box.BoxESPRepository#onWorldLoad
WorldLoadEvent ru.recoin.common.script.ScriptRuntime#onWorldLoad
WorldRenderEvent ru.recoin.api.repository.box.BoxESPRepository#onWorldRender
WorldRenderEvent ru.recoin.common.script.ScriptRuntime#onWorldRender
WorldRenderEvent ru.recoin.implement.features.modules.render.JumpCircle$JumpCircleFadeRenderer#onWorldRender
```

## world-off — сводка JFR по потокам

```text
event	thread	total	weight	owned	ownedWeight	ownSelf	ownSelfWeight
jdk.ExecutionSample	Download-1	6	0	0	0	0	0
jdk.ExecutionSample	HttpClient-1-SelectorManager	2	0	0	0	0	0
jdk.ExecutionSample	IO-Worker-4	2	0	0	0	0	0
jdk.ExecutionSample	IO-Worker-5	3	0	0	0	0	0
jdk.ExecutionSample	Netty Local IO #1	4	0	0	0	0	0
jdk.ExecutionSample	Netty Local IO #2	3	0	0	0	0	0
jdk.ExecutionSample	Recoin recording encoder	552	0	552	0	0	0
jdk.ExecutionSample	Render thread	285	0	94	0	20	0
jdk.ExecutionSample	Server thread	395	0	28	0	4	0
jdk.ExecutionSample	Sound engine	11	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-1	2	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-17	2	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-23	2	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-5	2	0	0	0	0	0
jdk.ExecutionSample	Worker-Main-9	1	0	0	0	0	0
jdk.ExecutionSample	pool-5-thread-1	6	0	0	0	0	0
jdk.ExecutionSample	zakoopt-worker-1	1	0	1	0	0	0
jdk.ExecutionSample	zakoopt-worker-2	3	0	3	0	2	0
jdk.ExecutionSample	zakoopt-worker-3	3	0	2	0	2	0
jdk.ExecutionSample	zakoopt-worker-4	1	0	1	0	1	0
jdk.ExecutionSample	zakoopt-worker-6	2	0	2	0	2	0
jdk.ExecutionSample	zakoopt-worker-7	3	0	3	0	2	0
jdk.NativeMethodSample	HttpClient-1-SelectorManager	662	0	0	0	0	0
jdk.NativeMethodSample	HttpClient-2-SelectorManager	663	0	0	0	0	0
jdk.NativeMethodSample	HttpClient-3-SelectorManager	663	0	0	0	0	0
jdk.NativeMethodSample	IO-Worker-4	4	0	0	0	0	0
jdk.NativeMethodSample	IO-Worker-5	4	0	0	0	0	0
jdk.NativeMethodSample	IO-Worker-7	1	0	0	0	0	0
jdk.NativeMethodSample	JFR Periodic Tasks	10	0	0	0	0	0
jdk.NativeMethodSample	Recoin recording encoder	199	0	199	0	0	0
jdk.NativeMethodSample	Render thread	539	0	67	0	0	0
jdk.NativeMethodSample	Server thread	4	0	0	0	0	0
jdk.ObjectAllocationSample	C1 CompilerThread0	1	29440	0	0	0	0
jdk.ObjectAllocationSample	Chunk Render Task Executor #4	7	13798200	0	0	0	0
jdk.ObjectAllocationSample	Discord-RPC	2	131272	2	131272	2	131272
jdk.ObjectAllocationSample	Download-1	127	39622776	0	0	0	0
jdk.ObjectAllocationSample	ForkJoinPool.commonPool-worker-1	1	8890152	0	0	0	0
jdk.ObjectAllocationSample	HttpClient-1-SelectorManager	9	6752	0	0	0	0
jdk.ObjectAllocationSample	HttpClient-2-SelectorManager	6	4824	0	0	0	0
jdk.ObjectAllocationSample	HttpClient-3-SelectorManager	7	4696	0	0	0	0
jdk.ObjectAllocationSample	IO-Worker-4	229	59402528	0	0	0	0
jdk.ObjectAllocationSample	IO-Worker-5	130	78318760	0	0	0	0
jdk.ObjectAllocationSample	JFR Periodic Tasks	10	122808	0	0	0	0
jdk.ObjectAllocationSample	JNA Cleaner	1	52928	0	0	0	0
jdk.ObjectAllocationSample	Java2D Disposer	10	2112	0	0	0	0
jdk.ObjectAllocationSample	Netty Local IO #1	429	92916904	110	1234552	38	398312
jdk.ObjectAllocationSample	Netty Local IO #2	425	53766200	1	24136	1	24136
jdk.ObjectAllocationSample	Recoin recording encoder	3343	20362669896	3343	20362669896	3	1234848
jdk.ObjectAllocationSample	Recoin-Site	8	146472	2	2168	1	64
jdk.ObjectAllocationSample	Render thread	575	6691063904	177	6211704768	6	4397584
jdk.ObjectAllocationSample	Server thread	1016	4237181504	2	2095960	0	0
jdk.ObjectAllocationSample	Sound engine	251	2444736	2	4112	0	0
jdk.ObjectAllocationSample	Worker-Main-1	228	205680960	0	0	0	0
jdk.ObjectAllocationSample	Worker-Main-17	218	225297312	0	0	0	0
jdk.ObjectAllocationSample	Worker-Main-23	206	244853312	0	0	0	0
jdk.ObjectAllocationSample	Worker-Main-5	218	220876336	0	0	0	0
jdk.ObjectAllocationSample	Worker-Main-9	166	221461736	0	0	0	0
jdk.ObjectAllocationSample	pool-5-thread-1	156	161962024	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-1	38	240936	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-2	40	243208	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-3	41	244872	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-4	43	243400	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-5	42	245000	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-6	37	243368	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-7	39	243240	0	0	0	0
jdk.ObjectAllocationSample	zakoopt-worker-8	42	243496	0	0	0	0
```

## world-off — все методы, прошедшие фильтр и попавшие в JFR

```text
event	thread	class#method	JVM descriptor	self	tree	nearest	treeWeight	invokespecial	invokedynamic	source
jdk.ExecutionSample	Render thread	ru.recoin.api.mods.zakoopt.particle.Workers$Stream#<init>	(Ljava/util/function/IntConsumer;)V	1	1	1	0	4	0	src/main/java/ru/recoin/api/mods/zakoopt/particle/Workers.java:45
jdk.NativeMethodSample	Render thread	ru.recoin.api.mods.zakoopt.gl.RealFence#create	()Lcom/mojang/blaze3d/buffers/GpuFence;	0	1	1	0	1	0	src/main/java/ru/recoin/api/mods/zakoopt/gl/RealFence.java:12
jdk.ObjectAllocationSample	Render thread	ru.recoin.api.mods.zakoopt.gl.FrameFence#create	()Lcom/mojang/blaze3d/buffers/GpuFence;	3	3	3	2036840	2	0	src/main/java/ru/recoin/api/mods/zakoopt/gl/FrameFence.java:26
```

## title-off — подписки EventManager

```text
AttackEvent ru.recoin.common.script.ScriptRuntime#onAttack
AttackEvent ru.recoin.core.listener.impl.EventListener#onAttack
BlockBreakingEvent ru.recoin.common.script.ScriptRuntime#onBlockBreaking
BlockUpdateEvent ru.recoin.api.repository.box.BoxESPRepository#onBlockUpdate
BlockUpdateEvent ru.recoin.common.script.ScriptRuntime#onBlockUpdate
ChatCommandEvent ru.recoin.implement.features.commands.CommandDispatcher#onIrcTagClick
ChatEvent ru.recoin.common.script.ScriptRuntime#onChatSend
ChatEvent ru.recoin.implement.features.commands.CommandDispatcher#onChat
ChatEvent ru.recoin.implement.features.commands.navigation.NavCommandDispatcher#onChat
ClickSlotEvent ru.recoin.common.script.ScriptRuntime#onClickSlot
DrawEvent ru.recoin.api.repository.way.WayRepository#onDraw
DrawEvent ru.recoin.common.script.ScriptRuntime#onDraw
GlobalTickEvent ru.recoin.common.script.ScriptRuntime#onGlobalTick
GlobalTickEvent ru.recoin.core.listener.impl.EventListener#onGlobalTick
InputEvent ru.recoin.common.script.ScriptRuntime#onInput
InputEvent ru.recoin.common.script.adapter.ScriptKeys#onInput
JumpEvent ru.recoin.common.script.ScriptRuntime#onJump
KeyEvent ru.recoin.api.feature.module.ModuleSwitcher#onKey
KeyEvent ru.recoin.api.repository.macro.MacroRepository#onKey
KeyEvent ru.recoin.common.script.ScriptRuntime#onKey
MotionEvent ru.recoin.common.script.ScriptRuntime#onMotion
MoveEvent ru.recoin.common.script.ScriptRuntime#onMove
PacketEvent ru.recoin.common.script.ScriptRuntime#onPacket
PacketEvent ru.recoin.core.listener.impl.EventListener#onPacket
PlaceBlockEvent ru.recoin.common.script.ScriptRuntime#onPlace
PostTickEvent ru.recoin.common.script.ScriptRuntime#onPostTick
SetScreenEvent ru.recoin.common.script.ScriptRuntime#onScreen
TabCompleteEvent ru.recoin.implement.features.commands.CommandDispatcher#onTabComplete
TabCompleteEvent ru.recoin.implement.features.commands.navigation.NavCommandDispatcher#onTabComplete
TickEvent ru.recoin.api.repository.rct.RCTRepository#onTick
TickEvent ru.recoin.common.script.ScriptRuntime#onTick
TickEvent ru.recoin.common.site.SiteService#onTick
TickEvent ru.recoin.core.listener.impl.EventListener#onTick
TickEvent ru.recoin.implement.features.modules.render.JumpCircle$JumpCircleFadeRenderer#onTick
UsingItemEvent ru.recoin.common.script.ScriptRuntime#onUsingItem
UsingItemEvent ru.recoin.core.listener.impl.EventListener#onUsingItemEvent
WorldLoadEvent ru.recoin.api.repository.box.BoxESPRepository#onWorldLoad
WorldLoadEvent ru.recoin.common.script.ScriptRuntime#onWorldLoad
WorldRenderEvent ru.recoin.api.repository.box.BoxESPRepository#onWorldRender
WorldRenderEvent ru.recoin.common.script.ScriptRuntime#onWorldRender
WorldRenderEvent ru.recoin.implement.features.modules.render.JumpCircle$JumpCircleFadeRenderer#onWorldRender
```

## title-off — сводка JFR по потокам

```text
event	thread	total	weight	owned	ownedWeight	ownSelf	ownSelfWeight
jdk.ExecutionSample	HttpClient-4-SelectorManager	1	0	0	0	0	0
jdk.ExecutionSample	Render thread	23	0	18	0	12	0
jdk.ExecutionSample	Sound engine	12	0	0	0	0	0
jdk.NativeMethodSample	HttpClient-1-SelectorManager	546	0	0	0	0	0
jdk.NativeMethodSample	HttpClient-2-SelectorManager	545	0	0	0	0	0
jdk.NativeMethodSample	HttpClient-3-SelectorManager	546	0	0	0	0	0
jdk.NativeMethodSample	HttpClient-4-SelectorManager	544	0	0	0	0	0
jdk.NativeMethodSample	IO-Worker-1	2	0	0	0	0	0
jdk.NativeMethodSample	JFR Periodic Tasks	9	0	0	0	0	0
jdk.NativeMethodSample	Render thread	519	0	22	0	0	0
jdk.NativeMethodSample	Sound engine	1	0	0	0	0	0
jdk.ObjectAllocationSample	JNA Cleaner	1	49376	0	0	0	0
jdk.ObjectAllocationSample	Render thread	4	4020831048	3	65159032	1	1047984
jdk.ObjectAllocationSample	Sound engine	1	1228552	0	0	0	0
```

## title-off — все методы, прошедшие фильтр и попавшие в JFR

```text
event	thread	class#method	JVM descriptor	self	tree	nearest	treeWeight	invokespecial	invokedynamic	source
jdk.ExecutionSample	Render thread	ru.recoin.common.util.render.pipeline.MenuLogoPipeline$LogoElement#pipeline	()Lcom/mojang/blaze3d/pipeline/RenderPipeline;	1	1	1	0	0	0	src/main/java/ru/recoin/common/util/render/pipeline/MenuLogoPipeline.java:78
```

## Статические точки входа mixin, прошедшие фильтр

Проверены 273 mixin-класса из двух конфигов и списка Sodium. Среди 532 скомпилированных инъекций с телом фильтр прошли 25. В журнале запуска видны 182 mixin-класса.

```text
mixin#method	JVM descriptor	annotations	instructions	invokespecial	invokedynamic	listed	applied	source
ru.recoin.mixins.CameraMixin#recoin$resetRotationCall	(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;ZZFLorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V	Inject	4	0	0	json	true	src/main/java/ru/recoin/mixins/CameraMixin.java:71
ru.recoin.mixins.ClientPlayerEntityMixin#recoin$motionGround	(Z)Z	ModifyExpressionValue	8	0	0	json	false	src/main/java/ru/recoin/mixins/ClientPlayerEntityMixin.java:237
ru.recoin.mixins.ConnectScreenMixin#recoin$rememberAttempt	(Lnet/minecraft/client/gui/screen/Screen;Lnet/minecraft/client/MinecraftClient;Lnet/minecraft/client/network/ServerAddress;Lnet/minecraft/client/network/ServerInfo;ZLnet/minecraft/client/network/CookieStorage;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V	Inject	3	0	0	json	false	src/main/java/ru/recoin/mixins/ConnectScreenMixin.java:21
ru.recoin.mixins.EntityMixin#isControlledByPlayerHook	(Z)Z	ModifyExpressionValue	8	0	0	json	false	src/main/java/ru/recoin/mixins/EntityMixin.java:120
ru.recoin.mixins.EntityRenderDispatcherMixin#renderHitboxHook	(ZLnet/minecraft/entity/Entity;)Z	ModifyExpressionValue	3	0	0	json	true	src/main/java/ru/recoin/mixins/EntityRenderDispatcherMixin.java:32
ru.recoin.mixins.geckolib.client.EntityRendererMixin#modifyMaxNameplateDistance	(D)D	ModifyConstant	7	0	0	json	true	src/main/java/ru/recoin/mixins/geckolib/client/EntityRendererMixin.java:23
ru.recoin.mixins.geckolib.client.TextureManagerMixin#geckolib_skipAnimatableTextureRegistration	(Lnet/minecraft/client/texture/TextureManager;Lnet/minecraft/util/Identifier;Lnet/minecraft/client/texture/ReloadableTexture;)Z	WrapWithCondition	7	0	0	json	true	src/main/java/ru/recoin/mixins/geckolib/client/TextureManagerMixin.java:40
ru.recoin.mixins.GuiRendererMixin#recoin$beginItemAlpha	(Lnet/minecraft/client/gui/render/state/ItemGuiElementRenderState;FFIILorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V	Inject	4	0	0	json	true	src/main/java/ru/recoin/mixins/GuiRendererMixin.java:21
ru.recoin.mixins.GuiRendererMixin#recoin$endItemAlpha	(Lnet/minecraft/client/gui/render/state/ItemGuiElementRenderState;FFIILorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V	Inject	4	0	0	json	true	src/main/java/ru/recoin/mixins/GuiRendererMixin.java:41
ru.recoin.mixins.GuiRendererRingPoolMixin#recoin$resetRingSets	(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V	Inject	4	0	0	json	true	src/main/java/ru/recoin/mixins/GuiRendererRingPoolMixin.java:55
ru.recoin.mixins.HeldItemRendererMixin#recoin$cancelCameraPitchSway	(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Quaternionfc;Lcom/llamalad7/mixinextras/injector/wrapoperation/Operation;)V	WrapOperation	1	0	0	json	true	src/main/java/ru/recoin/mixins/HeldItemRendererMixin.java:82
ru.recoin.mixins.HeldItemRendererMixin#recoin$cancelCameraYawSway	(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Quaternionfc;Lcom/llamalad7/mixinextras/injector/wrapoperation/Operation;)V	WrapOperation	1	0	0	json	true	src/main/java/ru/recoin/mixins/HeldItemRendererMixin.java:94
ru.recoin.mixins.ItemRenderStateMixin#recoin$clearUserCosmetic	(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V	Inject	4	0	0	json	true	src/main/java/ru/recoin/mixins/ItemRenderStateMixin.java:66
ru.recoin.mixins.NarratorManagerMixin#isActive	(Z)Z	ModifyReturnValue	2	0	0	json	true	src/main/java/ru/recoin/mixins/NarratorManagerMixin.java:13
ru.recoin.mixins.zakoopt.block.NonTerrainBlockRenderContextMixin#zakoopt$detectMoving	(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;Lnet/minecraft/world/BlockRenderView;)V	Inject	12	0	0	Sodium plugin	false	src/main/java/ru/recoin/mixins/zakoopt/block/NonTerrainBlockRenderContextMixin.java:24
ru.recoin.mixins.zakoopt.block.NonTerrainBlockRenderContextMixin#zakoopt$flat	(Lnet/caffeinemc/mods/sodium/client/model/light/LightMode;)Lnet/caffeinemc/mods/sodium/client/model/light/LightMode;	ModifyVariable	7	0	0	Sodium plugin	false	src/main/java/ru/recoin/mixins/zakoopt/block/NonTerrainBlockRenderContextMixin.java:29
ru.recoin.mixins.zakoopt.entity.ItemClusterRenderStateMixin#zakoopt$singleCopy	(I)I	ModifyExpressionValue	7	0	0	json	true	src/main/java/ru/recoin/mixins/zakoopt/entity/ItemClusterRenderStateMixin.java:14
ru.recoin.mixins.zakoopt.entity.LevelRendererOutlineMixin#zakoopt$rememberOutline	(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V	Inject	6	0	0	json	true	src/main/java/ru/recoin/mixins/zakoopt/entity/LevelRendererOutlineMixin.java:40
ru.recoin.mixins.zakoopt.entity.SubmitNodeStorageMixin#zakoopt$forget	(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V	Inject	4	0	0	json	true	src/main/java/ru/recoin/mixins/zakoopt/entity/SubmitNodeStorageMixin.java:35
ru.recoin.mixins.zakoopt.gl.BatchableBufferSourceMixin#zakoopt$renderType	(Lnet/minecraft/client/render/RenderLayer;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V	Inject	3	0	0	json	false	src/main/java/ru/recoin/mixins/zakoopt/gl/BatchableBufferSourceMixin.java:19
ru.recoin.mixins.zakoopt.gl.RenderTypeDrawMixin#zakoopt$baseVertex	(I)I	ModifyArg	4	0	0	json	false	src/main/java/ru/recoin/mixins/zakoopt/gl/RenderTypeDrawMixin.java:34
ru.recoin.mixins.zakoopt.hud.GuiRendererMixin#zakoopt$throttleAnimated	(Z)Z	ModifyExpressionValue	9	0	0	json	true	src/main/java/ru/recoin/mixins/zakoopt/hud/GuiRendererMixin.java:37
ru.recoin.mixins.zakoopt.hud.GuiRendererPipMixin#zakoopt$realTarget	(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V	Inject	3	0	0	json	true	src/main/java/ru/recoin/mixins/zakoopt/hud/GuiRendererPipMixin.java:14
ru.recoin.mixins.zakoopt.hud.GuiRendererPipMixin#zakoopt$hudTarget	(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V	Inject	3	0	0	json	true	src/main/java/ru/recoin/mixins/zakoopt/hud/GuiRendererPipMixin.java:19
ru.recoin.mixins.zakoopt.particle.ParticleMixin#zakoopt$restorePhysics	(DDDLorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V	Inject	5	0	0	json	true	src/main/java/ru/recoin/mixins/zakoopt/particle/ParticleMixin.java:65
```
