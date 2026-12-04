package ru.recoin.mixins.noclip;

import ru.recoin.implement.features.modules.movement.noclip.NoClipHiddenBlocks;

import net.minecraft.block.AbstractBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.block.ShapeContext;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractBlock.AbstractBlockState.class)
public abstract class NoClipBlockStateMixin {
    @Inject(method = "getCollisionShape(Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/ShapeContext;)Lnet/minecraft/util/shape/VoxelShape;",
            at = @At("HEAD"), cancellable = true)
    private void noClipCollision(BlockView world, BlockPos pos, ShapeContext context,
                                 CallbackInfoReturnable<VoxelShape> cir) {
        if (NoClipHiddenBlocks.contains(pos)) cir.setReturnValue(VoxelShapes.empty());
    }

    @Inject(method = "getCollisionShape(Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/shape/VoxelShape;",
            at = @At("HEAD"), cancellable = true)
    private void noClipCollisionWithoutContext(BlockView world, BlockPos pos,
                                               CallbackInfoReturnable<VoxelShape> cir) {
        if (NoClipHiddenBlocks.contains(pos)) cir.setReturnValue(VoxelShapes.empty());
    }
}
