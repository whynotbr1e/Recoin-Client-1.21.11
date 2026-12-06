package ru.recoin.mixins.wardentest;

import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.misc.AutoWardenTest;

@Mixin(ClientWorld.class)
public abstract class WardenTestClientWorldMixin {
   @Inject(method = "handleBlockUpdate", at = @At("HEAD"))
   private void recoin$wardenTestBlockChanged(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
      AutoWardenTest mod = AutoWardenTest.getInstance();
      if (mod != null && mod.isState()) {
         mod.blockChanged(pos, state);
      }
   }
}
