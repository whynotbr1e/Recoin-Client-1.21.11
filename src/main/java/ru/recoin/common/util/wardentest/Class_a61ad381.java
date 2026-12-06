package ru.recoin.common.util.wardentest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Class_a61ad381 {
   public static Logger 字奰 = LoggerFactory.getLogger("nightix/friends");
   public static Class_a61ad381 字奱 = new Class_a61ad381();
   public Path 字奲 = WardenTestPaths.resolve("nightix-friends.properties");
   public Map<String, String> 字女 = new LinkedHashMap<>();

   public Class_a61ad381() {
      this.方嘅();
   }

   public static boolean 方嘉(String var0) {
      return Class_cde620ae.方湲罧(var0);
   }

   public boolean 方嘁(String var1) {
      return Class_9cad9a15.方柽樊(this, var1);
   }

   public List<String> 方嘂() {
      return Class_79140189.方韻蚅(this);
   }

   public List<String> 方嘃() {
      return Class_0a6210c4.方翌戅(this);
   }

   public boolean 方嗾(String var1) {
      if (this.方嘄(var1)) {
         this.方嘇();
         return true;
      } else {
         return false;
      }
   }

   public void 方嗿(Iterable<String> var1) {
      boolean changed = false;
      for (String var4 : var1) {
         if (this.方嘄(var4)) {
            changed = true;
         }
      }
      if (changed) {
         this.方嘇();
      }
   }

   public boolean 方嘄(String var1) {
      return Class_7bfabe27.方幑譡(this, var1);
   }

   public boolean 方嘆(String var1) {
      if (var1 != null && this.字女.remove(var1.strip().toLowerCase(Locale.ROOT)) != null) {
         this.方嘇();
         return true;
      } else {
         return false;
      }
   }

   public boolean 方嘈(String var1) {
      return Class_f010ce07.方療呼(this, var1);
   }

   public void 方嘀() {
      if (!this.字女.isEmpty()) {
         this.字女.clear();
         this.方嘇();
      }
   }

   public void 方嘅() {
      this.字女.clear();
      if (Files.isRegularFile(this.字奲)) {
         try {
            Properties var1 = Class_5378cd83.方呥(this.字奲);
            for (String var3 : var1.stringPropertyNames()) {
               String var4 = var1.getProperty(var3);
               if (方嘉(var4)) {
                  this.字女.putIfAbsent(var4.strip().toLowerCase(Locale.ROOT), var4.strip());
               }
            }
         } catch (IOException | IllegalArgumentException var5) {
            字奰.warn("Unable to load friends", var5);
         }
      }
   }

   public void 方嘇() {
      Properties var1 = new Properties();
      this.字女.forEach(var1::setProperty);
      try {
         Class_5378cd83.方呦(this.字奲, var1, "Nightix friends");
      } catch (IOException var3) {
         字奰.warn("Unable to save friends", var3);
      }
   }
}
