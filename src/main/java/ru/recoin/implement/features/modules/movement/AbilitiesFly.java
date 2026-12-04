package ru.recoin.implement.features.modules.movement;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import net.minecraft.block.AbstractSignBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SignItem;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.OpenScreenS2CPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.sync.ItemStackHash;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.util.combat.RotationMath;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.SimulatedPlayer;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.common.util.task.TickSequence;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.container.SetScreenEvent;
import ru.recoin.implement.events.keyboard.HotBarScrollEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.MoveEvent;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.StepAngleSmoothMode;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Predicate;

public class AbilitiesFly extends Module {
    private final SelectSetting mode = new SelectSetting("Mode", "Fly mode")
            .value("Vanilla", "FunTime Sign", "Grim", "FunTime Damager").selected("Vanilla");
    private final ValueSetting speedSetting = new ValueSetting("Speed", "Select fly speed")
            .setValue(2.0F).range(0.5F, 4.0F).visible(() -> mode.isSelected("Vanilla"));
    private final BooleanSetting damagerNotify = new BooleanSetting("Предупреждать о дамагере",
            "Warn when there is no damager block in the hotbar")
            .setValue(true).visible(() -> mode.isSelected("FunTime Damager"));

    private final RotationConfig instantRotation = new RotationConfig(
            new StepAngleSmoothMode("Fly", 999.0F, 999.0F, 999.0F, 999.0F), true, true);
    private final Queue<DelayedPacket> delayedPackets = new ConcurrentLinkedQueue<>();
    private final TickSequence damagerSequence = new TickSequence();

    private transient boolean vanillaApplied;
    private transient boolean signBoosting;
    private transient long lastSignUse;
    private transient int bucketSlot = -1;
    private transient int signSlot = -1;

    private transient BlockPos placePos;
    private transient BlockPos pendingPlacePos;
    private transient float placeYaw;
    private transient float placePitch = 70.0F;
    private transient Vec3d savedPosition;
    private transient float savedYaw;
    private transient float savedPitch;
    private transient double baseY;

    private transient long lastDamagerAttempt;
    private transient volatile long lastDamagerPlace;
    private transient boolean damagerSlotSwapped;

    public AbilitiesFly() {
        super("Fly", "Fly", ModuleCategory.MOVEMENT);
        setup(mode, speedSetting, damagerNotify);
    }

    @Override
    public void activate() {
        super.activate();
        delayedPackets.clear();
        damagerSequence.clear();
        damagerSlotSwapped = false;
        lastDamagerAttempt = 0L;
        lastDamagerPlace = 0L;
        placePos = null;
        pendingPlacePos = null;
        savedPosition = null;
        if (mc.player == null) return;
        placeYaw = mc.player.getYaw();
        placePitch = 70.0F;
        baseY = Math.floor(mc.player.getY() - 1.0D);
        if (mode.isSelected("FunTime Sign")) prepareSignFly();
    }

    @Override
    public void deactivate() {
        releasePackets(0L);
        damagerSequence.clear();
        restoreDamagerSlot();
        if (mc.player != null) {
            disableAbilities();
            if (bucketSlot != -1) swapToHand(bucketSlot, Hand.MAIN_HAND);
            if (signSlot != -1) swapToHand(signSlot, Hand.OFF_HAND);
            if (mc.currentScreen instanceof AbstractSignEditScreen) mc.player.closeHandledScreen();
        }
        bucketSlot = -1;
        signSlot = -1;
        RotationController.INSTANCE.release(this);
        super.deactivate();
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (!mode.isSelected("Grim") && !delayedPackets.isEmpty()) releasePackets(0L);
        if (mode.isSelected("Vanilla")) {
            mc.player.getAbilities().allowFlying = true;
            mc.player.getAbilities().flying = true;
            vanillaApplied = true;
            return;
        }
        disableAbilities();
        switch (mode.getSelected()) {
            case "FunTime Sign" -> tickSignFly();
            case "Grim" -> tickGrimFly();
            case "FunTime Damager" -> tickDamagerFly();
            default -> {
            }
        }
        damagerSequence.tick();
    }

