package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.block.BlockState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import ru.recoin.common.QuickImports;

import java.util.Random;

public abstract class TargetFx implements QuickImports {
    protected final Random random = new Random();
    protected LivingEntity attached;
    protected float time;
    protected float appear;
    protected boolean released;
    private long lastFrame;

    public final void update(MatrixStack matrices, float tickDelta, LivingEntity target) {
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 0.016F : MathHelper.clamp((now - lastFrame) / 1.0E9F, 0.001F, 0.05F);
        lastFrame = now;
        time += dt;

        if (target != attached) {
            if (attached != null) {
                released = true;
                onRelease();
            }
            attached = target;
            if (target != null) {
                released = false;
                appear = 0.0F;
                onAttach(target);
            }
        }

        if (attached != null) {
            appear = Math.min(1.0F, appear + dt * 1.6F);
            Vec3d center = new Vec3d(
                    MathHelper.lerp(tickDelta, attached.lastRenderX, attached.getX()),
                    MathHelper.lerp(tickDelta, attached.lastRenderY, attached.getY()),
                    MathHelper.lerp(tickDelta, attached.lastRenderZ, attached.getZ()));
            tickAttached(center, attached.getHeight(), attached.getWidth(), dt);
        } else if (released) {
            if (!tickReleased(dt)) {
                released = false;
                clear();
            }
        }
        if (attached != null || released) render(matrices);
    }

    public void reset() {
        attached = null;
        released = false;
        clear();
    }

    public boolean isIdle() {
        return attached == null && !released;
    }

    protected float health() {
        if (attached == null) return 1.0F;
        return MathHelper.clamp(attached.getHealth() / Math.max(1.0F, attached.getMaxHealth()), 0.0F, 1.0F);
    }

    protected float rand(float min, float max) {
        return min + random.nextFloat() * (max - min);
    }

    protected double findGround(double gx, double fromY, double gz) {
        if (mc.world == null) return fromY - 1.0;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int startY = MathHelper.floor(fromY);
        for (int by = startY; by > startY - 12; by--) {
            pos.set(MathHelper.floor(gx), by, MathHelper.floor(gz));
            BlockState state = mc.world.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(mc.world, pos);
            if (!shape.isEmpty()) {
                double top = by + shape.getMax(Direction.Axis.Y);
                if (top <= fromY + 0.05) return top + 0.015;
            }
        }
        return fromY - 1.0;
    }

    protected abstract void onAttach(LivingEntity target);

    protected abstract void tickAttached(Vec3d center, float height, float width, float dt);

    protected abstract void onRelease();

    protected abstract boolean tickReleased(float dt);

    protected abstract void render(MatrixStack matrices);

    protected abstract void clear();
}
