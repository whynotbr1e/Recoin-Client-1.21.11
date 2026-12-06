package ru.recoin.common.util.wardentest;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.c2s.play.RequestCommandCompletionsC2SPacket;
import ru.recoin.mixins.wardentest.WardenTestClientCommandSourceAccessor;

public final class Class_de28357d {
   public static void 方忦(ClientPlayNetworkHandler var0, String var1) {
      方忥(var0, var1);
   }

   public static int 方忥(ClientPlayNetworkHandler var0, String var1) {
      WardenTestClientCommandSourceAccessor var2 = (WardenTestClientCommandSourceAccessor)var0.getCommandSource();
      int var3 = Math.max(0, var2.sequence());
      var2.sequence(var3 + 1);
      var0.sendPacket(new RequestCommandCompletionsC2SPacket(var3, "/".concat(String.valueOf(var1))));
      return var3;
   }
}
