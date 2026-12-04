package ru.recoin.implement.features.modules.combat;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.combat.AimPoints;
import ru.recoin.common.util.combat.CombatRaycast;
import ru.recoin.common.util.combat.RotationMath;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.StepAngleSmoothMode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE)
public final class AutoExtinguish extends Module {
    public static AutoExtinguish getInstance() {
        return Instance.get(AutoExtinguish.class);
    }

    final ValueSetting duration = new ValueSetting("Duration", "Сколько секунд тушить огонь после убийства").setValue(3.0F).range(1.0F, 10.0F).step(0.5F);
    final BooleanSetting aim = new BooleanSetting("Aim", "Поворачиваться к огню и тушить по одному").setValue(false);
    final ValueSetting batch = new ValueSetting("Batch", "Сколько огней тушить за тик").setValue(3.0F).range(1.0F, 10.0F).step(1.0F)
            .visible(() -> !aim.isValue());
    final BooleanSetting throughWalls = new BooleanSetting("Through Walls", "Тушить огонь за стенами").setValue(false);
    final StopWatch timer = new StopWatch();
    final RotationConfig rotationConfig = new RotationConfig(new StepAngleSmoothMode("AutoExtinguish", 180.0F, 90.0F, 180.0F, 90.0F), true, true);

    volatile Vec3d deathPos;
    BlockPos aimedFire;

    public AutoExtinguish() {
        super("AutoExtinguish", "Auto Extinguish", ModuleCategory.COMBAT);
        setup(duration, aim, batch, throughWalls);
    }

    @Override
    public void activate() {
        deathPos = null;
        aimedFire = null;
    }

    @Override
    public void deactivate() {
        deathPos = null;
        aimedFire = null;
        RotationController.INSTANCE.release(this);
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (e.isReceive() && e.getPacket() instanceof EntityStatusS2CPacket status && status.getStatus() == 3) {
            mc.execute(() -> handleEntityStatus(status));
        }
    }

    private void handleEntityStatus(EntityStatusS2CPacket status) {
        if (mc.player == null || mc.world == null) return;
        if (status.getEntity(mc.world) instanceof PlayerEntity victim && victim != mc.player) {
            double range = mc.player.getBlockInteractionRange() + 6.0D;
            if (victim.squaredDistanceTo(mc.player) <= range * range) {
                deathPos = victim.getEntityPos();
                timer.reset();
            }
        }
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (e.getType() != EventType.PRE) return;
        aimedFire = null;
        if (!aim.isValue() || !isActiveWindow() || mc.player.isUsingItem()) return;
        float range = (float) mc.player.getBlockInteractionRange();
        for (BlockPos fire : findFireBlocks(range)) {
            float[] rotation = rotationTo(fire, range);
            if (rotation == null) continue;
            Angle angle = new Angle(rotation[0], rotation[1]);
            RotationController.INSTANCE.rotateTo(rotationConfig.createRotationPlan(angle, angle.toVector(), null, 1), 3,
                    TaskPriority.HIGH_IMPORTANCE_3, this);
            aimedFire = fire;
            return;
        }
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (!isActiveWindow()) return;
        float range = (float) mc.player.getBlockInteractionRange();
        if (aim.isValue()) {
            if (aimedFire == null || mc.player.isUsingItem()) return;
            Angle rotation = RotationController.INSTANCE.getRotation();
            BlockHitResult hit = raycastFire(aimedFire, rotation.getYaw(), rotation.getPitch(), range);
            if (hit != null) breakFire(hit.getBlockPos(), hit.getSide());
            return;
        }
        int remaining = batch.getInt();
        for (BlockPos fire : findFireBlocks(range)) {
            if (remaining == 0) return;
            BlockHitResult hit = AimPoints.getBlockHit(fire, range, throughWalls.isValue());
            if (hit != null) {
                breakFire(fire, hit.getSide());
                remaining--;
            }
        }
    }

    private boolean isActiveWindow() {
        if (deathPos == null || mc.player == null || mc.world == null || mc.interactionManager == null) return false;
        if (timer.finished(duration.getValue() * 1000.0D)) {
            deathPos = null;
            return false;
        }
        return mc.player.isAlive() && !mc.player.isSpectator();
    }

    private List<BlockPos> findFireBlocks(float range) {
        Vec3d eye = mc.player.getEyePos();
        int radius = MathHelper.ceil(range);
        List<BlockPos> fires = new ArrayList<>();
        for (BlockPos pos : BlockPos.iterateOutwards(BlockPos.ofFloored(eye), radius, radius, radius)) {
            if (mc.world.getBlockState(pos).isIn(BlockTags.FIRE)
                    && eye.squaredDistanceTo(CombatRaycast.clampToBox(eye, new Box(pos))) <= range * range) {
                fires.add(pos.toImmutable());
            }
        }
        Vec3d center = deathPos;
        fires.sort(Comparator.comparingDouble(pos -> pos.toBottomCenterPos().squaredDistanceTo(center)));
        return fires;
    }

    private float[] rotationTo(BlockPos pos, float range) {
        BlockHitResult hit = AimPoints.getBlockHit(pos, range, throughWalls.isValue());
        if (hit == null) return null;
        Direction.Axis axis = hit.getSide().getAxis();
        Vec3d center = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos).getBoundingBox().offset(pos).getCenter();
        Vec3d inner = hit.getPos().lerp(center.withAxis(axis, hit.getPos().getComponentAlongAxis(axis)), 0.5D);
        for (Vec3d point : List.of(inner, hit.getPos())) {
            float[] rotation = RotationMath.rotations(mc.player.getEyePos(), point);
            if (raycastFire(pos, rotation[0], rotation[1], range) != null) return rotation;
        }
        return null;
    }

    private BlockHitResult raycastFire(BlockPos pos, float yaw, float pitch, float range) {
        if (throughWalls.isValue()) return CombatRaycast.raycastBlock(pos, yaw, pitch, range);
        return CombatRaycast.raycastBlocks(yaw, pitch, range, false) instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK
                && mc.world.getBlockState(hit.getBlockPos()).isIn(BlockTags.FIRE) ? hit : null;
    }

    private void breakFire(BlockPos pos, Direction side) {
        PlayerIntersectionUtil.sendSequencedPacket(sequence -> {
            mc.interactionManager.breakBlock(pos);
            return new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.START_DESTROY_BLOCK, pos, side, sequence);
        });
        mc.player.swingHand(Hand.MAIN_HAND);
    }
}
