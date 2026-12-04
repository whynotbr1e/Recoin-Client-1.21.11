package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import ru.recoin.common.util.render.Fx3D;

public final class SnowflakeTargetESP extends TargetFx {
    private static final Identifier FLAKE = Identifier.of("minecraft", "textures/fx/fx_snowflake.png");
    private static final int PER_RING = 7;
    private static final int SPARKLES = 22;
    private final Flake[] flakes = new Flake[PER_RING * 2];
    private final float[] sparkleSeeds = new float[SPARKLES * 3];
    private Vec3d lastCenter = Vec3d.ZERO;
    private float lastHeight = 1.8F;
    private float lastWidth = 0.6F;

    @Override
    protected void onAttach(LivingEntity target) {
        for (int i = 0; i < flakes.length; i++) {
            Flake f = new Flake();
            f.ring = i / PER_RING;
            f.angle = (i % PER_RING) * MathHelper.TAU / PER_RING;
            f.size = rand(0.2F, 0.3F);
            f.spin = rand(0.0F, 360.0F);
            f.spinSpeed = rand(-60.0F, 60.0F);
            f.tumble = rand(0.0F, MathHelper.TAU);
            f.alpha = 1.0F;
            flakes[i] = f;
        }
        for (int i = 0; i < sparkleSeeds.length; i++) sparkleSeeds[i] = random.nextFloat();
    }

    @Override
    protected void tickAttached(Vec3d center, float height, float width, float dt) {
        lastCenter = center;
        lastHeight = height;
        lastWidth = width;
        for (Flake f : flakes) {
            if (f == null) continue;
            float direction = f.ring == 0 ? 1.0F : -1.0F;
            float tilt = (f.ring == 0 ? 0.42F : -0.42F) + MathHelper.sin(time * 0.4F) * 0.08F;
            float angle = f.angle + time * 0.7F * direction;
            double radius = width * 0.5 + 0.32 + f.ring * 0.08;
            double ox = Math.cos(angle) * radius;
            double oz = Math.sin(angle) * radius;
            double oy = oz * Math.sin(tilt);
            oz *= Math.cos(tilt);
            f.x = center.x + ox;
            f.y = center.y + height * 0.55 + oy;
            f.z = center.z + oz;
            f.spin += f.spinSpeed * dt;
        }
    }

    @Override
    protected void onRelease() {
        double ground = findGround(lastCenter.x, lastCenter.y + 0.5, lastCenter.z);
        for (Flake f : flakes) {
            if (f == null) continue;
            f.vy = rand(-0.2F, 0.2F);
            f.ground = ground;
            f.alpha = 1.0F;
        }
    }

    @Override
    protected boolean tickReleased(float dt) {
        boolean alive = false;
        for (Flake f : flakes) {
            if (f == null) continue;
            if (f.y > f.ground) {
                f.vy = Math.max(-0.7, f.vy - 1.2 * dt);
                f.y = Math.max(f.ground, f.y + f.vy * dt);
                f.x += MathHelper.sin(time * 1.8F + f.tumble) * 0.35 * dt;
                f.z += MathHelper.cos(time * 1.5F + f.tumble) * 0.35 * dt;
                f.spin += f.spinSpeed * dt;
            } else {
                f.alpha = Math.max(0.0F, f.alpha - dt * 0.6F);
            }
            alive |= f.alpha > 0.0F;
        }
        return alive;
    }

    @Override
    protected void render(MatrixStack matrices) {
        float scale = attached != null ? appear : 1.0F;
        if (Fx3D.begin(matrices, Fx3D.GLOW, true, true)) {
            for (Flake f : flakes) {
                if (f == null) continue;
                Fx3D.billboard(f.x, f.y, f.z, f.size * 2.4F * scale, 0xFF9CD6FF, 0.3F * f.alpha);
            }
            if (attached != null) {
                for (int i = 0; i < SPARKLES; i++) {
                    float a = sparkleSeeds[i * 3] * MathHelper.TAU + time * 0.25F;
                    float level = sparkleSeeds[i * 3 + 1];
                    float twinkle = MathHelper.sin(time * (2.0F + sparkleSeeds[i * 3 + 2] * 3.0F) + i);
                    if (twinkle < 0.55F) continue;
                    double radius = lastWidth * 0.5 + 0.15 + sparkleSeeds[i * 3 + 2] * 0.35;
                    float glow = (twinkle - 0.55F) / 0.45F;
                    Fx3D.billboard(lastCenter.x + Math.cos(a) * radius, lastCenter.y + level * lastHeight * 1.1,
                            lastCenter.z + Math.sin(a) * radius, 0.09F * glow * scale, 0xFFEAF6FF, glow * scale);
                }
            }
            Fx3D.end();
        }
        if (Fx3D.begin(matrices, FLAKE, false, true)) {
            for (Flake f : flakes) {
                if (f == null) continue;
                Matrix4f m = Fx3D.at(f.x, f.y, f.z);
                if (released && f.y <= f.ground) {
                    m.rotateX(MathHelper.HALF_PI);
                } else {
                    m.rotateY(time * 0.6F + f.tumble).rotateX(MathHelper.sin(time * 0.8F + f.tumble) * 0.5F);
                }
                m.rotateZ((float) Math.toRadians(f.spin));
                Fx3D.quad(m, f.size * scale, f.size * scale, 0.0F, 0.0F, 1.0F, 1.0F, 0xFFFFFFFF, f.alpha);
            }
            Fx3D.end();
        }
    }

    @Override
    protected void clear() {
        for (int i = 0; i < flakes.length; i++) flakes[i] = null;
    }

    private static final class Flake {
        double x, y, z, vy, ground;
        int ring;
        float angle, size, spin, spinSpeed, tumble, alpha;
    }
}
