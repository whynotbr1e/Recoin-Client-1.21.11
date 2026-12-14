package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import ru.recoin.common.util.render.Fx3D;

import java.util.ArrayList;
import java.util.List;

public final class WaterTargetESP extends TargetFx {
    private static final Identifier RING = Identifier.of("recoin", "textures/circle_bold.png");
    private static final int STREAMS = 3;
    private static final int PER_STREAM = 30;
    private final double[] streamPosition = new double[3];
    private final List<Drop> drops = new ArrayList<>();
    private final List<Ripple> ripples = new ArrayList<>();
    private Vec3d center = Vec3d.ZERO;
    private float height = 1.8F;
    private float width = 0.6F;
    private double ground;
    private float rippleTimer;
    private float splashTimer;

    @Override
    protected void onAttach(LivingEntity target) {
        drops.clear();
        rippleTimer = 0.0F;
    }

    @Override
    protected void tickAttached(Vec3d center, float height, float width, float dt) {
        this.center = center;
        this.height = height;
        this.width = width;
        ground = center.y + 0.02;
        rippleTimer -= dt;
        if (rippleTimer <= 0.0F) {
            rippleTimer = 0.75F;
            ripples.add(new Ripple(center.x, ground, center.z, width * 0.5F + 0.1F, width * 0.5F + 0.8F, 1.4F));
        }
        splashTimer -= dt;
        if (splashTimer <= 0.0F) {
            splashTimer = rand(0.08F, 0.2F);
            double angle = random.nextDouble() * Math.PI * 2.0;
            Drop d = new Drop();
            d.x = center.x + Math.cos(angle) * (width * 0.5 + 0.2);
            d.y = center.y + height * rand(0.7F, 1.05F);
            d.z = center.z + Math.sin(angle) * (width * 0.5 + 0.2);
            d.vx = Math.cos(angle) * rand(0.4F, 1.0F);
            d.vz = Math.sin(angle) * rand(0.4F, 1.0F);
            d.vy = rand(0.6F, 1.8F);
            d.size = rand(0.05F, 0.08F);
            d.ground = ground;
            drops.add(d);
        }
        advance(dt);
    }

    private void advance(float dt) {
        for (int i = drops.size() - 1; i >= 0; i--) {
            Drop d = drops.get(i);
            d.vy -= 9.0F * dt;
            d.x += d.vx * dt;
            d.y += d.vy * dt;
            d.z += d.vz * dt;
            if (d.y <= d.ground) {
                ripples.add(new Ripple(d.x, d.ground, d.z, 0.05F, 0.45F, 0.7F));
                drops.remove(i);
            }
        }
        for (int i = ripples.size() - 1; i >= 0; i--) {
            Ripple r = ripples.get(i);
            r.age += dt;
            if (r.age >= r.life) ripples.remove(i);
        }
    }

    private float streamProgress(int index) {
        return (index / (float) PER_STREAM + time * 0.33F) % 1.0F;
    }

    private double[] streamPoint(int stream, float s) {
        double angle = stream * MathHelper.TAU / STREAMS + s * MathHelper.TAU * 1.25 + time * 1.4;
        double radius = (width * 0.5 + 0.2) * (1.0 + 0.1 * MathHelper.sin(s * 9.0F + time));
        streamPosition[0] = center.x + Math.cos(angle) * radius;
        streamPosition[1] = center.y + s * height * 1.1;
        streamPosition[2] = center.z + Math.sin(angle) * radius;
        return streamPosition;
    }

    @Override
    protected void onRelease() {
        double floor = findGround(center.x, center.y + 0.5, center.z);
        for (int stream = 0; stream < STREAMS; stream++) {
            for (int i = 0; i < PER_STREAM; i += 2) {
                double[] p = streamPoint(stream, streamProgress(i));
                Drop d = new Drop();
                d.x = p[0];
                d.y = p[1];
                d.z = p[2];
                d.vx = (p[0] - center.x) * rand(0.4F, 1.2F);
                d.vz = (p[2] - center.z) * rand(0.4F, 1.2F);
                d.vy = rand(-0.2F, 0.8F);
                d.size = rand(0.06F, 0.09F);
                d.ground = floor;
                drops.add(d);
            }
        }
    }

    @Override
    protected boolean tickReleased(float dt) {
        advance(dt);
        return !drops.isEmpty() || !ripples.isEmpty();
    }

    @Override
    protected void render(MatrixStack matrices) {
        float scale = attached != null ? appear : 1.0F;
        if (!ripples.isEmpty() && Fx3D.begin(matrices, RING, true, true)) {
            for (Ripple r : ripples) {
                float t = r.age / r.life;
                float radius = r.from + (r.to - r.from) * (1.0F - (1.0F - t) * (1.0F - t));
                Matrix4f m = Fx3D.at(r.x, r.y, r.z).rotateX(MathHelper.HALF_PI);
                Fx3D.quad(m, radius * 2.0F, radius * 2.0F, 0.0F, 0.0F, 1.0F, 1.0F, 0xFF7FD8FF, (1.0F - t) * 0.55F);
            }
            Fx3D.end();
        }
        if (attached == null && drops.isEmpty()) return;
        if (!Fx3D.begin(matrices, Fx3D.GLOW, true, true)) return;
        if (attached != null) {
            for (int stream = 0; stream < STREAMS; stream++) {
                for (int i = 0; i < PER_STREAM; i++) {
                    float s = streamProgress(i);
                    if (s > scale) continue;
                    double[] p = streamPoint(stream, s);
                    float edge = Math.min(1.0F, Math.min(s / 0.12F, (1.0F - s) / 0.15F));
                    float size = 0.07F + 0.06F * MathHelper.sin(s * MathHelper.PI);
                    Fx3D.billboard(p[0], p[1], p[2], size * 3.2F, 0xFF2E9BFF, edge * 0.28F);
                    Fx3D.billboard(p[0], p[1], p[2], size * 1.3F, 0xFF8FE3FF, edge * 0.8F);
                    Fx3D.billboard(p[0], p[1], p[2], size * 0.45F, 0xFFFFFFFF, edge * 0.9F);
                }
            }
        }
        for (Drop d : drops) {
            Fx3D.billboard(d.x, d.y, d.z, d.size * 2.8F, 0xFF2E9BFF, 0.3F);
            Fx3D.billboard(d.x, d.y, d.z, d.size, 0xFFB8EEFF, 0.9F);
        }
        Fx3D.end();
    }

    @Override
    protected void clear() {
        drops.clear();
        ripples.clear();
    }

    private static final class Drop {
        double x, y, z, vx, vy, vz, ground;
        float size;
    }

    private static final class Ripple {
        final double x, y, z;
        final float from, to, life;
        float age;

        Ripple(double x, double y, double z, float from, float to, float life) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.from = from;
            this.to = to;
            this.life = life;
        }
    }
}
