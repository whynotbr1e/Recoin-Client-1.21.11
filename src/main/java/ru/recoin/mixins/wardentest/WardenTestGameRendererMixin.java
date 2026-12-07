package ru.recoin.mixins.wardentest;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.misc.WardenFly;

@Mixin(GameRenderer.class)
public abstract class WardenTestGameRendererMixin {
   @WrapWithCondition(method = "render", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/MinecraftClient;openGameMenu(Z)V"))
   private boolean recoin$allowPauseOnFocusLoss(MinecraftClient client, boolean pauseOnly) {
      return !WardenFly.shouldKeepRunningInBackground(client);
   }

   @Inject(method = "render", at = @At("HEAD"))
   private void recoin$wtFrame(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
      if (tick) {
         WardenFly mod = WardenFly.getInstance();
         if (mod != null && mod.isState()) {
            mod.frame(MinecraftClient.getInstance());
         }
      }
   }
}
