package ru.recoin.common.script.adapter;

import hex.script.api.Interaction;
import hex.script.api.Prediction;
import hex.script.api.Rotations;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.entity.SimulatedPlayer;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.AngleSmoothMode;

import java.util.ArrayList;
import java.util.List;

public final class ScriptCombat {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final Module PROVIDER = new Module("Scripts", ModuleCategory.MISC);
    private final Rotations rotations = new Rotations(this::angle, this::look, this::delta, this::apply, this::priority);
    private final Interaction interaction = new Interaction(this::action, this::attack, this::block, this::point, this::state);
    private final Prediction prediction = new Prediction(this::path, this::projectile);
    private int lastPriority;

    public Rotations rotations() {
        return rotations;
    }

    public Interaction interaction() {
        return interaction;
    }

    public Prediction prediction() {
        return prediction;
    }

    private float angle(int query) {
        if (mc.player == null) return 0.0F;
        return switch (query) {
            case 1 -> mc.player.getPitch();
            case 2 -> RotationController.INSTANCE.getRotation().getYaw();
            case 3 -> RotationController.INSTANCE.getRotation().getPitch();
            default -> mc.player.getYaw();
        };
    }

    private float[] look(double x, double y, double z) {
        if (mc.player == null) return new float[]{0.0F, 0.0F};
        Vec3d delta = new Vec3d(x, y, z).subtract(mc.player.getEyePos());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (MathHelper.atan2(delta.z, delta.x) * 57.2957763671875) - 90.0F;
        float pitch = (float) -(MathHelper.atan2(delta.y, horizontal) * 57.2957763671875);
        return new float[]{MathHelper.wrapDegrees(yaw), MathHelper.clamp(pitch, -90.0F, 90.0F)};
    }

    private float delta(double x, double y, double z) {
        if (mc.player == null) return 0.0F;
        float[] target = look(x, y, z);
        float yaw = MathHelper.wrapDegrees(target[0] - mc.player.getYaw());
        float pitch = target[1] - mc.player.getPitch();
        return (float) Math.min(180.0, Math.hypot(yaw, pitch));
    }

    private boolean apply(float yaw, float pitch, float speed, int priority) {
        if (mc.player == null || mc.world == null) return false;
        int clamped = Math.max(0, Math.min(40, priority));
        float limit = speed <= 0.0F ? 180.0F : speed;
        lastPriority = clamped;
        RotationConfig config = new RotationConfig(new Limited(limit), true, true);
        RotationController.INSTANCE.rotateTo(new Angle(yaw, pitch), config, task(clamped), PROVIDER);
        return true;
    }

    private int priority() {
        return RotationController.INSTANCE.hasActiveRotation() ? lastPriority : 0;
    }

    private TaskPriority task(int priority) {
        if (priority >= 40) return TaskPriority.CRUCIAL_FOR_PLAYER_LIFE;
        if (priority >= 35) return TaskPriority.HIGH_IMPORTANCE_3;
        if (priority >= 30) return TaskPriority.HIGH_IMPORTANCE_2;
        if (priority >= 20) return TaskPriority.HIGH_IMPORTANCE_1;
        return TaskPriority.STANDARD;
    }

    private double[] point(Object target, String mode, double distance, boolean walls) {
        Entity entity = ScriptEntities.resolve(target);
        if (mc.player == null || entity == null) return null;
        Box box = entity.getBoundingBox();
        Vec3d result = switch (mode == null ? "nearest" : mode.toLowerCase()) {
            case "center" -> box.getCenter();
            case "multi" -> multi(entity, distance);
            default -> nearest(entity, distance, walls);
        };
        return new double[]{result.x, result.y, result.z};
    }

    private Vec3d nearest(Entity entity, double distance, boolean walls) {
        Vec3d eyes = mc.player.getEyePos();
        Box box = entity.getBoundingBox();
        Vec3d center = box.contract(0.01).getCenter();
        Vec3d closest = new Vec3d(MathHelper.clamp(eyes.x, box.minX, box.maxX), MathHelper.clamp(eyes.y, box.minY, box.maxY),
                MathHelper.clamp(eyes.z, box.minZ, box.maxZ));
        return !walls && eyes.distanceTo(closest) > distance ? center : closest;
    }

