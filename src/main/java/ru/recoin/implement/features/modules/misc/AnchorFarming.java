package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.util.other.BaritoneCompat;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AnchorFarming extends Module {
    private final TextSetting rtpCommand = new TextSetting("Команда RTP", "Команда для телепортации по миру")
            .setText("rtp");
    private final TextSetting sellCommand = new TextSetting("Команда продажи", "Команда для открытия меню скупки")
            .setText("sell");
    private final ValueSetting scanRadius = new ValueSetting("Радиус поиска", "Дистанция обнаружения якорей")
            .setValue(64.0F).range(16.0F, 128.0F).step(8.0F);
    private final ValueSetting rtpTimeoutMin = new ValueSetting("Таймаут RTP (мин)", "Минуты без находок до нового /rtp")
            .setValue(5.0F).range(1.0F, 15.0F).step(0.5F);
    private final BooleanSetting autoEat = new BooleanSetting("Авто еда", "Автоматически кушать при голоде")
            .setValue(true);
    private final BooleanSetting esp = new BooleanSetting("Подсветка", "Отображать 3D боксы найденных якорей")
            .setValue(true);

    private final ExecutorService scanner = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Recoin-AnchorFarming-Scanner");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicBoolean scanning = new AtomicBoolean(false);
    private final Set<BlockPos> foundAnchors = ConcurrentHashMap.newKeySet();
    private final Set<BlockPos> minedAnchors = ConcurrentHashMap.newKeySet();

    private Object baritone;
    private Boolean previousAllowBreak;
    private Boolean previousAllowSprint;
    private Boolean previousAllowParkour;
    private Boolean previousAllowParkourAscend;
    private Boolean previousAllowParkourPlace;
    private State state = State.SEARCHING;
    private BlockPos currentTarget;
    private BlockPos pendingPickupPos;
    private long lastFoundAnchorTime;
    private long lastScanTime;
    private long lastRtpTime;
    private long sellStartTime;
    private long lastSellSlotClickTime;
    private long mineStartTime;
    private long pickupStartTime;
    private long targetPathStartTime;
    private long targetProgressTime;
    private BlockPos lastTargetPathPosition;
    private int previousSlotBeforeEat = -1;
    private boolean isEating;

    private enum State {
        SEARCHING,
        GOING_TO_ANCHOR,
        MINING,
        SELLING,
        PICKING_UP,
        EATING,
        WAITING_RTP
    }

    public AnchorFarming() {
        super("Anchor Farming", "Anchor Farming", ModuleCategory.MISC);
        setup(rtpCommand, sellCommand, scanRadius, rtpTimeoutMin, autoEat, esp);
    }

    public static AnchorFarming getInstance() {
        return Instance.get(AnchorFarming.class);
    }

    @Override
    public void activate() {
        baritone = BaritoneCompat.getPrimaryBaritone();
        previousAllowBreak = BaritoneCompat.getBooleanSetting("allowBreak");
        previousAllowSprint = BaritoneCompat.getBooleanSetting("allowSprint");
        previousAllowParkour = BaritoneCompat.getBooleanSetting("allowParkour");
        previousAllowParkourAscend = BaritoneCompat.getBooleanSetting("allowParkourAscend");
        previousAllowParkourPlace = BaritoneCompat.getBooleanSetting("allowParkourPlace");
        foundAnchors.clear();
        minedAnchors.clear();
        currentTarget = null;
        pendingPickupPos = null;
        isEating = false;
        previousSlotBeforeEat = -1;
        state = State.SEARCHING;
        long now = System.currentTimeMillis();
        lastFoundAnchorTime = now;
        lastScanTime = 0L;
        lastRtpTime = 0L;
        sellStartTime = 0L;
        lastSellSlotClickTime = 0L;
        mineStartTime = 0L;
        pickupStartTime = 0L;
        targetPathStartTime = 0L;
        targetProgressTime = 0L;
        lastTargetPathPosition = null;

        if (mc.player == null) return;

        if (!hasPickaxe()) {
            notifyMessage("§cДля работы модуля необходима кирка с прочностью > 5% в хотбаре или инвентаре!");
            setState(false);
            return;
        }
        if (!hasFood()) {
            notifyMessage("§cДля работы модуля необходима еда в хотбаре или инвентаре!");
            setState(false);
            return;
        }

        configureBaritone(true);
        notifyMessage("§aМодуль запущен! Начинаем поиск якорей возрождения...");
    }

    @Override
    public void deactivate() {
        stopEating();
        if (baritone != null) {
            BaritoneCompat.cancelMining(baritone);
            BaritoneCompat.cancelPathing(baritone);
        }
        configureBaritone(false);
        foundAnchors.clear();
        minedAnchors.clear();
        currentTarget = null;
        pendingPickupPos = null;
        resetTargetPath();
        notifyMessage("§7Модуль остановлен.");
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (mc.world == null || event.isSend()) return;

        Packet<?> packet = event.getPacket();
        if (packet instanceof BlockUpdateS2CPacket blockUpdate) {
            handleBlockUpdate(blockUpdate.getPos(), blockUpdate.getState().getBlock());
        } else if (packet instanceof ChunkDeltaUpdateS2CPacket chunkDelta) {
            chunkDelta.visitUpdates((pos, blockState) -> handleBlockUpdate(pos, blockState.getBlock()));
        }
    }

    private void handleBlockUpdate(BlockPos pos, net.minecraft.block.Block block) {
        BlockPos immutable = pos.toImmutable();
        if (block == Blocks.RESPAWN_ANCHOR) {
            if (!minedAnchors.contains(immutable)) {
                foundAnchors.add(immutable);
                lastFoundAnchorTime = System.currentTimeMillis();
            }
        } else {
            foundAnchors.remove(immutable);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;

        long now = System.currentTimeMillis();

        if (!hasPickaxe()) {
            notifyMessage("§cКирка сломалась или отсутствует! Выключаем модуль.");
            setState(false);
            return;
        }
        if (!hasFood()) {
            notifyMessage("§cЗакончилась еда! Выключаем модуль.");
            setState(false);
            return;
        }

        if (autoEat.isValue()) {
            if (isEating || mc.player.getHungerManager().getFoodLevel() <= 16) {
                if (handleEating()) {
                    return;
                }
            }
        }

        if (countAnchorsInInventory() > 0) {
            handleSelling(now);
            return;
        } else if (state == State.SELLING) {
            if (mc.currentScreen instanceof HandledScreen) {
                mc.player.closeHandledScreen();
            }
            state = State.SEARCHING;
            lastFoundAnchorTime = now;
            currentTarget = null;
        }

        if (state == State.WAITING_RTP) {
            if (now - lastRtpTime < 4000L) {
                return;
            }
            state = State.SEARCHING;
            lastFoundAnchorTime = now;
            foundAnchors.clear();
            currentTarget = null;
        }

        if (state == State.PICKING_UP) {
            handlePickup(now);
            return;
        }

        if (now - lastScanTime >= 1500L && scanning.compareAndSet(false, true)) {
            lastScanTime = now;
            int radius = Math.round(scanRadius.getValue());
            BlockPos playerCenter = mc.player.getBlockPos();
            scanner.execute(() -> {
                try {
                    scanAnchorsAsync(playerCenter, radius);
                } finally {
                    scanning.set(false);
                }
            });
        }

        long timeoutMs = (long) (rtpTimeoutMin.getValue() * 60_000L);
        if (now - lastFoundAnchorTime >= timeoutMs) {
            notifyMessage("§eЗа " + Math.round(rtpTimeoutMin.getValue()) + " мин. якорей не найдено. Телепортируемся на /rtp...");
            performRtp(now);
            return;
        }

        purgeInvalidAnchors();

        if (currentTarget != null && !minedAnchors.contains(currentTarget)
                && mc.world.getChunkManager().isChunkLoaded(currentTarget.getX() >> 4, currentTarget.getZ() >> 4)
                && !mc.world.getBlockState(currentTarget).isOf(Blocks.RESPAWN_ANCHOR)) {
            beginPickup(currentTarget, now);
        } else if (currentTarget != null && minedAnchors.contains(currentTarget)) {
            currentTarget = null;
            resetTargetPath();
        }

        if (state == State.PICKING_UP) {
            handlePickup(now);
            return;
        }

        if (currentTarget == null && !foundAnchors.isEmpty()) {
            currentTarget = foundAnchors.stream()
                    .filter(pos -> !minedAnchors.contains(pos))
                    .min(Comparator.comparingDouble(pos -> mc.player.getBlockPos().getSquaredDistance(pos)))
                    .orElse(null);
            if (currentTarget != null) {
                lastFoundAnchorTime = now;
                resetTargetPath();
                BaritoneCompat.cancelPathing(baritone);
            }
        }

        if (currentTarget != null) {
            double reach = mc.player.getBlockInteractionRange();
            BlockHitResult visibleHit = visibleAnchorFace(currentTarget, reach);
            if (visibleHit != null) {
                state = State.MINING;
                handleMining(currentTarget, visibleHit, now);
            } else {
                if (state == State.MINING) {
                    mc.interactionManager.cancelBlockBreaking();
                }
                state = State.GOING_TO_ANCHOR;
                mineStartTime = 0L;
                navigateToTarget(now);
            }
        } else {
            state = State.SEARCHING;
            if (!BaritoneCompat.isPathing(baritone)) {
                wanderAround();
            }
        }
    }

    private BlockHitResult visibleAnchorFace(BlockPos target, double reach) {
        Vec3d eye = mc.player.getEyePos();
        return java.util.Arrays.stream(Direction.values())
                .map(side -> Vec3d.ofCenter(target).add(side.getOffsetX() * 0.45D,
                        side.getOffsetY() * 0.45D, side.getOffsetZ() * 0.45D))
                .filter(point -> eye.distanceTo(point) <= reach)
                .map(point -> mc.world.raycast(new RaycastContext(eye, point,
                        RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player)))
                .filter(hit -> hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target))
                .min(Comparator.comparingDouble(hit -> eye.squaredDistanceTo(hit.getPos())))
                .orElse(null);
    }

    private void handleMining(BlockPos target, BlockHitResult hit, long now) {
        ensurePickaxeSelected();

        if (mineStartTime == 0L) {
            mineStartTime = now;
        }

        BaritoneCompat.cancelPathing(baritone);

        mc.interactionManager.updateBlockBreakingProgress(target, hit.getSide());
        mc.player.swingHand(Hand.MAIN_HAND);

        if (!mc.world.getBlockState(target).isOf(Blocks.RESPAWN_ANCHOR)) {
            minedAnchors.add(target);
            foundAnchors.remove(target);
            currentTarget = null;
            mineStartTime = 0L;
            beginPickup(target, now);
            notifyMessage("§aЯкорь успешно добыт! Подбираем лут...");
        }
    }

    private void beginPickup(BlockPos target, long now) {
        minedAnchors.add(target.toImmutable());
        foundAnchors.remove(target);
        currentTarget = null;
        resetTargetPath();
        mineStartTime = 0L;
        pendingPickupPos = target.toImmutable();
        pickupStartTime = now;
        state = State.PICKING_UP;
        BaritoneCompat.cancelPathing(baritone);
    }

    private void navigateToTarget(long now) {
        if (baritone == null || currentTarget == null) return;

        BlockPos playerPos = mc.player.getBlockPos().toImmutable();
        if (lastTargetPathPosition == null || !lastTargetPathPosition.equals(playerPos)) {
            lastTargetPathPosition = playerPos;
            targetProgressTime = now;
        }

        boolean pathing = BaritoneCompat.isPathing(baritone);
        boolean retry = targetPathStartTime == 0L
                || (!pathing && now - targetPathStartTime >= 1500L)
                || (pathing && now - targetProgressTime >= 7000L);
        if (!retry) return;

        if (pathing) BaritoneCompat.cancelPathing(baritone);
        BaritoneCompat.goNear(baritone, currentTarget, 1);
        targetPathStartTime = now;
        targetProgressTime = now;
        lastTargetPathPosition = playerPos;
    }

    private void resetTargetPath() {
        targetPathStartTime = 0L;
        targetProgressTime = 0L;
        lastTargetPathPosition = null;
    }

    private void handlePickup(long now) {
        if (pendingPickupPos == null || now - pickupStartTime >= 6000L) {
            pendingPickupPos = null;
            state = State.SEARCHING;
            return;
        }

        ItemEntity drop = mc.world.getEntitiesByClass(ItemEntity.class,
                        new Box(pendingPickupPos).expand(6.0D),
                        item -> item.isAlive() && item.getStack().isOf(Items.RESPAWN_ANCHOR))
                .stream()
                .min(Comparator.comparingDouble(mc.player::squaredDistanceTo))
                .orElse(null);
        if (drop == null) return;

        if (mc.player.squaredDistanceTo(drop) <= 2.25D) {
            BaritoneCompat.cancelPathing(baritone);
            return;
        }
        if (!BaritoneCompat.isPathing(baritone)) {
            BaritoneCompat.goNear(baritone, drop.getBlockPos(), 0);
        }
    }

    private void handleSelling(long now) {
        if (baritone != null) {
            BaritoneCompat.cancelPathing(baritone);
            BaritoneCompat.cancelMining(baritone);
        }

        state = State.SELLING;

        if (!(mc.currentScreen instanceof HandledScreen<?> handledScreen)) {
            if (now - sellStartTime > 2000L) {
                sellStartTime = now;
                String cmd = sellCommand.getText().trim();
                if (cmd.startsWith("/")) cmd = cmd.substring(1);
                if (!cmd.isEmpty()) {
                    mc.player.networkHandler.sendChatCommand(cmd);
                    notifyMessage("§eОткрываем меню продажи /" + cmd + "...");
                }
            }
            return;
        }

        ScreenHandler handler = handledScreen.getScreenHandler();
        if (handler == null) return;

        if (now - lastSellSlotClickTime < 120L) {
            return;
        }

        Slot anchorSlot = null;
        for (Slot slot : handler.slots) {
            if (slot.inventory == mc.player.getInventory()) {
                if (slot.hasStack() && slot.getStack().isOf(Items.RESPAWN_ANCHOR)) {
                    anchorSlot = slot;
                    break;
                }
            }
        }

        if (anchorSlot != null) {
            lastSellSlotClickTime = now;
            mc.interactionManager.clickSlot(handler.syncId, anchorSlot.id, 0, SlotActionType.QUICK_MOVE, mc.player);
            return;
        }

        Slot confirmSlot = findSellConfirmButton(handler);
        if (confirmSlot != null) {
            lastSellSlotClickTime = now;
            mc.interactionManager.clickSlot(handler.syncId, confirmSlot.id, 0, SlotActionType.PICKUP, mc.player);
        }

        mc.player.closeHandledScreen();
        notifyMessage("§aЯкоря успешно сданы в /sell!");
        lastFoundAnchorTime = now;
        state = State.SEARCHING;
    }

    private Slot findSellConfirmButton(ScreenHandler handler) {
        for (Slot slot : handler.slots) {
            if (slot.inventory != mc.player.getInventory() && slot.hasStack()) {
                ItemStack stack = slot.getStack();
                String name = stack.getName().getString().toLowerCase();
                if (name.contains("продать") || name.contains("sell") || name.contains("подтвердить")
                        || stack.isOf(Items.EMERALD) || stack.isOf(Items.LIME_STAINED_GLASS_PANE)) {
                    return slot;
                }
            }
        }
        return null;
    }

    private void performRtp(long now) {
        if (baritone != null) {
            BaritoneCompat.cancelPathing(baritone);
            BaritoneCompat.cancelMining(baritone);
        }
        String cmd = rtpCommand.getText().trim();
        if (cmd.startsWith("/")) cmd = cmd.substring(1);
        if (!cmd.isEmpty()) {
            mc.player.networkHandler.sendChatCommand(cmd);
        }
        lastRtpTime = now;
        lastFoundAnchorTime = now;
        state = State.WAITING_RTP;
        currentTarget = null;
        foundAnchors.clear();
    }

    private void wanderAround() {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int dx = rnd.nextInt(-45, 46);
        int dz = rnd.nextInt(-45, 46);
        if (Math.abs(dx) < 15) dx = dx >= 0 ? 25 : -25;
        if (Math.abs(dz) < 15) dz = dz >= 0 ? 25 : -25;
        int targetX = mc.player.getBlockX() + dx;
        int targetZ = mc.player.getBlockZ() + dz;
        BaritoneCompat.goXZ(baritone, targetX, targetZ);
    }

    private void scanAnchorsAsync(BlockPos center, int radius) {
        net.minecraft.client.world.ClientWorld world = mc.world;
        if (world == null) return;
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        int minX = center.getX() - radius;
        int maxX = center.getX() + radius;
        int minY = Math.max(world.getBottomY(), center.getY() - 32);
        int maxY = Math.min(world.getBottomY() + world.getHeight() - 1, center.getY() + 32);
        int minZ = center.getZ() - radius;
        int maxZ = center.getZ() + radius;

        int minChunkX = minX >> 4;
        int maxChunkX = maxX >> 4;
        int minChunkZ = minZ >> 4;
        int maxChunkZ = maxZ >> 4;

        for (int cx = minChunkX; cx <= maxChunkX && isState(); cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ && isState(); cz++) {
                if (mc.world != world) return;
                net.minecraft.world.chunk.WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz, false);
                if (chunk == null) continue;
                int startX = Math.max(minX, cx << 4);
                int endX = Math.min(maxX, (cx << 4) + 15);
                int startZ = Math.max(minZ, cz << 4);
                int endZ = Math.min(maxZ, (cz << 4) + 15);

                for (int x = startX; x <= endX; x++) {
                    for (int z = startZ; z <= endZ; z++) {
                        for (int y = minY; y <= maxY; y++) {
                            mutable.set(x, y, z);
                            if (chunk.getBlockState(mutable).isOf(Blocks.RESPAWN_ANCHOR)) {
                                BlockPos immutable = mutable.toImmutable();
                                if (!minedAnchors.contains(immutable)) {
                                    foundAnchors.add(immutable);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void purgeInvalidAnchors() {
        if (mc.world == null) return;
        foundAnchors.removeIf(pos -> {
            if (minedAnchors.contains(pos)) return true;
            if (mc.world.getChunkManager().isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
                return !mc.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR);
            }
            return false;
        });
    }

    private boolean handleEating() {
        if (mc.player.getHungerManager().getFoodLevel() >= 20) {
            stopEating();
            return false;
        }

        int foodSlot = findHotbarFoodSlot();
        if (foodSlot < 0) {
            int invFoodSlot = findInventoryFoodSlot();
            if (invFoodSlot >= 0) {
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, invFoodSlot, 8, SlotActionType.SWAP, mc.player);
                foodSlot = 8;
            } else {
                stopEating();
                return false;
            }
        }

        if (!isEating) {
            isEating = true;
            previousSlotBeforeEat = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(foodSlot);
            if (baritone != null) {
                BaritoneCompat.pausePathing(baritone);
            }
        }

        mc.options.useKey.setPressed(true);
        if (!mc.player.isUsingItem()) {
            ActionResult result = mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            if (result.isAccepted()) {
                mc.player.setCurrentHand(Hand.MAIN_HAND);
            }
        }
        return true;
    }

    private void stopEating() {
        if (!isEating) return;
        if (mc.options != null) {
            mc.options.useKey.setPressed(false);
        }
        if (mc.player != null && previousSlotBeforeEat >= 0) {
            mc.player.getInventory().setSelectedSlot(previousSlotBeforeEat);
        }
        isEating = false;
        previousSlotBeforeEat = -1;
        if (baritone != null) {
            BaritoneCompat.resumePathing(baritone);
        }
    }

    private boolean hasPickaxe() {
        if (mc.player == null) return false;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (isGoodPickaxe(stack)) return true;
        }
        return false;
    }

    private boolean isGoodPickaxe(ItemStack stack) {
        if (stack.isEmpty() || !stack.isIn(ItemTags.PICKAXES)) return false;
        if (stack.isDamageable()) {
            int remaining = stack.getMaxDamage() - stack.getDamage();
            return remaining > stack.getMaxDamage() * 0.05D;
        }
        return true;
    }

    private void ensurePickaxeSelected() {
        if (mc.player == null) return;
        int hotbarPick = -1;
        int bestPriority = -1;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (isGoodPickaxe(stack)) {
                int priority = stack.isOf(Items.NETHERITE_PICKAXE) ? 3 : (stack.isOf(Items.DIAMOND_PICKAXE) ? 2 : 1);
                if (priority > bestPriority) {
                    bestPriority = priority;
                    hotbarPick = i;
                }
            }
        }

        if (hotbarPick >= 0) {
            mc.player.getInventory().setSelectedSlot(hotbarPick);
            return;
        }

        for (int i = 9; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (isGoodPickaxe(stack)) {
                int selected = mc.player.getInventory().getSelectedSlot();
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, i, selected, SlotActionType.SWAP, mc.player);
                break;
            }
        }
    }

    private boolean hasFood() {
        if (mc.player == null) return false;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.get(DataComponentTypes.FOOD) != null) return true;
        }
        return false;
    }

    private int findHotbarFoodSlot() {
        if (mc.player == null) return -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.get(DataComponentTypes.FOOD) != null) return i;
        }
        return -1;
    }

    private int findInventoryFoodSlot() {
        if (mc.player == null) return -1;
        for (int i = 9; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.get(DataComponentTypes.FOOD) != null) return i;
        }
        return -1;
    }

    private int countAnchorsInInventory() {
        if (mc.player == null) return 0;
        int count = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.isOf(Items.RESPAWN_ANCHOR)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private void configureBaritone(boolean enable) {
        if (baritone == null) return;
        BaritoneCompat.setBooleanSetting("allowBreak", false);
        BaritoneCompat.setSetting("allowSprint", true);
        BaritoneCompat.setSetting("allowParkour", false);
        BaritoneCompat.setSetting("allowParkourAscend", false);
        BaritoneCompat.setSetting("allowParkourPlace", false);
        if (!enable) {
            BaritoneCompat.cancelMining(baritone);
            BaritoneCompat.cancelPathing(baritone);
            if (previousAllowBreak != null) {
                BaritoneCompat.setBooleanSetting("allowBreak", previousAllowBreak);
            }
            if (previousAllowSprint != null) {
                BaritoneCompat.setBooleanSetting("allowSprint", previousAllowSprint);
            }
            if (previousAllowParkour != null) {
                BaritoneCompat.setBooleanSetting("allowParkour", previousAllowParkour);
            }
            if (previousAllowParkourAscend != null) {
                BaritoneCompat.setBooleanSetting("allowParkourAscend", previousAllowParkourAscend);
            }
            if (previousAllowParkourPlace != null) {
                BaritoneCompat.setBooleanSetting("allowParkourPlace", previousAllowParkourPlace);
            }
        }
    }

    private void notifyMessage(String text) {
        if (mc.inGameHud != null) {
            mc.inGameHud.getChatHud().addMessage(
                    QuickLogger.clientMessage(Text.literal(text).formatted(Formatting.GRAY)));
        }
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (!esp.isValue() || mc.world == null || mc.player == null) return;

        for (BlockPos pos : foundAnchors) {
            if (minedAnchors.contains(pos)) continue;
            boolean isTarget = pos.equals(currentTarget);
            int color = isTarget ? 0xCC00FF88 : 0xCCAA00FF;
            float lineWidth = isTarget ? 2.2F : 1.4F;
            Render3DUtil.drawBox(new Box(pos), color, lineWidth, true, true, false);
        }
    }
}
