package ru.recoin.mixins;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.event.EventManager;
import ru.recoin.implement.events.block.PlaceBlockEvent;

@Mixin(Block.class)
public class BlockPlacementMixin {
    @Inject(method = "onPlaced", at = @At("HEAD"))
    private void recoin$blockPlaced(World world, BlockPos pos, BlockState state,
                                          LivingEntity placer, ItemStack stack, CallbackInfo ci) {
        if (world.isClient() && placer == MinecraftClient.getInstance().player && state.isOf(Blocks.OBSIDIAN)) {
            EventManager.callEvent(new PlaceBlockEvent(state.getBlock(), pos.toImmutable()));
        }
    }
}
