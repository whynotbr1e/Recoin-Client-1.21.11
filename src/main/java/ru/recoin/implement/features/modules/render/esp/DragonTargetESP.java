package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Fx3D;

import java.util.ArrayList;
import java.util.List;

public final class DragonTargetESP extends TargetFx {
    private static final int SEGMENTS = 48;
    private static final float[] SEGMENT_SIZES = new float[SEGMENTS];

    static {
        for (int k = 0; k < SEGMENTS; k++) {
            float along = k / (float) SEGMENTS;
            SEGMENT_SIZES[k] = 0.29F * (float) Math.pow(1.0F - along, 0.75F) + 0.045F;
        }
    }
    private static final float SPACING = 0.045F;
    private final List<Spark> sparks = new ArrayList<>();
    private Vec3d center = Vec3d.ZERO;
    private float height = 1.8F;
    private float width = 0.6F;
    private float bodyTime;
    private float breathTimer;
    private double flyX, flyY, flyZ, flyVx, flyVz;
    private float fade = 1.0F;

    @Override
    protected void onAttach(LivingEntity target) {
        flyX = flyY = flyZ = 0.0;
        fade = 1.0F;
    }

    @Override
    protected void tickAttached(Vec3d center, float height, float width, float dt) {
        this.center = center;
        this.height = height;
        this.width = width;
        bodyTime += dt;
        breathTimer -= dt;
        if (breathTimer <= 0.0F) {
            breathTimer = rand(1.6F, 3.2F);
            breathe();
        }
        advanceSparks(dt);
    }

    private void curve(float t, double[] out) {
        double angle = t * 1.25;
        double radius = width * 0.5 + 0.5 + 0.12 * MathHelper.sin(t * 0.7F);
        out[0] = center.x + Math.cos(angle) * radius + flyX;
        out[1] = center.y + height * (0.55 + 0.36 * MathHelper.sin(t * 1.3F)) + flyY;
        out[2] = center.z + Math.sin(angle) * radius + flyZ;
    }

    private void breathe() {
        double[] head = new double[3];
        double[] neck = new double[3];
        curve(bodyTime, head);
        curve(bodyTime - SPACING, neck);
        double fx = head[0] - neck[0], fy = head[1] - neck[1], fz = head[2] - neck[2];
        double length = Math.max(1.0E-6, Math.sqrt(fx * fx + fy * fy + fz * fz));
        for (int i = 0; i < 26; i++) {
            Spark s = new Spark();
            s.x = head[0];
            s.y = head[1];
            s.z = head[2];
            double speed = rand(1.5F, 3.2F);
            s.vx = fx / length * speed + rand(-0.5F, 0.5F);
            s.vy = fy / length * speed + rand(-0.3F, 0.5F);
            s.vz = fz / length * speed + rand(-0.5F, 0.5F);
            s.life = rand(0.4F, 0.8F);
            s.size = rand(0.04F, 0.08F);
            sparks.add(s);
        }
    }

    private void advanceSparks(float dt) {
        for (int i = sparks.size() - 1; i >= 0; i--) {
            Spark s = sparks.get(i);
            s.age += dt;
            if (s.age >= s.life) {
                sparks.remove(i);
                continue;
            }
            float drag = (float) Math.exp(-2.2F * dt);
            s.vx *= drag;
            s.vy = s.vy * drag + 0.4F * dt;
            s.vz *= drag;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.z += s.vz * dt;
        }
    }

    @Override
    protected void onRelease() {
        double[] head = new double[3];
        curve(bodyTime, head);
        double angle = Math.atan2(head[2] - center.z, head[0] - center.x);
        flyVx = Math.cos(angle) * 2.5;
        flyVz = Math.sin(angle) * 2.5;
        breathe();
    }

    @Override
    protected boolean tickReleased(float dt) {
        bodyTime += dt * 1.6F;
        flyX += flyVx * dt;
        flyY += 2.6 * dt;
        flyZ += flyVz * dt;
        fade = Math.max(0.0F, fade - dt * 0.6F);
        advanceSparks(dt);
        return fade > 0.0F || !sparks.isEmpty();
    }