    private Vec3d multi(Entity entity, double distance) {
        Vec3d eyes = mc.player.getEyePos();
        Box box = entity.getBoundingBox().contract(0.05);
        Vec3d best = box.getCenter();
        double bestScore = Double.MAX_VALUE;
        for (int ix = 0; ix <= 2; ix++) {
            for (int iy = 0; iy <= 4; iy++) {
                for (int iz = 0; iz <= 2; iz++) {
                    Vec3d candidate = new Vec3d(MathHelper.lerp(ix / 2.0, box.minX, box.maxX), MathHelper.lerp(iy / 4.0, box.minY, box.maxY),
                            MathHelper.lerp(iz / 2.0, box.minZ, box.maxZ));
                    double reach = eyes.distanceTo(candidate);
                    if (reach > distance || !visible(eyes, candidate)) continue;
                    double score = delta(candidate.x, candidate.y, candidate.z) + reach * 0.1;
                    if (score < bestScore) {
                        bestScore = score;
                        best = candidate;
                    }
                }
            }
        }
        return best;
    }

    private boolean visible(Vec3d from, Vec3d to) {
        HitResult hit = mc.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        return hit == null || hit.getType() == HitResult.Type.MISS;
    }

    private boolean block(int kind, int x, int y, int z, int side, boolean offhand) {
        if (mc.player == null || mc.interactionManager == null) return false;
        BlockPos pos = new BlockPos(x, y, z);
        Direction direction = Direction.values()[Math.max(0, Math.min(5, side))];
        return switch (kind) {
            case 1 -> mc.interactionManager.attackBlock(pos, direction);
            case 2 -> mc.interactionManager.updateBlockBreakingProgress(pos, direction);
            default -> {
                Vec3d hit = Vec3d.ofCenter(pos).offset(direction, 0.5);
                mc.interactionManager.interactBlock(mc.player, offhand ? Hand.OFF_HAND : Hand.MAIN_HAND, new BlockHitResult(hit, direction, pos, false));
                yield true;
            }
        };
    }

    private float state(int query) {
        if (mc.player == null) return 0.0F;
        if (query == 1) return mc.player.getAttackCooldownProgress(0.0F);
        return mc.interactionManager != null && mc.interactionManager.isBreakingBlock() ? 1.0F : 0.0F;
    }

