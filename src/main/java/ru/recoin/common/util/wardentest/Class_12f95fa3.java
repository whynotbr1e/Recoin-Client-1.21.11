package ru.recoin.common.util.wardentest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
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
   public static Logger 字惒 = LoggerFactory.getLogger("recoin/warden-chests");
   public static final long 字惓 = 21600000L;
   public Class_214346eb 字惕 = new Class_214346eb();
   public Properties 字惖;
   public Map<String, String> 字惗 = new HashMap<>();
   public String 字惘 = "";

   private Path file;

   private void persist() throws IOException {
      Files.createDirectories(file.getParent());
      Path temporary = Files.createTempFile(file.getParent(), "warden-", ".tmp");
      try {
         try (var writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
            this.字惖.store(writer, "WardenFly chest timers");
         }
         try {
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
         } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally {
         Files.deleteIfExists(temporary);
      }
   }

   public void 方履(MinecraftClient mc, Class_b0f82e7a store) {
      if (mc.getNetworkHandler() == null || mc.getNetworkHandler().getServerInfo() == null) return;
      String prefix = WardenTestPaths.encodeUrl(mc.getNetworkHandler().getServerInfo().address.toLowerCase(Locale.ROOT)) + ".";
      Path nextFile = WardenTestPaths.resolve("timers", WardenTestPaths.encodeUrl(mc.getSession().getUsername()) + ".properties");
      if (nextFile.equals(file) && prefix.equals(this.字惘)) {
         if (this.字惕.方怃(5000L)) this.方層(store);
      } else {
         this.方層(store);
         if (!nextFile.equals(file)) {
            file = nextFile;
            this.字惖 = null;
         }
         store.字憒.clear();
         this.字惘 = prefix;
         this.方屡(store);
      }
   }

   public void 方層(Class_b0f82e7a store) {
      if (this.字惖 == null || this.字惘.isEmpty()) return;
      long now = System.currentTimeMillis();
      HashMap<String, String> next = new HashMap<>();
      for (Entry<Integer, Map<Vec3d, Class_356c1bf9>> byAnarchy : store.字憒.entrySet()) {
         for (Entry<Vec3d, Class_356c1bf9> entry : byAnarchy.getValue().entrySet()) {
            long expires = entry.getValue().方屘();
            if (entry.getValue().方屇() && expires > now) {
               next.put(this.字惘 + byAnarchy.getKey() + "." + BlockPos.ofFloored((Position) entry.getKey()).asLong(), Long.toString(expires));
            }
         }
      }
      if (!next.equals(this.字惗)) {
         this.字惖.keySet().removeIf(k -> k instanceof String s && s.startsWith(this.字惘));
         next.forEach(this.字惖::setProperty);
         try {
            persist();
            this.字惗 = next;
         } catch (IOException e) {
            字惒.warn("Cannot save chest timers", e);
         }
      }
   }

   public void endSession(Class_b0f82e7a store) {
      this.方層(store);
      this.字惘 = "";
   }

   public void 方屡(Class_b0f82e7a store) {
      if (this.字惖 == null) this.字惖 = this.方屢();
      this.字惗 = new HashMap<>();
      long now = System.currentTimeMillis();
      for (String key : this.字惖.stringPropertyNames()) {
         if (!key.startsWith(this.字惘)) continue;
         try {
            String[] parts = key.substring(this.字惘.length()).split("\\.", 2);
            if (parts.length != 2) continue;
            int anarchy = Integer.parseInt(parts[0]);
            Vec3d pos = Vec3d.ofCenter(BlockPos.fromLong(Long.parseLong(parts[1])));
            long expires = Long.parseLong(this.字惖.getProperty(key));
            if (Class_1f7ad3e8.supportsAnarchy(MinecraftClient.getInstance(), anarchy) && Class_af401e0f.方峥(pos) != null && expires > now && expires - now <= 字惓) {
               store.方崚(anarchy);
               store.方崐(anarchy).get(pos).方屛(expires);
               this.字惗.put(key, Long.toString(expires));
            }
         } catch (IllegalArgumentException e) {
            字惒.warn("Cannot read Warden chest timer {}", key, e);
         }
      }
   }

   public Properties 方屢() {
      Properties data = new Properties();
      if (file != null && Files.isRegularFile(file)) {
         try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            data.load(reader);
         } catch (IOException | IllegalArgumentException e) {
            字惒.warn("Cannot read chest timers", e);
         }
      }
      return data;
   }
}