    @Override
    protected void render(MatrixStack matrices) {
        if (!Fx3D.begin(matrices, Fx3D.GLOW, true, true)) return;
        int theme = ColorUtil.getClientColor();
        int tail = Fx3D.mix(theme, 0xFFFFD27A, 0.65F);
        int visible = attached != null ? Math.max(2, Math.round(SEGMENTS * appear)) : SEGMENTS;
        double[] p = new double[3];
        double[] q = new double[3];
        for (int k = visible - 1; k >= 0; k--) {
            float t = bodyTime - k * SPACING;
            curve(t, p);
            curve(t + 0.01F, q);
            double tx = q[0] - p[0], ty = q[1] - p[1], tz = q[2] - p[2];
            double tl = Math.max(1.0E-6, Math.sqrt(tx * tx + ty * ty + tz * tz));
            tx /= tl;
            ty /= tl;
            tz /= tl;
            double ux = -tx * ty, uy = 1.0 - ty * ty, uz = -tz * ty;
            double ul = Math.max(1.0E-6, Math.sqrt(ux * ux + uy * uy + uz * uz));
            ux /= ul;
            uy /= ul;
            uz /= ul;
            float along = k / (float) SEGMENTS;
            float size = SEGMENT_SIZES[k];
            int color = Fx3D.mix(theme, tail, along);
            float shimmer = 0.8F + 0.2F * MathHelper.sin(time * 7.0F - k * 0.6F);
            Fx3D.billboard(p[0], p[1], p[2], size * 2.6F, color, 0.16F * fade);
            Fx3D.billboard(p[0], p[1], p[2], size, color, 0.62F * shimmer * fade);
            Fx3D.billboard(p[0], p[1], p[2], size * 0.38F, 0xFFFFFFFF, 0.45F * fade);
            if (k % 3 == 0 && k > 2 && k < SEGMENTS - 4) {
                float spine = size * (0.75F + 0.35F * MathHelper.sin(time * 5.0F + k));
                Fx3D.billboard(p[0] + ux * spine, p[1] + uy * spine, p[2] + uz * spine, size * 0.35F, 0xFFFFE9A8, 0.75F * fade);
                Fx3D.billboard(p[0] + ux * spine * 1.5, p[1] + uy * spine * 1.5, p[2] + uz * spine * 1.5, size * 0.18F, 0xFFFFFFFF, 0.6F * fade);
            }
            if (k == 0) drawHead(p, tx, ty, tz, ux, uy, uz, theme);
        }
        for (Spark s : sparks) {
            float life = 1.0F - s.age / s.life;
            Fx3D.billboard(s.x, s.y, s.z, s.size * 2.5F, Fx3D.mix(0xFFFFF1B0, 0xFFFF5A2E, 1.0F - life), life * 0.8F);
        }
        Fx3D.end();
    }

    private void drawHead(double[] p, double tx, double ty, double tz, double ux, double uy, double uz, int theme) {
        double sx = ty * uz - tz * uy, sy = tz * ux - tx * uz, sz = tx * uy - ty * ux;
        Fx3D.billboard(p[0] + tx * 0.08, p[1] + ty * 0.08, p[2] + tz * 0.08, 0.95F, theme, 0.22F * fade);
        Fx3D.billboard(p[0] + tx * 0.12, p[1] + ty * 0.12, p[2] + tz * 0.12, 0.3F, 0xFFFFFFFF, 0.55F * fade);
        for (int side = -1; side <= 1; side += 2) {
            Fx3D.billboard(p[0] + tx * 0.1 + sx * side * 0.085 + ux * 0.06, p[1] + ty * 0.1 + sy * side * 0.085 + uy * 0.06,
                    p[2] + tz * 0.1 + sz * side * 0.085 + uz * 0.06, 0.07F, 0xFFFF2E3A, fade);
            for (int j = 1; j <= 4; j++) {
                double back = j * 0.06, lift = 0.07 + j * 0.045;
                Fx3D.billboard(p[0] - tx * back + sx * side * 0.07 + ux * lift, p[1] - ty * back + sy * side * 0.07 + uy * lift,
                        p[2] - tz * back + sz * side * 0.07 + uz * lift, 0.07F - j * 0.01F, 0xFFFFE9A8, 0.8F * fade);
            }
            for (int j = 1; j <= 12; j++) {
                double back = j * 0.055;
                double wave = MathHelper.sin(time * 4.0F + j * 0.6F + side) * 0.05;
                Fx3D.billboard(p[0] + tx * 0.16 - tx * back + sx * side * (0.09 + j * 0.012) + ux * wave,
                        p[1] + ty * 0.16 - ty * back + sy * side * (0.09 + j * 0.012) + uy * wave - j * 0.008,
                        p[2] + tz * 0.16 - tz * back + sz * side * (0.09 + j * 0.012) + uz * wave,
                        0.035F, theme, (1.0F - j / 13.0F) * 0.8F * fade);
            }
        }
    }

    @Override
    protected void clear() {
        sparks.clear();
        fade = 1.0F;
        flyX = flyY = flyZ = 0.0;
    }

    private static final class Spark {
        double x, y, z, vx, vy, vz;
        float age, life, size;
    }
}
