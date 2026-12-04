package ru.recoin.common.util.combat;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

@UtilityClass
public class RotationMath {
    public float[] rotations(Vec3d from, Vec3d to) {
        Vec3d direction = to.subtract(from).normalize();
        double horizontal = Math.hypot(direction.x, direction.z);
        float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, horizontal));
        return new float[]{yaw, pitch};
    }

    public float[] rotationArray(Vec3d from, Vec3d to) {
        double dx = to.x - from.x;
        double dy = -(to.y - from.y);
        double dz = to.z - from.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
        float pitch = (float) MathHelper.clamp(MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dy, horizontal))), -90.0D, 90.0D);
        return new float[]{yaw, pitch};
    }

    public float[] rotationArrayTo(Vec3d to) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return new float[]{0.0F, 0.0F};
        return rotationArray(eyePos(mc.player), to);
    }

    public Vec3d eyePos(Entity entity) {
        return new Vec3d(entity.getX(), entity.getY(), entity.getZ()).add(0.0D, entity.getEyeHeight(entity.getPose()), 0.0D);
    }

    public Vec3d direction(float yaw, float pitch) {
        float pitchRad = (float) Math.toRadians(pitch);
        float yawRad = (float) Math.toRadians(-yaw);
        float cosYaw = MathHelper.cos(yawRad);
        float sinYaw = MathHelper.sin(yawRad);
        float cosPitch = MathHelper.cos(pitchRad);
        float sinPitch = MathHelper.sin(pitchRad);
        return new Vec3d(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
    }

    public Vec3d rotationVector(float pitch, float yaw) {
        float yawRad = -yaw * MathHelper.RADIANS_PER_DEGREE - (float) Math.PI;
        float pitchRad = -pitch * MathHelper.RADIANS_PER_DEGREE;
        float cosYaw = MathHelper.cos(yawRad);
        float sinYaw = MathHelper.sin(yawRad);
        float cosPitch = -MathHelper.cos(pitchRad);
        float sinPitch = MathHelper.sin(pitchRad);
        return new Vec3d(sinYaw * cosPitch, sinPitch, cosYaw * cosPitch);
    }

    public Vec3d lookVector(float yaw, float pitch) {
        float yawRad = (float) Math.toRadians(MathHelper.wrapDegrees(yaw));
        float pitchRad = (float) Math.toRadians(pitch);
        return new Vec3d(-Math.cos(pitchRad) * Math.sin(yawRad), -Math.sin(pitchRad), Math.cos(pitchRad) * Math.cos(yawRad));
    }

    public float distance(float yawA, float pitchA, float yawB, float pitchB) {
        float yaw = MathHelper.wrapDegrees(yawA - yawB);
        float pitch = pitchA - pitchB;
        return (float) Math.sqrt(yaw * yaw + pitch * pitch);
    }

    public float sensitivityGcd() {
        double sensitivity = MinecraftClient.getInstance().options.getMouseSensitivity().getValue();
        float factor = (float) (Math.pow(sensitivity * 0.6F + 0.2F, 3.0D) * 8.0D);
        return (float) (factor * 0.15D);
    }

    public float snapDelta(float delta) {
        float gcd = sensitivityGcd();
        return gcd == 0.0F ? delta : Math.round(delta / gcd) * gcd;
    }
}
