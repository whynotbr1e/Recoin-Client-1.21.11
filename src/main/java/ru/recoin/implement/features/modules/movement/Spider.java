package ru.recoin.implement.features.modules.movement;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.util.shape.VoxelShape;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.SimulatedPlayer;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.common.util.task.scripts.Script;
import ru.recoin.implement.events.keyboard.HotBarScrollEvent;
import ru.recoin.implement.events.player.HotBarUpdateEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.JumpEvent;
import ru.recoin.implement.events.player.PostTickEvent;
import ru.recoin.implement.events.player.MotionEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.SnapSmoothMode;

import java.util.stream.Stream;

@Setter
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Spider extends Module {
    static final int MAX_PLACEMENT_DELAY_MS = 1000;
    static final int BIGCRAFT_BUCKET_DELAY_MS = 100;
    Script script = new Script();
    StopWatch stopWatch = new StopWatch();
    StopWatch blockTimer = new StopWatch();
    StopWatch waterBucketTimer = new StopWatch();
    transient FunTimeSpiderMode funTime = new FunTimeSpiderMode(this);
    @lombok.experimental.NonFinal String customBlockId = "";
    static RotationConfig BLOCK_ROTATION = new RotationConfig(new SnapSmoothMode(), true, true);

    SelectSetting mode = new SelectSetting("Mode", "Selects the type of spider")
            .value("Block", "HolyTime", "Matrix", "FT Rod", "FunTime", "Water Bucket", "BigCraft").selected("Block");

    ValueSetting spiderSpeed = new ValueSetting("Speed", "Spider climb speed")
            .range(1.0f, 10.0f)
            .visible(() -> mode.isSelected("Matrix") || mode.isSelected("FT Rod"));
    ValueSetting blockDelay = new ValueSetting("Задержка блоков", "Интервал между попытками установки блоков в мс")
            .range(0.0F, MAX_PLACEMENT_DELAY_MS).step(50.0F).setValue(0.0F)
            .visible(() -> mode.isSelected("Block"));
    ValueSetting waterBucketDelay = new ValueSetting("Задержка ведра", "Интервал между попытками использовать ведро воды в мс")
            .range(0.0F, MAX_PLACEMENT_DELAY_MS).step(50.0F).setValue(0.0F)
            .visible(() -> mode.isSelected("Water Bucket"));

    public Spider() {
        super("Spider", ModuleCategory.MOVEMENT);
        spiderSpeed.setValue(2.0f);
        setup(mode, spiderSpeed, blockDelay, waterBucketDelay);
    }

    @EventHandler
    public void onMotion(MotionEvent e) {
        if (mode.isSelected("FunTime") || funTime.isRunning()) return;
        if (!mc.player.horizontalCollision) return;

        long speed = (long) MathHelper.clamp(500 - (spiderSpeed.getValue() / 2 * 100), 0, 500);

        if (mode.isSelected("Matrix") || mode.isSelected("FT Rod")) {
            if (stopWatch.finished(speed)) {
                mc.player.jump();
                mc.player.setOnGround(true);
                e.setOnGround(true);

                if (mode.isSelected("FT Rod")) {
                    placeRodStack();
                }

                stopWatch.reset();
            }
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        funTime.input(event);
    }

    @EventHandler
    public void onJump(JumpEvent event) {
        if (event.getPlayer() == mc.player && funTime.isJumpSuppressed()) event.cancel();
    }

    @EventHandler
    public void onPostTick(PostTickEvent event) {
        funTime.postTick();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        funTime.packet(event);
    }

    @EventHandler
    public void onHotBarUpdate(HotBarUpdateEvent event) {
        if (funTime.blocksHotbar()) event.cancel();
    }

    @EventHandler
    public void onHotBarScroll(HotBarScrollEvent event) {
        if (funTime.blocksHotbar()) event.cancel();
    }

    @Override
    public void activate() {
        blockTimer.setMs(MAX_PLACEMENT_DELAY_MS);
        waterBucketTimer.setMs(MAX_PLACEMENT_DELAY_MS);
        funTime.reset();
        if (mode.isSelected("FunTime") && funTime.warnMissingItem()) setState(false);
    }

    @Override
    public void deactivate() {
        funTime.reset();
    }

    @Override
    public void setState(boolean enabled) {
        if (!enabled && isState() && funTime.requestDisable()) return;
        super.setState(enabled);
        if (!enabled) funTime.reset();
    }

    void finishFunTimeDisable() {
        super.setState(false);
        funTime.reset();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        funTime.tick();
        if (funTime.isRunning()) return;
        if (mode.isSelected("Water Bucket")) {
            handleWaterBucket(waterBucketDelay.getInt());
        } else if (mode.isSelected("BigCraft")) {
            handleWaterBucket(BIGCRAFT_BUCKET_DELAY_MS);
        }
    }

    private void handleWaterBucket(int delayMs) {
        if (mc.player == null || mc.interactionManager == null
                || !mc.player.horizontalCollision || !mc.player.getMainHandStack().isOf(Items.WATER_BUCKET)) {
            return;
        }
        if (!waterBucketTimer.every(delayMs)) return;
        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        mc.player.swingHand(Hand.MAIN_HAND);
        Vec3d velocity = mc.player.getVelocity();
        mc.player.setVelocity(velocity.x, 0.3D, velocity.z);
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (e.getType() != EventType.PRE) return;
        funTime.prepare(mode.isSelected("FunTime"));
        if (funTime.isRunning()) return;
        if (mode.isSelected("Block")) {
            handleBlockSpider(blockDelay.getInt());
        } else if (mode.isSelected("HolyTime")) {
            handleBlockSpider(0);
        }
    }

    private void useRakeButton(MotionEvent e, int slot) {
        int lastSlot = mc.player.getInventory().getSelectedSlot();
        mc.player.getInventory().setSelectedSlot(slot);

        e.setPitch(80f);
        e.setYaw(mc.player.getYaw());

        HitResult hitResult = mc.player.raycast(4.0, 1.0f, false);
        if (hitResult.getType() == HitResult.Type.BLOCK) {
            BlockHitResult r = (BlockHitResult) hitResult;
            mc.player.networkHandler.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, r);
        }

        mc.player.getInventory().setSelectedSlot(lastSlot);
        mc.player.fallDistance = 0;
    }

    private int getRakeButtonSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.isIn(ItemTags.BUTTONS)) {
                return i;
            }
        }
        return -1;
    }

    private void placeRodStack() {
        int slotRod = getSlotForRod();
        if (slotRod == -1) return;

        int lastSlot = mc.player.getInventory().getSelectedSlot();
        mc.player.getInventory().setSelectedSlot(slotRod);

        Direction facing = mc.player.getHorizontalFacing();
        BlockPos wallPos = mc.player.getBlockPos().offset(facing).up(1);

        if (mc.world.getBlockState(wallPos).isAir()) {
            BlockHitResult hit = new BlockHitResult(
                    wallPos.toCenterPos(),
                    facing.getOpposite(),
                    wallPos,
                    false
            );

            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            mc.player.networkHandler.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
        }

        mc.player.getInventory().setSelectedSlot(lastSlot);
    }

    private int getSlotForRod() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.getItem() == Items.LIGHTNING_ROD) {
                return i;
            }
        }
        return -1;
    }

    private void handleBlockSpider(int delayMs) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null
                || !mc.player.horizontalCollision || !blockTimer.finished(delayMs)) return;
        boolean offHand = mc.player.getOffHandStack().getItem() instanceof BlockItem;
        int slotId = PlayerInventoryUtil.getHotbarSlotId(i -> mc.player.getInventory().getStack(i).getItem() instanceof BlockItem);
        if (!offHand && slotId == -1) return;

        BlockPos targetPos = getBlockPos();
        BlockPos supportPos = findPos();
        if (supportPos.equals(BlockPos.ORIGIN)) return;

        Direction facing = Direction.getFacing(
                targetPos.getX() - supportPos.getX(),
                targetPos.getY() - supportPos.getY(),
                targetPos.getZ() - supportPos.getZ()
        );
        Vec3d hitVec = supportPos.toCenterPos().add(
                facing.getOffsetX() * 0.5D,
                facing.getOffsetY() * 0.5D,
                facing.getOffsetZ() * 0.5D
        );

        ItemStack stack = offHand ? mc.player.getOffHandStack() : mc.player.getInventory().getStack(slotId);
        Hand hand = offHand ? Hand.OFF_HAND : Hand.MAIN_HAND;

        if (canPlace(stack)) {
            Angle angle = AngleUtil.calculateAngle(hitVec);
            Angle.VecRotation vecRotation = new Angle.VecRotation(angle, angle.toVector());
            RotationController.INSTANCE.rotateTo(vecRotation, mc.player, 4, BLOCK_ROTATION, TaskPriority.HIGH_IMPORTANCE_1, this);
            int prev = mc.player.getInventory().getSelectedSlot();
            if (!offHand) mc.player.getInventory().setSelectedSlot(slotId);

            BlockHitResult hit = new BlockHitResult(hitVec, facing, supportPos, false);
            blockTimer.reset();
            mc.interactionManager.interactBlock(mc.player, hand, hit);
            mc.player.swingHand(hand);

            if (!offHand) mc.player.getInventory().setSelectedSlot(prev);

            if (mc.player.isOnGround()) {
                mc.player.jump();
            }
        }
    }

    private boolean canPlace(ItemStack stack) {
        BlockPos blockPos = getBlockPos();
        if (blockPos.getY() >= mc.player.getBlockY()) return false;
        if (!(stack.getItem() instanceof BlockItem blockItem)) return false;
        if (!mc.world.getBlockState(blockPos).isAir() && !mc.world.getBlockState(blockPos).isReplaceable()) return false;
        VoxelShape shape = blockItem.getBlock().getDefaultState().getCollisionShape(mc.world, blockPos);
        if (shape.isEmpty()) return true;
        Box box = shape.getBoundingBox().offset(blockPos);
        return !box.intersects(mc.player.getBoundingBox());
    }

    private BlockPos findPos() {
        BlockPos blockPos = getBlockPos();
        if (mc.world.getBlockState(blockPos).isSolid()) return BlockPos.ORIGIN;
        return Stream.of(blockPos.west(), blockPos.east(), blockPos.south(), blockPos.north())
                .filter(pos -> mc.world.getBlockState(pos).isSolid())
                .findFirst()
                .orElse(BlockPos.ORIGIN);
    }

    private BlockPos getBlockPos() {
        return BlockPos.ofFloored(SimulatedPlayer.simulateLocalPlayer(1).pos.add(0, -1e-3, 0));
    }

    private int getCustomBlockSlot() {
        Item target = getCustomBlockItem();
        if (target == null || target == Items.AIR) return -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.getItem() == target) {
                return i;
            }
        }
        return -1;
    }

    private void useCustomBlock(MotionEvent e, int slot) {
        int lastSlot = mc.player.getInventory().getSelectedSlot();
        mc.player.getInventory().setSelectedSlot(slot);

        e.setPitch(80f);
        e.setYaw(mc.player.getYaw());

        HitResult hitResult = mc.player.raycast(4.0, 1.0f, false);
        if (hitResult.getType() == HitResult.Type.BLOCK) {
            BlockHitResult r = (BlockHitResult) hitResult;
            mc.player.networkHandler.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, r);
        }

        mc.player.getInventory().setSelectedSlot(lastSlot);
        mc.player.fallDistance = 0;
    }


    public Item getCustomBlockItem() {
        if (customBlockId == null || customBlockId.isBlank()) return null;
        Identifier id = Identifier.tryParse(customBlockId.contains(":") ? customBlockId : "minecraft:" + customBlockId);
        if (id == null || !Registries.ITEM.containsId(id)) return null;
        return Registries.ITEM.get(id);
    }
}
