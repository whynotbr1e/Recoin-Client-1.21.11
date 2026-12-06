package ru.recoin.common.util.wardentest;

import java.util.function.BooleanSupplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import ru.recoin.implement.features.modules.misc.AutoWardenTest;

public final class Class_21abd31a {
   public static void 方屦(MinecraftClient var0, String var1) {
      方屧(var0, var1, () -> true, null);
   }

   public static void 方屧(MinecraftClient var0, String var1, BooleanSupplier var2, Runnable var3) {
      ClientPlayerEntity var4 = var0.player;
      if (var4 != null) {
         AutoWardenTest var5 = AutoWardenTest.getInstance();
         if (var5 != null && var5.isState() && (var2 == null || var2.getAsBoolean())) {
            Class_2d5260f7.方忭(var4.networkHandler, var1, var3);
         }
      }
   }
}
