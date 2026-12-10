package ru.recoin.common.util.wardentest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeRotationModel;
import ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeSensitivity;

import java.util.Random;

public final class WardenChestRotation {
    private static final float STEP_NANOS = 50_000_000.0F;
    private final FunTimeRotationModel model = new FunTimeRotationModel(new Random());
    private ClientPlayerEntity player;
    private Vec3d target;
    private int lastTick = Integer.MIN_VALUE;
    private float yaw;
    private float pitch;
    private float startYaw;
    private float startPitch;
    private float endYaw;
    private float endPitch;
    private long startedAt;

    public void aim(MinecraftClient client, Vec3d point) {
        ClientPlayerEntity current = client.player;
        if (current == null) {
            release();
            return;
        }
        if (player != current || target == null) {
            model.reset();
            startedAt = 0L;
            lastTick = Integer.MIN_VALUE;
            player = current;
            boolean ownsRotation = Class_182ebe02.方徂(this, player);
            yaw = ownsRotation ? Class_182ebe02.方徊() : player.getYaw();
            pitch = ownsRotation ? Class_182ebe02.方徃() : player.getPitch();
        }
        target = point;
        if (lastTick == player.age) return;
        lastTick = player.age;
        if (startedAt != 0L) {
            yaw = endYaw;
            pitch = endPitch;
        }
        startYaw = yaw;
        startPitch = pitch;

        Vec3d eye = player.getEyePos();
        Vec3d direction = target.subtract(eye);
        Vec3d velocity = player.getVelocity();
        var desired = Class_4e44cff2.between(eye, target);
        var motion = new FunTimeRotationModel.Motion(direction.length(), velocity.horizontalLength(),
                player.fallDistance, player.getHandSwingProgress(1.0F), 0.0D, -velocity.y,
                -velocity.dotProduct(direction.normalize()));
        var next = model.rotate(lastTick, yaw, pitch, desired.yaw(), desired.pitch(), FunTimeSensitivity.step(), motion);
        endYaw = yaw + MathHelper.wrapDegrees(next.yaw() - yaw);
        endPitch = MathHelper.clamp(next.pitch(), -90.0F, 90.0F);
        startedAt = System.nanoTime();
        apply(client);
    }

    public void render(MinecraftClient client) {
        if (target == null || player == null || player != client.player || startedAt == 0L) return;
        float progress = MathHelper.clamp((float) (System.nanoTime() - startedAt) / STEP_NANOS, 0.0F, 1.0F);
        yaw = startYaw + (endYaw - startYaw) * progress;
        pitch = startPitch + (endPitch - startPitch) * progress;
        apply(client);
    }

    private void apply(MinecraftClient client) {
        boolean ownsRotation = Class_182ebe02.方徂(this, player);
        if (Class_182ebe02.方彸(player) && !ownsRotation) {
            yaw = startYaw = endYaw = Class_182ebe02.方徊();
            pitch = startPitch = endPitch = Class_182ebe02.方徃();
            return;
        }
        var previous = ownsRotation ? new Class_4e44cff2(Class_182ebe02.方徃(), Class_182ebe02.方徊())
                : new Class_4e44cff2(player.getPitch(), player.getYaw());
        var result = new Class_4e44cff2(pitch, yaw).quantized(previous, client.options.getMouseSensitivity().getValue());
        Class_182ebe02.方彾(this, player, result.yaw(), result.pitch(), 2);
    }

    public void release() {
        if (target == null) return;
        Class_182ebe02.方很(this);
        target = null;
        startedAt = 0L;
    }

    public void reset() {
        Class_182ebe02.方徇(this);
        target = null;
        player = null;
        startedAt = 0L;
        lastTick = Integer.MIN_VALUE;
        model.reset();
    }
}
