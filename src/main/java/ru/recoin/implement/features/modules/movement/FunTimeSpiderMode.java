package ru.recoin.implement.features.modules.movement;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.sync.ItemStackHash;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.SimulatedPlayer;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.AngleSmoothMode;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

final class FunTimeSpiderMode implements QuickImports {
    private static final RotationConfig ROTATION = new RotationConfig(new AngleSmoothMode("Spider") {
        @Override
        public Angle limitAngleChange(Angle current, Angle target, Vec3d vector, Entity entity) {
            return target;
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    }, false, false);

    private final Spider owner;
    private ClientWorld world;
    private boolean running, disabling, restoringMode;
    private boolean inventoryBorrowed, hotbarBorrowed, headSwap, offhandPrepared, bootsBorrowed;
    private int sourceSlot = -1, originalSelected = -1, offhandSlot = -1, bootsSlot = -1, bootsHotbar = -1;
    private int rotationIdleTicks = -1;
    private long lastAction, inventoryDeadline;
    private Runnable inventoryAction, beforePhysics, afterPhysics;

    FunTimeSpiderMode(Spider owner) {
        this.owner = owner;
    }

    boolean isRunning() {
        return running;
    }

    void reset() {
        RotationController.INSTANCE.release(owner);
        world = null;
        running = disabling = restoringMode = false;
        clearItem();
        offhandPrepared = bootsBorrowed = false;
        offhandSlot = bootsSlot = bootsHotbar = -1;
        rotationIdleTicks = -1;
        lastAction = inventoryDeadline = 0L;
        inventoryAction = beforePhysics = afterPhysics = null;
    }

    boolean requestDisable() {
        if (!running || mc.player == null || mc.world != world || !busy()) return false;
        disabling = true;
        return true;
    }

    void prepare(boolean selected) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || mc.world != world) {
            boolean finish = disabling;
            reset();
            if (finish) {
                owner.finishFunTimeDisable();
                return;
            }
            if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        }
        if (!running) {
            if (!selected) return;
            running = true;
            world = mc.world;
        }
        restoringMode |= !selected;
        boolean rotated = false;
        try {
            if (inventoryAction != null) {
                if (System.currentTimeMillis() < inventoryDeadline
                        || mc.player.currentScreenHandler != mc.player.playerScreenHandler
                        || PlayerInventoryComponent.isInventoryActionBusy()) {
                    stopHorizontalMovement();
                    return;
                }
                Runnable action = inventoryAction;
                inventoryAction = null;
                action.run();
            }
            clampCeiling();
            if (disabling || restoringMode) {
                if (elapsed() >= 100L && beforePhysics == null && afterPhysics == null) {
                    if (hasBorrowedItems()) {
                        scheduleInventory(this::restoreInventory);
                    } else {
                        boolean finish = disabling;
                        reset();
                        if (finish) owner.finishFunTimeDisable();
                    }
                }
                return;
            }
            if (warnMissingItem()) {
                owner.setState(false);
                return;
            }
            equipJumpBoots();
            if (inventoryAction != null || !ServerUtil.isFunTime() || elapsed() < 100L) return;
            Item item = owner.getCustomBlockItem();
            int index = findItem(item);
            Box predicted = SimulatedPlayer.simulateLocalPlayer(1).boundingBox;
            if (!offhandPrepared && offhandSlot < 0 && !mc.player.getOffHandStack().isEmpty()
                    && findWall(predicted) != null) {
                prepareOffhand();
                return;
            }
            if (!mc.player.getMainHandStack().isOf(item) && findWall(predicted) != null) {
                selectItem(index);
                return;
            }
            BlockHitResult hit = findWall(mc.player.getBoundingBox());
            double jump = mc.player.getJumpVelocity();
            if (hit == null || verticalMovement(jump).y < jump - 1.0E-5) return;
            Vec3d delta = hit.getPos().subtract(mc.player.getEyePos());
            double horizontal = Math.hypot(delta.x, delta.z);
            float yaw = horizontal < 1.0E-4 ? mc.player.getYaw()
                    : (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0F;
            float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));
            rotate(new Angle(MathHelper.wrapDegrees(yaw), MathHelper.clamp(pitch, -90.0F, 90.0F)));
            rotationIdleTicks = 0;
            rotated = true;
            beforePhysics = () -> {
                boolean swapHands = ServerUtil.getAnarchy() > 100;
                if (swapHands) swapHands();
                mc.interactionManager.sendSequencedPacket(mc.world,
                        sequence -> new PlayerInteractBlockC2SPacket(Hand.MAIN_HAND, hit, sequence));
                afterPhysics = () -> {
                    if (swapHands) swapHands();
                    Vec3d velocity = mc.player.getVelocity();
                    mc.player.setVelocity(velocity.x, mc.player.getJumpVelocity(), velocity.z);
                    mc.player.setOnGround(true);
                };
            };
            lastAction = System.currentTimeMillis();
        } finally {
            if (!rotated && running && rotationIdleTicks >= 0) {
                rotate(new Angle(mc.player.getYaw(), mc.player.getPitch()));
                if (rotationIdleTicks++ > 20) {
                    rotationIdleTicks = -1;
                    RotationController.INSTANCE.release(owner);
                }
            }
        }
    }

    void tick() {
        if (!validWorld()) return;
        Runnable action = beforePhysics;
        beforePhysics = null;
        if (action != null) action.run();
    }

    void postTick() {
        if (!validWorld()) return;
        Runnable action = afterPhysics;
        afterPhysics = null;
        if (action != null) action.run();
    }

    void input(InputEvent event) {
        if (!validWorld()) return;
        if (inventoryAction != null) event.inputNonePreservingSneak();
        if (isJumpSuppressed()) event.setJumping(true);
    }

    boolean isJumpSuppressed() {
        return running && mc.world == world && lastAction != 0L && elapsed() < 100L;
    }

    void packet(PacketEvent event) {
        if (!validWorld() || !event.isReceive() || elapsed() >= 300L) return;
        if (event.getPacket() instanceof ScreenHandlerSlotUpdateS2CPacket update
                && update.getSlot() == mc.player.getInventory().getSelectedSlot() + 36
                && update.getStack().getItem() == mc.player.getOffHandStack().getItem()) {
            event.cancel();
        }
    }

    boolean blocksHotbar() {
        return running && (inventoryBorrowed || hotbarBorrowed || sourceSlot >= 0
                || offhandPrepared || offhandSlot >= 0);
    }

    private boolean validWorld() {
        return running && mc.player != null && mc.world == world && mc.interactionManager != null;
    }

    private long elapsed() {
        return System.currentTimeMillis() - lastAction;
    }

    private boolean hasBorrowedItems() {
        return blocksHotbar() || bootsBorrowed;
    }

    private boolean busy() {
        return elapsed() < 100L || beforePhysics != null || afterPhysics != null
                || inventoryAction != null || hasBorrowedItems();
    }

    private void rotate(Angle angle) {
        RotationController.INSTANCE.rotateTo(angle, 1, ROTATION, TaskPriority.HIGH_IMPORTANCE_3, owner);
    }

    private void swapHands() {
        mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(
                PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
    }

    private BlockHitResult findWall(Box bounds) {
        Box box = bounds.contract(1.0E-5);
        Box slice = new Box(box.minX, box.minY + 0.5, box.minZ,
                box.maxX, Math.min(box.minY + 1.0, box.maxY), box.maxZ);
        for (BlockPos cell : BlockPos.iterate(slice)) {
            for (Direction direction : Direction.values()) {
                if (direction.getOffsetY() != 0) continue;
                BlockState state = mc.world.getBlockState(cell.offset(direction));
                if (state.isReplaceable() || state.onUse(mc.world, mc.player,
                        new BlockHitResult(BlockPos.ORIGIN.toCenterPos(), Direction.SOUTH, BlockPos.ORIGIN, false)).isAccepted()
                        || state.getOutlineShape(mc.world, BlockPos.ORIGIN).isEmpty()) continue;
                BlockHitResult hit = wallHit(cell, direction);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private BlockHitResult wallHit(BlockPos cell, Direction direction) {
        BlockPos support = cell.offset(direction).toImmutable();
        Vec3d eye = mc.player.getEyePos();
        Vec3d offset = Vec3d.of(direction.getVector()).multiply(1.0E-12);
        Box plane = new Box(cell).union(new Box(support)).expand(
                -Math.max(0.05, Math.abs(direction.getOffsetX())),
                -Math.max(0.05, Math.abs(direction.getOffsetY())),
                -Math.max(0.05, Math.abs(direction.getOffsetZ()))).offset(offset);
        Vec3d point = new Vec3d(MathHelper.clamp(eye.x, plane.minX, plane.maxX),
                MathHelper.clamp(eye.y, plane.minY, plane.maxY),
                MathHelper.clamp(eye.z, plane.minZ, plane.maxZ));
        BlockHitResult hit = Box.raycast(List.of(Box.from(Vec3d.ZERO)), eye, point, support);
        if (hit == null || hit.getSide().getOpposite() != direction || eye.distanceTo(point) >= 4.45) return null;
        return new BlockHitResult(hit.getPos().add(offset), hit.getSide(), support, hit.isInsideBlock());
    }

    private Vec3d verticalMovement(double velocity) {
        return Entity.adjustMovementForCollisions(mc.player, new Vec3d(0.0, velocity, 0.0),
                mc.player.getBoundingBox().contract(1.0E-5, 0.0, 1.0E-5), mc.world, List.of());
    }

    private void clampCeiling() {
        if (elapsed() >= 250L) return;
        Vec3d velocity = mc.player.getVelocity();
        if (velocity.y <= 0.0) return;
        double allowed = verticalMovement(velocity.y).y;
        if (allowed + 1.0E-5 < velocity.y) {
            mc.player.setVelocity(velocity.x, Math.max(0.0, allowed - 1.0E-4), velocity.z);
        }
    }

    private int findItem(Item item) {
        int selected = mc.player.getInventory().getSelectedSlot();
        if (mc.player.getInventory().getStack(selected).isOf(item)) return selected;
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) return i;
        }
        return mc.player.getOffHandStack().isOf(item) ? 40 : -1;
    }

    private int screenSlot(int index) {
        return mc.player.playerScreenHandler.getSlotIndex(mc.player.getInventory(), index).orElse(-1);
    }

    private boolean scheduleInventory(Runnable action) {
        if (inventoryAction != null || PlayerInventoryComponent.isInventoryActionBusy()
                || !PlayerInventoryComponent.canMove
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler) return false;
        inventoryAction = action;
        inventoryDeadline = System.currentTimeMillis() + 60L;
        stopHorizontalMovement();
        return true;
    }

    private void stopHorizontalMovement() {
        mc.player.setSprinting(false);
        mc.player.setVelocity(0.0, mc.player.getVelocity().y, 0.0);
    }

    private void selectItem(int index) {
        if (inventoryBorrowed || hotbarBorrowed || sourceSlot >= 0 || inventoryAction != null) return;
        int selected = mc.player.getInventory().getSelectedSlot();
        if (index < 9) {
            if (index != selected) {
                originalSelected = selected;
                mc.player.getInventory().setSelectedSlot(index);
                mc.interactionManager.syncSelectedSlot();
                hotbarBorrowed = true;
            }
            return;
        }
        int slot = screenSlot(index);
        if (slot < 0) return;
        sourceSlot = slot;
        originalSelected = selected;
        headSwap = !offhandPrepared && slot != mc.player.playerScreenHandler.slots.getLast().id
                && mc.player.getMainHandStack().isOf(Items.PLAYER_HEAD);
        if (!scheduleInventory(() -> {
            if (disabling || restoringMode || !mc.player.playerScreenHandler.getSlot(slot).getStack().isOf(owner.getCustomBlockItem())) {
                clearItem();
                return;
            }
            swap(slot, selected);
            if (headSwap) swap(slot, 40);
            inventoryBorrowed = true;
        })) clearItem();
    }

    private void prepareOffhand() {
        int slot = screenSlot(mc.player.getInventory().getSelectedSlot());
        if (slot < 0) return;
        offhandSlot = slot;
        if (!scheduleInventory(() -> {
            if (disabling || restoringMode) {
                offhandSlot = -1;
                return;
            }
            swap(slot, 40);
            offhandPrepared = true;
        })) offhandSlot = -1;
    }

    private void clearItem() {
        sourceSlot = originalSelected = -1;
        inventoryBorrowed = hotbarBorrowed = headSwap = false;
    }

    private void restoreInventory() {
        boolean changed = false;
        if (inventoryBorrowed) {
            if (headSwap) swap(sourceSlot, 40);
            swap(sourceSlot, originalSelected);
            changed = true;
        } else if (hotbarBorrowed) {
            mc.player.getInventory().setSelectedSlot(originalSelected);
            mc.interactionManager.syncSelectedSlot();
        }
        clearItem();
        if (offhandPrepared) {
            swap(offhandSlot, 40);
            changed = true;
        }
        offhandSlot = -1;
        offhandPrepared = false;
        if (bootsBorrowed) {
            swapBoots();
            changed = true;
        }
        clearBoots();
        if (changed) resyncInventory();
    }

    private void swap(int slot, int button) {
        var handler = mc.player.playerScreenHandler;
        handler.onSlotClick(slot, button, SlotActionType.SWAP, mc.player);
        mc.player.networkHandler.sendPacket(new ClickSlotC2SPacket(handler.syncId, 0, (short) slot,
                (byte) button, SlotActionType.SWAP, Int2ObjectMaps.emptyMap(),
                ItemStackHash.fromItemStack(handler.getCursorStack().copy(), mc.player.networkHandler.getComponentHasher())));
    }

    private void resyncInventory() {
        var handler = mc.player.playerScreenHandler;
        ItemStack stack = Registries.ITEM.get(ThreadLocalRandom.current().nextInt(0, 101)).getDefaultStack();
        int slot = handler.slots.stream().filter(value -> !value.getStack().isEmpty()).mapToInt(value -> value.id).findFirst().orElse(0);
        mc.player.networkHandler.sendPacket(new ClickSlotC2SPacket(handler.syncId, 0, (short) slot,
                (byte) 0, SlotActionType.PICKUP_ALL, Int2ObjectMaps.emptyMap(),
                ItemStackHash.fromItemStack(stack, mc.player.networkHandler.getComponentHasher())));
    }

    private void equipJumpBoots() {
        if (bootsBorrowed || inventoryAction != null) return;
        var effect = mc.player.getStatusEffect(StatusEffects.JUMP_BOOST);
        ItemStack feet = mc.player.getEquippedStack(EquipmentSlot.FEET);
        if (isJumpBoots(feet) || effect != null && (!feet.isEmpty() || effect.getDuration() > 200)) return;
        for (int index = 0; index < 36; index++) {
            if (!isJumpBoots(mc.player.getInventory().getStack(index))) continue;
            int slot = screenSlot(index);
            if (slot < 0) return;
            bootsSlot = slot;
            bootsHotbar = index < 9 ? index : -1;
            if (!scheduleInventory(() -> {
                if (disabling || restoringMode || !isJumpBoots(mc.player.playerScreenHandler.getSlot(slot).getStack())) {
                    clearBoots();
                    return;
                }
                swapBoots();
                resyncInventory();
                bootsBorrowed = true;
            })) clearBoots();
            return;
        }
    }

    private void swapBoots() {
        if (bootsHotbar >= 0) {
            swap(8, bootsHotbar);
        } else {
            swap(bootsSlot, 8);
            swap(8, 8);
            swap(bootsSlot, 8);
        }
    }

    private void clearBoots() {
        bootsBorrowed = false;
        bootsSlot = bootsHotbar = -1;
    }

    private boolean isJumpBoots(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var equipment = stack.get(DataComponentTypes.EQUIPPABLE);
        if (equipment == null || equipment.slot() != EquipmentSlot.FEET) return false;
        if (jumpBootName(stack.getName().getString())) return true;
        LoreComponent lore = stack.getOrDefault(DataComponentTypes.LORE, LoreComponent.DEFAULT);
        return jumpBootName(lore.toString()) || lore.lines().stream().anyMatch(line -> jumpBootName(line.getString()));
    }

    private boolean jumpBootName(String value) {
        String name = value.toLowerCase(Locale.ROOT);
        return name.contains("попрыгун") || name.contains("прыгуч") || name.contains("poprygun");
    }

    private void warn(String message) {
        Notifications.getInstance().addIconList(Text.literal(message), 3000L, "\uE07E", 0xFFFF4D57);
    }

    boolean warnMissingItem() {
        if (mc.player == null) return false;
        Item item = owner.getCustomBlockItem();
        if (item == null || item == Items.AIR) {
            warn("Выберите блок в .spider");
            return true;
        }
        if (findItem(item) < 0) {
            warn("Выбранного предмета нет в инвентаре");
            return true;
        }
        return false;
    }
}
