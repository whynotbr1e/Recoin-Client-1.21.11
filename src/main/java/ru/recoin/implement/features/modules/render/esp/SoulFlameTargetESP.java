package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.render.Fx3D;

import java.util.ArrayList;
import java.util.List;

public final class SoulFlameTargetESP extends TargetFx {
    private static final int MAX_FLAMES = 170;
    private final List<Flame> flames = new ArrayList<>();
    private float spawnBudget;

    @Override
    protected void onAttach(LivingEntity target) {
        spawnBudget = 0.0F;
    }

    @Override
    protected void tickAttached(Vec3d center, float height, float width, float dt) {
        float danger = 1.0F - health();
        spawnBudget += dt * (95.0F + danger * 60.0F) * appear;
        while (spawnBudget >= 1.0F && flames.size() < MAX_FLAMES) {
            spawnBudget -= 1.0F;
            Flame f = new Flame();
            boolean spark = random.nextFloat() < 0.12F;
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = width * 0.5 * rand(0.55F, 1.05F);
            f.x = center.x + Math.cos(angle) * radius;
            f.y = center.y + rand(0.0F, 0.15F);
            f.z = center.z + Math.sin(angle) * radius;
            f.vx = -Math.cos(angle) * rand(0.05F, 0.25F);
            f.vz = -Math.sin(angle) * rand(0.05F, 0.25F);
            f.vy = (spark ? rand(1.8F, 2.8F) : rand(0.9F, 1.6F)) * (1.0F + danger * 0.6F) * (height / 1.8F);
            f.life = spark ? rand(0.8F, 1.3F) : rand(0.55F, 0.95F) * (1.0F + danger * 0.5F);
            f.size = spark ? rand(0.03F, 0.05F) : rand(0.18F, 0.3F);
            f.phase = rand(0.0F, MathHelper.TAU);
            f.spark = spark;
            f.danger = danger;
            flames.add(f);
        }
        if (spawnBudget > 1.0F) spawnBudget = 1.0F;
        advance(dt);
    }

    private void advance(float dt) {
        for (int i = flames.size() - 1; i >= 0; i--) {
            Flame f = flames.get(i);
            f.age += dt;
            if (f.age >= f.life) {
                flames.remove(i);
                continue;
            }
            float wobble = f.spark ? 1.6F : 0.5F;
            f.x += (f.vx + MathHelper.sin(time * 9.0F + f.phase) * wobble * 0.25) * dt;
            f.y += f.vy * dt;
            f.z += (f.vz + MathHelper.cos(time * 8.0F + f.phase) * wobble * 0.25) * dt;
            f.vy *= (float) Math.exp(-0.6F * dt);
        }
    }

    @Override
    protected void onRelease() {
    }

    @Override
    protected boolean tickReleased(float dt) {
        advance(dt);
        return !flames.isEmpty();
    }

    @Override
    protected void render(MatrixStack matrices) {
        if (!Fx3D.begin(matrices, Fx3D.GLOW, true, true)) return;
        for (Flame f : flames) {
            float t = f.age / f.life;
            float fadeIn = Math.min(1.0F, t / 0.12F);
            float fade = fadeIn * (1.0F - t) * (1.0F - t);
            int base = Fx3D.mix(0xFF59C8FF, 0xFFFF5A2E, f.danger);
            int tip = Fx3D.mix(0xFF6B3BFF, 0xFFB01E5A, f.danger);
            int color = t < 0.35F ? Fx3D.mix(0xFFE8FBFF, base, t / 0.35F) : Fx3D.mix(base, tip, (t - 0.35F) / 0.65F);
            if (f.spark) {
                Fx3D.billboard(f.x, f.y, f.z, f.size * 3.0F, color, fade);
                continue;
            }
            float size = f.size * (1.0F - t * 0.55F);
            float flicker = 0.85F + 0.15F * MathHelper.sin(time * 23.0F + f.phase * 5.0F);
            Fx3D.billboard(f.x, f.y, f.z, size, size * 1.7F, MathHelper.sin(time * 3.0F + f.phase) * 0.25F, color, fade * 0.55F * flicker);
            Fx3D.billboard(f.x, f.y, f.z, size * 0.45F, size * 0.9F, 0.0F, 0xFFFFFFFF, fade * 0.35F * (1.0F - t));
        }
        Fx3D.end();
    }

    @Override
    protected void clear() {
        flames.clear();
    }

    private static final class Flame {
        double x, y, z, vx, vy, vz;
        float age, life, size, phase, danger;
        boolean spark;
    }
}