    private boolean attack(Object target) {
        Entity entity = ScriptEntities.resolve(target);
        if (mc.player == null || mc.interactionManager == null || entity == null || !entity.isAlive()) return false;
        mc.interactionManager.attackEntity(mc.player, entity);
        mc.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    private boolean action(int kind, boolean offhand) {
        if (mc.player == null || mc.interactionManager == null) return false;
        Hand hand = offhand ? Hand.OFF_HAND : Hand.MAIN_HAND;
        switch (kind) {
            case 0 -> {
                if (!(mc.crosshairTarget instanceof EntityHitResult hit)) return false;
                mc.interactionManager.attackEntity(mc.player, hit.getEntity());
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            case 1 -> {
                if (!(mc.crosshairTarget instanceof BlockHitResult hit)) return false;
                mc.interactionManager.interactBlock(mc.player, hand, hit);
            }
            case 2 -> mc.interactionManager.stopUsingItem(mc.player);
            case 3 -> {
                if (mc.getNetworkHandler() == null) return false;
                mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
            }
            case 4 -> mc.player.swingHand(hand);
            case 5 -> mc.interactionManager.interactItem(mc.player, hand);
            case 6 -> mc.interactionManager.cancelBlockBreaking();
            default -> {
                return false;
            }
        }
        return true;
    }

    private double[] path(int ticks) {
        if (mc.player == null || mc.world == null) return null;
        int count = Math.max(1, Math.min(100, ticks));
        SimulatedPlayer simulated;
        try {
            simulated = SimulatedPlayer.fromClientPlayer(SimulatedPlayer.SimulatedPlayerInput.fromClientPlayer(mc.player.input.playerInput));
        } catch (Throwable e) {
            return null;
        }
        double[] result = new double[count * 9];
        for (int i = 0; i < count; i++) {
            simulated.tick();
            int offset = i * 9;
            result[offset] = simulated.pos.x;
            result[offset + 1] = simulated.pos.y;
            result[offset + 2] = simulated.pos.z;
            result[offset + 3] = simulated.velocity.x;
            result[offset + 4] = simulated.velocity.y;
            result[offset + 5] = simulated.velocity.z;
            result[offset + 6] = simulated.onGround ? 1.0 : 0.0;
            result[offset + 7] = simulated.touchingWater ? 1.0 : 0.0;
            result[offset + 8] = simulated.sprinting ? 1.0 : 0.0;
        }
        return result;
    }

    private double[] projectile(String kind, float yaw, float pitch, float power) {
        if (mc.player == null || mc.world == null) return null;
        String type = kind == null ? "arrow" : kind.toLowerCase();
        float aimYaw = Float.isNaN(yaw) ? RotationController.INSTANCE.getRotation().getYaw() : yaw;
        float aimPitch = Float.isNaN(pitch) ? RotationController.INSTANCE.getRotation().getPitch() : pitch;
        double speed = power > 0.0F ? power : switch (type) {
            case "pearl", "snowball", "egg" -> 1.5;
            case "potion" -> 0.5;
            case "trident" -> 2.5;
            default -> 3.0;
        };
        double gravity = switch (type) {
            case "pearl", "snowball", "egg" -> 0.03;
            default -> 0.05;
        };
        double waterDrag = type.equals("trident") ? 0.99 : 0.6;
        Vec3d position = mc.player.getCameraPosVec(1.0F).subtract(0.0, 0.1, 0.0);
        Vec3d velocity = direction(aimYaw, aimPitch).multiply(speed);
        List<Vec3d> points = new ArrayList<>();
        points.add(position);
        Vec3d landing = null;
        for (int i = 0; i < 120; i++) {
            Vec3d next = position.add(velocity);
            BlockHitResult hit = mc.world.raycast(new RaycastContext(position, next, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, mc.player));
            if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                landing = hit.getPos();
                points.add(landing);
                break;
            }
            Entity struck = struck(position, next);
            if (struck != null) {
                landing = struck.getBoundingBox().raycast(position, next).orElse(next);
                points.add(landing);
                break;
            }
            boolean water = !mc.world.getFluidState(BlockPos.ofFloored(next)).isEmpty();
            velocity = velocity.multiply(water ? waterDrag : 0.99).subtract(0.0, gravity, 0.0);
            position = next;
            points.add(position);
            if (position.y < mc.world.getBottomY() - 64) break;
        }
        double[] result = new double[4 + points.size() * 3];
        result[0] = landing != null ? 1.0 : 0.0;
        if (landing != null) {
            result[1] = landing.x;
            result[2] = landing.y;
            result[3] = landing.z;
        }
        for (int i = 0; i < points.size(); i++) {
            Vec3d point = points.get(i);
            result[4 + i * 3] = point.x;
            result[5 + i * 3] = point.y;
            result[6 + i * 3] = point.z;
        }
        return result;
    }

    private Entity struck(Vec3d from, Vec3d to) {
        Box area = new Box(from, to).expand(1.0);
        for (Entity entity : mc.world.getOtherEntities(mc.player, area, other -> other.isAlive() && other.canHit())) {
            if (entity.getBoundingBox().expand(0.3).raycast(from, to).isPresent()) return entity;
        }
        return null;
    }

    private Vec3d direction(float yaw, float pitch) {
        float f = -MathHelper.sin(yaw * 0.017453292F) * MathHelper.cos(pitch * 0.017453292F);
        float g = -MathHelper.sin(pitch * 0.017453292F);
        float h = MathHelper.cos(yaw * 0.017453292F) * MathHelper.cos(pitch * 0.017453292F);
        return new Vec3d(f, g, h).normalize();
    }

    private static final class Limited extends AngleSmoothMode {
        private final float limit;

        Limited(float limit) {
            super("Script");
            this.limit = limit;
        }

        @Override
        public Angle limitAngleChange(Angle current, Angle target, Vec3d vec, Entity entity) {
            Angle delta = AngleUtil.calculateDelta(current, target);
            float yaw = delta.getYaw();
            float pitch = delta.getPitch();
            float length = (float) Math.hypot(yaw, pitch);
            if (length <= limit || length == 0.0F) return new Angle(current.getYaw() + yaw, current.getPitch() + pitch);
            float scale = limit / length;
            return new Angle(current.getYaw() + yaw * scale, current.getPitch() + pitch * scale);
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    }
}
