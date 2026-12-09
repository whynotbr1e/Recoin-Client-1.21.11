package ru.recoin.common.util.wardentest;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Class_e4c5a9b5 {
   public static Logger 字愺 = LoggerFactory.getLogger("recoin/warden-homes");
   public Properties 字愼;
   public String 字愽 = "";

   public boolean 方岱(MinecraftClient mc, Class_b0f82e7a store) {
      if (mc.player == null || mc.getNetworkHandler() == null || mc.getNetworkHandler().getServerInfo() == null) return false;
      String prefix = WardenTestPaths.encodeUrl(mc.getNetworkHandler().getServerInfo().address.toLowerCase(Locale.ROOT))
         + "." + mc.player.getUuid() + ".";
      if (prefix.equals(this.字愽)) return false;
      this.字愽 = prefix;
      if (this.字愼 == null) this.字愼 = this.方岴();
      store.字憑.clear();
      for (String key : this.字愼.stringPropertyNames()) {
         if (key.startsWith(this.字愽)) this.方岳(store, key, this.字愼.getProperty(key));
      }
      store.方崘(() -> this.方岵(store));
      return true;
   }

   public Properties 方岴() {
      WardenTestPaths.cleanupLegacyFiles();
      return new Properties();
   }

   public void 方岳(Class_b0f82e7a store, String key, String value) {
      try {
         String[] parts = key.substring(this.字愽.length()).split("\\.", 2);
         String[] coords = value.split(",");
         if (parts.length != 2 || coords.length != 3) return;
         int anarchy = Integer.parseInt(parts[0]);
         String name = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
         double x = Double.parseDouble(coords[0]), y = Double.parseDouble(coords[1]), z = Double.parseDouble(coords[2]);
         if (name.isBlank() || name.chars().anyMatch(Character::isWhitespace) || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return;
         store.方崒(anarchy).add(new Class_8de6077a(name, new Vec3d(x, y, z), anarchy, new Class_214346eb()));
      } catch (IllegalArgumentException e) {
         字愺.warn("Cannot read Warden home {}", key, e);
      }
   }

   public void 方岵(Class_b0f82e7a store) {
      if (this.字愼 == null || this.字愽.isEmpty()) return;
      this.字愼.keySet().removeIf(k -> k instanceof String s && s.startsWith(this.字愽));
      for (List<Class_8de6077a> homes : store.字憑.values()) {
         for (Class_8de6077a home : homes) {
            Vec3d pos = home.position();
            this.字愼.setProperty(this.字愽 + home.anarchy() + "." + WardenTestPaths.encodeUrl(home.name()), pos.x + "," + pos.y + "," + pos.z);
         }
      }
      WardenTestPaths.cleanupLegacyFiles();
   }
}