    @EventHandler
    public void onMove(MoveEvent e) {
        if (mc.player != null && mode.isSelected("Vanilla") && mc.player.getAbilities().flying) {
            float speed = speedSetting.getValue();
            float y = mc.player.isSneaking() ? -speed : mc.player.jumping ? speed : 0;
            double[] motion = MovingUtil.calculateDirection(speed);
            e.setMovement(new Vec3d(motion[0], y, motion[1]));
        }
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (e.getType() != EventType.PRE || mc.player == null || mc.world == null) return;
        if (mode.isSelected("FunTime Sign")) {
            rotate(mc.player.getYaw(), 90.0F, 2);
        } else if (mode.isSelected("Grim") && findBlockSlot() != -1) {
            if (mc.options.jumpKey.isPressed()) {
                placePos = null;
                rotate(RotationController.INSTANCE.getRotation().getYaw(), 90.0F, 2);
            } else {
                if (mc.player.isOnGround()) baseY = Math.floor(mc.player.getY() - 1.0D);
                placePos = findPlacePos();
                computePlaceRotation(placePos);
                rotate(placeYaw, placePitch, 3);
            }
        }
    }

    @EventHandler
    public void onPostMotion(PostMotionEvent e) {
        if (!mode.isSelected("Grim") || mc.player == null) return;
        releasePackets(1000L);
        Angle rotation = RotationController.INSTANCE.getRotation();
        float pitch = rotation.getPitch();
        if (placePos != null && !mc.options.jumpKey.isPressed()) {
            Float found = findPitchForYaw(placePos, rotation.getYaw());
            if (found != null) {
                pitch = found;
                placePitch = found;
            }
        }
        savedPosition = mc.player.getEntityPos();
        savedYaw = rotation.getYaw();
        savedPitch = pitch;
        pendingPlacePos = placePos;
    }

    @EventHandler
    public void onInput(InputEvent e) {
        if (mc.player == null) return;
        PlayerInput input = e.getInput();
        if (mode.isSelected("FunTime Sign")) {
            if (signBoosting) {
                e.setInput(new PlayerInput(input.forward(), input.backward(), input.left(), input.right(),
                        input.jump(), true, input.sprint()));
            }
        } else if (mode.isSelected("Grim")) {
            boolean moving = input.forward() || input.backward() || input.left() || input.right();
            if (moving) {
                input = new PlayerInput(input.forward(), input.backward(), input.left(), input.right(),
                        false, false, input.sprint());
            }
            if (!mc.player.isOnGround()) {
                input = new PlayerInput(false, false, false, false, input.jump(), input.sneak(), input.sprint());
            }
            e.setInput(input);
        }
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (mode.isSelected("Grim") && e.isSend()) {
            delayedPackets.add(new DelayedPacket(e.getPacket(), System.currentTimeMillis()));
            e.cancel();
            return;
        }
        if (mode.isSelected("FunTime Damager") && e.isReceive() && e.getPacket() instanceof OpenScreenS2CPacket open
                && open.getName().getString().toLowerCase().contains("дамагер")) {
            long placedAt = lastDamagerPlace;
            lastDamagerPlace = 0L;
            if (placedAt == 0L || System.currentTimeMillis() - placedAt > 2000L) return;
            int syncId = open.getSyncId();
            e.cancel();
            mc.execute(() -> closeDamagerScreen(syncId));
        }
    }

    @EventHandler
    public void onSetScreen(SetScreenEvent e) {
        if (mode.isSelected("FunTime Sign") && e.getScreen() instanceof AbstractSignEditScreen) e.setScreen(null);
    }

    @EventHandler
    public void onScroll(HotBarScrollEvent e) {
        if (mode.isSelected("FunTime Sign") && mc.player != null) e.cancel();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        delayedPackets.clear();
        placePos = null;
        pendingPlacePos = null;
        savedPosition = null;
    }

    private void prepareSignFly() {
        int bucket = findInventorySlot(stack -> stack.isOf(Items.WATER_BUCKET));
        if (bucket == -1) {
            message("У тебя нет ведра воды");
            setState(false);
            return;
        }
        bucketSlot = bucket;
        swapToHand(bucketSlot, Hand.MAIN_HAND);
        int sign = findInventorySlot(stack -> stack.getItem() instanceof SignItem);
        if (sign == -1) {
            message("У тебя нет табличек, для работы флая возьми табличек");
            return;
        }
        signSlot = sign;
        swapToHand(signSlot, Hand.OFF_HAND);
    }

