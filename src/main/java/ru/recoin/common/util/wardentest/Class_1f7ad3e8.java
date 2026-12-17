package ru.recoin.common.util.wardentest;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.Team;
import net.minecraft.scoreboard.Scoreboard;
import ru.recoin.mixins.wardentest.WardenTestPlayerListHudAccessor;

public final class Class_1f7ad3e8 {
   public static Pattern 字拃 = Pattern.compile("(?iu)(?:анархия|anarchy)\\s*[-#№:]?\\s*(\\d{1,5})");

   public static boolean 方帣() {
      MinecraftClient client = MinecraftClient.getInstance();
      return client.player != null && isFunTime(client);
   }

   public static boolean isFunTime(MinecraftClient client) {
      return identifiesServer(client.getNetworkHandler(), "funtime");
   }

   private static boolean identifiesServer(ClientPlayNetworkHandler handler, String name) {
      if (handler == null) return false;
      ServerInfo info = handler.getServerInfo();
      String brand = handler.getBrand();
      return info != null && info.address.toLowerCase(Locale.ROOT).contains(name)
         || brand != null && Formatting.strip(brand).toLowerCase(Locale.ROOT).contains(name);
   }

   public static boolean supportsAnarchy(MinecraftClient client, int anarchy) {
      return Class_ee6601c2.字慦.contains(anarchy);
   }

   public static int 方帢() {
      int var0 = 方帧();
      return var0 < 0 ? 方帤() : var0;
   }

   public static int 方帧() {
      ClientWorld var0 = MinecraftClient.getInstance().world;
      if (var0 == null) {
         return -1;
      }

      Scoreboard var1 = var0.getScoreboard();
      ScoreboardObjective var2 = var1.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
      if (var2 == null) {
         return -1;
      }

      int var3 = 方帥(var2.getDisplayName().getString());
      if (var3 >= 0) {
         return var3;
      }

      for (ScoreboardEntry var5 : var1.getScoreboardEntries(var2)) {
         Team var6 = var1.getScoreHolderTeam(var5.owner());
         var3 = 方帥(Team.decorateName(var6, var5.name()).getString());
         if (var3 >= 0) {
            return var3;
         }
      }

      return -1;
   }

   public static int 方帤() {
      var session = ru.recoin.common.util.bot.BotSessions.contextSession();
      Text var0 = session != null ? session.wardenHeader : ((WardenTestPlayerListHudAccessor)MinecraftClient.getInstance().inGameHud.getPlayerListHud()).warden$header();
      if (var0 != null) {
         int anarchy = 方帥(var0.getString());
         if (anarchy >= 0) return anarchy;
         String[] var1 = 方带(var0.getString()).split("-");
         if (var1.length >= 2) {
            String var2 = var1[1].trim().replaceAll("[^0-9]", "");
            return !var2.isEmpty() && var2.length() <= 5 ? Integer.parseInt(var2) : -1;
         } else {
            return -1;
         }
      } else {
         return -1;
      }
   }

   public static int 方帥(String var0) {
      if (var0 != null && !var0.isBlank()) {
         Matcher var1 = 字拃.matcher(方带(Formatting.strip(var0)));
         return !var1.find() ? -1 : Integer.parseInt(var1.group(1));
      } else {
         return -1;
      }
   }

   public static String 方带(String var0) {
      return var0.replace('–', '-').replace('—', '-');
   }
}
