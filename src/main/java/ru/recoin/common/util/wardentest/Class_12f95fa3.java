package ru.recoin.common.util.wardentest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Map.Entry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Position;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Class_12f95fa3 {
   public static Logger 字惒 = LoggerFactory.getLogger("nightix/warden-chests");
   public static final long 字惓 = 21600000L;
   public Path 字惔 = WardenTestPaths.resolve("nightix-warden-chests.properties");
   public Class_214346eb 字惕 = new Class_214346eb();
   public Properties 字惖;
   public Map<String, String> 字惗 = new HashMap<>();
   public String 字惘 = "";

   public void 方履(MinecraftClient var1, Class_b0f82e7a var2) {
      if (var1.getNetworkHandler() != null && var1.getNetworkHandler().getServerInfo() != null) {
         String var3 = String.valueOf(方屣(var1.getNetworkHandler().getServerInfo().address.toLowerCase(Locale.ROOT))).concat(".");
         if (var3.equals(this.字惘)) {
            if (this.字惕.方怃(5000L)) {
               this.方層(var2);
            }
         } else {
            this.方層(var2);
            var2.字憒.clear();
            this.字惘 = var3;
            this.方屡(var2);
         }
      }
   }

   public void 方層(Class_b0f82e7a var1) {
      if (this.字惖 != null && !this.字惘.isEmpty()) {
         long var2 = System.currentTimeMillis();
         HashMap<String, String> var4 = new HashMap<>();

         for (Entry<Integer, Map<Vec3d, Class_356c1bf9>> var6 : var1.字憒.entrySet()) {
            for (Entry<Vec3d, Class_356c1bf9> var8 : var6.getValue().entrySet()) {
               long var9 = var8.getValue().方屘();
               if (var8.getValue().方屇() && var9 > var2) {
                  var4.put(this.字惘 + var6.getKey() + "." + BlockPos.ofFloored((Position)var8.getKey()).asLong(), Long.toString(var9));
               }
            }
         }

         if (!var4.equals(this.字惗)) {
            this.字惗 = var4;
            this.字惖.keySet().removeIf(var1x -> var1x instanceof String var2x && var2x.startsWith(this.字惘));
            var4.forEach(this.字惖::setProperty);

            try {
               Class_5378cd83.方呦(this.字惔, this.字惖, "Warden chest opening times by server and anarchy");
            } catch (IOException var11) {
               字惒.warn("Cannot save Warden chest timers", var11);
            }
         }
      }
   }

   public void endSession(Class_b0f82e7a chestData) {
      this.方層(chestData);
      this.字惘 = "";
   }

   public void 方屡(Class_b0f82e7a var1) {
      if (this.字惖 == null) {
         this.字惖 = this.方屢();
      }

      this.字惗 = new HashMap<>();
      long var2 = System.currentTimeMillis();

      for (String var5 : this.字惖.stringPropertyNames()) {
         if (var5.startsWith(this.字惘)) {
            try {
               String[] var6 = var5.substring(this.字惘.length()).split("\\.", 2);
               if (var6.length == 2) {
                  int var7 = Integer.parseInt(var6[0]);
                  Vec3d var8 = Vec3d.ofCenter(BlockPos.fromLong(Long.parseLong(var6[1])));
                  long var9 = Long.parseLong(this.字惖.getProperty(var5));
                  if (Class_1f7ad3e8.supportsAnarchy(MinecraftClient.getInstance(), var7)
                     && Class_af401e0f.方峥(var8) != null && var9 > var2 && var9 - var2 <= 21600000L) {
                     var1.方崚(var7);
                     var1.方崐(var7).get(var8).方屛(var9);
                     this.字惗.put(var5, Long.toString(var9));
                  }
               }
            } catch (IllegalArgumentException var11) {
               字惒.warn("Cannot read Warden chest timer {}", var5, var11);
            }
         }
      }
   }

   public Properties 方屢() {
      if (Files.isRegularFile(this.字惔)) {
         try {
            return Class_5378cd83.方呥(this.字惔);
         } catch (IOException | IllegalArgumentException var2) {
            字惒.warn("Cannot read Warden chest timers", var2);
            return new Properties();
         }
      } else {
         return new Properties();
      }
   }

   public static String 方屣(String var0) {
      return Base64.getUrlEncoder().withoutPadding().encodeToString(var0.getBytes(StandardCharsets.UTF_8));
   }
}
