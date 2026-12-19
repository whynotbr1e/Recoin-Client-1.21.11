package ru.recoin.common.util.render.itemphysics;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.model.json.Transformation;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import ru.recoin.implement.features.modules.render.ItemPhysics;

public final class ItemPhysicsRenderer {
    private static final MinecraftClient MC = MinecraftClient.getInstance();

    private ItemPhysicsRenderer() {
    }

    public static boolean render(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, Random random) {
        if (!ItemPhysics.active()) return false;
        ItemPhysicsState physics = (ItemPhysicsState) state;
        if (state.age < 1.0F || physics.recoin$skipRendering() || state.itemRenderState.isEmpty()) return false;
        matrices.push();
        random.setSeed(state.seed);
        int amount = state.renderedAmount;
        boolean block = physics.recoin$isBlock();
        Transformation transform = state.itemRenderState.layers[0].transform;
        matrices.multiply(RotationAxis.POSITIVE_X.rotation((float) (Math.PI / 2)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(physics.recoin$getYaw()));
        if (state.age != 0.0F && (block || MC.options != null)) {
            if (block) {
                matrices.translate(0.0, -0.2, -0.08);
            } else if (physics.recoin$hasAdditionalOffset()) {
                matrices.translate(0.0, 0.0, -0.14 - state.uniqueOffset * 0.007957747154594767);
            } else {
                matrices.translate(0.0, 0.0, -0.04 - state.uniqueOffset * 0.007957747154594767);
            }
            double scaleY = transform.scale().y();
            if (block) matrices.translate(0.0, scaleY, 0.0);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation(physics.recoin$getPitch()));
            if (block) matrices.translate(0.0, -scaleY, 0.0);
        }
        if (!block) matrices.translate(0.0F, 0.0F, -0.09375F * (amount - 1) * 0.5F);
        float scaleX = transform.scale().x();
        float scaleY = transform.scale().y();
        float scaleZ = transform.scale().z();
        for (int i = 0; i < amount; i++) {
            matrices.push();
            if (i > 0 && block) {
                matrices.translate((random.nextFloat() * 2.0F - 1.0F) * scaleX,
                        (random.nextFloat() * 2.0F - 1.0F) * scaleY,
                        (random.nextFloat() * 2.0F - 1.0F) * scaleZ);
            }
            state.itemRenderState.render(matrices, queue, state.light, OverlayTexture.DEFAULT_UV, state.outlineColor);
            matrices.pop();
            if (!block && i + 1 < amount) matrices.translate(0.0F, 0.0F, 0.09375F * scaleZ);
        }
        matrices.pop();
        return true;
    }

    public static void update(ItemEntity entity, ItemEntityRenderState state) {
        ItemPhysics module = ItemPhysics.getInstance();
        if (entity == null || module == null) return;
        boolean blockItem = ((ItemPhysicsState) state).recoin$isBlock();
        if (entity.isOnGround()) {
            float pitch = entity.getPitch();
            if (pitch == 0.0F || blockItem && (pitch == 90.0F || pitch == 180.0F || pitch == 270.0F)) return;
        }
        float speed = MC.getRenderTickCounter().getFixedDeltaTicks() * 0.25F;
        if (MC.isPaused()) speed = 0.0F;
        Vec3d stuck = entity.movementMultiplier;
        if (stuck != null && stuck.lengthSquared() > 0.0) speed = (float) (speed * (stuck.x * 0.2));
        if (blockItem) {
            if (!entity.isOnGround()) {
                speed *= 2.0F;
                Fluid fluid = fluidAt(entity, false);
                if (fluid == null) fluid = fluidAt(entity, true);
                if (fluid != null) speed /= 1.0F + viscosity(fluid);
                entity.setPitch(entity.getPitch() + speed);
            } else {
                settleToRightAngle(entity, speed);
            }
        } else if (!Double.isNaN(entity.getX()) && !Double.isNaN(entity.getY()) && !Double.isNaN(entity.getZ()) && entity.getEntityWorld() != null) {
            if (entity.isOnGround()) {
                entity.setPitch(0.0F);
            } else {
                speed *= 2.0F;
                Fluid fluid = fluidAt(entity, false);
                if (fluid != null) speed /= 1.0F + viscosity(fluid);
                entity.setPitch(entity.getPitch() + speed);
            }
        }
    }

    private static void settleToRightAngle(ItemEntity entity, float speed) {
        float pitch = entity.getPitch();
        if (pitch == 0.0F || pitch == 90.0F || pitch == 180.0F || pitch == 270.0F) return;
        for (int i = 0; i < 4; i++) {
            double angle = i * 90;
            if (pitch > angle - 5.0 && pitch < angle + 5.0) {
                entity.setPitch((float) angle);
                return;
            }
        }
        double to0 = Math.abs(pitch);
        double to90 = Math.abs(pitch - 90.0F);
        double to180 = Math.abs(pitch - 180.0F);
        double to270 = Math.abs(pitch - 270.0F);
        if (to0 <= to90 && to0 <= to180 && to0 <= to270) {
            entity.setPitch(entity.getPitch() < 0.0F ? entity.getPitch() + speed : entity.getPitch() - speed);
        }
        if (to90 < to0 && to90 <= to180 && to90 <= to270) {
            entity.setPitch(entity.getPitch() - 90.0F < 0.0F ? entity.getPitch() + speed : entity.getPitch() - speed);
        }
        if (to180 < to90 && to180 < to0 && to180 <= to270) {
            entity.setPitch(entity.getPitch() - 180.0F < 0.0F ? entity.getPitch() + speed : entity.getPitch() - speed);
        }
        if (to270 < to90 && to270 < to180 && to270 < to0) {
            entity.setPitch(entity.getPitch() - 270.0F < 0.0F ? entity.getPitch() + speed : entity.getPitch() - speed);
        }
    }

    public static boolean slowsDown(ItemEntity entity) {
        BlockState state = entity.getEntityWorld().getBlockState(entity.getBlockPos());
        return state.isOf(Blocks.SNOW) || state.isOf(Blocks.SOUL_SAND) || state.isOf(Blocks.MUD);
    }

    private static float viscosity(Fluid fluid) {
        return fluid.isIn(FluidTags.LAVA) ? 6.0F : 1.0F;
    }

    private static Fluid fluidAt(ItemEntity entity, boolean below) {
        World world = entity.getEntityWorld();
        if (world == null) return null;
        BlockPos pos = below ? entity.getBlockPos().down() : entity.getBlockPos();
        FluidState state = world.getFluidState(pos);
        if (state.isEmpty()) return null;
        if (below) return state.getFluid();
        return entity.getY() - pos.getY() - 0.2 <= state.getHeight(world, pos) ? state.getFluid() : null;
    }
}
