package ru.recoin.implement.features.modules.render.cosmetics.pet;

import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import ru.recoin.common.QuickImports;

public final class WardrobePetController implements QuickImports {
    private static final double SIDE_OFFSET = 1.1D;
    private static final double BACK_OFFSET = 1.3D;
    private static final double TELEPORT_DISTANCE = 16.0D;
    private static final double STOP_DISTANCE = 0.25D;
    private static final double RUN_SPEED = 0.2D;
    private static final long SIT_AFTER_MS = 6000L;
    private static final float BLEND_SECONDS = 0.22F;

    private final BlockPos.Mutable probe = new BlockPos.Mutable();
    private String id;
    private WardrobePetModel model;
    private ClientWorld world;
    private Vec3d position;
    private Vec3d previous;
    private Vec3d velocity = Vec3d.ZERO;
    private float yaw;
    private float previousYaw;
    private long lastMovedAt;
    private String clip = "idle";
    private String fromClip;
    private float clipStart;
    private float[] pose;
    private float[] fromPose;

    public void reset() {
        id = null;
        model = null;
        position = null;
        previous = null;
        world = null;
        fromClip = null;
    }

    public void tick(PlayerEntity player, String petId) {
        if (!petId.equals(id)) {
            reset();
            id = petId;
            model = WardrobePetModel.get(petId);
            if (model != null) {
                pose = model.newPose();
                fromPose = model.newPose();
            }
        }
        if (model == null) return;

        Vec3d target = followPoint(player);
        if (position == null || world != mc.world || position.squaredDistanceTo(target) > TELEPORT_DISTANCE * TELEPORT_DISTANCE) {
            world = mc.world;
            position = target;
            previous = target;
            velocity = Vec3d.ZERO;
            yaw = player.getYaw();
            previousYaw = yaw;
            lastMovedAt = System.currentTimeMillis();
        }

        previous = position;
        previousYaw = yaw;
        double dx = target.x - position.x;
        double dz = target.z - position.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        double speed = distance < STOP_DISTANCE ? 0.0D : Math.min(0.45D, 0.05D + distance * 0.09D);
        Vec3d desired = distance < 1.0E-4D ? Vec3d.ZERO : new Vec3d(dx / distance * speed, 0.0D, dz / distance * speed);
        velocity = velocity.lerp(desired, 0.25D);

        double groundY = isAirborne() ? target.y : groundHeight(position.x + velocity.x, position.y, position.z + velocity.z, player.getY());
        double nextY = position.y + (groundY - position.y) * (isAirborne() ? 0.12D : 0.4D);
        position = new Vec3d(position.x + velocity.x, nextY, position.z + velocity.z);

        double moved = velocity.horizontalLength();
        float wantedYaw = moved > 0.015D
                ? (float) Math.toDegrees(Math.atan2(-velocity.x, velocity.z))
                : facePlayerYaw(player);
        yaw = previousYaw + MathHelper.wrapDegrees(wantedYaw - previousYaw) * (moved > 0.015D ? 0.3F : 0.08F);

        long now = System.currentTimeMillis();
        if (moved > 0.015D) lastMovedAt = now;
        selectClip(moved, now - lastMovedAt);
    }

    public void render(MatrixStack matrices, float tickDelta) {
        if (model == null || position == null || mc.world != world) return;
        float time = (mc.world.getTime() + tickDelta) / 20.0F;
        model.samplePose(clip, time, pose);
        float blend = fromClip == null ? 1.0F : MathHelper.clamp((time - clipStart) / BLEND_SECONDS, 0.0F, 1.0F);
        if (blend < 1.0F) {
            model.samplePose(fromClip, time, fromPose);
            for (int i = 0; i < pose.length; i++) pose[i] = MathHelper.lerp(blend, fromPose[i], pose[i]);
        } else {
            fromClip = null;
        }

        Vec3d lerped = previous.lerp(position, tickDelta);
        Vec3d relative = lerped.subtract(mc.gameRenderer.getCamera().getCameraPos());
        float bob = isAirborne() ? MathHelper.sin(time * 2.2F) * 0.07F : 0.0F;
        float scale = model.scale;
        VertexConsumerProvider.Immediate buffers = mc.getBufferBuilders().getEntityVertexConsumers();
        int light = WorldRenderer.getLightmapCoordinates(mc.world, BlockPos.ofFloored(lerped.add(0.0D, 0.5D, 0.0D)));

        matrices.push();
        matrices.translate(relative.x, relative.y + model.feet * scale + bob, relative.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-MathHelper.lerpAngleDegrees(tickDelta, previousYaw, yaw)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180.0F));
        matrices.scale(scale, scale, scale);
        model.render(matrices, buffers.getBuffer(RenderLayers.entityTranslucent(model.texture)), pose, light);
        matrices.pop();
        buffers.draw();
    }

    private Vec3d followPoint(PlayerEntity player) {
        Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
        Vec3d side = new Vec3d(-forward.z, 0.0D, forward.x);
        Vec3d point = player.getEntityPos().subtract(forward.multiply(BACK_OFFSET)).add(side.multiply(SIDE_OFFSET));
        return isAirborne() ? point.add(0.0D, 1.1D + model.hover, 0.0D) : point;
    }

    private boolean isAirborne() {
        return model.hover > 0.0F || model.kind.equals("flyer") || model.kind.equals("floater");
    }

    private float facePlayerYaw(PlayerEntity player) {
        double dx = player.getX() - position.x;
        double dz = player.getZ() - position.z;
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    private double groundHeight(double x, double y, double z, double fallback) {
        int blockX = MathHelper.floor(x);
        int blockZ = MathHelper.floor(z);
        int top = MathHelper.floor(Math.max(y, fallback)) + 2;
        for (int blockY = top; blockY >= top - 6; blockY--) {
            probe.set(blockX, blockY, blockZ);
            VoxelShape shape = mc.world.getBlockState(probe).getCollisionShape(mc.world, probe);
            if (!shape.isEmpty()) return blockY + shape.getMax(net.minecraft.util.math.Direction.Axis.Y);
        }
        return fallback;
    }

    private void selectClip(double moved, long stillFor) {
        String next;
        if (moved > 0.015D) {
            if (isAirborne() && model.hasClip("fly")) next = "fly";
            else if (moved > RUN_SPEED && model.hasClip("run")) next = "run";
            else next = model.hasClip("walk") ? "walk" : "idle";
        } else if (stillFor > SIT_AFTER_MS && !isAirborne() && model.hasClip("sit")) {
            next = "sit";
        } else {
            next = isAirborne() && model.hasClip("fly") && !model.hasClip("idle") ? "fly" : "idle";
        }
        if (!next.equals(clip)) {
            fromClip = clip;
            clip = next;
            clipStart = mc.world == null ? 0.0F : mc.world.getTime() / 20.0F;
        }
    }
}
