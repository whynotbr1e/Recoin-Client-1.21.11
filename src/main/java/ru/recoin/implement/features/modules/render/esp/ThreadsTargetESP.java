package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Fx3D;
import ru.recoin.implement.features.modules.render.TargetESP;

public final class ThreadsTargetESP extends TargetFx {
    private static final int STRANDS = 3;
    private static final int SEGMENTS = 64;
    private static final float TURNS = 1.35F;
    private static final int LOW_HEALTH_COLOR = 0xFFFF2A3C;

    private final Sample[] path = new Sample[SEGMENTS + 1];
    private Vec3d center = Vec3d.ZERO;
    private float height;
    private float radius;
    private float lowHealth;
    private float hit;
    private float releaseAlpha;

    public ThreadsTargetESP() {
        for (int i = 0; i < path.length; i++) path[i] = new Sample();
    }

    @Override
    protected void onAttach(LivingEntity target) {
        time = 0.0F;
    }

    @Override
    protected void tickAttached(Vec3d center, float height, float width, float dt) {
        this.center = center;
        this.height = height;
        radius = width * 0.62F + 0.10F;
        lowHealth = 1.0F - health();
        TargetESP esp = TargetESP.getInstance();
        hit = (esp == null || esp.isHitEffectEnabled()) ? MathHelper.clamp(attached.hurtTime / 10.0F, 0.0F, 1.0F) : 0.0F;
    }

    @Override
    protected void onRelease() {
        releaseAlpha = appear;
    }

    @Override
    protected boolean tickReleased(float dt) {
        releaseAlpha = Math.max(0.0F, releaseAlpha - dt * 2.5F);
        return releaseAlpha > 0.0F;
    }

    @Override
    protected void render(MatrixStack matrices) {
        if (!Fx3D.begin(matrices, Fx3D.GLOW, true, true)) return;
        try {
            Vec3d camera = Fx3D.camera();
            float alpha = released ? releaseAlpha : appear;
            float reach = alpha * (2.0F - alpha);
            int color = Fx3D.mix(ColorUtil.getClientColor(), LOW_HEALTH_COLOR, lowHealth * lowHealth);
            for (int strand = 0; strand < STRANDS; strand++) {
                sampleStrand(strand, reach, alpha, color);
                faceCamera(camera);
                drawRibbon(0.055F, 0.30F, color);
                drawRibbon(0.015F, 1.0F, 0);
            }
        } finally {
            Fx3D.end();
        }
    }

    private void sampleStrand(int strand, float reach, float alpha, int color) {
        float phase = MathHelper.TAU * strand / STRANDS;
        for (int i = 0; i <= SEGMENTS; i++) {
            float u = (float) i / SEGMENTS;
            float level = u * reach;
            float wave = MathHelper.TAU * level + phase - time * 1.6F;
            float angle = phase + time * 2.2F + level * TURNS * MathHelper.TAU + 0.16F * MathHelper.sin(wave);
            float orbit = radius * (1.0F + 0.08F * MathHelper.cos(wave * 2.0F));
            float y = 0.04F + level * 0.92F + 0.025F * MathHelper.sin(level * MathHelper.PI) * MathHelper.sin(wave);

            Sample sample = path[i];
            sample.position.set(center.x + orbit * MathHelper.cos(angle), center.y + height * y,
                    center.z + orbit * MathHelper.sin(angle));
            float taper = Math.min(1.0F, Math.min(u, 1.0F - u) * 10.0F);
            float pulse = Math.max(0.0F, MathHelper.cos(level * MathHelper.TAU - time * 3.0F + phase));
            pulse *= pulse;
            sample.taper = taper;
            sample.alpha = alpha * taper * (0.76F + 0.24F * pulse);
            sample.color = Fx3D.mix(color, 0xFFFFFFFF, 0.18F + 0.47F * pulse * pulse + 0.30F * hit);
        }
    }

    private void faceCamera(Vec3d camera) {
        for (int i = 0; i <= SEGMENTS; i++) {
            Sample sample = path[i];
            Vector3d p = sample.position;
            Vector3d side = sample.side;
            side.set(path[Math.min(SEGMENTS, i + 1)].position).sub(path[Math.max(0, i - 1)].position)
                    .cross(camera.x - p.x, camera.y - p.y, camera.z - p.z);
            if (side.lengthSquared() < 1.0E-16D) {
                if (i == 0) side.set(1.0, 0.0, 0.0);
                else side.set(path[i - 1].side);
            } else {
                side.normalize();
                if (i > 0 && side.dot(path[i - 1].side) < 0.0D) side.negate();
            }
        }
    }

    private void drawRibbon(float halfWidth, float strength, int color) {
        for (int i = 0; i < SEGMENTS; i++) {
            Sample from = path[i];
            Sample to = path[i + 1];
            from.edge(-halfWidth, 0.0F, strength, color);
            from.edge(halfWidth, 1.0F, strength, color);
            to.edge(halfWidth, 1.0F, strength, color);
            to.edge(-halfWidth, 0.0F, strength, color);
        }
    }

    @Override
    protected void clear() {
        center = Vec3d.ZERO;
        releaseAlpha = 0.0F;
    }

    private static final class Sample {
        final Vector3d position = new Vector3d();
        final Vector3d side = new Vector3d();
        float taper;
        float alpha;
        int color;

        void edge(float offset, float u, float strength, int overrideColor) {
            double width = offset * taper;
            Fx3D.vertex(position.x + side.x * width, position.y + side.y * width, position.z + side.z * width,
                    u, 0.5F, overrideColor == 0 ? color : overrideColor, alpha * strength);
        }
    }
}
