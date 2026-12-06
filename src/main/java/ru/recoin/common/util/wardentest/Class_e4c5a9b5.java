package ru.recoin.common.util.wardentest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Class_e4c5a9b5 {
   public static Logger 字愺 = LoggerFactory.getLogger("nightix/warden-homes");
   public Path 字愻 = WardenTestPaths.resolve("nightix-warden-homes.properties");
   public Properties 字愼;
   public String 字愽 = "";

   public boolean 方岱(MinecraftClient var1, Class_b0f82e7a var2) {
      if (var1.player != null && var1.getNetworkHandler() != null && var1.getNetworkHandler().getServerInfo() != null) {
         String var3 = var1.getNetworkHandler().getServerInfo().address.toLowerCase(Locale.ROOT);
         String var10000 = 方岲(var3);
         String var8 = String.valueOf(var1.player.getUuid());
         String var7 = var10000;
         String var4 = var7 + "." + var8 + ".";
         if (!var4.equals(this.字愽)) {
            this.字愽 = var4;
            if (this.字愼 == null) {
               this.字愼 = this.方岴();
            }

            var2.字憑.clear();

            for (String var6 : this.字愼.stringPropertyNames()) {
               if (var6.startsWith(this.字愽)) {
                  this.方岳(var2, var6, this.字愼.getProperty(var6));
               }
            }

            var2.方崘(() -> this.方岵(var2));
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public Properties 方岴() {
      if (Files.isRegularFile(this.字愻)) {
         try {
            return Class_5378cd83.方呥(this.字愻);
         } catch (IOException | IllegalArgumentException var2) {
            字愺.warn("Cannot read Warden homes", var2);
            return new Properties();
         }
      } else {
         return new Properties();
      }
   }

   public void 方岳(Class_b0f82e7a var1, String var2, String var3) {

      try {
         String[] var4 = var2.substring(this.字愽.length()).split("\\.", 2);
         String[] var5 = var3.split(",");
         if (var4.length != 2 || var5.length != 3) {
            return;
         }

         int var6 = Integer.parseInt(var4[0]);
         String var7 = new String(Base64.getUrlDecoder().decode(var4[1]), StandardCharsets.UTF_8);
         double var8 = Double.parseDouble(var5[0]);
         double var10 = Double.parseDouble(var5[1]);
         double var12 = Double.parseDouble(var5[2]);
         if (var7.isBlank() || var7.chars().anyMatch(Character::isWhitespace) || !Double.isFinite(var8) || !Double.isFinite(var10) || !Double.isFinite(var12)) {
            return;
         }

         var1.方崒(var6).add(new Class_8de6077a(var7, new Vec3d(var8, var10, var12), var6, new Class_214346eb()));
      } catch (IllegalArgumentException var14) {
         字愺.warn("Cannot read Warden home {}", var2, var14);
      }
   }

   public void 方岵(Class_b0f82e7a var1) {
      if (this.字愼 != null && !this.字愽.isEmpty()) {
         this.字愼.keySet().removeIf(k -> k instanceof String s && s.startsWith(this.字愽));

         for (List<Class_8de6077a> var3 : var1.字憑.values()) {
            for (Class_8de6077a var5 : var3) {
               Vec3d var6 = var5.position();
               String var10000 = this.字愽;
               String var10 = 方岲(var5.name());
               int var9 = var5.anarchy();
               String var8 = var10000;
               String var7 = var8 + var9 + "." + var10;
               double var15 = var6.z;
               double var13 = var6.y;
               double var11 = var6.x;
               this.字愼.setProperty(var7, var11 + "," + var13 + "," + var15);
            }
         }

         try {
            Class_5378cd83.方呦(this.字愻, this.字愼, "Warden homes by server, account and anarchy");
         } catch (IOException var17) {
            字愺.warn("Cannot save Warden homes", var17);
         }
      }
   }

   public static String 方岲(String var0) {
      return Base64.getUrlEncoder().withoutPadding().encodeToString(var0.getBytes(StandardCharsets.UTF_8));
   }
}
