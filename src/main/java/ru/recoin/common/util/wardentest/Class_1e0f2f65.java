package ru.recoin.common.util.wardentest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import ru.recoin.mixins.wardentest.WardenTestClientPlayerInteractionManagerAccessor;

public final class Class_1e0f2f65 {
   public static void 方忤(MinecraftClient var0, int var1) {
      if (var0.player != null && var0.interactionManager != null) {
         WardenTestClientPlayerInteractionManagerAccessor var2 = (WardenTestClientPlayerInteractionManagerAccessor)var0.interactionManager;
         if (var2.get_carried_slot() != var1) {
            var0.player.networkHandler.getConnection().send(new UpdateSelectedSlotC2SPacket(var1), null, true);
            var2.set_carried_slot(var1);
         }
      }
   }
}
