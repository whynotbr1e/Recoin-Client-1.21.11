package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.DecoratedPotBlock;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.DeathMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.other.BaritoneCompat;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.player.DeathScreenEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.draggables.Notifications;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public final class AutoEnd extends Module {
    private static final int MIN_ANARCHY = 101;
    private static final int MAX_ANARCHY = 905;
    private static final int SEARCH_RADIUS = 40;
    private static final int DUNGEON_FLOOR_TOLERANCE = 3;
    private static final int SAND_SEARCH_DEPTH = 18;
    private static final int ABOVE_POT_SEARCH_HEIGHT = 18;
    private static final int EMPTY_SCANS_BEFORE_RETURN = 8;
    private static final int MIN_LOOT_BEFORE_RETURN = 5;
    private static final int MIN_FOOD_SUPPLY = 2;
    private static final long ACTION_DELAY = 120L;
    private static final long SWITCH_DELAY = 2_000L;
    private static final long COMBAT_TIME = 30_000L;
    private static final long LOOT_WAIT = 2_500L;
    private static final int BUFF_REFRESH_TICKS = 10 * 20;
    private static final long CONSUME_TIMEOUT = 5_000L;
    private static final long HOME_RETRY_DELAY = 12_000L;
    private static final long POT_REACH_TIMEOUT = 8_000L;
    private static final long PATH_REISSUE_DELAY = 1_500L;
    private static final long DESCENT_TIMEOUT = 10_000L;

    private static AutoEnd instance;

    public final BooleanSetting takeSpeed = new BooleanSetting(
            "Брать скорость", "Брать одно зелье скорости перед походом в Энд"
    ).setValue(false);
    public final BooleanSetting reportKillers = new BooleanSetting(
            "Репортить обидчиков", "После смерти отправлять /report <ник> чит"
    ).setValue(false);
    private final BooleanSetting chatActions = new BooleanSetting(
            "Действия в чат", "Показывать этапы AutoEnd от имени RecoinDLC"
    ).setValue(true);
    private final ValueSetting dungeonRadius = new ValueSetting(
            "Радиус данжа", "За этой дистанцией AutoEnd возвращается к X=0, Z=0"
    ).setValue(96).range(32, 256);
    private final TextSetting baseAnarchy = new TextSetting(
            "Основная анархия", "Анархия с сундуком для расходников и добычи"
    ).setText("").setMax(3);
    private final TextSetting endAnarchy = new TextSetting(
            "Энд-анархия", "Анархия с кастомным миром Энда"
    ).setText("").setMax(3);
    private final TextSetting endWarp = new TextSetting(
            "Варп в Энде", "Название личного варпа в данже; AutoEnd использует /warp <название>"
    ).setText("").setMax(32);

    private final Set<BlockPos> exhaustedPots = new HashSet<>();
    private final Set<BlockPos> exhaustedSand = new HashSet<>();
    private final Set<BlockPos> rejectedStorageChests = new HashSet<>();
    private final List<ItemStack> departureInventory = new ArrayList<>();

    private Object baritone;
    private Phase phase = Phase.SWITCH_BASE;
    private BlockPos storageChest;
    private BlockPos supplyChest;
    private BlockPos lootChest;
    private BlockPos target;
    private BlockPos patrolTarget;
    private long nextActionAt;
    private long phaseStartedAt;
    private long combatUntil;
    private long nextScanAt;
    private long patrolExpiresAt;
    private int emptyScans;
    private int dungeonFloorY = Integer.MIN_VALUE;
    private int lootActionsThisRun;
    private int previousSelectedSlot = -1;
    private int swappedBrushSlot = -1;
    private boolean deathReported;
    private String supplySearchKey;
    private PendingTransfer pendingTransfer;
    private Phase resumeAfterBuffs = Phase.SEARCHING;
    private Phase resumeAfterOrigin = Phase.SEARCHING;
    private BuffConsumeAction consumeAction = BuffConsumeAction.NONE;
    private int originalBuffHotbar = -1;
    private int swappedBuffSlot = -1;
    private int consumeInitialDuration;
    private int consumeInitialStackCount;
    private int consumeInitialHunger;
    private long consumeStartedAt;
    private boolean homeRequired;
    private boolean homeCommandSent;
    private BlockPos homeCommandOrigin;
    private long homeCommandAt;
    private boolean homeTeleportConfirmed;
    private int descentStartY = Integer.MIN_VALUE;
    private long descentStartedAt;
    private BlockPos lastPathTarget;
    private int lastPathRadius = -1;
    private long lastPathIssuedAt;
    private Vec3d lastPathPlayerPos;
    private long lastPathProgressAt;
    private Boolean previousAllowBreak;
    private Boolean previousAllowPlace;
    private Boolean previousAllowInventory;
    private Boolean previousAllowSprint;

    public AutoEnd() {
        super("AutoEnd", "Auto End", ModuleCategory.MISC);
        instance = this;
        setup(takeSpeed, reportKillers, chatActions,
                dungeonRadius, baseAnarchy, endAnarchy, endWarp);
    }

    public static AutoEnd getInstance() {
        return instance;
    }

    public boolean configure(int base, int end) {
        if (!validAnarchy(base) || !validAnarchy(end) || base == end) return false;
        baseAnarchy.setText(Integer.toString(base));
        endAnarchy.setText(Integer.toString(end));
        return true;
    }

    public int addAnarchy(int value) {
        if (!validAnarchy(value)) return 0;
        if (!validAnarchy(getBaseAnarchy())) {
            baseAnarchy.setText(Integer.toString(value));
            return 1;
        }
        if (!validAnarchy(getEndAnarchy()) && value != getBaseAnarchy()) {
            endAnarchy.setText(Integer.toString(value));
            return 2;
        }
        return 0;
    }

    public int getBaseAnarchy() {
        return parseAnarchy(baseAnarchy.getText());
    }

    public int getEndAnarchy() {
        return parseAnarchy(endAnarchy.getText());
    }

    public String status() {
        return "база=" + displayAnarchy(getBaseAnarchy())
                + ", энд=" + displayAnarchy(getEndAnarchy())
                + ", варп=" + (getEndWarp().isEmpty() ? "не задан" : getEndWarp())
                + ", этап=" + phase.title;
    }

    @Override
    public void activate() {
        if (!validAnarchy(getBaseAnarchy()) || !validAnarchy(getEndAnarchy())) {
            notifyUser("§cСначала укажи анархии: .autoend add <база> <энд>");
            setState(false);
            return;
        }
        if (!validWarpName(getEndWarp())) {
            notifyUser("§cУкажи название варпа в настройке AutoEnd «Варп в Энде»");
            setState(false);
            return;
        }

        baritone = BaritoneCompat.getPrimaryBaritone();
        if (baritone == null) {
            notifyUser("§cAutoEnd требует установленный Baritone");
            setState(false);
            return;
        }
        previousAllowBreak = BaritoneCompat.getBooleanSetting("allowBreak");
        previousAllowPlace = BaritoneCompat.getBooleanSetting("allowPlace");
        previousAllowInventory = BaritoneCompat.getBooleanSetting("allowInventory");
        previousAllowSprint = BaritoneCompat.getBooleanSetting("allowSprint");
        BaritoneCompat.setBooleanSetting("allowBreak", false);
        BaritoneCompat.setBooleanSetting("allowPlace", false);
        BaritoneCompat.setBooleanSetting("allowInventory", false);
        BaritoneCompat.setBooleanSetting("allowSprint", true);
        exhaustedPots.clear();
        exhaustedSand.clear();
        departureInventory.clear();
        rejectedStorageChests.clear();
        storageChest = null;
        supplyChest = null;
        lootChest = null;
        supplySearchKey = null;
        pendingTransfer = null;
        consumeAction = BuffConsumeAction.NONE;
        originalBuffHotbar = -1;
        swappedBuffSlot = -1;
        homeRequired = false;
        homeCommandSent = false;
        homeCommandOrigin = null;
        homeCommandAt = 0L;
        homeTeleportConfirmed = false;
        descentStartY = Integer.MIN_VALUE;
        descentStartedAt = 0L;
        lastPathTarget = null;
        lastPathRadius = -1;
        lastPathIssuedAt = 0L;
        lastPathPlayerPos = null;
        lastPathProgressAt = 0L;
        resumeAfterBuffs = Phase.SEARCHING;
        resumeAfterOrigin = Phase.SEARCHING;
        target = null;
        patrolTarget = null;
        combatUntil = 0L;
        nextActionAt = 0L;
        nextScanAt = 0L;
        emptyScans = 0;
        dungeonFloorY = Integer.MIN_VALUE;
        lootActionsThisRun = 0;
        deathReported = false;
        changePhase(Phase.SWITCH_BASE);
        notifyUser("§aЦикл AutoEnd запущен");
        action("AutoEnd запущен. Готовлю поход в Энд.");
    }

    @Override
    public void deactivate() {
        action("AutoEnd остановлен.");
        stopBuffConsumption();
        releaseBrush();
        stopDescentMovement();
        cancelPathing();
        restoreBaritoneSettings();
        recoverPendingTransfer();
        if (mc.player != null && mc.currentScreen instanceof GenericContainerScreen) {
            mc.player.closeHandledScreen();
        }
    }

    @EventHandler
    public void onDeath(DeathScreenEvent event) {
        if (event.getTicksSinceDeath() > 2) return;
        handleDeath();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isSend()) return;
        if (event.getPacket() instanceof DeathMessageS2CPacket packet
                && mc.player != null && packet.playerId() == mc.player.getId()) {
            handleDeath();
            return;
        }
        if (event.getPacket() instanceof PlayerPositionLookS2CPacket
                && phase == Phase.END_HOME && homeCommandSent) {
            homeTeleportConfirmed = true;
        }
    }

    private void handleDeath() {
        if (deathReported || mc.player == null) return;
        deathReported = true;
        cancelPathing();
        stopBuffConsumption();
        releaseBrush();
        stopDescentMovement();
        homeRequired = true;
        homeCommandSent = false;
        homeCommandOrigin = null;
        homeCommandAt = 0L;
        homeTeleportConfirmed = false;
        dungeonFloorY = Integer.MIN_VALUE;
        combatUntil = 0L;
        resumeAfterBuffs = Phase.SEARCHING;
        changePhase(Phase.SWITCH_BASE);

        if (!reportKillers.isValue()) return;
        LivingEntity attacker = mc.player.getAttacker();
        if (attacker instanceof PlayerEntity player
                && !player.getUuid().equals(mc.player.getUuid())) {
            mc.player.networkHandler.sendChatCommand("report " + player.getName().getString() + " чит");
            notifyUser("§eОтправлен репорт на " + player.getName().getString());
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (mc.player.isDead() || mc.currentScreen instanceof DeathScreen) {
            handleDeath();
            return;
        }
        deathReported = false;

        long now = System.currentTimeMillis();
        if (consumeAction != BuffConsumeAction.NONE) {
            handleBuffConsumption(now);
            return;
        }
        boolean keepBrushInHand = phase == Phase.BRUSHING
                && mc.player.getMainHandStack().isOf(Items.BRUSH);
        if (mc.currentScreen == null && stowHeldItems(!keepBrushInHand, now)) {
            return;
        }
        if (mc.currentScreen instanceof GenericContainerScreen
                && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler
                && (phase == Phase.PREPARE || phase == Phase.DEPOSIT)) {
            handleStorage(handler, now);
            return;
        }

        if (homeRequired
                && ServerUtil.getAnarchy() == getEndAnarchy()
                && isEndWorkPhase(phase)) {
            target = null;
            patrolTarget = null;
            cancelPathing();
            resumeAfterBuffs = Phase.SEARCHING;
            changePhase(Phase.END_BUFFS);
            return;
        }

        if (ServerUtil.getAnarchy() == getEndAnarchy()
                && isEndWorkPhase(phase)
                && needsBuffRefresh()) {
            resumeAfterBuffs = phase;
            changePhase(Phase.END_BUFFS);
        }
        if (ServerUtil.getAnarchy() == getEndAnarchy()
                && isEndWorkPhase(phase)
                && mc.player.getHungerManager().getFoodLevel() <= 17) {
            if (!beginBuffConsumption(BuffConsumeAction.FOOD,
                    stack -> stack.isOf(Items.GOLDEN_CARROT))) {
                returnToBaseForBuff(now, "золотые морковки");
            }
            return;
        }
        if (ServerUtil.getAnarchy() == getEndAnarchy()
                && isEndWorkPhase(phase)
                && outsideDungeon()) {
            resumeAfterOrigin = Phase.SEARCHING;
            target = null;
            patrolTarget = null;
            emptyScans = 0;
            changePhase(Phase.END_ORIGIN);
        }

        if (now < nextActionAt) return;

        switch (phase) {
            case SWITCH_BASE -> switchToAnarchy(getBaseAnarchy(), Phase.OPEN_BASE, now);
            case OPEN_BASE -> openStorage(now);
            case PREPARE, DEPOSIT -> {
                if (!(mc.currentScreen instanceof GenericContainerScreen)) openStorage(now);
            }
            case SWITCH_END -> switchToAnarchy(getEndAnarchy(), Phase.END_BUFFS, now);
            case END_ORIGIN -> reachEndOrigin(now);
            case END_BUFFS -> prepareEndBuffs(now);
            case END_HOME -> enterEndHome(now);
            case DESCENDING -> descendAtOrigin(now);
            case SEARCHING -> searchEnd(now);
            case BREAKING_POT -> breakPot(now);
            case COLLECTING -> collectDrops(now);
            case BRUSHING -> brushSand(now);
            case COMBAT_WAIT -> waitCombat(now);
        }
    }

    private void switchToAnarchy(int anarchy, Phase after, long now) {
        if (anarchy == getBaseAnarchy()
                && ServerUtil.getAnarchy() == getEndAnarchy()
                && combatActive(now)
                && !homeRequired) {
            changePhase(Phase.COMBAT_WAIT);
            return;
        }
        if (ServerUtil.getAnarchy() == anarchy) {
            if (after == Phase.OPEN_BASE) {
                rejectedStorageChests.clear();
                supplySearchKey = null;
            }
            storageChest = after == Phase.OPEN_BASE ? storageChest : null;
            target = null;
            patrolTarget = null;
            emptyScans = 0;
            if (after == Phase.END_BUFFS) {
                homeCommandSent = false;
                resumeAfterBuffs = Phase.SEARCHING;
            }
            changePhase(after);
            return;
        }
        if (now - phaseStartedAt < 350L) return;
        sendCommand("an" + anarchy);
        nextActionAt = now + SWITCH_DELAY;
    }

    private void openStorage(long now) {
        if (ServerUtil.getAnarchy() != getBaseAnarchy()) {
            changePhase(Phase.SWITCH_BASE);
            return;
        }

        boolean preparing = departureInventory.isEmpty();
        BlockPos preferred = preparing ? supplyChest : lootChest;
        if (storageChest == null && preferred != null
                && !rejectedStorageChests.contains(preferred)
                && mc.world.getBlockEntity(preferred) instanceof ChestBlockEntity) {
            storageChest = preferred;
        }
        if (storageChest == null || !(mc.world.getBlockEntity(storageChest) instanceof ChestBlockEntity)) {
            storageChest = nearestChest(28);
        }
        if (storageChest == null) {
            if (preparing && !rejectedStorageChests.isEmpty()) {
                stopForMissing("нужные расходники");
            } else {
                notifyUser("§cAutoEnd: рядом не найден подходящий сундук");
                nextActionAt = now + 2_000L;
            }
            return;
        }

        if (!mc.player.getBlockPos().isWithinDistance(storageChest, 4.5D)) {
            pathNear(storageChest, 3);
            nextActionAt = now + 350L;
            return;
        }

        cancelPathing();
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND,
                new BlockHitResult(Vec3d.ofCenter(storageChest), Direction.UP, storageChest, false));
        nextActionAt = now + 500L;
        if (phase == Phase.OPEN_BASE) {
            changePhase(departureInventory.isEmpty() ? Phase.PREPARE : Phase.DEPOSIT);
        }
    }

    private void handleStorage(GenericContainerScreenHandler handler, long now) {
        if (now < nextActionAt) return;
        if (pendingTransfer != null) {
            tickPendingTransfer(now);
            return;
        }
        if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
            settleUnexpectedCursor(handler, now);
            return;
        }

        if (phase == Phase.DEPOSIT) {
            if (lootChest == null && storageChest != null && storageChest.equals(supplyChest)
                    && tryNextStorageChest("свободный сундук для добычи", false)) {
                return;
            }
            Transfer excess = findExcessLoot(handler);
            if (excess != null) {
                lootChest = storageChest;
                startTransfer(excess.from, excess.to, excess.amount);
                nextActionAt = now + ACTION_DELAY;
                return;
            }
            if (hasExcessLoot()) {
                if (tryNextStorageChest("место для добычи", true)) return;
                return;
            }

            departureInventory.clear();
            rejectedStorageChests.clear();
            rejectChest(storageChest);
            supplySearchKey = null;
            mc.player.closeHandledScreen();
            storageChest = null;
            changePhase(Phase.OPEN_BASE);
            nextActionAt = now + 300L;
            return;
        }

        int missingInvisibility = Math.max(0, 1 - countInventory(this::isInvisibilityPotion));
        if (missingInvisibility > 0) {
            prepareSupplySearch("invisibility");
            if (!takeFromStorage(handler, this::isInvisibilityPotion, missingInvisibility)) {
                tryNextStorageChest("зелье невидимости", true);
                return;
            }
            nextActionAt = now + ACTION_DELAY;
            return;
        }

        if (takeSpeed.isValue()) {
            int missingSpeed = Math.max(0, 1 - countInventory(this::isSpeedPotion));
            if (missingSpeed > 0) {
                prepareSupplySearch("speed");
                if (!takeFromStorage(handler, this::isSpeedPotion, missingSpeed)) {
                    tryNextStorageChest("зелье скорости", true);
                    return;
                }
                nextActionAt = now + ACTION_DELAY;
                return;
            }
        }

        int missingFood = Math.max(0, MIN_FOOD_SUPPLY
                - countInventory(stack -> stack.isOf(Items.GOLDEN_CARROT)));
        if (missingFood > 0) {
            prepareSupplySearch("food");
            if (!takeFromStorage(handler, stack -> stack.isOf(Items.GOLDEN_CARROT), missingFood)) {
                tryNextStorageChest("золотые морковки", true);
                return;
            }
            nextActionAt = now + ACTION_DELAY;
            return;
        }

        snapshotDepartureInventory();
        dungeonFloorY = Integer.MIN_VALUE;
        lootActionsThisRun = 0;
        homeRequired = true;
        homeCommandSent = false;
        homeCommandOrigin = null;
        homeCommandAt = 0L;
        homeTeleportConfirmed = false;
        supplyChest = storageChest;
        rejectedStorageChests.clear();
        supplySearchKey = null;
        mc.player.closeHandledScreen();
        storageChest = null;
        changePhase(Phase.SWITCH_END);
        nextActionAt = now + 500L;
    }

    private void reachEndOrigin(long now) {
        if (ServerUtil.getAnarchy() != getEndAnarchy()) {
            changePhase(Phase.SWITCH_END);
            return;
        }

        BlockPos current = mc.player.getBlockPos();
        ensureDungeonFloor();
        long horizontalDistanceSquared = (long) current.getX() * current.getX()
                + (long) current.getZ() * current.getZ();
        if (horizontalDistanceSquared > 9L) {
            pathNear(new BlockPos(0, dungeonFloorY, 0), 2);
            nextActionAt = now + 300L;
            return;
        }

        cancelPathing();
        BlockPos potAbove = nearestBlock(
                state -> state.getBlock() instanceof DecoratedPotBlock,
                exhaustedPots,
                1,
                ABOVE_POT_SEARCH_HEIGHT);
        if (potAbove != null) {
            target = potAbove;
            emptyScans = 0;
            changePhase(Phase.BREAKING_POT);
            return;
        }

        descentStartY = current.getY();
        descentStartedAt = now;
        changePhase(Phase.DESCENDING);
    }

    private void descendAtOrigin(long now) {
        if (ServerUtil.getAnarchy() != getEndAnarchy()) {
            stopDescentMovement();
            changePhase(Phase.SWITCH_END);
            return;
        }

        int dropped = descentStartY == Integer.MIN_VALUE
                ? 0 : descentStartY - mc.player.getBlockPos().getY();
        if (dropped >= 3 && mc.player.isOnGround()) {
            stopDescentMovement();
            dungeonFloorY = mc.player.getBlockPos().getY();
            target = null;
            patrolTarget = null;
            emptyScans = 0;
            changePhase(Phase.SEARCHING);
            return;
        }
        if (now - descentStartedAt >= DESCENT_TIMEOUT) {
            stopDescentMovement();
            descentStartY = mc.player.getBlockPos().getY();
            descentStartedAt = now;
            action("Не удалось спуститься у X=0, Z=0. Повторяю прыжок.");
        }

        cancelPathing();
        BlockPos drop = nearestDropAtOrigin();
        Vec3d destination = drop == null
                ? new Vec3d(0.5D, mc.player.getY(), 0.5D)
                : Vec3d.ofCenter(drop);
        Vec3d delta = destination.subtract(mc.player.getEntityPos());
        double horizontalDistanceSquared = delta.x * delta.x + delta.z * delta.z;
        if (horizontalDistanceSquared > 0.04D) {
            mc.player.setYaw((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
            mc.options.forwardKey.setPressed(true);
        } else {
            mc.options.forwardKey.setPressed(false);
        }
        mc.options.jumpKey.setPressed(mc.player.isOnGround()
                && (drop == null || horizontalDistanceSquared > 4.0D));
        nextActionAt = now + 50L;
    }

    private BlockPos nearestDropAtOrigin() {
        int y = mc.player.getBlockPos().getY();
        BlockPos result = null;
        double best = Double.MAX_VALUE;
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockPos candidate = new BlockPos(x, y, z);
                if (!mc.world.getBlockState(candidate).isAir()
                        || !mc.world.getBlockState(candidate.down()).isAir()
                        || !mc.world.getBlockState(candidate.down(2)).isAir()) continue;
                double distance = mc.player.squaredDistanceTo(Vec3d.ofCenter(candidate));
                if (distance < best) {
                    best = distance;
                    result = candidate;
                }
            }
        }
        return result;
    }

    private void stopDescentMovement() {
        if (mc.options == null) return;
        mc.options.forwardKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }

    private void prepareEndBuffs(long now) {
        if (ServerUtil.getAnarchy() != getEndAnarchy()) {
            changePhase(Phase.SWITCH_END);
            return;
        }
        cancelPathing();

        if (buffNeedsRefresh(StatusEffects.INVISIBILITY)) {
            if (!beginBuffConsumption(BuffConsumeAction.INVISIBILITY, this::isInvisibilityPotion)) {
                returnToBaseForBuff(now, "зелье невидимости");
            }
            return;
        }
        if (takeSpeed.isValue() && buffNeedsRefresh(StatusEffects.SPEED)) {
            if (!beginBuffConsumption(BuffConsumeAction.SPEED, this::isSpeedPotion)) {
                returnToBaseForBuff(now, "зелье скорости");
            }
            return;
        }
        if (mc.player.getHungerManager().getFoodLevel() <= 17) {
            if (!beginBuffConsumption(BuffConsumeAction.FOOD,
                    stack -> stack.isOf(Items.GOLDEN_CARROT))) {
                returnToBaseForBuff(now, "золотые морковки");
            }
            return;
        }

        if (homeRequired) {
            homeCommandSent = false;
            changePhase(Phase.END_HOME);
        } else {
            Phase resume = isEndWorkPhase(resumeAfterBuffs) ? resumeAfterBuffs : Phase.SEARCHING;
            changePhase(resume);
        }
    }

    private void enterEndHome(long now) {
        if (ServerUtil.getAnarchy() != getEndAnarchy()) {
            changePhase(Phase.SWITCH_END);
            return;
        }
        if (needsBuffRefresh()) {
            changePhase(Phase.END_BUFFS);
            return;
        }
        if (!homeCommandSent) {
            action("Бафы готовы. Телепортируюсь на варп " + getEndWarp() + ".");
            homeCommandOrigin = mc.player.getBlockPos().toImmutable();
            homeCommandAt = now;
            homeTeleportConfirmed = false;
            sendCommand("warp " + getEndWarp());
            homeCommandSent = true;
            nextActionAt = now + 500L;
            return;
        }

        BlockPos current = mc.player.getBlockPos();
        if (!homeTeleportConfirmed) {
            if (now - homeCommandAt >= HOME_RETRY_DELAY) {
                action("Телепорт на варп не произошёл. Повторяю команду.");
                homeCommandOrigin = current.toImmutable();
                homeCommandAt = now;
                homeTeleportConfirmed = false;
                sendCommand("warp " + getEndWarp());
            }
            nextActionAt = now + 500L;
            return;
        }

        homeRequired = false;
        homeCommandSent = false;
        homeCommandOrigin = null;
        homeTeleportConfirmed = false;
        dungeonFloorY = current.getY();
        target = null;
        patrolTarget = null;
        emptyScans = 0;
        resumeAfterOrigin = Phase.SEARCHING;
        changePhase(Phase.END_ORIGIN);
    }

    private boolean beginBuffConsumption(BuffConsumeAction action, Predicate<ItemStack> predicate) {
        if (mc.currentScreen != null || consumeAction != BuffConsumeAction.NONE) return false;
        Slot source = mc.player.currentScreenHandler.slots.stream()
                .filter(slot -> slot.inventory instanceof PlayerInventory)
                .filter(slot -> slot.getIndex() >= 0 && slot.getIndex() < 36)
                .filter(Slot::hasStack)
                .filter(slot -> predicate.test(slot.getStack()))
                .findFirst().orElse(null);
        if (source == null) return false;

        if (action == BuffConsumeAction.FOOD) {
            cancelPathing();
            stopMovementKeys();
        }

        originalBuffHotbar = mc.player.getInventory().getSelectedSlot();
        swappedBuffSlot = -1;
        if (source.getIndex() >= 0 && source.getIndex() < 9) {
            mc.player.getInventory().setSelectedSlot(source.getIndex());
            mc.player.networkHandler.sendPacket(
                    new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(source.getIndex()));
        } else {
            swappedBuffSlot = source.id;
            mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, source.id,
                    originalBuffHotbar, SlotActionType.SWAP, mc.player);
        }

        ItemStack held = mc.player.getMainHandStack();
        if (!predicate.test(held)) {
            stopBuffConsumption();
            return false;
        }

        consumeAction = action;
        consumeInitialDuration = action.effect == null ? 0 : buffDuration(action.effect);
        consumeInitialStackCount = held.getCount();
        consumeInitialHunger = mc.player.getHungerManager().getFoodLevel();
        consumeStartedAt = System.currentTimeMillis();
        action(switch (action) {
            case INVISIBILITY -> "Пью зелье невидимости.";
            case SPEED -> "Пью зелье скорости.";
            case FOOD -> "Проголодалась. Ем золотую морковку.";
            case NONE -> "";
        });
        mc.options.useKey.setPressed(true);
        ActionResult result = mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        if (result.isAccepted() && !mc.player.isUsingItem()) {
            mc.player.setCurrentHand(Hand.MAIN_HAND);
        }
        return true;
    }

    private void handleBuffConsumption(long now) {
        if (consumeAction == BuffConsumeAction.NONE || mc.player == null) return;
        if (consumeAction == BuffConsumeAction.FOOD) stopMovementKeys();
        int duration = consumeAction.effect == null ? 0 : buffDuration(consumeAction.effect);
        ItemStack held = mc.player.getMainHandStack();
        boolean durationRenewed = consumeAction != BuffConsumeAction.FOOD
                && duration > Math.max(BUFF_REFRESH_TICKS, consumeInitialDuration + 20);
        boolean hungerRestored = consumeAction == BuffConsumeAction.FOOD
                && mc.player.getHungerManager().getFoodLevel() > consumeInitialHunger;
        boolean itemConsumed = held.getCount() < consumeInitialStackCount
                || !consumeAction.matches(this, held);
        if (durationRenewed || hungerRestored || itemConsumed && now - consumeStartedAt > 350L
                || now - consumeStartedAt >= CONSUME_TIMEOUT) {
            stopBuffConsumption();
            nextActionAt = now + 500L;
            return;
        }

        mc.options.useKey.setPressed(true);
        if (!mc.player.isUsingItem() && now - consumeStartedAt > 250L) {
            ActionResult result = mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            if (result.isAccepted() && !mc.player.isUsingItem()) {
                mc.player.setCurrentHand(Hand.MAIN_HAND);
            }
        }
    }

    private void stopBuffConsumption() {
        if (mc.options != null) mc.options.useKey.setPressed(false);
        if (mc.player == null) {
            consumeAction = BuffConsumeAction.NONE;
            return;
        }
        if (mc.player.isUsingItem() && mc.interactionManager != null) {
            mc.interactionManager.stopUsingItem(mc.player);
        }
        if (swappedBuffSlot >= 0 && originalBuffHotbar >= 0 && mc.interactionManager != null) {
            mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, swappedBuffSlot,
                    originalBuffHotbar, SlotActionType.SWAP, mc.player);
        } else if (originalBuffHotbar >= 0
                && originalBuffHotbar != mc.player.getInventory().getSelectedSlot()) {
            mc.player.getInventory().setSelectedSlot(originalBuffHotbar);
            mc.player.networkHandler.sendPacket(
                    new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(originalBuffHotbar));
        }
        originalBuffHotbar = -1;
        swappedBuffSlot = -1;
        consumeAction = BuffConsumeAction.NONE;
    }

    private void stopMovementKeys() {
        if (mc.options == null) return;
        mc.options.forwardKey.setPressed(false);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
        mc.options.sprintKey.setPressed(false);
    }

    private void returnToBaseForBuff(long now, String missing) {
        notifyUser("§eAutoEnd: закончился расходник — " + missing + ", возвращаюсь на базу");
        resumeAfterBuffs = Phase.SEARCHING;
        requestReturn(now);
    }

    private boolean needsBuffRefresh() {
        return buffNeedsRefresh(StatusEffects.INVISIBILITY)
                || takeSpeed.isValue() && buffNeedsRefresh(StatusEffects.SPEED);
    }

    private boolean buffNeedsRefresh(
            net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> effect) {
        return buffDuration(effect) <= BUFF_REFRESH_TICKS;
    }

    private int buffDuration(
            net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> effect) {
        StatusEffectInstance instance = mc.player.getStatusEffect(effect);
        return instance == null ? 0 : instance.getDuration();
    }

    private boolean isEndWorkPhase(Phase value) {
        return value == Phase.SEARCHING || value == Phase.BREAKING_POT
                || value == Phase.COLLECTING || value == Phase.BRUSHING
                || value == Phase.DESCENDING;
    }

    private boolean outsideDungeon() {
        double radius = dungeonRadius.getInt();
        double x = mc.player.getX();
        double z = mc.player.getZ();
        return x * x + z * z > radius * radius;
    }

    private void searchEnd(long now) {
        if (ServerUtil.getAnarchy() != getEndAnarchy()) {
            changePhase(Phase.SWITCH_END);
            return;
        }
        ensureDungeonFloor();
        if (combatActive(now) && evadeNearbyPlayer(now)) return;

        if (now < nextScanAt) return;
        nextScanAt = now + 650L;
        boolean full = inventoryFull();
        if (!full && acquiredLootCount() >= MIN_LOOT_BEFORE_RETURN) {
            requestReturn(now);
            return;
        }
        if (!full) {
            target = nearestBlock(state -> state.getBlock() instanceof DecoratedPotBlock, exhaustedPots);
        }
        if (target != null) {
            emptyScans = 0;
            changePhase(Phase.BREAKING_POT);
            return;
        }

        if (hasBrush()) {
            BlockPos sand = nearestBlock(
                    state -> state.isOf(net.minecraft.block.Blocks.SUSPICIOUS_SAND),
                    exhaustedSand,
                    -SAND_SEARCH_DEPTH,
                    DUNGEON_FLOOR_TOLERANCE);
            if (sand != null) {
                target = sand;
                changePhase(Phase.BRUSHING);
                return;
            }
        }

        if (full) {
            if (hasRunLoot()) {
                requestReturn(now);
            } else {
                notifyUser("§cAutoEnd: инвентарь был заполнен ещё до сбора добычи");
                setState(false);
            }
            return;
        }

        emptyScans++;
        if (emptyScans >= EMPTY_SCANS_BEFORE_RETURN
                && acquiredLootCount() >= MIN_LOOT_BEFORE_RETURN) {
            requestReturn(now);
        } else {
            patrol(now, false);
            nextScanAt = now + 900L;
        }
    }

    private void breakPot(long now) {
        if (target == null || !(mc.world.getBlockState(target).getBlock() instanceof DecoratedPotBlock)) {
            if (target != null) exhaustedPots.add(target.toImmutable());
            target = null;
            lootActionsThisRun++;
            combatUntil = Math.max(combatUntil, now + COMBAT_TIME);
            action("Ваза разбита. Запущен КТ на 30 секунд.");
            changePhase(Phase.COLLECTING);
            return;
        }
        if (combatActive(now) && evadeNearbyPlayer(now)) return;
        if (!mc.player.getBlockPos().isWithinDistance(target, 4.4D)) {
            pathNear(target, 3);
            nextActionAt = now + 220L;
            return;
        }

        BlockHitResult potHit = raycastPot(target);
        if (potHit == null) {
            if (now - phaseStartedAt >= POT_REACH_TIMEOUT) {
                exhaustedPots.add(target.toImmutable());
                target = null;
                changePhase(Phase.SEARCHING);
            } else {
                pathNear(target, 1);
                nextActionAt = now + 220L;
            }
            return;
        }
        cancelPathing();
        aimAt(potHit.getPos());
        mc.interactionManager.updateBlockBreakingProgress(target, potHit.getSide());
        mc.player.swingHand(Hand.MAIN_HAND);
        nextActionAt = now + 70L;
    }

    private BlockHitResult raycastPot(BlockPos pot) {
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                mc.player.getEyePos(), Vec3d.ofCenter(pot),
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                mc.player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pot) ? hit : null;
    }

    private void collectDrops(long now) {
        ItemEntity drop = mc.world.getEntitiesByClass(ItemEntity.class,
                        mc.player.getBoundingBox().expand(14.0D), entity -> !entity.getStack().isEmpty()
                                && Math.abs(entity.getBlockY() - dungeonFloor()) <= DUNGEON_FLOOR_TOLERANCE)
                .stream()
                .min(Comparator.comparingDouble(mc.player::squaredDistanceTo))
                .orElse(null);
        if (drop != null && now - phaseStartedAt < 8_000L) {
            pathNear(drop.getBlockPos(), 1);
            nextActionAt = now + 180L;
            return;
        }
        if (now - phaseStartedAt < LOOT_WAIT) return;
        changePhase(Phase.SEARCHING);
    }

    private void brushSand(long now) {
        if (target == null || !mc.world.getBlockState(target).isOf(net.minecraft.block.Blocks.SUSPICIOUS_SAND)) {
            if (target != null) exhaustedSand.add(target.toImmutable());
            target = null;
            lootActionsThisRun++;
            releaseBrush();
            changePhase(Phase.COLLECTING);
            return;
        }
        if (!hasBrush()) {
            releaseBrush();
            changePhase(Phase.SEARCHING);
            return;
        }
        if (combatActive(now) && evadeNearbyPlayer(now)) {
            releaseBrush();
            return;
        }
        if (!mc.player.getBlockPos().isWithinDistance(target, 4.0D)) {
            releaseBrush();
            pathNear(target, 2);
            nextActionAt = now + 180L;
            return;
        }
        if (!equipBrush()) {
            changePhase(Phase.SEARCHING);
            return;
        }

        cancelPathing();
        aimAt(Vec3d.ofCenter(target));
        mc.options.useKey.setPressed(true);
        if (!mc.player.isUsingItem()) {
            Vec3d center = Vec3d.ofCenter(target);
            Vec3d towardPlayer = mc.player.getEyePos().subtract(center);
            Direction face = Direction.getFacing(towardPlayer.x, towardPlayer.y, towardPlayer.z);
            Vec3d hitPos = center.add(Vec3d.of(face.getVector()).multiply(0.5D));
            ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND,
                    new BlockHitResult(hitPos, face, target, false));
            if (result.isAccepted() && !mc.player.isUsingItem()) {
                mc.player.setCurrentHand(Hand.MAIN_HAND);
            }
        }
        nextActionAt = now + 50L;
    }

    private void requestReturn(long now) {
        releaseBrush();
        cancelPathing();
        if (combatActive(now)) {
            changePhase(Phase.COMBAT_WAIT);
            patrol(now, true);
            return;
        }
        changePhase(Phase.SWITCH_BASE);
        nextActionAt = now + 150L;
    }

    private void waitCombat(long now) {
        if (!combatActive(now)) {
            cancelPathing();
            changePhase(Phase.SWITCH_BASE);
            return;
        }
        if (!evadeNearbyPlayer(now)) patrol(now, true);
    }

    private boolean evadeNearbyPlayer(long now) {
        PlayerEntity nearest = mc.world.getPlayers().stream()
                .filter(player -> player != mc.player && player.isAlive() && !player.isSpectator())
                .min(Comparator.comparingDouble(mc.player::squaredDistanceTo))
                .orElse(null);
        if (nearest == null) return false;

        Vec3d away = mc.player.getEntityPos().subtract(nearest.getEntityPos());
        if (away.horizontalLengthSquared() < 0.01D) away = new Vec3d(1.0D, 0.0D, 0.0D);
        away = away.normalize().multiply(42.0D);
        patrolTarget = new BlockPos(
                MathHelper.floor(mc.player.getX() + away.x),
                dungeonFloor(),
                MathHelper.floor(mc.player.getZ() + away.z));
        patrolExpiresAt = now + 4_000L;
        pathNear(patrolTarget, 2);
        nextActionAt = now + 300L;
        return true;
    }

    private void patrol(long now, boolean combat) {
        if (patrolTarget == null || now >= patrolExpiresAt
                || mc.player.getBlockPos().isWithinDistance(patrolTarget, 5.0D)) {
            double angle = (mc.world.getTime() * 0.73D + emptyScans * 1.91D) % (Math.PI * 2.0D);
            double distance = combat ? 34.0D : 24.0D;
            patrolTarget = new BlockPos(
                    MathHelper.floor(mc.player.getX() + Math.cos(angle) * distance),
                    dungeonFloor(),
                    MathHelper.floor(mc.player.getZ() + Math.sin(angle) * distance));
            patrolExpiresAt = now + 7_000L;
        }
        pathNear(patrolTarget, 2);
        nextActionAt = now + 350L;
    }

    private void pathNear(BlockPos pos, int radius) {
        if (pos == null) return;
        long now = System.currentTimeMillis();
        boolean sameGoal = pos.equals(lastPathTarget) && radius == lastPathRadius;
        Vec3d playerPos = mc.player.getEntityPos();
        if (sameGoal) {
            if (mc.player.getBlockPos().isWithinDistance(pos, radius + 0.75D)) return;
            if (lastPathPlayerPos == null || playerPos.squaredDistanceTo(lastPathPlayerPos) >= 0.0625D) {
                lastPathPlayerPos = playerPos;
                lastPathProgressAt = now;
                return;
            }
            if (now - Math.max(lastPathIssuedAt, lastPathProgressAt) < PATH_REISSUE_DELAY) return;
        }
        if (BaritoneCompat.goNear(baritone, pos, radius)) {
            lastPathTarget = pos.toImmutable();
            lastPathRadius = radius;
            lastPathIssuedAt = now;
            lastPathPlayerPos = playerPos;
            lastPathProgressAt = now;
        }
    }

    private void cancelPathing() {
        BaritoneCompat.cancelPathing(baritone);
        lastPathTarget = null;
        lastPathRadius = -1;
        lastPathIssuedAt = 0L;
        lastPathPlayerPos = null;
        lastPathProgressAt = 0L;
    }

    private BlockPos nearestBlock(Predicate<net.minecraft.block.BlockState> predicate,
                                  Set<BlockPos> exhausted) {
        return nearestBlock(predicate, exhausted,
                -DUNGEON_FLOOR_TOLERANCE, DUNGEON_FLOOR_TOLERANCE);
    }

    private BlockPos nearestBlock(Predicate<net.minecraft.block.BlockState> predicate,
                                  Set<BlockPos> exhausted,
                                  int minYOffset,
                                  int maxYOffset) {
        BlockPos origin = mc.player.getBlockPos();
        int floorY = dungeonFloor();
        BlockPos min = new BlockPos(origin.getX() - SEARCH_RADIUS,
                floorY + minYOffset, origin.getZ() - SEARCH_RADIUS);
        BlockPos max = new BlockPos(origin.getX() + SEARCH_RADIUS,
                floorY + maxYOffset, origin.getZ() + SEARCH_RADIUS);
        BlockPos result = null;
        double best = Double.MAX_VALUE;
        for (BlockPos candidate : BlockPos.iterate(min, max)) {
            if (exhausted.contains(candidate) || !predicate.test(mc.world.getBlockState(candidate))) continue;
            double distance = mc.player.squaredDistanceTo(Vec3d.ofCenter(candidate));
            if (distance < best) {
                best = distance;
                result = candidate.toImmutable();
            }
        }
        return result;
    }

    private void ensureDungeonFloor() {
        if (dungeonFloorY == Integer.MIN_VALUE) {
            dungeonFloorY = mc.player.getBlockPos().getY();
        }
    }

    private int dungeonFloor() {
        ensureDungeonFloor();
        return dungeonFloorY;
    }

    private BlockPos nearestChest(int radius) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos result = null;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.iterate(origin.add(-radius, -8, -radius), origin.add(radius, 8, radius))) {
            if (rejectedStorageChests.contains(pos)
                    || !(mc.world.getBlockEntity(pos) instanceof ChestBlockEntity)) continue;
            double distance = mc.player.squaredDistanceTo(Vec3d.ofCenter(pos));
            if (distance < best) {
                best = distance;
                result = pos.toImmutable();
            }
        }
        return result;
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
        supplyChest = storageChest;
        startTransfer(source, destination, Math.min(amount, source.getStack().getCount()));
        return true;
    }

    private void prepareSupplySearch(String key) {
        if (key.equals(supplySearchKey)) return;
        supplySearchKey = key;
        rejectedStorageChests.clear();
    }

    private boolean tryNextStorageChest(String missing, boolean required) {
        BlockPos current = storageChest == null ? null : storageChest.toImmutable();
        rejectChest(current);
        BlockPos next = nearestChest(28);
        if (next == null) {
            if (current != null && !required) rejectedStorageChests.clear();
            if (required) stopForMissing(missing);
            return false;
        }

        recoverPendingTransfer();
        mc.player.closeHandledScreen();
        storageChest = next;
        changePhase(Phase.OPEN_BASE);
        nextActionAt = System.currentTimeMillis() + 300L;
        return true;
    }

    private void rejectChest(BlockPos pos) {
        if (pos == null) return;
        rejectedStorageChests.add(pos.toImmutable());
        for (Direction direction : Direction.Type.HORIZONTAL) {
            BlockPos neighbor = pos.offset(direction);
            if (mc.world.getBlockEntity(neighbor) instanceof ChestBlockEntity) {
                rejectedStorageChests.add(neighbor.toImmutable());
            }
        }
    }

    private Transfer findExcessLoot(GenericContainerScreenHandler handler) {
        for (Slot source : handler.slots) {
            if (!(source.inventory instanceof PlayerInventory) || !source.hasStack()) continue;
            if (source.getStack().isOf(Items.BRUSH)) continue;
            int current = countMainInventory(stack -> ItemStack.areItemsAndComponentsEqual(stack, source.getStack()));
            int baseline = departureInventory.stream()
                    .filter(stack -> ItemStack.areItemsAndComponentsEqual(stack, source.getStack()))
                    .mapToInt(ItemStack::getCount).sum();
            int excess = current - baseline;
            if (excess <= 0) continue;

            Slot destination = handler.slots.stream()
                    .filter(slot -> !(slot.inventory instanceof PlayerInventory))
                    .filter(slot -> !slot.hasStack()
                            || ItemStack.areItemsAndComponentsEqual(slot.getStack(), source.getStack())
                            && slot.getStack().getCount() < slot.getStack().getMaxCount())
                    .findFirst().orElse(null);
            if (destination != null) {
                int room = destination.hasStack()
                        ? destination.getStack().getMaxCount() - destination.getStack().getCount()
                        : source.getStack().getMaxCount();
                return new Transfer(source, destination, Math.min(Math.min(excess, source.getStack().getCount()), room));
            }
        }
        return null;
    }

    private boolean hasExcessLoot() {
        for (int index = 0; index < Math.min(36, mc.player.getInventory().size()); index++) {
            ItemStack currentStack = mc.player.getInventory().getStack(index);
            if (currentStack.isEmpty() || currentStack.isOf(Items.BRUSH)) continue;
            int current = countMainInventory(stack -> ItemStack.areItemsAndComponentsEqual(stack, currentStack));
            int baseline = departureInventory.stream()
                    .filter(stack -> ItemStack.areItemsAndComponentsEqual(stack, currentStack))
                    .mapToInt(ItemStack::getCount).sum();
            if (current > baseline) return true;
        }
        return false;
    }

    private boolean hasRunLoot() {
        return lootActionsThisRun > 0 || hasExcessLoot();
    }

    private int acquiredLootCount() {
        int total = 0;
        int size = Math.min(36, mc.player.getInventory().size());
        for (int index = 0; index < size; index++) {
            ItemStack type = mc.player.getInventory().getStack(index);
            if (type.isEmpty() || type.isOf(Items.BRUSH)) continue;
            boolean alreadyCounted = false;
            for (int previous = 0; previous < index; previous++) {
                ItemStack previousStack = mc.player.getInventory().getStack(previous);
                if (!previousStack.isEmpty() && ItemStack.areItemsAndComponentsEqual(previousStack, type)) {
                    alreadyCounted = true;
                    break;
                }
            }
            if (alreadyCounted) continue;

            int current = countMainInventory(stack -> ItemStack.areItemsAndComponentsEqual(stack, type));
            int baseline = departureInventory.stream()
                    .filter(stack -> ItemStack.areItemsAndComponentsEqual(stack, type))
                    .mapToInt(ItemStack::getCount).sum();
            total += Math.max(0, current - baseline);
        }
        return total;
    }

    private void startTransfer(Slot source, Slot destination, int amount) {
        if (amount <= 0 || source == null || destination == null
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty()) return;
        int syncId = mc.player.currentScreenHandler.syncId;
        if (amount >= source.getStack().getCount()) {
            mc.interactionManager.clickSlot(syncId, source.id, 0, SlotActionType.QUICK_MOVE, mc.player);
            return;
        }
        pendingTransfer = new PendingTransfer(syncId, source.id, destination.id, amount);
    }

    private void tickPendingTransfer(long now) {
        PendingTransfer transfer = pendingTransfer;
        if (transfer == null || mc.player.currentScreenHandler.syncId != transfer.syncId) {
            pendingTransfer = null;
            return;
        }

        switch (transfer.stage) {
            case PICKUP -> {
                if (mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                    mc.interactionManager.clickSlot(transfer.syncId, transfer.sourceSlot,
                            0, SlotActionType.PICKUP, mc.player);
                }
                transfer.stage = TransferStage.PLACE;
            }
            case PLACE -> {
                if (mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                    pendingTransfer = null;
                    return;
                }
                if (transfer.remaining > 0) {
                    mc.interactionManager.clickSlot(transfer.syncId, transfer.destinationSlot,
                            1, SlotActionType.PICKUP, mc.player);
                    transfer.remaining--;
                }
                if (transfer.remaining <= 0) transfer.stage = TransferStage.RETURN;
            }
            case RETURN -> {
                if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                    mc.interactionManager.clickSlot(transfer.syncId, transfer.sourceSlot,
                            0, SlotActionType.PICKUP, mc.player);
                }
                if (mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                    pendingTransfer = null;
                }
            }
        }
        nextActionAt = now + ACTION_DELAY;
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
        nextActionAt = now + ACTION_DELAY;
    }

    private boolean equipBrush() {
        if (mc.player.getMainHandStack().isOf(Items.BRUSH)) return true;
        Slot brush = PlayerInventoryUtil.getSlot(Items.BRUSH,
                slot -> slot.inventory instanceof PlayerInventory);
        if (brush == null) return false;

        previousSelectedSlot = mc.player.getInventory().getSelectedSlot();
        if (brush.getIndex() >= 0 && brush.getIndex() < 9) {
            mc.player.getInventory().setSelectedSlot(brush.getIndex());
            mc.player.networkHandler.sendPacket(
                    new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(brush.getIndex()));
        } else {
            swappedBrushSlot = brush.id;
            PlayerInventoryUtil.clickSlot(brush.id, previousSelectedSlot, SlotActionType.SWAP, false);
        }
        return mc.player.getMainHandStack().isOf(Items.BRUSH);
    }

    private boolean stowHeldItems(boolean stowMainHand, long now) {
        if (mc.player == null || mc.interactionManager == null
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty()) return false;

        if (!mc.player.getOffHandStack().isEmpty()) {
            Slot destination = emptyPlayerSlot(-1);
            if (destination != null) {
                mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId,
                        destination.id, 40, SlotActionType.SWAP, mc.player);
                nextActionAt = now + ACTION_DELAY;
                return true;
            }
        }

        if (!stowMainHand || mc.player.getMainHandStack().isEmpty()) return false;
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        Slot destination = emptyPlayerSlot(selectedSlot);
        if (destination == null) return false;

        mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId,
                destination.id, selectedSlot, SlotActionType.SWAP, mc.player);
        nextActionAt = now + ACTION_DELAY;
        return true;
    }

    private Slot emptyPlayerSlot(int excludedInventoryIndex) {
        return mc.player.currentScreenHandler.slots.stream()
                .filter(slot -> slot.inventory instanceof PlayerInventory)
                .filter(slot -> slot.getIndex() >= 9 && slot.getIndex() < 36)
                .filter(slot -> slot.getIndex() != excludedInventoryIndex && !slot.hasStack())
                .findFirst()
                .orElseGet(() -> mc.player.currentScreenHandler.slots.stream()
                        .filter(slot -> slot.inventory instanceof PlayerInventory)
                        .filter(slot -> slot.getIndex() >= 0 && slot.getIndex() < 9)
                        .filter(slot -> slot.getIndex() != excludedInventoryIndex && !slot.hasStack())
                        .findFirst().orElse(null));
    }

    private void releaseBrush() {
        if (mc.player == null || mc.interactionManager == null) return;
        mc.options.useKey.setPressed(false);
        if (mc.player.isUsingItem()) mc.interactionManager.stopUsingItem(mc.player);
        if (swappedBrushSlot >= 0 && previousSelectedSlot >= 0) {
            PlayerInventoryUtil.clickSlot(swappedBrushSlot, previousSelectedSlot, SlotActionType.SWAP, false);
        } else if (previousSelectedSlot >= 0
                && previousSelectedSlot != mc.player.getInventory().getSelectedSlot()) {
            mc.player.getInventory().setSelectedSlot(previousSelectedSlot);
            mc.player.networkHandler.sendPacket(
                    new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(previousSelectedSlot));
        }
        swappedBrushSlot = -1;
        previousSelectedSlot = -1;
    }

    private void aimAt(Vec3d point) {
        Vec3d delta = point.subtract(mc.player.getEyePos());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        mc.player.setYaw((float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0D));
        mc.player.setPitch(MathHelper.clamp((float) -Math.toDegrees(Math.atan2(delta.y, horizontal)), -90.0F, 90.0F));
    }

    private boolean combatActive(long now) {
        return now < combatUntil || ServerUtil.isPvp();
    }

    private boolean inventoryFull() {
        return mc.player.getInventory().getEmptySlot() == -1;
    }

    private boolean hasBrush() {
        return countInventory(stack -> stack.isOf(Items.BRUSH)) > 0;
    }

    private boolean isInvisibilityPotion(ItemStack stack) {
        return potionHas(stack, StatusEffects.INVISIBILITY);
    }

    private boolean isSpeedPotion(ItemStack stack) {
        return potionHas(stack, StatusEffects.SPEED);
    }

    private boolean potionHas(ItemStack stack,
                              net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> effect) {
        if (stack == null || stack.isEmpty() || !stack.isOf(Items.POTION)) return false;
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return false;
        for (StatusEffectInstance instance : contents.getEffects()) {
            if (instance.getEffectType().equals(effect)) return true;
        }
        return false;
    }

    private int countInventory(Predicate<ItemStack> predicate) {
        int count = 0;
        for (int index = 0; index < mc.player.getInventory().size(); index++) {
            ItemStack stack = mc.player.getInventory().getStack(index);
            if (!stack.isEmpty() && predicate.test(stack)) count += stack.getCount();
        }
        return count;
    }

    private int countMainInventory(Predicate<ItemStack> predicate) {
        int count = 0;
        for (int index = 0; index < Math.min(36, mc.player.getInventory().size()); index++) {
            ItemStack stack = mc.player.getInventory().getStack(index);
            if (!stack.isEmpty() && predicate.test(stack)) count += stack.getCount();
        }
        return count;
    }

    private void snapshotDepartureInventory() {
        departureInventory.clear();
        for (int index = 0; index < Math.min(36, mc.player.getInventory().size()); index++) {
            ItemStack stack = mc.player.getInventory().getStack(index);
            if (!stack.isEmpty()) departureInventory.add(stack.copy());
        }
    }

    private void stopForMissing(String name) {
        notifyUser("§cAutoEnd: в сундуке не найдено — " + name);
        mc.player.closeHandledScreen();
        setState(false);
    }

    private void sendCommand(String command) {
        if (mc.player != null && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendChatCommand(command);
        }
    }

    private void changePhase(Phase next) {
        boolean changed = phase != next;
        if (phase == Phase.DESCENDING && next != Phase.DESCENDING) {
            stopDescentMovement();
        }
        phase = next;
        phaseStartedAt = System.currentTimeMillis();
        if (changed) announcePhase(next);
    }

    private void notifyUser(String message) {
        Notifications.getInstance().addList(Text.literal(message), 3000);
    }

    private void announcePhase(Phase value) {
        switch (value) {
            case SWITCH_BASE -> action("Перехожу на основную анархию.");
            case OPEN_BASE -> action("Ищу подходящий сундук на базе.");
            case PREPARE -> action("Пополняю расходники.");
            case DEPOSIT -> action("Складываю добычу в сундук.");
            case SWITCH_END -> action("Возвращаюсь на Энд-анархию.");
            case END_ORIGIN -> action("Иду к X=0, Z=0 и проверяю вазы сверху.");
            case END_BUFFS -> action("Проверяю длительность бафов.");
            case END_HOME -> action("Перехожу на личный варп в Энде.");
            case DESCENDING -> action("Сверху ваз нет. Прыгаю вниз у X=0, Z=0.");
            case SEARCHING -> action("Ищу вазы и подозрительный песок.");
            case BREAKING_POT -> action("Найдена ваза. Иду за добычей.");
            case COLLECTING -> action("Подбираю выпавшие предметы.");
            case BRUSHING -> action("Найден подозрительный песок. Использую кисточку.");
            case COMBAT_WAIT -> action("Действует КТ. Ухожу подальше от игроков.");
        }
    }

    private void action(String message) {
        if (chatActions.isValue() && mc.inGameHud != null) {
            mc.inGameHud.getChatHud().addMessage(ru.recoin.common.QuickLogger.clientMessage(
                    Text.literal(message).formatted(Formatting.GRAY)));
        }
    }

    private void restoreBaritoneSettings() {
        if (previousAllowBreak != null) BaritoneCompat.setBooleanSetting("allowBreak", previousAllowBreak);
        if (previousAllowPlace != null) BaritoneCompat.setBooleanSetting("allowPlace", previousAllowPlace);
        if (previousAllowInventory != null) BaritoneCompat.setBooleanSetting("allowInventory", previousAllowInventory);
        if (previousAllowSprint != null) BaritoneCompat.setBooleanSetting("allowSprint", previousAllowSprint);
        previousAllowBreak = null;
        previousAllowPlace = null;
        previousAllowInventory = null;
        previousAllowSprint = null;
    }

    private static boolean validAnarchy(int value) {
        return value >= MIN_ANARCHY && value <= MAX_ANARCHY;
    }

    private String getEndWarp() {
        String value = endWarp.getText();
        return value == null ? "" : value.trim();
    }

    private static boolean validWarpName(String value) {
        return value != null && value.matches("[\\p{L}\\p{N}_.-]{1,32}");
    }

    private static int parseAnarchy(String value) {
        try {
            return Integer.parseInt(value == null ? "" : value.replaceAll("[^0-9]", ""));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static String displayAnarchy(int value) {
        return validAnarchy(value) ? Integer.toString(value) : "не задана";
    }

    private record Transfer(Slot from, Slot to, int amount) {
    }

    private static final class PendingTransfer {
        private final int syncId;
        private final int sourceSlot;
        private final int destinationSlot;
        private int remaining;
        private TransferStage stage = TransferStage.PICKUP;

        private PendingTransfer(int syncId, int sourceSlot, int destinationSlot, int amount) {
            this.syncId = syncId;
            this.sourceSlot = sourceSlot;
            this.destinationSlot = destinationSlot;
            this.remaining = amount;
        }
    }

    private enum TransferStage {
        PICKUP,
        PLACE,
        RETURN
    }

    private enum BuffConsumeAction {
        NONE(null),
        INVISIBILITY(StatusEffects.INVISIBILITY),
        SPEED(StatusEffects.SPEED),
        FOOD(null);

        private final net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> effect;

        BuffConsumeAction(
                net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> effect) {
            this.effect = effect;
        }

        private boolean matches(AutoEnd owner, ItemStack stack) {
            return switch (this) {
                case INVISIBILITY -> owner.isInvisibilityPotion(stack);
                case SPEED -> owner.isSpeedPotion(stack);
                case FOOD -> stack != null && stack.isOf(Items.GOLDEN_CARROT);
                case NONE -> false;
            };
        }
    }

    private enum Phase {
        SWITCH_BASE("переход на базу"),
        OPEN_BASE("поиск сундука"),
        PREPARE("пополнение"),
        DEPOSIT("складирование"),
        SWITCH_END("переход в Энд"),
        END_ORIGIN("путь к 0,0"),
        END_BUFFS("использование бафов"),
        END_HOME("переход на варп"),
        DESCENDING("прыжок вниз"),
        SEARCHING("поиск ваз"),
        BREAKING_POT("разбивание вазы"),
        COLLECTING("сбор добычи"),
        BRUSHING("очистка песка"),
        COMBAT_WAIT("ожидание КТ");

        private final String title;

        Phase(String title) {
            this.title = title;
        }
    }
}
