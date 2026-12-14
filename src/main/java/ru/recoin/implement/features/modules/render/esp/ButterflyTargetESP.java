package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Fx3D;

public final class ButterflyTargetESP extends TargetFx {
    private static final Identifier WING = Identifier.of("recoin", "textures/fx/fx_butterfly_wing.png");
    private static final int COUNT = 7;
    private final Matrix4f wing = new Matrix4f();
    private final Butterfly[] butterflies = new Butterfly[COUNT];

    @Override
    protected void onAttach(LivingEntity target) {
        for (int i = 0; i < COUNT; i++) {
            Butterfly b = butterflies[i] == null ? new Butterfly() : butterflies[i];
            butterflies[i] = b;
            b.angle = i * MathHelper.TAU / COUNT + rand(-0.3F, 0.3F);
            b.speed = rand(0.7F, 1.3F) * (random.nextBoolean() ? 1.0F : -1.0F);
            b.radius = rand(0.85F, 1.15F);
            b.level = rand(0.25F, 0.95F);
            b.phase = rand(0.0F, MathHelper.TAU);
            b.size = rand(0.2F, 0.28F);
            b.hue = rand(-0.12F, 0.12F);
            b.alpha = 0.0F;
            b.placed = false;
        }
    }

    @Override
    protected void tickAttached(Vec3d center, float height, float width, float dt) {
        for (Butterfly b : butterflies) {
            if (b == null) continue;
            b.angle += b.speed * dt * (1.0F + 0.35F * MathHelper.sin(time * 0.9F + b.phase));
            float wander = MathHelper.sin(time * 0.7F + b.phase * 2.0F);
            double radius = (width * 0.5 + 0.2) * b.radius + wander * 0.1;
            double level = MathHelper.clamp(b.level + MathHelper.sin(time * 0.55F + b.phase) * 0.25F, 0.1F, 1.15F);
            move(b, center.x + Math.cos(b.angle) * radius,
                    center.y + level * height + MathHelper.sin(time * 3.1F + b.phase) * 0.06,
                    center.z + Math.sin(b.angle) * radius, dt);
            b.alpha = Math.min(1.0F, b.alpha + dt * 1.5F);
        }
    }

    private void move(Butterfly b, double x, double y, double z, float dt) {
        if (b.placed) {
            b.vx = (x - b.x) / dt;
            b.vy = (y - b.y) / dt;
            b.vz = (z - b.z) / dt;
        }
        b.x = x;
        b.y = y;
        b.z = z;
        b.placed = true;
    }

    @Override
    protected void onRelease() {
        for (Butterfly b : butterflies) {
            if (b == null) continue;
            double out = Math.atan2(b.vz, b.vx);
            b.vx = Math.cos(out) * rand(1.2F, 2.2F);
            b.vz = Math.sin(out) * rand(1.2F, 2.2F);
            b.vy = rand(0.9F, 1.6F);
        }
    }

    @Override
    protected boolean tickReleased(float dt) {
        boolean alive = false;
        for (Butterfly b : butterflies) {
            if (b == null) continue;
            b.x += b.vx * dt;
            b.y += (b.vy + MathHelper.sin(time * 4.0F + b.phase) * 0.6) * dt;
            b.z += b.vz * dt;
            b.alpha = Math.max(0.0F, b.alpha - dt * 0.45F);
            alive |= b.alpha > 0.0F;
        }
        return alive;
    }

    @Override
    protected void render(MatrixStack matrices) {
        int theme = ColorUtil.getClientColor();
        if (Fx3D.begin(matrices, Fx3D.GLOW, true, true)) {
            for (Butterfly b : butterflies) {
                if (b == null || b.alpha <= 0.0F) continue;
                Fx3D.billboard(b.x, b.y, b.z, b.size * 2.6F, tint(theme, b), 0.22F * b.alpha * appearOr(1.0F));
            }
            Fx3D.end();
        }
        if (Fx3D.begin(matrices, WING, false, true)) {
            for (Butterfly b : butterflies) {
                if (b == null || b.alpha <= 0.0F) continue;
                float heading = (float) Math.atan2(b.vx, b.vz);
                float flap = 0.25F + 0.95F * (0.5F + 0.5F * MathHelper.sin(time * 15.0F + b.phase * 3.0F));
                int color = tint(theme, b);
                float span = b.size;
                float chord = b.size * 0.95F;
                Matrix4f body = Fx3D.at(b.x, b.y, b.z).rotateY(heading).rotateX(-0.35F);
                Matrix4f right = wing.set(body).rotateZ(flap);
                Fx3D.quadXZ(right, 0.0F, span, chord * 0.5F, -chord * 0.5F, 0.0F, 1.0F, color, b.alpha);
                Matrix4f left = body.rotateZ(-flap);
                Fx3D.quadXZ(left, 0.0F, -span, chord * 0.5F, -chord * 0.5F, 0.0F, 1.0F, color, b.alpha);
            }
            Fx3D.end();
        }
    }

    private float appearOr(float fallback) {
        return attached != null ? appear : fallback;
    }

    private static int tint(int theme, Butterfly b) {
        return b.hue >= 0.0F ? Fx3D.mix(theme, 0xFFFFFFFF, b.hue * 2.0F) : Fx3D.mix(theme, 0xFFFF7AD9, -b.hue * 2.5F);
    }

    @Override
    protected void clear() {
        for (int i = 0; i < COUNT; i++) butterflies[i] = null;
    }

    private static final class Butterfly {
        double x, y, z, vx, vy, vz;
        float angle, speed, radius, level, phase, size, hue, alpha;
        boolean placed;
    }
}
