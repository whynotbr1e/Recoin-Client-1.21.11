package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.render.Fx3D;

public final class FireflyTargetESP extends TargetFx {
    private static final int COUNT = 28;
    private static final int TRAIL = 6;
    private final Fly[] flies = new Fly[COUNT];

    @Override
    protected void onAttach(LivingEntity target) {
        for (int i = 0; i < COUNT; i++) {
            Fly f = new Fly();
            f.seedA = rand(0.0F, 100.0F);
            f.seedB = rand(0.0F, 100.0F);
            f.seedC = rand(0.0F, 100.0F);
            f.blink = rand(0.0F, MathHelper.TAU);
            f.blinkSpeed = rand(1.6F, 3.4F);
            f.size = rand(0.05F, 0.09F);
            f.warm = random.nextFloat();
            flies[i] = f;
        }
    }

    @Override
    protected void tickAttached(Vec3d center, float height, float width, float dt) {
        for (Fly f : flies) {
            if (f == null) continue;
            float t = time * 0.35F;
            double angle = f.seedA + t * (0.6 + 0.3 * MathHelper.sin(f.seedB));
            double radius = width * 0.5 + 0.12 + 0.3 * (0.5 + 0.5 * MathHelper.sin(t * 1.3F + f.seedC));
            double y = center.y + height * (0.5 + 0.55 * MathHelper.sin(t * 0.9F + f.seedB));
            step(f, center.x + Math.cos(angle) * radius + MathHelper.sin(t * 2.1F + f.seedC) * 0.12,
                    y, center.z + Math.sin(angle) * radius + MathHelper.cos(t * 1.7F + f.seedA) * 0.12, dt);
            f.alpha = Math.min(1.0F, f.alpha + dt * 0.8F);
        }
    }

    private void step(Fly f, double x, double y, double z, float dt) {
        if (f.placed) {
            f.vx = (x - f.x) / dt;
            f.vy = (y - f.y) / dt;
            f.vz = (z - f.z) / dt;
        }
        System.arraycopy(f.trail, 0, f.trail, 3, (TRAIL - 1) * 3);
        f.trail[0] = x;
        f.trail[1] = y;
        f.trail[2] = z;
        if (!f.placed) for (int i = 1; i < TRAIL; i++) System.arraycopy(f.trail, 0, f.trail, i * 3, 3);
        f.x = x;
        f.y = y;
        f.z = z;
        f.placed = true;
    }

    @Override
    protected void onRelease() {
        for (Fly f : flies) {
            if (f == null) continue;
            f.vx = f.vx * 0.3 + rand(-0.6F, 0.6F);
            f.vy = rand(0.2F, 0.8F);
            f.vz = f.vz * 0.3 + rand(-0.6F, 0.6F);
        }
    }

    @Override
    protected boolean tickReleased(float dt) {
        boolean alive = false;
        for (Fly f : flies) {
            if (f == null) continue;
            step(f, f.x + f.vx * dt, f.y + f.vy * dt, f.z + f.vz * dt, dt);
            f.alpha = Math.max(0.0F, f.alpha - dt * 0.4F);
            alive |= f.alpha > 0.0F;
        }
        return alive;
    }

    @Override
    protected void render(MatrixStack matrices) {
        if (!Fx3D.begin(matrices, Fx3D.GLOW, true, true)) return;
        float scale = attached != null ? appear : 1.0F;
        for (Fly f : flies) {
            if (f == null || f.alpha <= 0.0F) continue;
            float pulse = 0.5F + 0.5F * MathHelper.sin(time * f.blinkSpeed + f.blink);
            float glow = (float) Math.pow(pulse, 2.2) * f.alpha * scale;
            if (glow < 0.02F) continue;
            int color = Fx3D.mix(0xFFFFE66B, 0xFFB8FF5A, f.warm);
            for (int i = TRAIL - 1; i >= 1; i--) {
                float k = 1.0F - i / (float) TRAIL;
                Fx3D.billboard(f.trail[i * 3], f.trail[i * 3 + 1], f.trail[i * 3 + 2], f.size * (0.6F + k), color, glow * k * 0.25F);
            }
            Fx3D.billboard(f.x, f.y, f.z, f.size * 6.0F, color, glow * 0.18F);
            Fx3D.billboard(f.x, f.y, f.z, f.size * 2.2F, color, glow * 0.7F);
            Fx3D.billboard(f.x, f.y, f.z, f.size, 0xFFFFFFF0, glow);
        }
        Fx3D.end();
    }

    @Override
    protected void clear() {
        for (int i = 0; i < COUNT; i++) flies[i] = null;
    }

    private static final class Fly {
        double x, y, z, vx, vy, vz;
        final double[] trail = new double[TRAIL * 3];
        float seedA, seedB, seedC, blink, blinkSpeed, size, warm, alpha;
        boolean placed;
    }
}
