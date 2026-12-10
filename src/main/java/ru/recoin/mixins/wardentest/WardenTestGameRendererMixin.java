package ru.recoin.mixins.wardentest;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.implement.features.modules.misc.WardenFly;

@Mixin(GameRenderer.class)
public abstract class WardenTestGameRendererMixin {
   @WrapWithCondition(method = "render", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/MinecraftClient;openGameMenu(Z)V"))
   private boolean recoin$allowPauseOnFocusLoss(MinecraftClient client, boolean pauseOnly) {
      return !WardenFly.shouldKeepRunningInBackground(client);
   }

}
