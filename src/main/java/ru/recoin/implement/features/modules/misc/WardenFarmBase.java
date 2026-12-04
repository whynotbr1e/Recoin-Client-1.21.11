package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.enums.ChestType;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import ru.recoin.implement.events.packet.PacketEvent;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ArrowItem;
import net.minecraft.item.BannerItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SmithingTemplateItem;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.registry.tag.ItemTags;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import org.lwjgl.glfw.GLFW;
import ru.recoin.common.util.other.BaritoneCompat;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.pathfinding.goals.GoalBlock;
import ru.recoin.common.navigation.pathfinding.goals.GoalNear;
import ru.recoin.common.navigation.tasks.GotoTask;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.common.util.warden.DungeonPatrol;
import ru.recoin.common.util.warden.FarmStats;
import ru.recoin.core.Main;
import ru.recoin.common.util.warden.WardenLootPolicy;
import ru.recoin.common.util.warden.WardenStorageTrip;
import ru.recoin.common.util.warden.HumanMovementProfile;
import ru.recoin.common.util.warden.HumanWalker;
import ru.recoin.common.util.warden.WardenSafeNavigator;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.ai.NeuroRotation;
import ru.recoin.common.util.warden.WardenTimerCache;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.AngleSmoothMode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class WardenFarmBase extends Module {
    public final SelectSetting movementMode = new SelectSetting("Режим", "FunTime — свой ходок по повадкам игрока, Spooky — Baritone с плавными поворотами и обзором головой")
            .value("FunTime", "Spooky").selected("FunTime");
    public final BooleanSetting useSpeed = new BooleanSetting("Использовать скорость", "Брать и поддерживать эффект скорости")
            .setValue(false);
    public final BooleanSetting reportOffenders = new BooleanSetting("Репортить обидчиков", "Отправлять жалобу на игрока после смерти")
            .setValue(false);
    public final SelectSetting lootPriority = new SelectSetting("Приоритеты лута", "Фильтр ценности предметов")
            .value("Низкий", "Средний", "Высокий").selected("Средний");
    public final BooleanSetting debug = new BooleanSetting("Отладка", "Показывать состояние AutoWarden в чате")
            .setValue(false);
    private final TextSetting learnedSupplyChests = new TextSetting("AutoWarden Supply Memory", "")
            .setText("").setMax(2048).hidden();
    private final TextSetting learnedLootChests = new TextSetting("AutoWarden Loot Memory", "")
            .setText("").setMax(2048).hidden();
    private final TextSetting movementMemory = new TextSetting("AutoWarden Movement Memory", "")
            .setText("").setMax(256).hidden();

    private static final Pattern CLOCK = Pattern.compile("(\\d{1,2}:\\d{2}(?::\\d{2})?)");
    private static final Pattern SECONDS = Pattern.compile("(\\d+)\\s*(?:с|s|сек|sec)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern MINUTES = Pattern.compile(
            "(\\d+)\\s*(?:м|m|мин|min(?:ute)?)\\s*(?:(\\d+)\\s*(?:с|s|сек|sec(?:ond)?))?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern SPOOKY_ANARCHY = Pattern.compile("(?iu)анархия\\s*[-#№]?\\s*(\\d{1,3})");
    private static final long TARGET_TIMEOUT = 15_000L;
    private static final long OPEN_TIMEOUT = 1_500L;
    private static final long OPEN_EARLY = 250L;
    private static final long OPEN_RETRY = 180L;
    private static final long LOOT_CLICK_DELAY = 100L;
    private static final long RESTOCK_LOOT_GUARD = 15_000L;
    private static final long HOME_RETRY_INTERVAL = 2_500L;
    private static final int FOOD_SUPPLY_TARGET = 3;
    private static final int DUNGEON_MIN_X = -2070;
    private static final int DUNGEON_MAX_X = -1921;
    private static final int DUNGEON_MIN_Y = -60;
    private static final int DUNGEON_MAX_Y = -35;
    private static final int DUNGEON_MIN_Z = -2076;
    private static final int DUNGEON_MAX_Z = -1929;
    private static final long PATROL_RETRY_DELAY = 5_000L;
    private static final long PATROL_LEG_TIMEOUT = 120_000L;
    private static final long FORCED_DEPOSIT_INTERVAL = 180_000L;
    private static final RotationConfig LOOK_ROTATION = new RotationConfig(new AngleSmoothMode("AutoWarden") {
        @Override
        public Angle limitAngleChange(Angle current, Angle target, Vec3d point, Entity entity) {
            if (target == null) return current;
            if (current == null || RotationController.INSTANCE.getCurrentAngle() == null) {
                current = RotationController.INSTANCE.getServerAngle();
            }

            Angle delta = AngleUtil.calculateDelta(current, target);
            float yawStep = MathHelper.clamp(delta.getYaw() * 0.28F, -10.0F, 10.0F);
            float pitchStep = MathHelper.clamp(delta.getPitch() * 0.28F, -6.0F, 6.0F);
            return new Angle(current.getYaw() + yawStep,
                    MathHelper.clamp(current.getPitch() + pitchStep, -90.0F, 90.0F));
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    }, false, true);

    private final TextSetting farmAnarchies = new TextSetting("Анархии для фарма", "")
            .setText("").setMax(64).hidden();
    private final TextSetting baseAnarchy = new TextSetting("Базовая анархия", "")
            .setText("").setMax(8).hidden();

    private static final String TRIAL_CHEST_LABEL = "сундук испытани";
    private static final java.util.regex.Pattern TRIAL_FORMATTING = java.util.regex.Pattern.compile("§.");
    private final List<BlockPos> containers = new ArrayList<>();
    private final Map<BlockPos, Long> respawnAt = new HashMap<>();
    private final Map<BlockPos, Long> timerShown = new HashMap<>();
    private final Map<BlockPos, Long> ignoredUntil = new HashMap<>();
    private final Map<BlockPos, Long> recentWardenPositions = new HashMap<>();
    private final Set<BlockPos> visited = new HashSet<>();
    private final Set<BlockPos> readyChests = new HashSet<>();
    private final Set<BlockPos> rejectedStorageChests = new HashSet<>();
    private final Set<BlockPos> knownDungeonChests = new HashSet<>();
    private final Set<BlockPos> trialChests = new HashSet<>();
    private final Map<Integer, DungeonPatrol> dungeonPatrols = new HashMap<>();
    private final WardenStorageTrip storageTrip = new WardenStorageTrip();
    private int activeFarmAnarchy;
    private long depositBlockedSince;

    private Object baritone;
    private Boolean previousSmoothLook;
    private Integer previousSmoothLookTicks;
    private Boolean previousBaritoneSprint;
    private Boolean previousBaritoneParkour;
    private Boolean previousBaritoneBreak;
    private Boolean previousBaritonePlace;
    private Boolean previousFreeLook;
    private BlockPos baritoneGoal;
    private int baritoneGoalRadius;
    private ClientWorld lastWorld;
    private int lastAnarchy = -1;
    private Phase phase = Phase.SEARCHING;
    private ContainerPurpose containerPurpose = ContainerPurpose.LOOT;
    private ConsumeAction consumeAction = ConsumeAction.NONE;
    private BlockPos target;
    private BlockPos supplyChest;
    private BlockPos lootChest;
    private long phaseSince;
    private long nextActionAt;
    private long nextScanAt;
    private long nextPathAt;
    private long nextTimerScanAt;
    private long nextServerActionAt;
    private long nextRestockAttemptAt;
    private long lastProgressAt;
    private double lastTargetDistance = Double.MAX_VALUE;
    private int openAttempts;
    private int originalHotbar = -1;
    private int swappedConsumeSlot = -1;
    private int consumeInitialCount;
    private int consumeInitialHunger;
    private int consumeInitialEffectDuration;
    private long consumeStartedAt;
    private int farmIndex;
    private boolean walking;
    private int waitPatrolIndex;
    private PendingTransfer pendingTransfer;
    private String supplySearchKey;
    private int pendingFarmAnarchy;
    private boolean farmHomeSent;
    private boolean farmTravelActive;
    private boolean farmCenterPending;
    private BlockPos farmCenterTarget;
    private long farmCenterSince;
    private static final Pattern SWITCH_COMMAND = Pattern.compile("(?i)an\\s*(\\d{1,3})");
    private int knownAnarchy = -1;
    private static final long SWITCH_WINDOW = 45_000L;
    private int switchTarget;
    private boolean switchMoved;
    private boolean bootstrapSwitch;
    private int unmovedBootstraps;
    private long switchIssuedAt;
    private ClientWorld trackedWorld;
    private static final long LOOK_AROUND_TIME = 3_000L;
    private ClientWorld lookAroundWorld;
    private long lookAroundStartedAt;
    private long lastLookAroundAt;
    private float lookAroundYaw;
    private static int backgroundHolders;
    private static boolean savedPauseOnLostFocus = true;
    private boolean backgroundHold;
    private boolean pvpLastTick;
    private boolean depositAfterPvp;
    private long farmSwitchIssuedAt;
    private BlockPos patrolTarget;
    private DungeonPatrol dungeonPatrol;
    private DungeonPatrol.Sector patrolSector;
    private long lastPatrolTickAt;
    private long patrolStuckMillis;
    private long patrolLegMillis;
    private double patrolDistance = Double.MAX_VALUE;
    private BlockPos movementGoal;
    private boolean walkerControl;
    private BlockPos walkerGoal;
    private BlockPos walkerFailedGoal;
    private long walkerFailedUntil;
    private BlockPos preferredChest;
    private long nextChestSelectionAt;
    private long lootBlockedSince;
    private final List<Integer> anarchies = new ArrayList<>();
    private boolean deathReported;
    private boolean deathHomePending;
    private long deathHomeNotBefore;
    private long forcedDepositAt;
    private long activatedAt;
    private boolean initialInvisDone;
    private boolean storageSelectionPending;

    public WardenFarmBase() {
        this("AutoWarden", "Auto Warden");
    }

    protected WardenFarmBase(String name, String visibleName) {
        super(name, visibleName, ModuleCategory.MISC);
        setup(movementMode, useSpeed, reportOffenders, lootPriority, debug,
                baseAnarchy, farmAnarchies, learnedSupplyChests, learnedLootChests, movementMemory);
    }

    @Override
    public void activate() {
        loadAnarchySettings();
        selectStorageAnarchy();
        storageSelectionPending = true;
        baritone = getPrimaryBaritone();
        HumanWalker.INSTANCE.cancel();
        HumanWalker.INSTANCE.setSprintAllowed(true);
        walkerControl = false;
        HumanMovementProfile.INSTANCE.load(movementMemory.getText());
        if (funTimeMode()) NeuroRotation.ensureRunning();
        configureGentlePathing();
        holdBackgroundRun();
        if (mc.inGameHud != null) mc.inGameHud.getChatHud().addMessage(Text.literal("Shift + Пробел — быстрое выключение функции"));
        resetRuntime();
        long now = System.currentTimeMillis();
        activatedAt = now;
        initialInvisDone = mc.player != null && mc.player.hasStatusEffect(StatusEffects.INVISIBILITY);
        forcedDepositAt = now + FORCED_DEPOSIT_INTERVAL;
    }

    protected final void holdBackgroundRun() {
        if (backgroundHold) return;
        backgroundHold = true;
        if (backgroundHolders++ == 0 && mc.options != null) {
            savedPauseOnLostFocus = mc.options.pauseOnLostFocus;
            mc.options.pauseOnLostFocus = false;
        }
    }

    protected final void releaseBackgroundRun() {
        if (!backgroundHold) return;
        backgroundHold = false;
        if (--backgroundHolders == 0 && mc.options != null) mc.options.pauseOnLostFocus = savedPauseOnLostFocus;
    }

    @Override
    public void deactivate() {
        FarmStats.idle();
        stopWalking();
        stopConsuming();
        recoverPendingTransfer();
        cancelBaritonePathing();
        restoreBaritonePathingSettings();
        releaseBackgroundRun();
        movementMemory.setText(HumanMovementProfile.INSTANCE.save());
        RotationController.INSTANCE.release(this);
        if (mc.player != null) mc.player.setSneaking(false);
        resetRuntime();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || mc.player.networkHandler == null) return;
        if (storageSelectionPending && selectStorageAnarchy()) storageSelectionPending = false;
        if (baritone == null) {
            baritone = getPrimaryBaritone();
        }
        FarmStats.farming(getName(), System.currentTimeMillis());
        if (mc.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen && !mc.isWindowFocused()) mc.setScreen(null);
        if (debug.isValue() && mc.player.age % 20 == 0) {
            mc.inGameHud.getChatHud().addMessage(Text.literal("[AW] " + getPatrolStatus()
                    + " Состояние: " + phase + ", Baritone: " + (isBaritonePathing() ? "идёт" : "стоит")));
        }
        long window = mc.getWindow().getHandle();
        if ((GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS)
                && GLFW.glfwGetKey(window, GLFW.GLFW_KEY_SPACE) == GLFW.GLFW_PRESS) {
            setState(false);
            return;
        }
        if (useWalker()) {
            HumanWalker.INSTANCE.tick(this);
            if (!funTimeMode() && !HumanWalker.INSTANCE.isDriving() && HumanWalker.INSTANCE.hasFailed()) {
                walkerFailedGoal = walkerGoal;
                walkerFailedUntil = System.currentTimeMillis() + 15_000L;
                walkerControl = false;
                nextPathAt = 0L;
            }
        }
        trackAnarchy(System.currentTimeMillis());
        int activeAnarchy = currentAnarchy();
        if (lastWorld != mc.world || activeAnarchy > 0 && activeAnarchy != lastAnarchy) {
            resetWorldNavigation();
            lastWorld = mc.world;
        }
        if (activeAnarchy > 0) lastAnarchy = activeAnarchy;

        long now = System.currentTimeMillis();
        if (!useWalker() && isBaritonePathing() && mc.currentScreen == null) {
            RotationController.INSTANCE.release(this);
        }
        boolean inPvp = ServerUtil.isPvp();
        if (pvpLastTick && !inPvp) {
            if (hasDepositExtras()) {
                depositAfterPvp = true;
                nextServerActionAt = 0L;
            }
            if (phase == Phase.RETREATING) {
                target = null;
                patrolTarget = null;
                nextActionAt = 0L;
                nextPathAt = 0L;
                stopWalking();
                cancelBaritonePathing();
                changePhase(Phase.SEARCHING, now);
            }
        }
        pvpLastTick = inPvp;
        if (handleDeath(now)) return;
        if (insideDungeon(mc.player.getEntityPos())) {
            if (now >= nextScanAt) {
                scanContainers();
                nextScanAt = now + 750L;
            }
            if (mc.player.getY() >= dungeonMinY() && mc.player.getY() <= dungeonMaxY() + 2
                    && mc.world.isChunkLoaded(mc.player.getBlockPos())) {
                dungeonPatrol.recordVisit(mc.player.getBlockX(), mc.player.getBlockZ(), now);
            }
        }
        if (handleConsumption(now)) return;
        if (storageTrip.active()) {
            WardenStorageTrip.Action action = storageTrip.advance(currentAnarchy(), inPvp, now);
            if (action == WardenStorageTrip.Action.ARRIVED) {
                if (mc.player.age < 10) return;
                ContainerPurpose purpose = storageTrip.purpose() == WardenStorageTrip.Purpose.DEPOSIT
                        ? ContainerPurpose.DEPOSIT : ContainerPurpose.RESTOCK;
                storageTrip.clear();
                target = null;
                containerPurpose = purpose;
                nextServerActionAt = nextRestockAttemptAt = nextActionAt = 0L;
                if (hasDepositExtras()) handleDeposit(now);
                else handleRestock(now);
            } else if (inPvp) {
                waitOutPvp(now);
            } else {
                stopWalking();
                if (action == WardenStorageTrip.Action.SWITCH) sendCommand("an" + storageTrip.destination());
            }
            return;
        }
        boolean lootingOpenChest = containerPurpose == ContainerPurpose.LOOT
                && mc.currentScreen instanceof GenericContainerScreen
                && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler openHandler
                && hasCollectableLoot(openHandler);
        if (inPvp && shouldDeposit() && currentAnarchy() != baseAnarchyNumber() && !lootingOpenChest
                && !continuesLootDuringPvpCooldown()) {
            if (mc.currentScreen instanceof GenericContainerScreen) mc.player.closeHandledScreen();
            waitOutPvp(now);
            return;
        }
        if (now >= nextTimerScanAt) {
            scanRespawnTimers(now);
            syncSharedTimers(now);
            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof WardenEntity && entity.isAlive()) {
                    recentWardenPositions.put(entity.getBlockPos().toImmutable(), now + 5_000L);
                }
            }
            recentWardenPositions.values().removeIf(expires -> expires <= now);
            nextTimerScanAt = now + (lootTimerClose(now) ? 100L : 500L);
        }
        if (containerPurpose == ContainerPurpose.LOOT
                && phase != Phase.RETREATING && insideDungeon(mc.player.getEntityPos()) && dangerNearby()) {
            if (mc.currentScreen instanceof GenericContainerScreen) mc.player.closeHandledScreen();
            stopWalking();
            target = null;
            changePhase(Phase.RETREATING, now);
            return;
        }
        if (depositAfterPvp && !inPvp && hasDepositExtras() && baseAnarchyNumber() > 0
                && containerPurpose == ContainerPurpose.LOOT && !lootingOpenChest) {
            if (mc.currentScreen instanceof GenericContainerScreen) mc.player.closeHandledScreen();
            handleDeposit(now);
            return;
        }
        if (canUseConsumablesHere()) {
            if (!initialInvisDone) {
                if (mc.player.hasStatusEffect(StatusEffects.INVISIBILITY)
                        || countInventory(this::isInvisibilityPotion) < 1) {
                    initialInvisDone = true;
                } else {
                    stopWalking();
                    cancelBaritonePathing();
                    if (tryStartConsumable()) return;
                    return;
                }
            }
            if (tryStartConsumable()) return;
        }

        if (mc.currentScreen instanceof GenericContainerScreen
                && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            handleContainer(handler, now);
            return;
        }
        if (mc.currentScreen != null) return;
        if (lookingAround(now)) return;
        if (now < nextActionAt) return;

        if (containerPurpose != ContainerPurpose.LOOT && phase != Phase.RETREATING) {
            if (phase == Phase.OPENING) openTarget(now);
            else if (phase == Phase.WAITING_GUI) waitForGui(now);
            else if (target != null) moveToTarget(now);
            else if (containerPurpose == ContainerPurpose.DEPOSIT) handleDeposit(now);
            else handleRestock(now);
            return;
        }

        if (moveHeldItemToInventory(now)) return;
        if (freeOneHotbarSlot(now)) return;
        boolean lootChestSoon = lootChestReadyWithin(RESTOCK_LOOT_GUARD, now);
        if (lootChestSoon && containerPurpose == ContainerPurpose.RESTOCK) {
            stopWalking();
            cancelBaritonePathing();
            target = null;
            containerPurpose = ContainerPurpose.LOOT;
            changePhase(Phase.SEARCHING, now);
        }
        if (!farmTravelActive && baseAnarchyNumber() > 0 && needsOperationalRestock()
                && !lootChestSoon && (ServerUtil.isSpookyTime() || now >= nextRestockAttemptAt)
                && (containerPurpose != ContainerPurpose.RESTOCK || target == null)) {
            if (now >= nextRestockAttemptAt) {
                if (hasDepositExtras()) handleDeposit(now);
                else handleRestock(now);
            }
            return;
        }
        if (depositAfterPvp && !hasDepositExtras()) depositAfterPvp = false;
        boolean forceDeposit = (now >= forcedDepositAt || depositAfterPvp) && hasDepositExtras();
        if (baseAnarchyNumber() > 0 && (shouldDeposit() || forceDeposit) && !inPvp
                && (containerPurpose != ContainerPurpose.DEPOSIT || target == null)) {
            handleDeposit(now);
            return;
        }

        switch (phase) {
            case SEARCHING -> search(now);
            case MOVING -> {
                if (!tryExtraLoot(target, now)) moveToTarget(now);
            }
            case DEPOSIT, RESTOCK -> moveToTarget(now);
            case OPENING -> openTarget(now);
            case WAITING_GUI -> waitForGui(now);
            case RETREATING -> retreat(now);
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (target != null) Render3DUtil.drawBox(new Box(target), 0xAA0096FF, 1.5F, true, true, false);
        knownDungeonChests.forEach(pos -> {
            if (pos.equals(target)) return;
            int color = readyChests.contains(pos) ? 0x8800FF96
                    : !respawnAt.containsKey(pos) ? 0x88788CA8
                    : 0x88FF4600;
            Render3DUtil.drawBox(new Box(pos), color, 1.0F, true, false, false);
        });
    }

    private void search(long now) {
        if (baseAnarchyNumber() > 0 && currentAnarchy() <= 0) {
            stopWalking();
            if (switchTarget <= 0 && now >= nextServerActionAt) {
                farmTravelActive = false;
                pendingFarmAnarchy = 0;
                sendCommand("an" + baseAnarchyNumber());
                bootstrapSwitch = true;
                nextServerActionAt = now + 10_000L;
            }
            return;
        }
        if (baseAnarchyNumber() > 0 && currentAnarchy() == baseAnarchyNumber()) {
            if (hasDepositExtras() || shouldDeposit()) {
                handleDeposit(now);
                return;
            }
            if (needsRestock() || needsOperationalRestock()) {
                handleRestock(now);
                return;
            }
            stopWalking();
            if (farmTravelActive) handleFarmTravel(now);
            else beginFarmTravel(now);
            return;
        }
        if (isForeignStorageAnarchy(currentAnarchy())) {
            stopWalking();
            if (farmTravelActive) handleFarmTravel(now);
            else beginFarmTravel(now);
            return;
        }
        if (farmTravelActive) {
            if (pendingFarmAnarchy > 0 && currentAnarchy() != pendingFarmAnarchy) {
                handleFarmTravel(now);
                return;
            }
            if (farmHomeSent && insideDungeon(mc.player.getEntityPos())) {
                if (farmCenterPending && moveToDungeonCenter(now)) return;
                farmTravelActive = false;
                pendingFarmAnarchy = 0;
            } else if (nearDungeonArea()) {
                farmTravelActive = false;
                farmHomeSent = true;
                pendingFarmAnarchy = 0;
                requireFarmCenter();
                if (moveToDungeonCenter(now)) return;
            } else {
                handleFarmTravel(now);
                return;
            }
        }
        if (farmCenterPending && insideDungeon(mc.player.getEntityPos()) && moveToDungeonCenter(now)) return;
        if (!insideDungeon(mc.player.getEntityPos())) {
            if (nearDungeonArea()) {
                requireFarmCenter();
                moveToDungeonCenter(now);
                return;
            }
            stopWalking();
            beginFarmTravel(now);
            return;
        }
        pendingFarmAnarchy = 0;
        farmHomeSent = true;

        BlockPos pick = findPreferredChest(now);
        if (tryExtraLoot(pick, now)) return;
        pauseExtraLoot();
        int pickTier = pick == null ? -1 : WardenLootPolicy.chestTier(remainingRespawn(pick),
                mc.player.getEyePos().squaredDistanceTo(pick.toCenterPos()));
        boolean worthChest = pickTier >= 0 && pickTier <= 4;
        if (!worthChest && dungeonPatrol.hasPending(now)) {
            patrolDungeonChests(now);
            return;
        }
        target = pick;
        if (target != null) {
            patrolTarget = null;
            nextPathAt = 0L;
            cancelBaritonePathing();
            containerPurpose = ContainerPurpose.LOOT;
            changePhase(Phase.MOVING, now);
            return;
        }

        patrolDungeonChests(now);
    }

    private boolean tryExtraLoot(BlockPos chest, long now) {
        if (containerPurpose != ContainerPurpose.LOOT
                || !prefersExtraLoot(chest, chest == null ? 0L : remainingRespawn(chest), now)
                || !handleExtraLoot(now)) return false;
        target = preferredChest = movementGoal = patrolTarget = null;
        nextChestSelectionAt = 0L;
        if (phase != Phase.SEARCHING) changePhase(Phase.SEARCHING, now);
        return true;
    }

    private void patrolDungeonChests(long now) {
        if (!insideDungeon(mc.player.getEntityPos())) {
            stopWalking();
            patrolTarget = null;
            handleFarmTravel(now);
            return;
        }
        DungeonPatrol.Sector nextSector = dungeonPatrol.next(now, mc.player.getBlockX(), mc.player.getBlockZ());
        if (nextSector == null) {
            if (patrolTarget != null) cancelBaritonePathing();
            patrolTarget = null;
            return;
        }
        if (!nextSector.equals(patrolSector) || patrolTarget == null) {
            BlockPos standable = standablePointIn(nextSector);
            if (standable == null) {
                dungeonPatrol.defer(now, 60_000L);
                patrolTarget = null;
                return;
            }
            patrolSector = nextSector;
            patrolTarget = standable;
            cancelBaritonePathing();
            nextPathAt = 0L;
            lastPatrolTickAt = now;
            patrolStuckMillis = patrolLegMillis = 0L;
            patrolDistance = Double.MAX_VALUE;
        }
        long elapsed = MathHelper.clamp(now - lastPatrolTickAt, 0L, 250L);
        lastPatrolTickAt = now;
        patrolStuckMillis += elapsed;
        patrolLegMillis += elapsed;
        double distance = mc.player.getEntityPos().distanceTo(patrolTarget.toBottomCenterPos());
        if (distance < patrolDistance - 0.75D) {
            patrolDistance = distance;
            patrolStuckMillis = 0L;
        }
        if (distance <= 2.5D) {
            dungeonPatrol.recordVisit(nextSector.centerX(), nextSector.centerZ(), now);
            patrolTarget = null;
            cancelBaritonePathing();
            nextPathAt = 0L;
            return;
        }
        if (patrolStuckMillis >= TARGET_TIMEOUT || patrolLegMillis >= PATROL_LEG_TIMEOUT
                || patrolLegMillis > 1_000L && HumanWalker.INSTANCE.hasFailed() && !HumanWalker.INSTANCE.isDriving()) {
            long delay = Math.min(300_000L, PATROL_RETRY_DELAY << Math.min(6, dungeonPatrol.attempts()));
            dungeonPatrol.defer(now, delay);
            patrolTarget = null;
            cancelBaritonePathing();
            nextPathAt = 0L;
            return;
        }
        if (now >= nextPathAt && !isBaritonePathing()) {
            navigateTo(patrolTarget, 2, now);
            nextPathAt = now + 2_500L;
        }
    }

    private BlockPos standablePointIn(DungeonPatrol.Sector sector) {
        int centerX = sector.centerX();
        int centerZ = sector.centerZ();
        int baseY = MathHelper.clamp(mc.player.getBlockY(), dungeonMinY(), dungeonMaxY() + 2);
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = sector.minX(); x <= sector.maxX(); x++) {
            for (int z = sector.minZ(); z <= sector.maxZ(); z++) {
                double horizontal = (x - centerX) * (x - centerX) + (z - centerZ) * (z - centerZ);
                if (horizontal >= bestScore) continue;
                for (int dy = 0; dy <= 14; dy++) {
                    for (int sign = 1; sign >= -1; sign -= 2) {
                        if (dy == 0 && sign < 0) continue;
                        int y = baseY + dy * sign;
                        if (y < dungeonMinY() || y > dungeonMaxY() + 2) continue;
                        mutable.set(x, y, z);
                        if (!WardenSafeNavigator.canStand(mutable)) continue;
                        double score = horizontal + dy * dy * 0.5D;
                        if (score < bestScore) {
                            bestScore = score;
                            best = mutable.toImmutable();
                        }
                    }
                }
            }
        }
        return best;
    }

    private double weightedChestDistance(BlockPos pos) {
        double dx = pos.getX() + 0.5D - mc.player.getX();
        double dy = pos.getY() + 0.5D - mc.player.getEyeY();
        double dz = pos.getZ() + 0.5D - mc.player.getZ();
        return dx * dx + dz * dz + (dy > 0.0D ? 2.0D : 1.0D) * dy * dy;
    }

    private BlockPos findPreferredChest(long now) {
        if (now < nextChestSelectionAt && (preferredChest == null || !visited.contains(preferredChest)
                && ignoredUntil.getOrDefault(preferredChest, 0L) <= now && isDungeonContainer(preferredChest))) return preferredChest;
        nextChestSelectionAt = now + 500L;
        preferredChest = null;
        int bestTier = Integer.MAX_VALUE;
        double bestScore = Double.MAX_VALUE;
        for (BlockPos chest : containers) {
            if (visited.contains(chest) || ignoredUntil.getOrDefault(chest, 0L) > now || !isDungeonContainer(chest)) continue;
            long remaining = remainingRespawn(chest);
            double distance = mc.player.getEyePos().squaredDistanceTo(chest.toCenterPos());
            int tier = WardenLootPolicy.chestTier(remaining, distance);
            if (tier < 0) continue;
            double score = tier == 5 ? remaining : weightedChestDistance(chest);
            if (tier > bestTier || tier == bestTier && score >= bestScore) continue;
            if (isArmoredPlayerNear(chest) || isWardenNear(chest) && !(remaining <= 0L && distance <= 16.0D)) continue;
            if (findStandSpot(chest) == null) continue;
            bestTier = tier;
            bestScore = score;
            preferredChest = chest;
        }
        return preferredChest;
    }

    private boolean isArmoredPlayerNear(BlockPos chest) {
        return mc.world.getPlayers().stream().anyMatch(player -> player != mc.player && player.isAlive()
                && player.getArmor() > 0 && player.squaredDistanceTo(chest.toCenterPos()) < 20.0D);
    }

    private boolean isWardenNear(BlockPos chest) {
        return recentWardenPositions.keySet().stream().anyMatch(pos -> pos.getSquaredDistance(chest) < 25.0D);
    }

    private void pathTo(BlockPos pos, long now) {
        if (pos == null) return;
        boolean changed = !pos.equals(movementGoal);
        if (changed || now >= nextPathAt && !isBaritonePathing()) {
            RotationController.INSTANCE.release(this);
            navigateTo(pos, 0, now);
            movementGoal = pos;
            nextPathAt = now + 500L;
        }
    }

    protected void navigateTo(BlockPos pos, int radius, long now) {
        if (funTimeMode() || baritone == null) {
            HumanWalker.INSTANCE.moveTo(pos, radius);
            walkerControl = !funTimeMode();
            walkerGoal = pos;
            return;
        }
        if (walkerControl) HumanWalker.INSTANCE.cancel();
        walkerControl = false;
        if (pos.equals(baritoneGoal) && radius == baritoneGoalRadius && BaritoneCompat.isPathing(baritone)) return;
        baritoneGoal = pos;
        baritoneGoalRadius = radius;
        NavigationManager.getInstance().startTaskSilently(new GotoTask(
                radius > 0 ? new GoalNear(pos, radius) : new GoalBlock(pos), getName() + ": движение").walkingOnly());
    }

    private Object getPrimaryBaritone() {
        return BaritoneCompat.getPrimaryBaritone();
    }

    protected boolean forcesBaritone() {
        return false;
    }

    private boolean funTimeMode() {
        return !forcesBaritone() && movementMode.isSelected("FunTime");
    }

    private boolean useWalker() {
        return funTimeMode() || walkerControl;
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (useWalker()) HumanWalker.INSTANCE.input(event);
    }

    protected boolean isBaritonePathing() {
        if (useWalker()) return HumanWalker.INSTANCE.isDriving();
        return baritone != null && BaritoneCompat.isPathing(baritone);
    }

    protected void cancelBaritonePathing() {
        HumanWalker.INSTANCE.cancel();
        baritoneGoal = null;
        if (baritone != null) BaritoneCompat.cancelPathing(baritone);
    }

    private void configureGentlePathing() {
        previousSmoothLook = BaritoneCompat.getBooleanSetting("smoothLook");
        previousSmoothLookTicks = BaritoneCompat.getIntegerSetting("smoothLookTicks");
        previousBaritoneSprint = BaritoneCompat.getBooleanSetting("allowSprint");
        previousBaritoneParkour = BaritoneCompat.getBooleanSetting("allowParkour");
        previousBaritoneBreak = BaritoneCompat.getBooleanSetting("allowBreak");
        previousBaritonePlace = BaritoneCompat.getBooleanSetting("allowPlace");
        previousFreeLook = BaritoneCompat.getBooleanSetting("freeLook");
        if (forcesBaritone()) BaritoneCompat.setBooleanSetting("freeLook", true);
        BaritoneCompat.setBooleanSetting("smoothLook", true);
        BaritoneCompat.setSetting("smoothLookTicks", funTimeMode() ? 10 : 18);
        BaritoneCompat.setBooleanSetting("allowSprint", true);
        BaritoneCompat.setBooleanSetting("allowParkour", false);
        BaritoneCompat.setBooleanSetting("allowBreak", false);
        BaritoneCompat.setBooleanSetting("allowPlace", false);
    }

    private void restoreBaritonePathingSettings() {
        if (previousSmoothLook != null) BaritoneCompat.setBooleanSetting("smoothLook", previousSmoothLook);
        if (previousSmoothLookTicks != null) BaritoneCompat.setSetting("smoothLookTicks", previousSmoothLookTicks);
        if (previousBaritoneSprint != null) BaritoneCompat.setBooleanSetting("allowSprint", previousBaritoneSprint);
        if (previousBaritoneParkour != null) BaritoneCompat.setBooleanSetting("allowParkour", previousBaritoneParkour);
        if (previousBaritoneBreak != null) BaritoneCompat.setBooleanSetting("allowBreak", previousBaritoneBreak);
        if (previousBaritonePlace != null) BaritoneCompat.setBooleanSetting("allowPlace", previousBaritonePlace);
        if (previousFreeLook != null) BaritoneCompat.setBooleanSetting("freeLook", previousFreeLook);
        previousFreeLook = null;
        previousBaritoneBreak = null;
        previousBaritonePlace = null;
        previousSmoothLook = null;
        previousSmoothLookTicks = null;
        previousBaritoneSprint = null;
        previousBaritoneParkour = null;
    }

    private boolean moveToDungeonCenter(long now) {
        if (mc.player == null) return true;
        if (farmCenterTarget == null) {
            farmCenterTarget = standableNearCenter();
            farmCenterSince = now;
        }
        BlockPos center = farmCenterTarget;
        double dx = mc.player.getX() - center.getX() - 0.5D;
        double dz = mc.player.getZ() - center.getZ() - 0.5D;
        if (dx * dx + dz * dz <= 36.0D || now - farmCenterSince > 25_000L) {
            if (center.equals(movementGoal)) cancelBaritonePathing();
            movementGoal = null;
            farmCenterPending = false;
            farmCenterTarget = null;
            nextPathAt = 0L;
            return false;
        }
        if (!center.equals(movementGoal) || now >= nextPathAt && !isBaritonePathing()) {
            cancelBaritonePathing();
            navigateTo(center, 1, now);
            movementGoal = center;
            nextPathAt = now + 2_500L;
        }
        return true;
    }

    private BlockPos standableNearCenter() {
        int centerX = (dungeonMinX() + dungeonMaxX()) / 2;
        int centerZ = (dungeonMinZ() + dungeonMaxZ()) / 2;
        int baseY = MathHelper.clamp(mc.player.getBlockY(), dungeonMinY(), dungeonMaxY() + 2);
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int radius = 0; radius <= 20; radius++) {
            BlockPos best = null;
            double bestScore = Double.MAX_VALUE;
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                    for (int dy = 0; dy <= 16; dy++) {
                        for (int sign = 1; sign >= -1; sign -= 2) {
                            if (dy == 0 && sign < 0) continue;
                            int y = baseY + dy * sign;
                            if (y < dungeonMinY() || y > dungeonMaxY() + 2) continue;
                            mutable.set(centerX + x, y, centerZ + z);
                            if (!mc.world.isChunkLoaded(mutable) || !WardenSafeNavigator.canStand(mutable)) continue;
                            double score = x * x + z * z + dy * dy * 0.5D;
                            if (score < bestScore) {
                                bestScore = score;
                                best = mutable.toImmutable();
                            }
                        }
                    }
                }
            }
            if (best != null) return best;
        }
        return new BlockPos(centerX, baseY, centerZ);
    }

    private void requireFarmCenter() {
        if (farmCenterPending) return;
        farmCenterPending = true;
        farmCenterTarget = null;
    }

    private void moveToTarget(long now) {
        if ((phase == Phase.RESTOCK || phase == Phase.DEPOSIT) && target == null) {
            if (containerPurpose == ContainerPurpose.DEPOSIT) handleDeposit(now);
            else handleRestock(now);
            return;
        }
        if (target == null || !validTargetForPhase()) {
            failTarget(now, 5_000L);
            return;
        }
        Vec3d targetVisible = containerPurpose == ContainerPurpose.LOOT ? visiblePoint(target) : null;
        boolean atChest = targetVisible != null && mc.player.getEyePos().squaredDistanceTo(targetVisible) <= 20.25D;
        if (containerPurpose == ContainerPurpose.LOOT && !atChest && now >= nextChestSelectionAt) {
            BlockPos pick = findPreferredChest(now);
            if (pick == null) {
                failTarget(now, 2_000L);
                return;
            }
            if (!pick.equals(target) && (remainingRespawn(target) <= 25_000L || now - phaseSince >= 1_000L)) {
                target = pick;
                changePhase(Phase.MOVING, now);
                nextPathAt = 0L;
            }
        }
        long remaining = containerPurpose == ContainerPurpose.LOOT ? remainingRespawn(target) : 0L;
        if (remaining > 0L) {
            readyChests.remove(target);
            if (remaining > 15_000L) {
                failTarget(now, remaining - 10_000L);
                return;
            }
            if (now - phaseSince > 60_000L) {
                failTarget(now, 30_000L);
                return;
            }
        }
        BlockPos standTarget = findStandSpot(target);
        if (standTarget == null) {
            failTarget(now, 30_000L);
            return;
        }
        double distance = mc.player.getEntityPos().distanceTo(standTarget.toBottomCenterPos());
        if (distance < lastTargetDistance - 0.8D) {
            lastTargetDistance = distance;
            lastProgressAt = now;
        }
        if (now - lastProgressAt > TARGET_TIMEOUT) {
            failTarget(now, 30_000L);
            return;
        }
        Vec3d visible = visiblePoint(target);
        if (visible != null && mc.player.getEyePos().squaredDistanceTo(visible) <= 20.25D) {
            lookSilently(visible);
            stopWalking();
            if (remaining > OPEN_EARLY) {
                lastProgressAt = now;
                return;
            }
            changePhase(Phase.OPENING, now);
            return;
        }
        pathTo(standTarget, now);
    }

    private BlockPos findStandSpot(BlockPos chest) {
        int range = ServerUtil.isSpookyTime() ? 3 : 1;
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -range; dx <= range; dx++) {
            for (int dz = -range; dz <= range; dz++) {
                if (dx == 0 && dz == 0) continue;
                for (int dy = ServerUtil.isSpookyTime() ? -3 : -1; dy <= 1; dy++) {
                    BlockPos side = chest.add(dx, dy, dz);
                    boolean standable = ServerUtil.isSpookyTime() ? WardenSafeNavigator.canStand(side)
                            : mc.world.getBlockState(side).isAir() && mc.world.getBlockState(side.up()).isAir()
                            && !mc.world.getBlockState(side.down()).isAir();
                    double distance = mc.player.squaredDistanceTo(side.toBottomCenterPos());
                    if (standable && distance < bestDistance && canReachChest(side, chest)) {
                        best = side;
                        bestDistance = distance;
                    }
                }
            }
        }
        if (best != null) return best;
        if (ServerUtil.isSpookyTime()) return null;
        BlockPos above = chest.up();
        if (mc.world.getBlockState(above).isAir()
                && mc.world.getBlockState(above.up()).isAir()
                && canReachChest(above, chest)) return above;
        return null;
    }

    private boolean canReachChest(BlockPos from, BlockPos chest) {
        Vec3d eye = from.toCenterPos().add(0.0D, mc.player.getEyeHeight(mc.player.getPose()) - 0.5D, 0.0D);
        return visiblePoint(eye, chest) != null;
    }

    private void openTarget(long now) {
        if (target == null || !validTargetForPhase()) {
            failTarget(now, 5_000L);
            return;
        }
        if (containerPurpose == ContainerPurpose.LOOT && remainingRespawn(target) > OPEN_EARLY) {
            stopWalking();
            changePhase(Phase.MOVING, now);
            return;
        }
        if (now < nextActionAt) return;
        Vec3d point = visiblePoint(target);
        if (point == null || mc.player.getEyePos().squaredDistanceTo(point) > 20.25D) {
            changePhase(phaseForPurpose(), now);
            return;
        }
        stopWalking();
        lookSilently(point);
        BlockHitResult hit = aimedHit(target, 4.5D);
        if (hit == null) {
            return;
        }
        selectSafeHotbarSlot();
        mc.player.swingHand(Hand.MAIN_HAND);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        openAttempts++;
        nextActionAt = now + 50L;
        changePhase(Phase.WAITING_GUI, now);
    }

    private boolean lootTimerClose(long now) {
        if (target == null || containerPurpose != ContainerPurpose.LOOT) return false;
        long remaining = remainingRespawn(target);
        return remaining > -3_000L && remaining < 6_000L;
    }

    private void waitForGui(long now) {
        stopWalking();
        cancelBaritonePathing();
        if (target != null) lookSilently(visiblePoint(target));
        if (lootTimerClose(now) && now - phaseSince >= OPEN_RETRY && openAttempts < 20) {
            changePhase(Phase.OPENING, now);
            return;
        }
        if (now - phaseSince < OPEN_TIMEOUT) return;
        if (openAttempts < 4) changePhase(Phase.OPENING, now);
        else failTarget(now, 30_000L);
    }

    private void handleContainer(GenericContainerScreenHandler handler, long now) {
        stopWalking();
        cancelBaritonePathing();
        if (target == null && mc.crosshairTarget instanceof BlockHitResult hit && isDungeonContainer(hit.getBlockPos())) {
            target = hit.getBlockPos().toImmutable();
        }
        if (target == null && !containers.isEmpty()) {
            target = containers.stream()
                    .filter(pos -> mc.player.squaredDistanceTo(pos.toCenterPos()) <= 25.0D)
                    .min(Comparator.comparingDouble(pos -> mc.player.squaredDistanceTo(pos.toCenterPos())))
                    .orElse(null);
        }
        if (!isExpectedContainer()) return;
        if (containerPurpose == ContainerPurpose.LOOT) {
            if (onStorageAnarchy()) return;
            if (now < nextActionAt) return;
            int containerSlots = handler.getInventory().size();
            boolean remainingLoot = false;
            boolean attempted = false;
            boolean moved = false;
            for (int slot = 0; slot < containerSlots; slot++) {
                ItemStack stack = handler.getSlot(slot).getStack();
                if (!isLoot(stack)) continue;
                remainingLoot = true;
                if (!canReceiveLoot(handler, stack)) continue;
                attempted = true;
                ItemStack before = stack.copy();
                clickQuickMove(handler, slot);
                ItemStack after = handler.getSlot(slot).getStack();
                if (!ItemStack.areItemsAndComponentsEqual(before, after) || after.getCount() < before.getCount()) {
                    moved = true;
                    FarmStats.loot(before, ItemStack.areItemsAndComponentsEqual(before, after)
                            ? before.getCount() - after.getCount() : before.getCount());
                }
            }
            if (attempted) {
                if (moved) {
                    lootBlockedSince = 0L;
                } else if (lootBlockedSince == 0L) {
                    lootBlockedSince = now;
                } else if (now - lootBlockedSince >= 1_500L) {
                    mc.player.closeHandledScreen();
                    lootBlockedSince = 0L;
                    if (hasDepositExtras()) handleDeposit(now);
                    else failTarget(now, 5_000L);
                    return;
                }
                nextActionAt = now + LOOT_CLICK_DELAY;
                return;
            }
            if (remainingLoot) {
                mc.player.closeHandledScreen();
                if (hasDepositExtras()) handleDeposit(now);
                else failTarget(now, 5_000L);
                return;
            }
            if (now - phaseSince < 250L) return;
            finishLoot(now);
            return;
        }
        if (now < nextActionAt) return;
        if (pendingTransfer != null) {
            tickPendingTransfer(now);
            return;
        }
        if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
            settleUnexpectedCursor(handler, now);
            return;
        }
        int containerSlots = handler.getInventory().size();
        if (!learnOpenedStorage(handler, containerSlots, now)) return;
        if (containerPurpose == ContainerPurpose.DEPOSIT) {
            boolean keptInvisibility = false;
            boolean keptSpeed = false;
            boolean keptFood = false;
            int moved = 0;
            for (int slot = containerSlots; slot < handler.slots.size(); slot++) {
                ItemStack stack = handler.getSlot(slot).getStack();
                if (stack.isEmpty()) continue;
                if (isSpeedPotion(stack) && useSpeed.isValue() && !keptSpeed) {
                    keptSpeed = true;
                    continue;
                }
                if (isInvisibilityPotion(stack) && usesInvisibility() && !keptInvisibility) {
                    keptInvisibility = true;
                    continue;
                }
                if (isFoodSupply(stack) && !keptFood) {
                    keptFood = true;
                    continue;
                }
                ItemStack before = stack.copy();
                clickQuickMove(handler, slot);
                ItemStack after = handler.getSlot(slot).getStack();
                if (ItemStack.areItemsAndComponentsEqual(before, after) && after.getCount() >= before.getCount()) {
                    if (depositBlockedSince == 0L) depositBlockedSince = now;
                    if (now - depositBlockedSince > 1_500L) storageMessage("Сундук для выгрузки заполнен, ожидаю свободное место.", now);
                    nextActionAt = now + 300L;
                    return;
                }
                depositBlockedSince = 0L;
                FarmStats.deposit(ItemStack.areItemsAndComponentsEqual(before, after)
                        ? before.getCount() - after.getCount() : before.getCount());
                if (++moved >= 4) {
                    nextActionAt = now + LOOT_CLICK_DELAY;
                    return;
                }
            }
            if (moved > 0) {
                nextActionAt = now + LOOT_CLICK_DELAY;
                return;
            }
            finishDeposit(now);
            return;
        }
        int missingInvisibility = usesInvisibility() ? Math.max(0, 1 - countInventory(this::isInvisibilityPotion)) : 0;
        if (missingInvisibility > 0) {
            prepareSupplySearch("invisibility");
            if (!takeFromStorage(handler, this::isInvisibilityPotion, missingInvisibility)) {
                rejectCurrentSupplyChest(now);
                return;
            }
            nextActionAt = now + 70L;
            return;
        }
        if (useSpeed.isValue()) {
            int missingSpeed = Math.max(0, 1 - countInventory(this::isSpeedPotion));
            if (missingSpeed > 0) {
                prepareSupplySearch("speed");
                if (takeFromStorage(handler, this::isSpeedPotion, missingSpeed)) {
                    nextActionAt = now + 70L;
                    return;
                }
                rejectCurrentSupplyChest(now);
                return;
            }
        }
        int missingFood = Math.max(0, FOOD_SUPPLY_TARGET - countInventory(this::isFoodSupply));
        if (missingFood > 0) {
            prepareSupplySearch("food");
            if (!takeFromStorage(handler, this::isFoodSupply, missingFood)) {
                rejectCurrentSupplyChest(now);
                return;
            } else {
                nextActionAt = now + 70L;
                return;
            }
        }
        supplyChest = target;
        supplySearchKey = null;
        mc.player.closeHandledScreen();
        target = null;
        rejectedStorageChests.clear();
        containerPurpose = ContainerPurpose.LOOT;
        beginFarmTravel(now);
        changePhase(Phase.SEARCHING, now);
    }

    private boolean hasCollectableLoot(GenericContainerScreenHandler handler) {
        for (int slot = 0; slot < handler.getInventory().size(); slot++) {
            ItemStack stack = handler.getSlot(slot).getStack();
            if (isLoot(stack) && canReceiveLoot(handler, stack)) return true;
        }
        return false;
    }

    private boolean canReceiveLoot(GenericContainerScreenHandler handler, ItemStack stack) {
        for (Slot slot : handler.slots) {
            if (!(slot.inventory instanceof PlayerInventory) || slot.getIndex() < 0 || slot.getIndex() >= 36
                    || !slot.canInsert(stack)) continue;
            if (!slot.hasStack() || ItemStack.areItemsAndComponentsEqual(slot.getStack(), stack)
                    && slot.getStack().getCount() < slot.getMaxItemCount(stack)) return true;
        }
        return false;
    }

    private void finishLoot(long now) {
        lootBlockedSince = 0L;
        nextChestSelectionAt = 0L;
        BlockPos looted = target;
        mc.player.closeHandledScreen();
        if (looted != null) {
            FarmStats.chest();
            readyChests.remove(looted);
            visited.add(looted);
            ignoredUntil.put(looted, now + 120_000L);
            if (!respawnAt.containsKey(looted)) {
                long defaultRespawn = now + 180_000L;
                respawnAt.put(looted, defaultRespawn);
                WardenTimerCache.update(currentAnarchy(), looted, defaultRespawn);
            }
        }
        target = null;
        openAttempts = 0;
        if (shouldDeposit()) {
            if (dangerNearby()) changePhase(Phase.RETREATING, now);
            else handleDeposit(now);
        } else if (dangerNearby()) {
            changePhase(Phase.RETREATING, now);
        } else {
            changePhase(Phase.SEARCHING, now);
        }
    }

    private void handleDeposit(long now) {
        pauseExtraLoot();
        if (!hasDepositExtras()) {
            target = null;
            containerPurpose = ContainerPurpose.LOOT;
            if (currentAnarchy() == baseAnarchyNumber() || needsRestock()) {
                handleRestock(now);
                return;
            }
            changePhase(Phase.SEARCHING, now);
            return;
        }
        if (!ensureStorageAnarchy(ContainerPurpose.DEPOSIT, now)) return;
        scanContainersAndStorage();
        BlockPos remembered = rememberedChest(lootMemory());
        if (remembered != null) lootChest = remembered;
        BlockPos storage = nearestStorageChest(this::hasHopperBelow);
        if (storage == null && lootChest != null && isStorageContainer(lootChest)
                && !sameStorageContainer(lootChest, supplyChest) && !rejectedStorageChests.contains(lootChest)) storage = lootChest;
        if (storage == null) storage = nearestStorageChest(pos -> !sameStorageContainer(pos, supplyChest));
        target = storage;
        if (target != null) {
            lootChest = target;
            changePhase(Phase.DEPOSIT, now);
        } else {
            stopWalking();
            lookAroundAgain(now);
            storageMessage("Ищу сундук для выгрузки рядом со складом.", now);
            nextActionAt = now + 500L;
            changePhase(Phase.DEPOSIT, now);
        }
    }

    private void handleRestock(long now) {
        if (hasDepositExtras()) {
            handleDeposit(now);
            return;
        }
        if (!needsRestock()) {
            target = null;
            containerPurpose = ContainerPurpose.LOOT;
            if (currentAnarchy() == baseAnarchyNumber()) beginFarmTravel(now);
            changePhase(Phase.SEARCHING, now);
            return;
        }
        prepareSupplySearch(nextMissingSupplyKey());
        if (!ensureStorageAnarchy(ContainerPurpose.RESTOCK, now)) return;
        scanContainersAndStorage();
        BlockPos rememberedLootChest = rememberedChest(lootMemory());
        if (rememberedLootChest != null) lootChest = rememberedLootChest;
        if (supplyChest == null) supplyChest = rememberedChest(supplyMemory());
        if (target == null || !isStorageContainer(target) || rejectedStorageChests.contains(target)) {
            target = supplyChest != null && isStorageContainer(supplyChest) && !sameStorageContainer(supplyChest, lootChest)
                    && !rejectedStorageChests.contains(supplyChest) ? supplyChest
                    : nearestStorageChest(pos -> !hasHopperBelow(pos) && !sameStorageContainer(pos, lootChest));
            if (target == null) target = nearestStorageChest(pos -> !sameStorageContainer(pos, lootChest));
        }
        if (target != null) {
            changePhase(Phase.RESTOCK, now);
        } else {
            stopWalking();
            lookAroundAgain(now);
            storageMessage("Жду недостающие расходники во втором сундуке.", now);
            rejectedStorageChests.clear();
            changePhase(Phase.RESTOCK, now);
            nextRestockAttemptAt = now + 4_000L;
        }
    }

    private void storageMessage(String message, long now) {
        if (now < nextServerActionAt || mc.inGameHud == null) return;
        mc.inGameHud.getChatHud().addMessage(Text.literal("[" + getName() + "] " + message));
        nextServerActionAt = now + 5_000L;
    }

    private void startLookAround(long now) {
        lookAroundWorld = mc.world;
        lookAroundStartedAt = lastLookAroundAt = now;
        lookAroundYaw = mc.player.getYaw();
    }

    private boolean lookingAround(long now) {
        long elapsed = now - lookAroundStartedAt;
        if (elapsed >= LOOK_AROUND_TIME) return false;
        stopWalking();
        float progress = (float) elapsed / LOOK_AROUND_TIME;
        float yaw = lookAroundYaw + 360.0F * progress + 30.0F;
        float pitch = 6.0F + 14.0F * (float) Math.sin(progress * Math.PI * 4.0D);
        requestLook(new Angle(yaw, pitch).adjustSensitivity());
        if (mc.player.age % 4 == 0) scanContainersAndStorage();
        return true;
    }

    private void lookAroundAgain(long now) {
        if (now - lastLookAroundAt >= 8_000L) startLookAround(now);
    }

    private boolean ensureStorageAnarchy(ContainerPurpose purpose, long now) {
        if (containerPurpose != purpose) {
            target = null;
            stopWalking();
        }
        containerPurpose = purpose;
        int destination = baseAnarchyNumber();
        if (destination <= 0) {
            stopWalking();
            if (now >= nextServerActionAt) {
                mc.inGameHud.getChatHud().addMessage(Text.literal("[" + getName() + "] Включи модуль на анархии со складом."));
                nextServerActionAt = now + 5_000L;
            }
            return false;
        }
        if (currentAnarchy() == destination) {
            if (lookAroundWorld != mc.world) startLookAround(now);
            return !lookingAround(now);
        }
        int currentFarm = currentAnarchy();
        if (currentFarm > 0 && currentFarm != destination) activeFarmAnarchy = currentFarm;
        storageTrip.begin(destination, purpose == ContainerPurpose.DEPOSIT
                ? WardenStorageTrip.Purpose.DEPOSIT : WardenStorageTrip.Purpose.RESTOCK);
        farmTravelActive = farmHomeSent = false;
        farmCenterPending = false;
        farmCenterTarget = null;
        pendingFarmAnarchy = 0;
        target = null;
        stopWalking();
        changePhase(Phase.SEARCHING, now);
        return false;
    }

    private void rejectCurrentSupplyChest(long now) {
        if (target != null && target.equals(supplyChest)) {
            supplyChest = null;
        }
        rejectStorageChest(target);
        recoverPendingTransfer();
        mc.player.closeHandledScreen();
        target = null;
        changePhase(Phase.RESTOCK, now);
        nextActionAt = now + 300L;
    }

    private boolean learnOpenedStorage(GenericContainerScreenHandler handler, int containerSlots, long now) {
        if (target == null && mc.crosshairTarget instanceof BlockHitResult hit && isStorageContainer(hit.getBlockPos())) {
            target = hit.getBlockPos().toImmutable();
        }
        if (target == null) {
            target = nearestStorageChest(pos -> true);
        }
        if (target == null) return false;
        boolean containsSupplies = false;
        for (int slot = 0; slot < containerSlots; slot++) {
            ItemStack stack = handler.getSlot(slot).getStack();
            if (isInvisibilityPotion(stack) || isSpeedPotion(stack) || isFoodSupply(stack)) {
                containsSupplies = true;
                break;
            }
        }
        if (containerPurpose == ContainerPurpose.RESTOCK) {
            if (!sameStorageContainer(target, lootChest) && !hasHopperBelow(target)) {
                supplyChest = target == null ? null : target.toImmutable();
                rememberChest(supplyMemory(), supplyChest);
                return true;
            }
            lootChest = target == null ? null : target.toImmutable();
            rememberChest(lootMemory(), lootChest);
            if (lootChest != null) rejectedStorageChests.add(lootChest);
            mc.player.closeHandledScreen();
            target = null;
            changePhase(Phase.RESTOCK, now);
            nextActionAt = now + 150L;
            return false;
        }
        if (containsSupplies && !hasHopperBelow(target)
                && !sameStorageContainer(target, rememberedChest(lootMemory()))) {
            supplyChest = target == null ? null : target.toImmutable();
            rememberChest(supplyMemory(), supplyChest);
            if (supplyChest != null) rejectedStorageChests.add(supplyChest);
            if (sameStorageContainer(target, lootChest)) lootChest = null;
            mc.player.closeHandledScreen();
            target = null;
            changePhase(Phase.DEPOSIT, now);
            nextActionAt = now + 150L;
            return false;
        }
        lootChest = target == null ? null : target.toImmutable();
        rememberChest(lootMemory(), lootChest);
        return true;
    }

    private BlockPos rememberedChest(TextSetting memory) {
        int anarchy = baseAnarchyNumber();
        if (anarchy <= 0 || memory.getText() == null) return null;
        for (String entry : memory.getText().split(";")) {
            String[] pair = entry.split("=");
            if (pair.length != 2 || !pair[0].equals(String.valueOf(anarchy))) continue;
            String[] xyz = pair[1].split(",");
            if (xyz.length != 3) continue;
            try {
                BlockPos pos = new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
                return isStorageContainer(pos) ? pos : null;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private void rememberChest(TextSetting memory, BlockPos pos) {
        int anarchy = baseAnarchyNumber();
        if (anarchy <= 0 || pos == null) return;
        StringBuilder value = new StringBuilder();
        String current = memory.getText() == null ? "" : memory.getText();
        for (String entry : current.split(";")) {
            if (entry.isBlank() || entry.startsWith(anarchy + "=")) continue;
            if (!value.isEmpty()) value.append(';');
            value.append(entry);
        }
        if (!value.isEmpty()) value.append(';');
        value.append(anarchy).append('=').append(pos.getX()).append(',').append(pos.getY()).append(',').append(pos.getZ());
        if (value.toString().equals(current)) return;
        memory.setText(value.toString());
        Main.getInstance().getFileController().requestSave();
    }

    private void finishDeposit(long now) {
        pvpLastTick = false;
        depositAfterPvp = false;
        forcedDepositAt = now + FORCED_DEPOSIT_INTERVAL;
        mc.player.closeHandledScreen();
        target = null;
        depositBlockedSince = 0L;
        containerPurpose = ContainerPurpose.RESTOCK;
        handleRestock(now);
    }

    private void retreat(long now) {
        if (!dangerNearby() || now - phaseSince > 8_000L) {
            stopWalking();
            if (baritone != null) cancelBaritonePathing();
            if (shouldDeposit()) handleDeposit(now);
            else changePhase(Phase.SEARCHING, now);
            return;
        }
        if (target == null || now >= nextPathAt) {
            target = safeRetreatPoint();
            pathTo(target, now);
            nextPathAt = now + 1_500L;
        }
    }

    private void waitOutPvp(long now) {
        containerPurpose = ContainerPurpose.DEPOSIT;
        if (phase != Phase.RETREATING) {
            target = null;
            stopWalking();
            if (baritone != null) cancelBaritonePathing();
            changePhase(Phase.RETREATING, now);
        }
        if (target == null || now >= nextPathAt) {
            target = safeRetreatPoint();
            pathTo(target, now);
            nextPathAt = now + 1_000L;
        }
    }

    private boolean handleDeath(long now) {
        if (!mc.player.isDead() && !(mc.currentScreen instanceof DeathScreen)) {
            deathReported = false;
            if (deathHomePending) {
                stopWalking();
                stopConsuming();
                cancelBaritonePathing();
                if (now < deathHomeNotBefore) return true;
                deathHomePending = false;
                initialInvisDone = false;
                activatedAt = now;
                farmTravelActive = false;
                farmHomeSent = false;
                pendingFarmAnarchy = 0;
                activeFarmAnarchy = 0;
                resetWorldNavigation();
                forcedDepositAt = now + FORCED_DEPOSIT_INTERVAL;
                containerPurpose = ContainerPurpose.RESTOCK;
                handleRestock(now);
                nextActionAt = now + 1_500L;
                return true;
            }
            return false;
        }
        if (!deathHomePending) {
            deathHomePending = true;
            deathHomeNotBefore = now + 1_500L;
            FarmStats.death();
            TelegramAPI telegram = TelegramAPI.getInstance();
            if (telegram != null) {
                String killer = mc.player.getAttacker() instanceof PlayerEntity attacker ? " — убил " + attacker.getName().getString() : "";
                telegram.notifyDeath(mc.player.getName().getString() + " умер (" + getName() + ")" + killer);
            }
        }
        stopWalking();
        stopConsuming();
        cancelBaritonePathing();
        if (reportOffenders.isValue() && !deathReported && mc.player.getAttacker() instanceof PlayerEntity attacker) {
            sendCommand("report " + attacker.getName().getString() + " чит");
            deathReported = true;
        }
        if (now >= nextActionAt) {
            mc.player.requestRespawn();
            nextActionAt = now + 1_000L;
        }
        return true;
    }

    private boolean tryStartConsumable() {
        if (mc.currentScreen != null || consumeAction != ConsumeAction.NONE) return false;
        if (needsInvisibilityBuff() && countInventory(this::isInvisibilityPotion) > 0) {
            return beginConsuming(ConsumeAction.INVISIBILITY, this::isInvisibilityPotion);
        }
        if (mc.player.getHungerManager().getFoodLevel() <= 18 && countInventory(this::isFoodSupply) > 0) {
            return beginConsuming(ConsumeAction.FOOD, this::isFoodSupply);
        }
        if (needsSpeedBuff()) {
            if (mc.player.getItemCooldownManager().isCoolingDown(Items.POTION.getDefaultStack())
                    || mc.player.getItemCooldownManager().isCoolingDown(Items.SPLASH_POTION.getDefaultStack())) {
                return false;
            }
            if (countInventory(this::isSpeedPotion) > 0) {
                return beginConsuming(ConsumeAction.SPEED, this::isSpeedPotion);
            }
        }
        return false;
    }

    private boolean beginConsuming(ConsumeAction action, Predicate<ItemStack> predicate) {
        Slot source = mc.player.currentScreenHandler.slots.stream()
                .filter(slot -> slot.inventory instanceof PlayerInventory)
                .filter(slot -> slot.getIndex() >= 0 && slot.getIndex() < 36)
                .filter(Slot::hasStack)
                .filter(slot -> predicate.test(slot.getStack()))
                .findFirst().orElse(null);
        if (source == null) return false;
        stopWalking();
        cancelBaritonePathing();
        originalHotbar = mc.player.getInventory().getSelectedSlot();
        swappedConsumeSlot = -1;
        if (source.getIndex() < 9) {
            mc.player.getInventory().setSelectedSlot(source.getIndex());
            mc.player.networkHandler.sendPacket(
                    new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(source.getIndex()));
        } else {
            swappedConsumeSlot = source.id;
            mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, source.id,
                    originalHotbar, SlotActionType.SWAP, mc.player);
        }
        if (!predicate.test(mc.player.getMainHandStack())) {
            stopConsuming();
            return false;
        }
        consumeAction = action;
        consumeInitialCount = mc.player.getMainHandStack().getCount();
        consumeInitialHunger = mc.player.getHungerManager().getFoodLevel();
        StatusEffectInstance effect = action == ConsumeAction.INVISIBILITY ? mc.player.getStatusEffect(StatusEffects.INVISIBILITY)
                : action == ConsumeAction.SPEED ? mc.player.getStatusEffect(StatusEffects.SPEED) : null;
        consumeInitialEffectDuration = effect == null ? 0 : effect.getDuration();
        consumeStartedAt = System.currentTimeMillis();
        mc.options.useKey.setPressed(true);
        ActionResult result = mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        if (result.isAccepted() && !mc.player.isUsingItem()) mc.player.setCurrentHand(Hand.MAIN_HAND);
        return true;
    }

    private boolean handleConsumption(long now) {
        if (consumeAction == ConsumeAction.NONE) return false;
        stopWalking();
        cancelBaritonePathing();
        ItemStack held = mc.player.getMainHandStack();
        boolean valid = switch (consumeAction) {
            case INVISIBILITY -> isInvisibilityPotion(held);
            case SPEED -> isSpeedPotion(held);
            case FOOD -> isFoodSupply(held);
            default -> false;
        };
        boolean completed = switch (consumeAction) {
            case INVISIBILITY -> effectRenewed(StatusEffects.INVISIBILITY);
            case SPEED -> effectRenewed(StatusEffects.SPEED);
            case FOOD -> mc.player.getHungerManager().getFoodLevel() > consumeInitialHunger;
            default -> true;
        };
        boolean consumed = held.getCount() < consumeInitialCount || !valid;
        if (completed || consumed && now - consumeStartedAt > 350L || now - consumeStartedAt > 4_500L) {
            stopConsuming();
            nextActionAt = now + 500L;
        } else {
            mc.options.useKey.setPressed(true);
            if (!mc.player.isUsingItem() && now - consumeStartedAt > 250L) {
                ActionResult result = mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                if (result.isAccepted() && !mc.player.isUsingItem()) mc.player.setCurrentHand(Hand.MAIN_HAND);
            }
        }
        return consumeAction != ConsumeAction.NONE;
    }

    private boolean effectRenewed(net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> type) {
        StatusEffectInstance effect = mc.player.getStatusEffect(type);
        return effect != null && effect.getDuration() > consumeInitialEffectDuration + 20;
    }

    private void stopConsuming() {
        mc.options.useKey.setPressed(false);
        if (mc.player == null) {
            consumeAction = ConsumeAction.NONE;
            return;
        }
        if (mc.player.isUsingItem() && mc.interactionManager != null) {
            mc.interactionManager.stopUsingItem(mc.player);
        }
        if (swappedConsumeSlot >= 0 && originalHotbar >= 0 && mc.interactionManager != null) {
            mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, swappedConsumeSlot,
                    originalHotbar, SlotActionType.SWAP, mc.player);
        } else if (originalHotbar >= 0 && originalHotbar != mc.player.getInventory().getSelectedSlot()) {
            mc.player.getInventory().setSelectedSlot(originalHotbar);
            mc.player.networkHandler.sendPacket(
                    new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(originalHotbar));
        }
        originalHotbar = -1;
        swappedConsumeSlot = -1;
        consumeAction = ConsumeAction.NONE;
    }

    private boolean freeOneHotbarSlot(long now) {
        if (mc.player == null) return false;
        for (int hotbar = 0; hotbar < 9; hotbar++) {
            if (mc.player.getInventory().getStack(hotbar).isEmpty()) return false;
        }
        int emptyInventory = -1;
        for (int slot = 9; slot < 36; slot++) {
            if (mc.player.getInventory().getStack(slot).isEmpty()) {
                emptyInventory = slot;
                break;
            }
        }
        if (emptyInventory < 0) return false;
        for (int hotbar = 0; hotbar < 9; hotbar++) {
            if (hotbar != mc.player.getInventory().getSelectedSlot()) {
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, emptyInventory,
                        hotbar, SlotActionType.SWAP, mc.player);
                nextActionAt = now + 150L;
                return true;
            }
        }
        return false;
    }

    private boolean moveHeldItemToInventory(long now) {
        if (mc.player == null || mc.interactionManager == null || consumeAction != ConsumeAction.NONE
                || mc.player.isUsingItem()) return false;
        int hotbar = mc.player.getInventory().getSelectedSlot();
        ItemStack held = mc.player.getInventory().getStack(hotbar);
        if (held.isEmpty()) return false;
        for (int inventory = 9; inventory < 36; inventory++) {
            if (!mc.player.getInventory().getStack(inventory).isEmpty()) continue;
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, inventory,
                    hotbar, SlotActionType.SWAP, mc.player);
            nextActionAt = now + 150L;
            return true;
        }
        return false;
    }

    private void scanContainers() {
        containers.clear();
        if (insideDungeon(mc.player.getEntityPos())) {
            for (int chunkX = dungeonMinX() >> 4; chunkX <= dungeonMaxX() >> 4; chunkX++) {
                for (int chunkZ = dungeonMinZ() >> 4; chunkZ <= dungeonMaxZ() >> 4; chunkZ++) {
                    try {
                        if (!mc.world.isChunkLoaded(new BlockPos(chunkX << 4, -40, chunkZ << 4))) continue;
                        WorldChunk chunk = mc.world.getChunk(chunkX, chunkZ);
                        for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
                            if (isDungeonChestPosition(entry.getKey()) && !trialChests.contains(entry.getKey())
                                    && isChestState(chunk.getBlockState(entry.getKey()))) {
                                BlockPos chest = entry.getKey().toImmutable();
                                containers.add(chest);
                                knownDungeonChests.add(chest);
                            }
                        }
                        dungeonPatrol.recordScan(chunkX, chunkZ);
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        } else {
            ChunkPos origin = new ChunkPos(mc.player.getBlockPos());
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    try {
                        WorldChunk chunk = mc.world.getChunk(origin.x + x, origin.z + z);
                        for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
                            if (!trialChests.contains(entry.getKey()) && isChestState(chunk.getBlockState(entry.getKey()))) {
                                BlockPos chest = entry.getKey().toImmutable();
                                containers.add(chest);
                                knownDungeonChests.add(chest);
                            }
                        }
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        }
    }

    private void scanRespawnTimers(long now) {
        for (Entity entity : mc.world.getEntities()) {
            if (markTrialChest(entity, labelText(entity))) continue;
            String text = getEntityTimerText(entity);
            if (text.isEmpty()) continue;
            long duration = parseTimer(text);
            if (duration < 0L) continue;
            BlockPos chest = findChestBelow(entity.getBlockPos());
            if (chest != null) {
                if (duration == 0L) {
                    timerShown.remove(chest);
                    respawnAt.remove(chest);
                    visited.remove(chest);
                    ignoredUntil.remove(chest);
                    readyChests.add(chest);
                } else {
                    Long shown = timerShown.put(chest, duration);
                    if (shown != null && shown == duration && respawnAt.containsKey(chest)) continue;
                    long expiresAt = now + duration;
                    respawnAt.put(chest, expiresAt);
                    readyChests.remove(chest);
                    knownDungeonChests.add(chest);
                    WardenTimerCache.update(currentAnarchy(), chest, expiresAt);
                }
            }
        }
        Vec3d playerPos = mc.player.getEntityPos();
        for (BlockPos chest : containers) {
            if (isDungeonChestPosition(chest) && mc.world.isChunkLoaded(chest)
                    && playerPos.squaredDistanceTo(chest.toCenterPos()) <= 1_024.0D) {
                if (!visited.contains(chest) && !respawnAt.containsKey(chest)
                        && !hasCooldownEntity(chest)) {
                    readyChests.add(chest);
                }
            }
        }
    }

    private String labelText(Entity entity) {
        if (entity instanceof net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity display
                && display.getData() != null && display.getData().text() != null) {
            return display.getData().text().getString();
        }
        return getEntityTimerText(entity);
    }

    private boolean markTrialChest(Entity entity, String text) {
        if (text == null || text.isEmpty()) return false;
        String plain = TRIAL_FORMATTING.matcher(text).replaceAll("").toLowerCase(java.util.Locale.ROOT);
        if (!plain.contains(TRIAL_CHEST_LABEL)) return false;
        BlockPos origin = entity.getBlockPos();
        for (int dy = 0; dy <= 5; dy++) {
            BlockPos check = origin.down(dy);
            if (!isChestState(mc.world.getBlockState(check))) continue;
            BlockPos chest = check.toImmutable();
            if (trialChests.add(chest)) {
                readyChests.remove(chest);
                respawnAt.remove(chest);
                knownDungeonChests.remove(chest);
                containers.remove(chest);
            }
            return true;
        }
        return true;
    }

    private String getEntityTimerText(Entity entity) {
        if (entity == null) return "";
        Text customName = entity.getCustomName();
        if (customName != null && !customName.getString().isBlank()) {
            return customName.getString();
        }
        Text name = entity.getName();
        if (name != null && !name.getString().isBlank() && !(entity instanceof PlayerEntity)) {
            String str = name.getString();
            if (!str.equalsIgnoreCase("Armor Stand") && !str.equalsIgnoreCase("Стойка для брони")) {
                return str;
            }
        }
        return "";
    }

    private void syncSharedTimers(long now) {
        for (var it = respawnAt.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Long> entry = it.next();
            if (entry.getValue() <= now) {
                if (isDungeonChestPosition(entry.getKey())) {
                    visited.remove(entry.getKey());
                    ignoredUntil.remove(entry.getKey());
                    readyChests.add(entry.getKey());
                }
                it.remove();
            }
        }
        Map<BlockPos, Long> shared = WardenTimerCache.snapshot(currentAnarchy(), now);
        respawnAt.keySet().removeIf(pos -> !shared.containsKey(pos) && !readyChests.contains(pos));
        respawnAt.putAll(shared);
        shared.keySet().stream().filter(this::isDungeonChestPosition)
                .forEach(knownDungeonChests::add);
    }

    private BlockPos findChestBelow(BlockPos origin) {
        for (int dy = 0; dy <= 5; dy++) {
            BlockPos check = origin.down(dy);
            if (isDungeonContainer(check)) return check.toImmutable();
        }
        return null;
    }

    private boolean hasCooldownEntity(BlockPos pos) {
        if (mc.world == null) return false;
        Box box = new Box(pos).expand(2.5, 5.0, 2.5);
        for (Entity entity : mc.world.getOtherEntities(mc.player, box)) {
            BlockPos timerPos = entity.getBlockPos();
            if (timerPos.getX() != pos.getX() || timerPos.getZ() != pos.getZ()
                    || timerPos.getY() < pos.getY() || timerPos.getY() > pos.getY() + 5) continue;
            String text = getEntityTimerText(entity);
            if (!text.isEmpty() && parseTimer(text) >= 0L) return true;
        }
        return false;
    }

    private long parseTimer(String text) {
        if (text == null || text.isBlank()) return -1L;
        String clean = text.replaceAll("§.", "").toLowerCase(Locale.ROOT);
        Matcher matcher = CLOCK.matcher(clean);
        if (matcher.find()) {
            String[] parts = matcher.group(1).split(":");
            try {
                if (parts.length == 3) {
                    return (Integer.parseInt(parts[0]) * 3600L + Integer.parseInt(parts[1]) * 60L + Integer.parseInt(parts[2])) * 1000L;
                }
                if (parts.length == 2) {
                    return (Integer.parseInt(parts[0]) * 60L + Integer.parseInt(parts[1])) * 1000L;
                }
            } catch (NumberFormatException ignored) {}
        }
        matcher = MINUTES.matcher(clean);
        if (matcher.find()) {
            try {
                long mins = Long.parseLong(matcher.group(1));
                long secs = matcher.group(2) != null ? Long.parseLong(matcher.group(2)) : 0L;
                return (mins * 60L + secs) * 1000L;
            } catch (NumberFormatException ignored) {}
        }
        matcher = SECONDS.matcher(clean);
        if (matcher.find()) {
            try {
                return Long.parseLong(matcher.group(1)) * 1000L;
            } catch (NumberFormatException ignored) {}
        }
        return -1L;
    }

    private boolean isLoot(ItemStack stack) {
        return stack != null && !stack.isEmpty() && !isJunk(stack);
    }

    private boolean isJunk(ItemStack stack) {
        if (lootPriority.isSelected("Низкий")) return false;
        return isHighPriorityJunk(stack) || lootPriority.isSelected("Высокий") && isLowPriorityJunk(stack);
    }

    private boolean isHighPriorityJunk(ItemStack stack) {
        Item item = stack.getItem();
        return stack.isIn(ItemTags.SHOVELS) || stack.isIn(ItemTags.AXES) || item instanceof BannerItem
                || item instanceof SmithingTemplateItem && item != Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE
                || item == Items.BLAZE_ROD || item == Items.ENCHANTED_BOOK || item == Items.TRIDENT
                || item == Items.NAME_TAG || item == Items.SCULK || item == Items.SCULK_SENSOR
                || item == Items.ENDER_CHEST || item == Items.REINFORCED_DEEPSLATE || item == Items.PUFFERFISH
                || item == Items.HONEY_BOTTLE || item == Items.FERMENTED_SPIDER_EYE || item == Items.ANVIL
                || item == Items.COOKED_PORKCHOP || item == Items.HEART_OF_THE_SEA || item == Items.NAUTILUS_SHELL
                || item == Items.DISC_FRAGMENT_5 || stack.contains(DataComponentTypes.JUKEBOX_PLAYABLE) || isPotionPopper(stack);
    }

    private boolean isPotionPopper(ItemStack stack) {
        var data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.copyNbt().getCompound("PublicBukkitValues")
                .flatMap(values -> values.getString("minecraft:ftid")).filter("potion-popper"::equals).isPresent();
    }

    private boolean isLowPriorityJunk(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof ArrowItem || stack.isIn(ItemTags.PICKAXES) || stack.isIn(ItemTags.AXES)
                || item == Items.CHORUS_FRUIT
                || item == Items.BOOKSHELF || item == Items.COOKED_MUTTON || item == Items.SKELETON_SPAWN_EGG
                || item == Items.CREEPER_SPAWN_EGG || item == Items.ZOMBIE_SPAWN_EGG || item == Items.VINDICATOR_SPAWN_EGG
                || item == Items.PIGLIN_SPAWN_EGG || item == Items.FIRE_CHARGE || item == Items.LEATHER
                || item == Items.SHULKER_SHELL || item == Items.EXPERIENCE_BOTTLE || item == Items.WITHER_ROSE
                || item == Items.EMERALD || item == Items.SUGAR
                || item == Items.GHAST_TEAR || item == Items.DRAGON_BREATH || item == Items.VEX_SPAWN_EGG
                || item == Items.ENDERMITE_SPAWN_EGG || item == Items.CAT_SPAWN_EGG || item == Items.ENCHANTING_TABLE
                || item == Items.DIAMOND_HELMET || item == Items.DIAMOND_CHESTPLATE
                || item == Items.DIAMOND_LEGGINGS || item == Items.DIAMOND_BOOTS;
    }

    private boolean takeFromStorage(GenericContainerScreenHandler handler,
                                    Predicate<ItemStack> predicate, int amount) {
        Slot source = handler.slots.stream()
                .filter(slot -> !(slot.inventory instanceof PlayerInventory))
                .filter(Slot::hasStack)
                .filter(slot -> predicate.test(slot.getStack()))
                .findFirst().orElse(null);
        Slot destination = handler.slots.stream()
                .filter(slot -> slot.inventory instanceof PlayerInventory)
                .filter(slot -> slot.getIndex() >= 0 && slot.getIndex() < 36)
                .filter(slot -> !slot.hasStack()
                        || ItemStack.areItemsAndComponentsEqual(slot.getStack(), source == null ? ItemStack.EMPTY : source.getStack())
                        && slot.getStack().getCount() < slot.getStack().getMaxCount())
                .findFirst().orElse(null);
        if (source == null || destination == null) return false;
        if (containerPurpose == ContainerPurpose.RESTOCK && target != null) {
            supplyChest = target.toImmutable();
            rememberChest(supplyMemory(), supplyChest);
        }
        if (amount >= source.getStack().getCount() || !source.getStack().isStackable()) {
            clickQuickMove(handler, source.id);
            return true;
        }
        startTransfer(source, destination, Math.min(amount, source.getStack().getCount()));
        return true;
    }

    private void prepareSupplySearch(String key) {
        if (key.equals(supplySearchKey)) return;
        supplySearchKey = key;
        rejectedStorageChests.clear();
    }

    private String nextMissingSupplyKey() {
        if (usesInvisibility() && countInventory(this::isInvisibilityPotion) < 1) return "invisibility";
        if (useSpeed.isValue() && countInventory(this::isSpeedPotion) < 1) return "speed";
        if (countInventory(this::isFoodSupply) < FOOD_SUPPLY_TARGET) return "food";
        return "";
    }

    private void startTransfer(Slot source, Slot destination, int amount) {
        if (amount <= 0 || source == null || destination == null
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty()) return;
        pendingTransfer = new PendingTransfer(mc.player.currentScreenHandler.syncId,
                source.id, destination.id, amount);
    }

    private void tickPendingTransfer(long now) {
        PendingTransfer transfer = pendingTransfer;
        if (transfer == null || mc.player.currentScreenHandler.syncId != transfer.syncId) {
            recoverPendingTransfer();
            return;
        }
        switch (transfer.stage) {
            case PICKUP -> {
                if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                    transfer.stage = TransferStage.PLACE;
                    transfer.lastClickAt = 0L;
                    return;
                }
                if (now - transfer.lastClickAt >= 120L) {
                    mc.interactionManager.clickSlot(transfer.syncId, transfer.sourceSlot,
                            0, SlotActionType.PICKUP, mc.player);
                    transfer.lastClickAt = now;
                }
            }
            case PLACE -> {
                if (mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                    if (transfer.remaining <= 0) transfer.stage = TransferStage.RETURN;
                    return;
                }
                if (transfer.remaining > 0 && now - transfer.lastClickAt >= 120L) {
                    mc.interactionManager.clickSlot(transfer.syncId, transfer.destinationSlot,
                            1, SlotActionType.PICKUP, mc.player);
                    transfer.remaining--;
                    transfer.lastClickAt = now;
                }
                if (transfer.remaining <= 0) transfer.stage = TransferStage.RETURN;
            }
            case RETURN -> {
                if (mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                    pendingTransfer = null;
                    nextActionAt = now + 300L;
                    return;
                }
                if (now - transfer.lastClickAt >= 120L) {
                    mc.interactionManager.clickSlot(transfer.syncId, transfer.sourceSlot,
                            0, SlotActionType.PICKUP, mc.player);
                    transfer.lastClickAt = now;
                }
            }
        }
        nextActionAt = now + 120L;
    }

    private void recoverPendingTransfer() {
        if (pendingTransfer == null || mc.player == null || mc.interactionManager == null) return;
        if (mc.player.currentScreenHandler.syncId == pendingTransfer.syncId
                && !mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
            mc.interactionManager.clickSlot(pendingTransfer.syncId, pendingTransfer.sourceSlot,
                    0, SlotActionType.PICKUP, mc.player);
        }
        pendingTransfer = null;
    }

    private void settleUnexpectedCursor(GenericContainerScreenHandler handler, long now) {
        ItemStack cursor = mc.player.currentScreenHandler.getCursorStack();
        Slot destination = handler.slots.stream()
                .filter(slot -> !(slot.inventory instanceof PlayerInventory))
                .filter(slot -> !slot.hasStack()
                        || ItemStack.areItemsAndComponentsEqual(slot.getStack(), cursor)
                        && slot.getStack().getCount() < slot.getStack().getMaxCount())
                .findFirst()
                .orElseGet(() -> handler.slots.stream()
                        .filter(slot -> slot.inventory instanceof PlayerInventory)
                        .filter(slot -> slot.getIndex() >= 0 && slot.getIndex() < 36)
                        .filter(slot -> !slot.hasStack()
                                || ItemStack.areItemsAndComponentsEqual(slot.getStack(), cursor)
                                && slot.getStack().getCount() < slot.getStack().getMaxCount())
                        .findFirst().orElse(null));
        if (destination != null) {
            mc.interactionManager.clickSlot(handler.syncId, destination.id,
                    0, SlotActionType.PICKUP, mc.player);
        }
        nextActionAt = now + 70L;
    }

    private boolean canUseConsumablesHere() {
        if (mc.player == null) return false;
        if (phase == Phase.DEPOSIT || phase == Phase.RESTOCK) return false;
        if (containerPurpose == ContainerPurpose.RESTOCK || containerPurpose == ContainerPurpose.DEPOSIT) return false;
        int currentAnarchy = currentAnarchy();
        if (currentAnarchy > 0) return currentAnarchy != baseAnarchyNumber();
        return baseAnarchyNumber() <= 0 || insideDungeon(mc.player.getEntityPos());
    }

    private boolean needsOperationalRestock() {
        boolean missingInvis = needsInvisibilityBuff() && countInventory(this::isInvisibilityPotion) < 1;
        boolean missingFood = mc.player.getHungerManager().getFoodLevel() <= 18
                && countInventory(this::isFoodSupply) < 1;
        boolean missingSpeed = needsSpeedBuff() && countInventory(this::isSpeedPotion) < 1;
        return missingInvis || missingFood || missingSpeed;
    }

    private boolean needsRestock() {
        boolean missingInvis = usesInvisibility() && countInventory(this::isInvisibilityPotion) < 1;
        boolean missingFood = countInventory(this::isFoodSupply) < FOOD_SUPPLY_TARGET;
        boolean missingSpeed = useSpeed.isValue() && countInventory(this::isSpeedPotion) < 1;
        return missingInvis || missingFood || missingSpeed;
    }

    private boolean needsInvisibilityBuff() {
        return usesInvisibility() && !mc.player.isGlowing() && !mc.player.hasStatusEffect(StatusEffects.INVISIBILITY);
    }

    private boolean needsSpeedBuff() {
        return useSpeed.isValue() && !mc.player.hasStatusEffect(StatusEffects.SPEED);
    }

    private boolean lootChestReadyWithin(long delay, long now) {
        if (onStorageAnarchy() || !insideDungeon(mc.player.getEntityPos())) return false;
        return respawnAt.entrySet().stream()
                .filter(entry -> isDungeonChestPosition(entry.getKey()))
                .filter(entry -> !visited.contains(entry.getKey()))
                .filter(entry -> ignoredUntil.getOrDefault(entry.getKey(), 0L) <= now)
                .anyMatch(entry -> entry.getValue() - now <= delay);
    }

    private int countInventory(Predicate<ItemStack> predicate) {
        int count = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (!stack.isEmpty() && predicate.test(stack)) count += stack.getCount();
        }
        return count;
    }

    private boolean isInvisibilityPotion(ItemStack stack) { return potionHas(stack, StatusEffects.INVISIBILITY, "инвиз", "invis"); }
    private boolean isSpeedPotion(ItemStack stack) { return potionHas(stack, StatusEffects.SPEED, "скорост", "speed", "swift"); }
    private boolean potionHas(ItemStack stack, net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> effect, String... names) {
        if (stack.isEmpty() || (!stack.isOf(Items.POTION) && !stack.isOf(Items.SPLASH_POTION) && !stack.isOf(Items.LINGERING_POTION))) return false;
        if (containsAny(normalize(stack.getName().getString()), names)) return true;
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return false;
        for (StatusEffectInstance instance : contents.getEffects()) if (instance.getEffectType().equals(effect)) return true;
        return false;
    }

    private boolean isFoodSupply(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.isOf(Items.GOLDEN_CARROT);
    }

    private boolean dangerNearby() {
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player != mc.player && !player.isDead() && mc.player.isGlowing()
                    && player.distanceTo(mc.player) <= 32.0F) return true;
        }
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof WardenEntity warden) || warden.distanceTo(mc.player) > 30.0F) continue;
            Vec3d toPlayer = mc.player.getEntityPos().subtract(warden.getEntityPos());
            double targetYaw = Math.toDegrees(Math.atan2(toPlayer.z, toPlayer.x)) - 90.0D;
            if (Math.abs(MathHelper.wrapDegrees((float) (warden.getBodyYaw() - targetYaw))) > 10.0F) continue;
            if (warden.distanceTo(mc.player) < 4.0F || warden.getVelocity().dotProduct(toPlayer.normalize()) > 0.01D) return true;
        }
        return false;
    }

    private BlockPos safeRetreatPoint() {
        BlockPos best = mc.player.getBlockPos();
        double bestScore = -1.0D;
        for (int angle = 0; angle < 360; angle += 30) {
            int x = (int) Math.floor(mc.player.getX() + Math.cos(Math.toRadians(angle)) * 25.0D);
            int z = (int) Math.floor(mc.player.getZ() + Math.sin(Math.toRadians(angle)) * 25.0D);
            if (insideDungeon(mc.player.getEntityPos())) {
                x = MathHelper.clamp(x, dungeonMinX() + 10, dungeonMaxX() - 10);
                z = MathHelper.clamp(z, dungeonMinZ() + 10, dungeonMaxZ() - 10);
            }
            double score = Double.MAX_VALUE;
            for (Entity entity : mc.world.getEntities()) {
                if (entity != mc.player && (entity instanceof PlayerEntity || entity instanceof WardenEntity)) {
                    score = Math.min(score, Math.hypot(entity.getX() - x, entity.getZ() - z));
                }
            }
            if (score > bestScore) {
                BlockPos candidate = new BlockPos(x, mc.player.getBlockY(), z);
                if (ServerUtil.isSpookyTime() && !WardenSafeNavigator.canStand(candidate)) continue;
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    private BlockPos nearestStorageChest(Predicate<BlockPos> predicate) {
        return containers.stream()
                .filter(this::isStorageContainer)
                .filter(pos -> !rejectedStorageChests.contains(pos))
                .filter(predicate)
                .min(Comparator.comparingDouble(pos -> mc.player.squaredDistanceTo(pos.toCenterPos())))
                .orElse(null);
    }

    private void rejectStorageChest(BlockPos pos) {
        if (pos == null) return;
        rejectedStorageChests.add(pos.toImmutable());
        for (Direction direction : Direction.Type.HORIZONTAL) {
            BlockPos neighbor = pos.offset(direction);
            if (sameStorageContainer(pos, neighbor)) rejectedStorageChests.add(neighbor.toImmutable());
        }
    }

    private boolean sameStorageContainer(BlockPos first, BlockPos second) {
        if (first == null || second == null || mc.world == null) return false;
        if (first.equals(second)) return true;
        BlockState state = mc.world.getBlockState(first);
        if (!(state.getBlock() instanceof ChestBlock) || state.get(ChestBlock.CHEST_TYPE) == ChestType.SINGLE) return false;
        return first.offset(ChestBlock.getFacing(state)).equals(second);
    }

    private void scanContainersAndStorage() {
        if (mc.world == null || mc.player == null) return;
        BlockPos playerPos = mc.player.getBlockPos();
        ChunkPos origin = new ChunkPos(playerPos);
        for (int cx = -3; cx <= 3; cx++) {
            for (int cz = -3; cz <= 3; cz++) {
                try {
                    WorldChunk chunk = mc.world.getChunk(origin.x + cx, origin.z + cz);
                    if (chunk == null) continue;
                    for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
                        BlockPos pos = entry.getKey();
                        if (Math.abs(pos.getX() - playerPos.getX()) <= 32
                                && Math.abs(pos.getY() - playerPos.getY()) <= 16
                                && Math.abs(pos.getZ() - playerPos.getZ()) <= 32
                                && isStorageContainer(pos) && !containers.contains(pos)) {
                            containers.add(pos.toImmutable());
                        }
                    }
                } catch (RuntimeException ignored) {
                }
            }
        }
    }

    private boolean validTargetForPhase() {
        if (target == null) return false;
        if (phase == Phase.RETREATING) return true;
        if (containerPurpose == ContainerPurpose.LOOT) {
            return isDungeonContainer(target);
        }
        return isStorageContainer(target);
    }

    private boolean isDungeonContainer(BlockPos pos) {
        return isDungeonChestPosition(pos) && mc.world != null && !trialChests.contains(pos)
                && isChestState(mc.world.getBlockState(pos));
    }

    private boolean isDungeonChestPosition(BlockPos pos) {
        return pos != null && mc.world != null
                && "minecraft:overworld".equals(mc.world.getRegistryKey().getValue().toString())
                && pos.getX() >= dungeonMinX() && pos.getX() <= dungeonMaxX()
                && pos.getY() >= dungeonMinY() && pos.getY() <= dungeonMaxY()
                && pos.getZ() >= dungeonMinZ() && pos.getZ() <= dungeonMaxZ();
    }

    private boolean isChestState(BlockState state) {
        return isLootContainer(state);
    }

    protected boolean isLootContainer(BlockState state) {
        return state.isOf(Blocks.CHEST) || state.isOf(Blocks.TRAPPED_CHEST);
    }

    protected int dungeonMinX() {
        return DUNGEON_MIN_X;
    }

    protected int dungeonMaxX() {
        return DUNGEON_MAX_X;
    }

    protected int dungeonMinY() {
        return DUNGEON_MIN_Y;
    }

    protected int dungeonMaxY() {
        return DUNGEON_MAX_Y;
    }

    protected int dungeonMinZ() {
        return DUNGEON_MIN_Z;
    }

    protected int dungeonMaxZ() {
        return DUNGEON_MAX_Z;
    }

    protected String commandLabel() {
        return "warden";
    }

    protected boolean usesInvisibility() {
        return true;
    }

    protected boolean handleExtraLoot(long now) {
        return false;
    }

    protected boolean prefersExtraLoot(BlockPos chest, long remaining, long now) {
        return true;
    }

    protected boolean continuesLootDuringPvpCooldown() {
        return false;
    }

    protected void pauseExtraLoot() {
    }

    private boolean isStorageContainer(BlockPos pos) {
        if (pos == null || mc.world == null) return false;
        BlockEntity entity = mc.world.getBlockEntity(pos);
        return entity instanceof ChestBlockEntity
                || entity instanceof BarrelBlockEntity
                || entity instanceof ShulkerBoxBlockEntity;
    }

    private boolean hasHopperBelow(BlockPos pos) {
        if (pos == null) return false;
        if (mc.world.getBlockEntity(pos.down()) instanceof HopperBlockEntity) return true;
        for (Direction direction : Direction.Type.HORIZONTAL) {
            BlockPos neighbor = pos.offset(direction);
            if (mc.world.getBlockEntity(neighbor) instanceof ChestBlockEntity
                    && mc.world.getBlockEntity(neighbor.down()) instanceof HopperBlockEntity) return true;
        }
        return false;
    }

    protected boolean insideDungeon(Vec3d pos) {
        return mc.world != null && "minecraft:overworld".equals(mc.world.getRegistryKey().getValue().toString())
                && pos.x >= dungeonMinX() && pos.x <= dungeonMaxX()
                && pos.z >= dungeonMinZ() && pos.z <= dungeonMaxZ();
    }

    private boolean nearDungeonArea() {
        if (mc.player == null || mc.world == null) return false;
        if (!"minecraft:overworld".equals(mc.world.getRegistryKey().getValue().toString())) return false;
        double dx = mc.player.getX() - (dungeonMinX() + dungeonMaxX()) * 0.5D;
        double dz = mc.player.getZ() - (dungeonMinZ() + dungeonMaxZ()) * 0.5D;
        return dx * dx + dz * dz <= 100.0D * 100.0D;
    }

    protected Vec3d visiblePoint(BlockPos pos) {
        return visiblePoint(mc.player.getEyePos(), pos);
    }

    protected Vec3d visiblePoint(Vec3d eye, BlockPos pos) {
        Vec3d center = pos.toCenterPos();
        Vec3d best = null;
        double bestSquared = Double.MAX_VALUE;
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    Vec3d point = center.add(x * 0.4D, y * 0.4D, z * 0.4D);
                    double squared = point.squaredDistanceTo(center);
                    if (squared >= bestSquared) continue;
                    BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, point,
                            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
                    if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
                        best = point;
                        bestSquared = squared;
                    }
                }
            }
        }
        return best;
    }

    protected BlockHitResult aimedHit(BlockPos pos, double reach) {
        Angle angle = RotationController.INSTANCE.getServerAngle();
        Vec3d eye = mc.player.getEyePos();
        BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, eye.add(angle.toVector().multiply(reach)),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) ? hit : null;
    }

    protected void lookSilently(Vec3d point) {
        if (point == null || mc.player == null) return;
        Angle targetAngle = AngleUtil.calculateAngle(point).adjustSensitivity();
        requestLook(targetAngle);
    }

    private void requestLook(Angle angle) {
        if (!RotationController.INSTANCE.hasActiveRotation()) {
            RotationController.INSTANCE.setRotation(RotationController.INSTANCE.getServerAngle());
        }
        RotationController.INSTANCE.rotateTo(LOOK_ROTATION.createRotationPlan(angle, angle.toVector(), null, 1),
                2, TaskPriority.HIGH_IMPORTANCE_2, this);
    }

    protected void stopWalking() {
        movementGoal = null;
        nextPathAt = 0L;
        if (baritone != null) {
            cancelBaritonePathing();
        }
        if (mc.options != null) {
            mc.options.forwardKey.setPressed(false);
            mc.options.backKey.setPressed(false);
            mc.options.leftKey.setPressed(false);
            mc.options.rightKey.setPressed(false);
            mc.options.sprintKey.setPressed(false);
            mc.options.jumpKey.setPressed(false);
        }
        if (mc.player != null) {
            mc.player.setSprinting(false);
        }
        walking = false;
    }

    private void selectSafeHotbarSlot() {
        ItemStack held = mc.player.getMainHandStack();
        if (!held.isOf(Items.TRIPWIRE_HOOK) && !held.getName().getString().contains("★")) return;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isEmpty() || !stack.isOf(Items.TRIPWIRE_HOOK) && !stack.getName().getString().contains("★")) {
                mc.player.getInventory().setSelectedSlot(slot);
                return;
            }
        }
    }

    private boolean shouldDeposit() {
        if (!hasDepositExtras()) return false;
        if (wantsDeposit()) return true;
        int occupiedSlots = 0;
        for (int i = 0; i < 36; i++) {
            if (!mc.player.getInventory().getStack(i).isEmpty()) occupiedSlots++;
        }
        return occupiedSlots > WardenLootPolicy.depositThreshold(lootPriority.getSelected(), ServerUtil.isPvp());
    }

    private boolean hasDepositExtras() {
        return countDepositExtras() > 0;
    }

    protected boolean wantsDeposit() {
        return false;
    }

    protected final int countDepositExtras() {
        return countDepositExtras(false);
    }

    protected final int countDepositItems() {
        return countDepositExtras(true);
    }

    private int countDepositExtras(boolean countItems) {
        if (mc.player == null) return 0;
        boolean keptInvisibility = false;
        boolean keptFood = false;
        int extras = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            if (useSpeed.isValue() && isSpeedPotion(stack)) continue;
            if (!keptInvisibility && isInvisibilityPotion(stack)) keptInvisibility = true;
            else if (!keptFood && isFoodSupply(stack)) keptFood = true;
            else extras += countItems ? stack.getCount() : 1;
        }
        return extras;
    }

    private boolean isExpectedContainer() {
        if (containerPurpose != ContainerPurpose.LOOT) return true;
        return (target != null && isDungeonContainer(target)) || insideDungeon(mc.player.getEntityPos());
    }

    private void clickQuickMove(GenericContainerScreenHandler handler, int slot) {
        mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
    }

    private long remainingRespawn(BlockPos pos) { return respawnAt.getOrDefault(pos, 0L) - System.currentTimeMillis(); }
    private String normalize(String text) { return text == null ? "" : text.replaceAll("§.", "").toLowerCase(Locale.ROOT).trim(); }
    private boolean containsAny(String text, String... parts) { for (String part : parts) if (text.contains(part)) return true; return false; }
    private String digits(String text) { return text == null ? "" : text.replaceAll("\\D", ""); }

    private String nextFarmAnarchy() {
        String raw = farmAnarchies.getText();
        if (raw == null) raw = "";
        String[] values = raw.split(",");
        List<String> valid = new ArrayList<>();
        for (String v : values) {
            int anarchy = parseAnarchy(v);
            if (anarchy > 0 && anarchy != baseAnarchyNumber() && !isForeignStorageAnarchy(anarchy)) valid.add(String.valueOf(anarchy));
        }
        if (valid.isEmpty()) return "";
        return valid.get(Math.floorMod(farmIndex++, valid.size()));
    }

    private void beginFarmTravel(long now) {
        if (farmTravelActive) return;
        String value = activeFarmAnarchy > 0 && getAnarchies().contains(activeFarmAnarchy)
                && activeFarmAnarchy != baseAnarchyNumber() && !isForeignStorageAnarchy(activeFarmAnarchy) ? String.valueOf(activeFarmAnarchy) : nextFarmAnarchy();
        if (value.isEmpty()) {
            if (now >= nextServerActionAt) {
                mc.inGameHud.getChatHud().addMessage(Text.literal(noFarmMessage()));
                nextServerActionAt = now + 5_000L;
            }
            return;
        }
        try {
            pendingFarmAnarchy = Integer.parseInt(value);
            activeFarmAnarchy = pendingFarmAnarchy;
        } catch (NumberFormatException ignored) {
            pendingFarmAnarchy = 0;
            return;
        }
        farmHomeSent = false;
        farmTravelActive = true;
        farmSwitchIssuedAt = now;
        initialInvisDone = mc.player != null && mc.player.hasStatusEffect(StatusEffects.INVISIBILITY);
        int currentAnarchy = currentAnarchy();
        if (currentAnarchy <= 0) {
            if (ServerUtil.isSpookyTime()) {
                sendCommand("an" + pendingFarmAnarchy);
                nextServerActionAt = now + 5_000L;
            } else {
                nextServerActionAt = now + 1_000L;
            }
            return;
        }
        if (currentAnarchy != pendingFarmAnarchy) {
            sendCommand("an" + pendingFarmAnarchy);
            nextServerActionAt = now + 12_000L;
        } else if (nearDungeonArea()) {
            farmHomeSent = true;
            requireFarmCenter();
        } else {
            if (countInventory(this::isInvisibilityPotion) > 0
                    && (mc.player == null || !mc.player.hasStatusEffect(StatusEffects.INVISIBILITY))) {
                return;
            }
            sendCommand("home");
            farmHomeSent = true;
            requireFarmCenter();
            nextServerActionAt = now + HOME_RETRY_INTERVAL;
        }
    }

    private void handleFarmTravel(long now) {
        if (farmHomeSent) {
            if (!insideDungeon(mc.player.getEntityPos()) && !nearDungeonArea() && now >= nextServerActionAt) {
                if (countInventory(this::isInvisibilityPotion) > 0
                        && (mc.player == null || !mc.player.hasStatusEffect(StatusEffects.INVISIBILITY))) {
                    return;
                }
                sendCommand("home");
                requireFarmCenter();
                nextServerActionAt = now + HOME_RETRY_INTERVAL;
            }
            return;
        }
        if (pendingFarmAnarchy <= 0) {
            beginFarmTravel(now);
            return;
        }
        int currentAnarchy = currentAnarchy();
        if (currentAnarchy <= 0) {
            if (now >= nextServerActionAt) {
                if (ServerUtil.isSpookyTime()) {
                    sendCommand("an" + pendingFarmAnarchy);
                    farmSwitchIssuedAt = now;
                    nextServerActionAt = now + 5_000L;
                } else {
                    nextServerActionAt = now + 1_000L;
                }
            }
            return;
        }
        if (currentAnarchy != pendingFarmAnarchy) {
            if (now >= nextServerActionAt) {
                sendCommand("an" + pendingFarmAnarchy);
                farmSwitchIssuedAt = now;
                nextServerActionAt = now + 12_000L;
            }
            return;
        }
        if (!farmHomeSent && (farmSwitchIssuedAt == 0L || now - farmSwitchIssuedAt >= 1_700L)) {
            if (countInventory(this::isInvisibilityPotion) > 0
                    && (mc.player == null || !mc.player.hasStatusEffect(StatusEffects.INVISIBILITY))) {
                return;
            }
            farmHomeSent = true;
            if (!nearDungeonArea()) {
                sendCommand("home");
                requireFarmCenter();
                nextServerActionAt = now + HOME_RETRY_INTERVAL;
            } else {
                requireFarmCenter();
            }
        }
    }

    private void sendCommand(String command) {
        String clean = command == null ? "" : command.trim();
        if (clean.equalsIgnoreCase("home") && (currentAnarchy() == baseAnarchyNumber()
                || containerPurpose != ContainerPurpose.LOOT || currentAnarchy() != pendingFarmAnarchy)) return;
        if (clean.isEmpty()) return;
        Matcher switchMatcher = SWITCH_COMMAND.matcher(clean);
        if (switchMatcher.matches()) {
            int requested = Integer.parseInt(switchMatcher.group(1));
            if (requested != switchTarget || !switchMoved) switchMoved = false;
            switchTarget = requested;
            switchIssuedAt = System.currentTimeMillis();
            bootstrapSwitch = false;
        }
        mc.player.networkHandler.sendChatCommand(clean);
    }

    private void trackAnarchy(long now) {
        boolean switching = switchTarget > 0 && now - switchIssuedAt < SWITCH_WINDOW;
        if (mc.world != trackedWorld) {
            trackedWorld = mc.world;
            knownAnarchy = switching ? switchTarget : -1;
            if (switching) {
                switchMoved = true;
                unmovedBootstraps = 0;
            }
        }
        if (switchTarget > 0 && !switching) {
            if (!switchMoved && bootstrapSwitch && ++unmovedBootstraps >= 2) {
                knownAnarchy = switchTarget;
                unmovedBootstraps = 0;
            }
            switchTarget = 0;
            switchMoved = false;
            bootstrapSwitch = false;
        }
    }

    @EventHandler
    public void onAnarchyMessage(PacketEvent event) {
        if (switchTarget <= 0 || event.isSend() || !(event.getPacket() instanceof GameMessageS2CPacket packet)) return;
        String text = packet.content().getString().toLowerCase(Locale.ROOT);
        if (text.contains("уже") && (text.contains("подключ") || text.contains("находит") || text.contains("на этой"))) {
            knownAnarchy = switchTarget;
            switchMoved = true;
        } else if (text.contains("команды не существует") && System.currentTimeMillis() - switchIssuedAt < 3_000L) {
            mc.execute(() -> {
                if (mc.inGameHud != null) mc.inGameHud.getChatHud().addMessage(Text.literal("[" + getName()
                        + "] Сервер не принял /an" + switchTarget + " — переход на анку не сработал"));
            });
        }
    }

    private int spookyAnarchy() {
        int current = knownAnarchy;
        if (mc.world == null) return current;
        var scoreboard = mc.world.getScoreboard();
        var objective = scoreboard.getObjectiveForSlot(net.minecraft.scoreboard.ScoreboardDisplaySlot.SIDEBAR);
        if (objective == null) return current;
        int fromTitle = parseSpookyAnarchy(objective.getDisplayName().getString());
        if (fromTitle > 0) return fromTitle;
        for (net.minecraft.scoreboard.ScoreboardEntry entry : scoreboard.getScoreboardEntries(objective)) {
            String line = net.minecraft.scoreboard.Team.decorateName(scoreboard.getScoreHolderTeam(entry.owner()), entry.name()).getString();
            int fromLine = parseSpookyAnarchy(line);
            if (fromLine > 0) return fromLine;
        }
        return current;
    }

    private int parseSpookyAnarchy(String text) {
        Matcher matcher = SPOOKY_ANARCHY.matcher(text.replaceAll("§.", ""));
        if (!matcher.find()) return -1;
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private boolean onStorageAnarchy() {
        int base = baseAnarchyNumber();
        if (base <= 0) return false;
        int current = currentAnarchy();
        return current <= 0 || current == base || isForeignStorageAnarchy(current);
    }

    private boolean isForeignStorageAnarchy(int anarchy) {
        return foreignStorageOwner(anarchy) != null;
    }

    private WardenFarmBase foreignStorageOwner(int anarchy) {
        if (anarchy <= 0) return null;
        for (WardenFarmBase module : new WardenFarmBase[]{WardenFarmBase.getInstance(), AutoMedka.getInstance()}) {
            if (module == null || module == this || module.getClass() == getClass()) continue;
            if (module.baseAnarchyNumber() == anarchy) return module;
        }
        return null;
    }

    private String noFarmMessage() {
        int base = baseAnarchyNumber();
        StringBuilder message = new StringBuilder("[" + getName() + "] Нет анархий для фарма.");
        if (base > 0) message.append(" ").append(base).append(" — база (склад), на ней не фармит.");
        for (String value : farmAnarchies.getText().split(",")) {
            WardenFarmBase owner = foreignStorageOwner(parseAnarchy(value));
            if (owner != null) {
                message.append(" ").append(value.trim()).append(" — база ").append(owner.getName())
                        .append(" (.").append(owner.commandLabel()).append(" base <анархия>).");
            }
        }
        return message.append(" Добавь ещё: .").append(commandLabel()).append(" add <анархия>").toString();
    }

    private int currentAnarchy() {
        return ServerUtil.isSpookyTime() ? spookyAnarchy() : ServerUtil.getAnarchy();
    }

    private void failTarget(long now, long ignoreFor) {
        nextChestSelectionAt = 0L;
        lootBlockedSince = 0L;
        if (target != null) ignoredUntil.put(target, now + ignoreFor);
        target = null;
        openAttempts = 0;
        stopWalking();
        cancelBaritonePathing();
        changePhase(Phase.SEARCHING, now);
    }

    private Phase phaseForPurpose() {
        return switch (containerPurpose) {
            case LOOT -> Phase.MOVING;
            case DEPOSIT -> Phase.DEPOSIT;
            case RESTOCK -> Phase.RESTOCK;
        };
    }

    private void changePhase(Phase next, long now) {
        phase = next;
        phaseSince = now;
        lastProgressAt = now;
        lastTargetDistance = target == null ? Double.MAX_VALUE : mc.player.getEntityPos().distanceTo(target.toCenterPos());
    }

    private void resetRuntime() {
        storageTrip.clear();
        activeFarmAnarchy = 0;
        depositBlockedSince = 0L;
        dungeonPatrols.clear();
        resetWorldNavigation();
        deathHomePending = false;
        deathHomeNotBefore = 0L;
        rejectedStorageChests.clear();
        supplyChest = null;
        lootChest = null;
        farmIndex = 0;
        nextServerActionAt = 0L;
        pendingTransfer = null;
        supplySearchKey = null;
        pendingFarmAnarchy = 0;
        farmHomeSent = false;
        farmTravelActive = false;
        farmCenterPending = false;
        farmCenterTarget = null;
        farmSwitchIssuedAt = 0L;
        forcedDepositAt = System.currentTimeMillis() + FORCED_DEPOSIT_INTERVAL;
        depositAfterPvp = false;
        initialInvisDone = false;
        RotationController.INSTANCE.release(this);
    }

    protected boolean autoAssignsBase() {
        return true;
    }

    protected TextSetting baseAnarchySetting() {
        return baseAnarchy;
    }

    protected TextSetting supplyMemory() {
        return learnedSupplyChests;
    }

    protected TextSetting lootMemory() {
        return learnedLootChests;
    }

    private int baseAnarchyNumber() {
        return parseAnarchy(baseAnarchySetting().getText());
    }

    private int parseAnarchy(String text) {
        if (text == null) return 0;
        try {
            int value = Integer.parseInt(text.trim());
            return value >= 1 && value <= 999 ? value : 0;
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private void loadAnarchySettings() {
        anarchies.clear();
        int base = baseAnarchyNumber();
        if (base > 0) anarchies.add(base);
        for (String value : farmAnarchies.getText().split(",")) {
            int anarchy = parseAnarchy(value);
            if (anarchy > 0 && !anarchies.contains(anarchy)) anarchies.add(anarchy);
        }
    }

    private boolean selectStorageAnarchy() {
        int current = currentAnarchy();
        if (current <= 0) return false;
        loadAnarchySettings();
        if (baseAnarchyNumber() <= 0 && autoAssignsBase()) {
            anarchies.remove(Integer.valueOf(current));
            anarchies.addFirst(current);
            syncAnarchySettings();
        }
        return true;
    }

    public static WardenFarmBase getInstance() {
        return Instance.get(AutoWarden.class);
    }

    public List<Integer> getAnarchies() {
        loadAnarchySettings();
        return List.copyOf(anarchies);
    }

    public boolean addAnarchy(int anarchy) {
        loadAnarchySettings();
        if (anarchy < 1 || anarchy > 999 || anarchies.contains(anarchy) || anarchies.size() >= 10) return false;
        anarchies.add(anarchy);
        syncAnarchySettings();
        return true;
    }

    public boolean setBaseAnarchy(int anarchy) {
        loadAnarchySettings();
        if (anarchy < 1 || anarchy > 999 || !anarchies.contains(anarchy) && anarchies.size() >= 10) return false;
        anarchies.remove(Integer.valueOf(anarchy));
        anarchies.addFirst(anarchy);
        syncAnarchySettings();
        return true;
    }

    public boolean removeAnarchy(int anarchy) {
        loadAnarchySettings();
        boolean removed = anarchies.remove(Integer.valueOf(anarchy));
        if (removed) syncAnarchySettings();
        return removed;
    }

    public void clearAnarchies() {
        anarchies.clear();
        syncAnarchySettings();
    }

    private void syncAnarchySettings() {
        baseAnarchySetting().setText(anarchies.isEmpty() ? "" : String.valueOf(anarchies.getFirst()));
        farmAnarchies.setText(anarchies.stream().skip(1).map(String::valueOf).collect(java.util.stream.Collectors.joining(",")));
    }

    private void resetWorldNavigation() {
        dungeonPatrol = dungeonPatrols.computeIfAbsent(currentAnarchy(), ignored ->
                new DungeonPatrol(dungeonMinX(), dungeonMaxX(), dungeonMinZ(), dungeonMaxZ()));
        containers.clear();
        recentWardenPositions.clear();
        preferredChest = movementGoal = null;
        nextChestSelectionAt = lootBlockedSince = 0L;
        knownDungeonChests.clear();
        trialChests.clear();
        readyChests.clear();
        respawnAt.clear();
        timerShown.clear();
        syncSharedTimers(System.currentTimeMillis());
        ignoredUntil.clear();
        visited.clear();
        target = null;
        phase = Phase.SEARCHING;
        containerPurpose = ContainerPurpose.LOOT;
        consumeAction = ConsumeAction.NONE;
        phaseSince = System.currentTimeMillis();
        nextActionAt = nextScanAt = nextPathAt = nextTimerScanAt = 0L;
        openAttempts = 0;
        originalHotbar = -1;
        walking = false;
        waitPatrolIndex = 0;
        patrolTarget = null;
        patrolSector = null;
        lastPatrolTickAt = 0L;
        patrolStuckMillis = patrolLegMillis = 0L;
        patrolDistance = Double.MAX_VALUE;
    }

    public String getPatrolStatus() {
        if (dungeonPatrol == null) return "Патруль ещё не запускался.";
        return "Анархия " + currentAnarchy() + ", склад " + baseAnarchyNumber()
                + (storageTrip.active() ? ", переход на " + storageTrip.destination() : "")
                + ": пройдено участков " + dungeonPatrol.visitedCount() + "/" + dungeonPatrol.total()
                + ", просканировано чанков за круг " + dungeonPatrol.scannedCount() + "/" + dungeonPatrol.total()
                + ", отложено до повторной попытки " + dungeonPatrol.deferredCount(System.currentTimeMillis())
                + ", полных кругов " + dungeonPatrol.completedPasses() + ".";
    }

    public Phase getCurrentPhase() { return phase; }
    public BlockPos getTargetChestPos() { return target; }

    public enum Phase { SEARCHING, MOVING, OPENING, WAITING_GUI, RETREATING, DEPOSIT, RESTOCK }
    private enum ContainerPurpose { LOOT, DEPOSIT, RESTOCK }
    private enum ConsumeAction { NONE, INVISIBILITY, FOOD, SPEED }
    private enum TransferStage { PICKUP, PLACE, RETURN }

    private static final class PendingTransfer {
        private final int syncId;
        private final int sourceSlot;
        private final int destinationSlot;
        private int remaining;
        private TransferStage stage = TransferStage.PICKUP;
        private long lastClickAt;

        private PendingTransfer(int syncId, int sourceSlot, int destinationSlot, int remaining) {
            this.syncId = syncId;
            this.sourceSlot = sourceSlot;
            this.destinationSlot = destinationSlot;
            this.remaining = remaining;
        }
    }
}
