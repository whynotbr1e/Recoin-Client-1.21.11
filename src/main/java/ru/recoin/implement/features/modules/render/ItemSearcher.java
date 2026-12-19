package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ItemSearcher extends Module {
    static int SEARCH_RADIUS = 20;
    static int WALK_SEARCH_RADIUS = 6;
    static int WALK_SEARCH_Y = 3;
    static double OPEN_DISTANCE = 4.6D;
    static int FOUND_COLOR = 0x9000FF66;

    Set<BlockPos> foundContainers = ConcurrentHashMap.newKeySet();
    Set<BlockPos> queuedContainers = ConcurrentHashMap.newKeySet();
    Queue<BlockPos> containerQueue = new ArrayDeque<>();
    Set<BlockPos> checkedContainers = ConcurrentHashMap.newKeySet();

    @NonFinal
    Item targetItem = Items.AIR;
    @NonFinal
    String targetName = "";
    @NonFinal
    BlockPos currentTarget;
    @NonFinal
    BlockPos currentWalkPos;
    @NonFinal
    boolean searching;
    @NonFinal
    boolean baritoneAvailable;
    @NonFinal
    boolean sentGoto;
    @NonFinal
    boolean baritoneConfigured;
    @NonFinal
    boolean manualWalking;
    @NonFinal
    int totalContainers;
    @NonFinal
    int foundItemCount;
    @NonFinal
    long nextActionAt;
    @NonFinal
    long openDeadline;
    @NonFinal
    long lastGotoAt;
    @NonFinal
    long navigationStartedAt;
    @NonFinal
    double lastWalkDistance;

    public ItemSearcher() {
        super("ItemSearcher", "Item Searcher", ModuleCategory.RENDER);
    }

    public static ItemSearcher getInstance() {
        return Instance.get(ItemSearcher.class);
    }

    public void startSearch(Item item, String name) {
        targetItem = item;
        targetName = name;
        foundContainers.clear();
        queuedContainers.clear();
        checkedContainers.clear();
        containerQueue.clear();
        currentTarget = null;
        currentWalkPos = null;
        sentGoto = false;
        baritoneConfigured = false;
        manualWalking = false;
        foundItemCount = 0;
        baritoneAvailable = isBaritoneAvailable();
        collectContainers();
        totalContainers = containerQueue.size();
        searching = totalContainers > 0;
        nextActionAt = System.currentTimeMillis();
        openDeadline = 0L;
        lastGotoAt = 0L;
        navigationStartedAt = 0L;
        lastWalkDistance = Double.MAX_VALUE;

        if (!isState()) {
            setState(true);
        }

        sendChat(Text.literal("[ItemSearcher] ").formatted(Formatting.AQUA)
                .append(Text.literal("Контейнеров рядом: ").formatted(Formatting.GRAY))
                .append(Text.literal(String.valueOf(totalContainers)).formatted(Formatting.WHITE)));

        if (!searching) {
            finishSearch();
        }
    }

    @Override
    public void deactivate() {
        foundContainers.clear();
        queuedContainers.clear();
        checkedContainers.clear();
        containerQueue.clear();
        currentTarget = null;
        currentWalkPos = null;
        searching = false;
        baritoneConfigured = false;
        manualWalking = false;
        foundItemCount = 0;
        targetItem = Items.AIR;
        targetName = "";
        stopManualWalking();
        stopBaritone();
        super.deactivate();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!searching || mc.player == null || mc.world == null || mc.interactionManager == null) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now < nextActionAt && !manualWalking) {
            return;
        }

        if (currentTarget != null && mc.currentScreen instanceof HandledScreen<?> screen) {
            stopManualWalking();
            int foundInContainer = checkOpenedContainer(screen);
            mc.player.closeHandledScreen();
            finishCurrentTarget();
            sendProgressLog(foundInContainer);
            nextActionAt = now + 250L;
            return;
        }

        if (currentTarget != null && openDeadline > 0L) {
            if (now > openDeadline) {
                sendChat(Text.literal("[ItemSearcher] Не смог открыть контейнер: ")
                        .formatted(Formatting.YELLOW)
                        .append(Text.literal(currentTarget.toShortString()).formatted(Formatting.GRAY)));
                finishCurrentTarget();
                nextActionAt = now + 150L;
            }
            return;
        }

        if (currentTarget == null) {
            currentTarget = pollNextContainer();
            currentWalkPos = null;
            sentGoto = false;
            manualWalking = false;
            navigationStartedAt = 0L;
            lastWalkDistance = Double.MAX_VALUE;
            openDeadline = 0L;
            if (currentTarget == null) {
                finishSearch();
                return;
            }
        }

        if (mc.currentScreen != null) {
            return;
        }

        if (isNear(currentTarget)) {
            if (sentGoto) {
                stopBaritone();
                sentGoto = false;
            }
            stopManualWalking();
            openCurrentTarget(now);
            return;
        }

        if (false && !baritoneAvailable) {
            sendChat(Text.literal("[ItemSearcher] Baritone не найден, пропускаю дальний контейнер: ")
                    .formatted(Formatting.RED)
                    .append(Text.literal(currentTarget.toShortString()).formatted(Formatting.GRAY)));
            finishCurrentTarget();
            nextActionAt = now + 150L;
            return;
        }

        if (!sentGoto) {
            configureBaritoneForSafeWalking();
            currentWalkPos = findWalkPos(currentTarget);
            if (currentWalkPos == null) {
                sendChat(Text.literal("[ItemSearcher] ").formatted(Formatting.AQUA)
                        .append(Text.literal("Не нашёл точку подхода к контейнеру: ").formatted(Formatting.YELLOW))
                        .append(Text.literal(currentTarget.toShortString()).formatted(Formatting.GRAY)));
                finishCurrentTarget();
                nextActionAt = now + 150L;
                return;
            }
            if (!baritoneAvailable || isContainerFloor(currentWalkPos)) {
                manualWalking = true;
                sentGoto = true;
                navigationStartedAt = now;
                lastWalkDistance = distanceToWalkPos();
                sendChat(Text.literal("[ItemSearcher] ").formatted(Formatting.AQUA)
                        .append(Text.literal("Иду сам по контейнерам к: ").formatted(Formatting.YELLOW))
                        .append(Text.literal(currentWalkPos.toShortString()).formatted(Formatting.GRAY)));
                manualWalkTo(currentWalkPos);
                return;
            }

            sendBaritone("#goto " + currentWalkPos.getX() + " " + currentWalkPos.getY() + " " + currentWalkPos.getZ());
            sentGoto = true;
            lastGotoAt = now;
            navigationStartedAt = now;
            lastWalkDistance = distanceToWalkPos();
            nextActionAt = now + 250L;
            return;
        }

        double distance = distanceToWalkPos();
        if (!manualWalking && now - navigationStartedAt > 2_000L && distance >= lastWalkDistance - 0.15D) {
            manualWalking = true;
            stopBaritone();
            sendChat(Text.literal("[ItemSearcher] ").formatted(Formatting.AQUA)
                    .append(Text.literal("Baritone завис, иду сам к: ").formatted(Formatting.YELLOW))
                    .append(Text.literal(currentWalkPos.toShortString()).formatted(Formatting.GRAY)));
        }
        lastWalkDistance = Math.min(lastWalkDistance, distance);

        if (manualWalking) {
            manualWalkTo(currentWalkPos);
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null || foundContainers.isEmpty()) {
            return;
        }

        for (Iterator<BlockPos> iterator = foundContainers.iterator(); iterator.hasNext(); ) {
            BlockPos pos = iterator.next();
            if (mc.world.getBlockEntity(pos) == null) {
                iterator.remove();
                continue;
            }

            Render3DUtil.drawBlockBox(pos, FOUND_COLOR, 2.0F, true, true, true);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        foundContainers.clear();
        queuedContainers.clear();
        checkedContainers.clear();
        containerQueue.clear();
        currentTarget = null;
        searching = false;
        baritoneConfigured = false;
        foundItemCount = 0;
    }

    private void collectContainers() {
        List<BlockPos> containers = new ArrayList<>();
        BlockPos center = mc.player.getBlockPos();
        int minX = (center.getX() - SEARCH_RADIUS) >> 4, maxX = (center.getX() + SEARCH_RADIUS) >> 4;
        int minZ = (center.getZ() - SEARCH_RADIUS) >> 4, maxZ = (center.getZ() + SEARCH_RADIUS) >> 4;
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                var chunk = mc.world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;
                // Includes pending block entities that are not instantiated yet.
                for (BlockPos pos : chunk.getBlockEntityPositions()) {
                    if (Math.abs(pos.getX() - center.getX()) > SEARCH_RADIUS
                            || Math.abs(pos.getY() - center.getY()) > SEARCH_RADIUS
                            || Math.abs(pos.getZ() - center.getZ()) > SEARCH_RADIUS
                            || !isInSearchRadius(pos)) continue;
                    if (mc.world.getBlockEntity(pos) instanceof Inventory && queuedContainers.add(pos)) {
                        containers.add(pos);
                    }
                }
            }
        }
        // Reproduce the old x/y/z traversal order even for equidistant containers.
        containers.sort(Comparator.comparingDouble((BlockPos pos) -> pos.getSquaredDistance(center))
                .thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getY).thenComparingInt(BlockPos::getZ));
        containerQueue.addAll(containers);
    }

    private BlockPos pollNextContainer() {
        while (!containerQueue.isEmpty()) {
            BlockPos pos = containerQueue.poll();
            if (pos != null && !checkedContainers.contains(pos) && mc.world.getBlockEntity(pos) instanceof Inventory) {
                return pos;
            }
        }
        return null;
    }

    private void openCurrentTarget(long now) {
        Direction side = getInteractSide(currentTarget);
        BlockHitResult hit = new BlockHitResult(
                currentTarget.toCenterPos().add(side.getOffsetX() * 0.5D, side.getOffsetY() * 0.5D, side.getOffsetZ() * 0.5D),
                side,
                currentTarget,
                false
        );

        Angle angle = AngleUtil.calculateAngle(hit.getPos());
        mc.player.setYaw(angle.getYaw());
        mc.player.setPitch(angle.getPitch());

        ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        if (result.isAccepted()) {
            mc.player.swingHand(Hand.MAIN_HAND);
            mc.player.networkHandler.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
        }
        openDeadline = now + 1_500L;
        nextActionAt = now + 100L;
    }

    private int checkOpenedContainer(HandledScreen<?> screen) {
        int count = 0;
        int containerSlots = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty() && stack.isOf(targetItem)) {
                count += stack.getCount();
            }
        }

        if (count > 0 && currentTarget != null) {
            foundContainers.add(currentTarget.toImmutable());
            foundItemCount += count;
        }

        return count;
    }

    private void finishCurrentTarget() {
        if (currentTarget != null) {
            markChecked(currentTarget);
        }
        stopManualWalking();
        currentTarget = null;
        currentWalkPos = null;
        openDeadline = 0L;
        sentGoto = false;
    }

    private void finishSearch() {
        searching = false;
        stopManualWalking();
        stopBaritone();

        int checked = checkedContainers.size();
        int found = foundContainers.size();

        Text message = Text.literal("[ItemSearcher] ").formatted(Formatting.AQUA)
                .append(Text.literal("Проверено: ").formatted(Formatting.GRAY))
                .append(Text.literal(checked + "/" + totalContainers).formatted(Formatting.WHITE))
                .append(Text.literal(", найдено: ").formatted(Formatting.GRAY))
                .append(Text.literal(String.valueOf(found)).formatted(found > 0 ? Formatting.GREEN : Formatting.RED));
        sendChat(message);
        sendChat(Text.literal("[ItemSearcher] ").formatted(Formatting.AQUA)
                .append(Text.literal("Итог: проверено ").formatted(Formatting.GRAY))
                .append(Text.literal(checked + "/" + totalContainers).formatted(Formatting.WHITE))
                .append(Text.literal(", контейнеров с предметом ").formatted(Formatting.GRAY))
                .append(Text.literal(String.valueOf(found)).formatted(found > 0 ? Formatting.GREEN : Formatting.RED))
                .append(Text.literal(", предметов всего ").formatted(Formatting.GRAY))
                .append(Text.literal(String.valueOf(foundItemCount)).formatted(foundItemCount > 0 ? Formatting.GREEN : Formatting.RED)));

        if (found > 0) {
            Notifications.getInstance().addList(Text.literal("ItemSearcher: найдено ")
                    .append(Text.literal(String.valueOf(found)).formatted(Formatting.GREEN))
                    .append(Text.literal(" контейнер(ов)")), 3000, targetItem);
        } else {
            Notifications.getInstance().addList(Text.literal("ItemSearcher: ")
                    .append(Text.literal(targetName).formatted(Formatting.RED))
                    .append(Text.literal(" не найден")), 3000, targetItem);
            setState(false);
        }
    }

    private boolean isInSearchRadius(BlockPos pos) {
        return mc.player != null && pos.isWithinDistance(mc.player.getEntityPos(), SEARCH_RADIUS);
    }

    private boolean isNear(BlockPos pos) {
        return mc.player != null && pos.toCenterPos().squaredDistanceTo(mc.player.getEyePos()) <= OPEN_DISTANCE * OPEN_DISTANCE;
    }

    private Direction getInteractSide(BlockPos pos) {
        if (mc.player == null) {
            return Direction.UP;
        }

        return Direction.getFacing(
                mc.player.getEyePos().x - pos.getX() - 0.5D,
                mc.player.getEyePos().y - pos.getY() - 0.5D,
                mc.player.getEyePos().z - pos.getZ() - 0.5D
        );
    }

    private BlockPos findWalkPos(BlockPos container) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;

        BlockPos player = mc.player.getBlockPos();
        double eye = mc.player.getEyeHeight(mc.player.getPose());
        BlockPos.Mutable candidate = new BlockPos.Mutable();
        for (int x = -WALK_SEARCH_RADIUS; x <= WALK_SEARCH_RADIUS; x++) {
            for (int y = -WALK_SEARCH_Y; y <= WALK_SEARCH_Y; y++) {
                for (int z = -WALK_SEARCH_RADIUS; z <= WALK_SEARCH_RADIUS; z++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    candidate.set(container.getX() + x, container.getY() + y, container.getZ() + z);
                    double distance = candidate.getSquaredDistance(player);
                    if (distance >= bestDistance) continue;
                    double dy = (candidate.getY() + 0.5D + eye) - (container.getY() + 0.5D);
                    if (x * x + dy * dy + z * z > OPEN_DISTANCE * OPEN_DISTANCE) continue;
                    if (canStandAt(candidate)) {
                        bestDistance = distance;
                        best = candidate.toImmutable();
                    }
                }
            }
        }

        return best;
    }

    private boolean canStandAt(BlockPos pos) {
        if (mc.world == null) {
            return false;
        }

        return mc.world.getBlockState(pos).isAir()
                && mc.world.getBlockState(pos.up()).isAir()
                && !mc.world.getBlockState(pos.down()).isAir();
    }


    private boolean isContainerFloor(BlockPos walkPos) {
        return mc.world != null && mc.world.getBlockEntity(walkPos.down()) instanceof Inventory;
    }

    private double distanceToWalkPos() {
        if (mc.player == null || currentWalkPos == null) {
            return Double.MAX_VALUE;
        }

        return mc.player.getEntityPos().squaredDistanceTo(currentWalkPos.toCenterPos());
    }

    private void manualWalkTo(BlockPos walkPos) {
        if (mc.player == null || walkPos == null) {
            stopManualWalking();
            return;
        }

        Vec3d target = walkPos.toCenterPos();
        Angle angle = AngleUtil.calculateAngle(target);
        mc.player.setYaw(angle.getYaw());
        mc.player.setPitch(0.0F);

        mc.options.forwardKey.setPressed(true);
        mc.options.sprintKey.setPressed(true);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);

        boolean shouldJump = mc.player.horizontalCollision || target.y > mc.player.getY() + 0.3D;
        mc.options.jumpKey.setPressed(shouldJump);

        Vec3d forward = angle.toVector();
        Vec3d currentVelocity = mc.player.getVelocity();
        mc.player.setVelocity(
                forward.x * 0.22D,
                currentVelocity.y,
                forward.z * 0.22D
        );

        if (mc.player.getEntityPos().squaredDistanceTo(target) <= 1.0D) {
            stopManualWalking();
        }
    }

    private void stopManualWalking() {
        manualWalking = false;
        if (mc.options == null) {
            return;
        }

        mc.options.forwardKey.setPressed(false);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
        mc.options.sprintKey.setPressed(false);
    }

    private void sendProgressLog(int foundInContainer) {
        sendChat(Text.literal("[ItemSearcher] ").formatted(Formatting.AQUA)
                .append(Text.literal("Проверено: ").formatted(Formatting.GRAY))
                .append(Text.literal(checkedContainers.size() + "/" + totalContainers).formatted(Formatting.WHITE))
                .append(Text.literal(", в этом контейнере: ").formatted(Formatting.GRAY))
                .append(Text.literal(String.valueOf(foundInContainer)).formatted(foundInContainer > 0 ? Formatting.GREEN : Formatting.RED))
                .append(Text.literal(", всего предметов: ").formatted(Formatting.GRAY))
                .append(Text.literal(String.valueOf(foundItemCount)).formatted(foundItemCount > 0 ? Formatting.GREEN : Formatting.RED)));
    }

    private void markChecked(BlockPos pos) {
        checkedContainers.add(pos.toImmutable());

        if (!(mc.world.getBlockEntity(pos) instanceof ChestBlockEntity)) {
            return;
        }

        for (Direction direction : Direction.Type.HORIZONTAL) {
            BlockPos adjacent = pos.offset(direction);
            if (mc.world.getBlockEntity(adjacent) instanceof ChestBlockEntity) {
                checkedContainers.add(adjacent.toImmutable());
            }
        }
    }

    private void configureBaritoneForSafeWalking() {
        if (!baritoneAvailable || baritoneConfigured) {
            return;
        }

        sendBaritone("#set allowBreak false");
        sendBaritone("#set allowPlace false");
        sendBaritone("#set allowInventory false");
        sendBaritone("#set allowParkour false");
        baritoneConfigured = true;
    }

    private void sendBaritone(String command) {
        if (mc.player != null && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendChatMessage(command);
        }
    }

    private void stopBaritone() {
        if (baritoneAvailable) {
            sendBaritone("#stop");
        }
    }

    private boolean isBaritoneAvailable() {
        try {
            Class.forName("baritone.api.BaritoneAPI");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void sendChat(Text text) {
        if (mc.inGameHud != null) {
            mc.inGameHud.getChatHud().addMessage(ru.recoin.common.QuickLogger.clientMessage(text));
        }
    }
}