    private void tickSignFly() {
        if (countInventory(stack -> stack.isOf(Items.WATER_BUCKET)) < 1) {
            message("Закончились таблички или нет ведра воды!");
            setState(false);
            return;
        }
        signBoosting = mc.player.input.playerInput.jump()
                && mc.world.getBlockState(mc.player.getBlockPos().up()).getBlock() instanceof AbstractSignBlock
                && mc.player.fallDistance == 0.0D;
        if (!(mc.player.getOffHandStack().getItem() instanceof SignItem)) {
            int sign = findInventorySlot(stack -> stack.getItem() instanceof SignItem);
            if (sign != -1) swapToHand(sign, Hand.OFF_HAND);
        }
        long now = System.currentTimeMillis();
        if (now - lastSignUse < 67L || !mc.player.input.playerInput.jump()) return;
        Vec3d eye = mc.player.getCameraPosVec(1.0F);
        BlockHitResult hit = mc.world.raycast(new RaycastContext(eye,
                eye.add(Vec3d.fromPolar(90.0F, mc.player.getYaw()).multiply(3.0D)),
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.SOURCE_ONLY, mc.player));
        BlockHitResult inside = new BlockHitResult(hit.getPos(), hit.getSide(), hit.getBlockPos(), true);
        if (mc.player.getOffHandStack().getItem() instanceof SignItem) {
            mc.interactionManager.interactBlock(mc.player, Hand.OFF_HAND, inside);
        }
        if (mc.player.getMainHandStack().isOf(Items.WATER_BUCKET)) {
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, inside);
            mc.player.networkHandler.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
        }
        if (signBoosting) {
            mc.player.setVelocity(mc.player.getVelocity().x, 0.42F, mc.player.getVelocity().z);
        }
        lastSignUse = now;
    }

    private void tickGrimFly() {
        int slot = findBlockSlot();
        if (slot == -1 || savedPosition == null) return;
        if (mc.options.jumpKey.isPressed()) {
            if (mc.player.fallDistance == 0.0D) return;
            Vec3d eye = savedEyePos();
            BlockHitResult hit = mc.world.raycast(new RaycastContext(eye,
                    eye.add(Vec3d.fromPolar(90.0F, savedYaw).multiply(4.0D)),
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.SOURCE_ONLY, mc.player));
            if (hit.getType() != HitResult.Type.BLOCK) return;
            placeBlock(slot, hit);
            mc.player.fallDistance = 0.0D;
            return;
        }
        if (pendingPlacePos != null && mc.world.getBlockState(pendingPlacePos).isAir()) {
            BlockHitResult hit = raycastFrom(savedEyePos(), savedYaw, savedPitch, pendingPlacePos);
            if (hit == null) return;
            placeBlock(slot, hit);
            if (pendingPlacePos.equals(placePos)) placePos = null;
            pendingPlacePos = null;
        }
    }

    private void tickDamagerFly() {
        if (!ServerUtil.isFunTime()) return;
        BlockPos below = mc.player.getBlockPos().down();
        Box belowBox = new Box(below).contract(0.01D);
        if (!mc.world.getBlockState(below).getOutlineShape(mc.world, below).isEmpty()
                || mc.player.getBoundingBox().intersects(belowBox)
                || !mc.world.getOtherEntities(null, belowBox).isEmpty()) return;
        if (BlockPos.ofFloored(SimulatedPlayer.simulateLocalPlayer(2).pos).getY() > below.getY()) return;
        if (!damagerSequence.isFinished()) return;
        long now = System.currentTimeMillis();
        if (now - lastDamagerAttempt < 2000L) return;
        lastDamagerAttempt = now;
        int slot = findHotbarSlot(stack -> stack.isOf(Items.JIGSAW));
        if (slot == -1) {
            if (damagerNotify.isValue()) message("Нет блока-дамагера в быстром доступе");
            return;
        }
        Vec3d aim = below.toCenterPos().add(0.0D, 0.5D, 0.0D);
        float[] angle = RotationMath.rotationArray(mc.player.getEyePos(), aim);
        rotate(angle[0], angle[1], 3);
        damagerSequence.clear()
                .then(1, () -> {
                    if (mc.player == null || mc.world == null) return;
                    damagerSlotSwapped = true;
                    mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
                    sendPlace(below, aim);
                    mc.world.setBlockState(below, Blocks.JIGSAW.getDefaultState());
                    sendPlace(below, aim);
                    lastDamagerPlace = System.currentTimeMillis();
                })
                .then(1, this::restoreDamagerSlot);
    }

    private void closeDamagerScreen(int syncId) {
        if (mc.player == null || mc.getNetworkHandler() == null) return;
        mc.player.networkHandler.sendPacket(new ClickSlotC2SPacket(syncId, 0, (short) 14, (byte) 0,
                SlotActionType.QUICK_MOVE, Int2ObjectMaps.emptyMap(),
                ItemStackHash.fromItemStack(Items.BARRIER.getDefaultStack(), mc.player.networkHandler.getComponentHasher())));
        mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(syncId));
        lastDamagerAttempt = 0L;
    }

    private void restoreDamagerSlot() {
        if (damagerSlotSwapped && mc.player != null) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(mc.player.getInventory().getSelectedSlot()));
        }
        damagerSlotSwapped = false;
    }

    private void sendPlace(BlockPos pos, Vec3d hitPos) {
        BlockHitResult hit = new BlockHitResult(hitPos, Direction.UP, pos, false);
        PlayerIntersectionUtil.sendSequencedPacket(sequence -> new PlayerInteractBlockC2SPacket(Hand.MAIN_HAND, hit, sequence));
    }

    private void releasePackets(long minAge) {
        if (mc.getNetworkHandler() == null) {
            delayedPackets.clear();
            return;
        }
        long now = System.currentTimeMillis();
        DelayedPacket delayed;
        while ((delayed = delayedPackets.peek()) != null && now - delayed.time() >= minAge) {
            delayedPackets.poll();
            PlayerIntersectionUtil.sendPacketWithOutEvent(delayed.packet());
        }
    }

    private Vec3d savedEyePos() {
        return savedPosition.add(0.0D, mc.player.getEyePos().y - mc.player.getY(), 0.0D);
    }

    private BlockPos findPlacePos() {
        BlockPos pos = placePosAt(mc.player.getX(), mc.player.getZ());
        if (pos != null) return pos;
        Vec3d velocity = mc.player.getVelocity();
        return placePosAt(mc.player.getX() + velocity.x * 3.0D, mc.player.getZ() + velocity.z * 3.0D);
    }

    private BlockPos placePosAt(double x, double z) {
        double height = mc.player.getY() - baseY;
        double y = height >= 0.0D && height <= 3.0D ? baseY : Math.floor(mc.player.getY()) - 1.0D;
        BlockPos pos = BlockPos.ofFloored(x, y, z);
        if (!mc.world.getBlockState(pos).isAir() || mc.player.getBoundingBox().intersects(new Box(pos))) return null;
        return hasSupport(pos) ? pos : null;
    }

    private boolean hasSupport(BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (isSupport(pos.offset(direction))) return true;
        }
        return false;
    }

    private boolean isSupport(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        return state.isSolidBlock(mc.world, pos) && state.getFluidState().isEmpty();
    }

    private void computePlaceRotation(BlockPos pos) {
        float base = MathHelper.wrapDegrees(mc.player.getYaw() + 180.0F);
        placeYaw = base;
        if (pos == null) return;
        for (float offset = 0.0F; offset <= 30.0F; offset += 10.0F) {
            for (int sign = 1; sign >= -1; sign -= 2) {
                float yaw = MathHelper.wrapDegrees(base + offset * sign);
                Float pitch = findPitchForYaw(pos, yaw);
                if (pitch != null) {
                    placeYaw = yaw;
                    placePitch = pitch;
                    return;
                }
                if (offset == 0.0F) break;
            }
        }
    }

    private Float findPitchForYaw(BlockPos pos, float yaw) {
        Vec3d eye = mc.player.getEyePos();
        Float best = null;
        float bestDelta = Float.MAX_VALUE;
        for (Direction direction : Direction.values()) {
            BlockPos support = pos.offset(direction);
            if (!isSupport(support)) continue;
            Direction face = direction.getOpposite();
            for (float v = 0.2F; v <= 0.8F; v += 0.2F) {
                Vec3d point = facePoint(support, face, 0.5F, v);
                if (eye.squaredDistanceTo(point) > 20.25D) continue;
                float pitch = RotationMath.rotationArray(eye, point)[1];
                float delta = Math.abs(pitch - placePitch);
                if (delta < bestDelta && raycastFrom(eye, yaw, pitch, pos) != null) {
                    bestDelta = delta;
                    best = pitch;
                }
            }
        }
        return best;
    }

    private Vec3d facePoint(BlockPos pos, Direction face, float u, float v) {
        double x = pos.getX() + (face.getOffsetX() == 0 ? u : (face.getOffsetX() > 0 ? 1.0D : 0.0D));
        double y = pos.getY() + (face.getOffsetY() == 0 ? v : (face.getOffsetY() > 0 ? 1.0D : 0.0D));
        double z = pos.getZ() + (face.getOffsetZ() == 0 ? (face.getOffsetX() == 0 ? v : u) : (face.getOffsetZ() > 0 ? 1.0D : 0.0D));
        return new Vec3d(x, y, z);
    }

    private BlockHitResult raycastFrom(Vec3d eye, float yaw, float pitch, BlockPos target) {
        BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, eye.add(Vec3d.fromPolar(pitch, yaw).multiply(4.0D)),
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        return hit.getBlockPos().offset(hit.getSide()).equals(target) ? hit : null;
    }

    private int findBlockSlot() {
        int slot = findHotbarSlot(stack -> stack.getItem() instanceof BlockItem);
        if (slot == -1) {
            message("Для работы этого режима нужны блоки в хотбаре!");
            setState(false);
        }
        return slot;
    }

    private void placeBlock(int slot, BlockHitResult hit) {
        int previous = mc.player.getInventory().getSelectedSlot();
        mc.player.getInventory().setSelectedSlot(slot);
        if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted()) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
        mc.player.getInventory().setSelectedSlot(previous);
    }

    private void rotate(float yaw, float pitch, int ticks) {
        RotationController.INSTANCE.rotateTo(new Angle(yaw, pitch), ticks, instantRotation, TaskPriority.HIGH_IMPORTANCE_3, this);
    }

    private void disableAbilities() {
        if (!vanillaApplied || mc.player == null) return;
        vanillaApplied = false;
        if (!mc.player.isCreative() && !mc.player.isSpectator()) {
            mc.player.getAbilities().flying = false;
            mc.player.getAbilities().allowFlying = false;
        }
    }

    private int findHotbarSlot(Predicate<ItemStack> filter) {
        for (int i = 0; i < 9; i++) {
            if (filter.test(mc.player.getInventory().getStack(i))) return i;
        }
        return -1;
    }

    private int findInventorySlot(Predicate<ItemStack> filter) {
        for (int i = 0; i < 36; i++) {
            if (filter.test(mc.player.getInventory().getStack(i))) return i < 9 ? 36 + i : i;
        }
        return -1;
    }

    private int countInventory(Predicate<ItemStack> filter) {
        int count = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (filter.test(stack)) count += stack.getCount();
        }
        if (filter.test(mc.player.getOffHandStack())) count += mc.player.getOffHandStack().getCount();
        return count;
    }

    private void swapToHand(int slotId, Hand hand) {
        if (mc.player == null || mc.interactionManager == null) return;
        int button = hand == Hand.OFF_HAND ? 40 : mc.player.getInventory().getSelectedSlot();
        if (hand == Hand.MAIN_HAND && slotId == 36 + button) return;
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId, button, SlotActionType.SWAP, mc.player);
    }

    private void message(String text) {
        if (mc.player != null) mc.player.sendMessage(QuickLogger.clientMessage(Text.literal("§5[Fly] §f" + text)), false);
    }

    private record DelayedPacket(Packet<?> packet, long time) {
    }
}
