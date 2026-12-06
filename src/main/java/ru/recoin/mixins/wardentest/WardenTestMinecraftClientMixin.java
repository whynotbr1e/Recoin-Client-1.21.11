package ru.recoin.mixins.wardentest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.wardentest.Class_1d497ace;
import ru.recoin.implement.features.modules.misc.AutoWardenTest;

@Mixin(MinecraftClient.class)
public abstract class WardenTestMinecraftClientMixin {
   @Inject(method = "tick", at = @At("HEAD"))
   private void recoin$wtBeforeTick(CallbackInfo ci) {
      AutoWardenTest mod = AutoWardenTest.getInstance();
      if (mod != null && mod.isState()) {
         MinecraftClient mc = (MinecraftClient) (Object) this;
         Class_1d497ace.字撎.方怀(mc);
         mod.beforeTick(mc);
         Class_1d497ace.字撎.方怂(mc);
      }
   }

   @Inject(method = "tick", at = @At("RETURN"))
   private void recoin$wtAfterTick(CallbackInfo ci) {
      AutoWardenTest mod = AutoWardenTest.getInstance();
      if (mod != null && mod.isState()) {
         mod.afterTick((MinecraftClient) (Object) this);
      }
   }

   @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
   private void recoin$wtHideLootScreen(Screen screen, CallbackInfo ci) {
      if (screen instanceof GenericContainerScreen containerScreen) {
         AutoWardenTest mod = AutoWardenTest.getInstance();
         if (mod != null && mod.hideLootScreen(containerScreen)) {
            ci.cancel();
         }
      }
   }
}
