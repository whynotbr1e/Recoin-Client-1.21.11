package ru.recoin.mixins.wardentest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.misc.AutoWardenTest;

@Mixin(GameRenderer.class)
public abstract class WardenTestGameRendererMixin {
   @Inject(method = "render", at = @At("HEAD"))
   private void recoin$wtFrame(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
      if (tick) {
         AutoWardenTest mod = AutoWardenTest.getInstance();
         if (mod != null && mod.isState()) {
            mod.frame(MinecraftClient.getInstance());
         }
      }
   }
}
