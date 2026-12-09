package ru.recoin.common.util.wardentest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.c2s.play.RequestCommandCompletionsC2SPacket;
import ru.recoin.mixins.wardentest.WardenTestClientCommandSourceAccessor;

public final class Class_2d5260f7 {
   public static ScheduledExecutorService 字摻 = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "Warden command typing");
      t.setDaemon(true);
      return t;
   });
   public static Deque<Class_2d5260f7Support_0affd616> 字摼 = new ArrayDeque<>();
   public static long 字摽;
   public static boolean 字摾;
   public static String 字摿;
   public static ClientPlayNetworkHandler 字撀;
   public static int 字撁;
   public static int 字撂;
   public static boolean 字撃;
   public static Class_2d5260f7Support_0affd616 字撄;

   public static void 方忩(boolean var0) {
      字摽 = !var0 ? 0L : System.currentTimeMillis() + 100L;
   }

   public static boolean 方忨(ClientPlayNetworkHandler var0, String var1) {
      MinecraftClient var2 = MinecraftClient.getInstance();
      if (System.currentTimeMillis() >= 字摽 && !字摾 && var1 != null && !var1.isBlank() && var2.getNetworkHandler() == var0 && var2.isOnThread()) {
         if (!var1.equals(字摿) && 字摼.stream().noneMatch(var1x -> var1x.text().equals(var1))) {
            字摼.addLast(new Class_2d5260f7Support_0affd616(var1, false, null, null));
         }

         if (字摿 == null) {
            方忪();
         }

         return true;
      } else {
         return false;
      }
   }

   public static void 方忮(ClientPlayNetworkHandler var0, String var1, BooleanSupplier var2, Runnable var3) {
      if (var1 != null && !var1.isBlank() && MinecraftClient.getInstance().getNetworkHandler() == var0) {
         字摼.addLast(new Class_2d5260f7Support_0affd616(var1, true, var2, var3));
         if (字摿 == null) {
            方忪();
         }
      }
   }

   public static void 方忭(ClientPlayNetworkHandler var0, String var1, Runnable var2) {
      if (var1 != null && !var1.isBlank() && MinecraftClient.getInstance().getNetworkHandler() == var0) {
         字摾 = true;

         try {
            var0.sendChatCommand(var1);
            if (var2 != null) {
               var2.run();
            }
         } finally {
            字摾 = false;
         }
      }
   }

   public static void 方忪() {

      do {
         字撄 = 字摼.pollFirst();
      } while (字撄 != null && !字撄.isValid());

      字摿 = 字撄 != null ? 字撄.text() : null;
      字撃 = 字撄 != null && 字撄.fast();
      字撀 = MinecraftClient.getInstance().getNetworkHandler();
      字撁 = 0;
      字撂 = 0;
      if (字摿 != null) {
         方快(!字撃 ? ThreadLocalRandom.current().nextLong(60L, 180L) : 0L);
      }
   }

   public static void 方快(long var0) {
      字摻.schedule(() -> MinecraftClient.getInstance().execute(Class_2d5260f7::方忬), var0, TimeUnit.MILLISECONDS);
   }

   public static void 方忬() {
      MinecraftClient var0 = MinecraftClient.getInstance();
      if (字摿 != null) {
         if (var0.getNetworkHandler() != 字撀 || var0.player == null) {
            字摼.clear();
            字摿 = null;
            字撄 = null;
         } else if (字撄.isValid()) {
            ThreadLocalRandom var1 = ThreadLocalRandom.current();
            if (字撂 > 字撁) {
               字撁 = 字撂;
               字撂 = 0;
               方忧(字撀, 字摿, 字撁);
               方快(var1.nextLong(70L, 180L));
            } else if (字撁 >= 字摿.length()) {
               String var6 = 字摿;
               字摾 = true;

               try {
                  字撀.sendChatCommand(var6);
                  if (字撄.onSent() != null) {
                     字撄.onSent().run();
                  }
               } finally {
                  字摾 = false;
               }

               字摿 = null;
               字撄 = null;
               if (!字摼.isEmpty()) {
                  字摻.schedule(() -> MinecraftClient.getInstance().execute(Class_2d5260f7::方忪), !字摼.peekFirst().fast() ? var1.nextLong(120L, 320L) : 0L, TimeUnit.MILLISECONDS);
               }
            } else {
               字撁++;
               if (!字撃) {
                  方忧(字撀, 字摿, 字撁);
                  char var2 = 字摿.charAt(字撁 - 1);
                  方快(var2 != ' ' ? var1.nextLong(30L, 95L) : var1.nextLong(70L, 160L));
               } else {
                  方忥(字撀, 字摿.substring(0, 字撁));
                  方快(var1.nextLong(16L, 29L));
               }
            }
         } else {
            字摿 = null;
            方忪();
         }
      }
   }

   public static void 方忧(ClientPlayNetworkHandler var0, String var1, int var2) {
      String var3 = var1.substring(0, var2);

      try {
         CommandDispatcher var4 = var0.getCommandDispatcher();
         StringReader var5 = new StringReader("/".concat(String.valueOf(var3)));
         var5.skip();
         ParseResults var6 = var4.parse(var5, var0.getCommandSource());
         var4.getCompletionSuggestions(var6, var3.length() + 1).thenAccept(s -> {});
      } catch (RuntimeException ignored) {
      }
   }

   public static int 方忥(ClientPlayNetworkHandler handler, String command) {
      WardenTestClientCommandSourceAccessor accessor = (WardenTestClientCommandSourceAccessor) handler.getCommandSource();
      int seq = Math.max(0, accessor.sequence());
      accessor.sequence(seq + 1);
      handler.sendPacket(new RequestCommandCompletionsC2SPacket(seq, "/" + command));
      return seq;
   }
}
