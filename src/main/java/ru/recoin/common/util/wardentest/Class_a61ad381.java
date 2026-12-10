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
   public static Logger 字奰 = LoggerFactory.getLogger("recoin/friends");
   public static Class_a61ad381 字奱 = new Class_a61ad381();
   public Path 字奲 = WardenTestPaths.resolve("recoin-friends.properties");
   public Map<String, String> 字女 = new LinkedHashMap<>();

   public Class_a61ad381() {
      this.方嘅();
   }

   public static boolean 方嘉(String name) {
      return name != null && name.strip().matches("[A-Za-z0-9_]{1,16}");
   }

   public boolean 方嘁(String name) {
      return name != null && this.字女.containsKey(name.strip().toLowerCase(Locale.ROOT));
   }

   public List<String> 方嘂() {
      return this.字女.values().stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
   }

   public List<String> 方嘃() {
      return this.方嘂();
   }

   public boolean 方嗾(String name) {
      if (!this.方嘄(name)) return false;
      this.方嘇();
      return true;
   }

   public void 方嗿(Iterable<String> names) {
      boolean changed = false;
      for (String name : names) {
         if (this.方嘄(name)) changed = true;
      }
      if (changed) this.方嘇();
   }

   public boolean 方嘄(String name) {
      if (!方嘉(name)) return false;
      String clean = name.strip();
      return this.字女.putIfAbsent(clean.toLowerCase(Locale.ROOT), clean) == null;
   }

   public boolean 方嘆(String name) {
      if (name != null && this.字女.remove(name.strip().toLowerCase(Locale.ROOT)) != null) {
         this.方嘇();
         return true;
      }
      return false;
   }

   public boolean 方嘈(String name) {
      if (!this.方嘁(name)) return this.方嗾(name);
      this.方嘆(name);
      return false;
   }

   public void 方嘀() {
      if (!this.字女.isEmpty()) {
         this.字女.clear();
         this.方嘇();
      }
   }

   public void 方嘅() {
      this.字女.clear();
      if (!Files.isRegularFile(this.字奲)) return;
      try {
         Properties props = Class_5378cd83.方呥(this.字奲);
         for (String key : props.stringPropertyNames()) {
            String value = props.getProperty(key);
            if (方嘉(value)) {
               String clean = value.strip();
               this.字女.putIfAbsent(clean.toLowerCase(Locale.ROOT), clean);
            }
         }
      } catch (IOException | IllegalArgumentException e) {
         字奰.warn("Unable to load friends", e);
      }
   }

   public void 方嘇() {
      Properties props = new Properties();
      this.字女.forEach(props::setProperty);
      try {
         Class_5378cd83.方呦(this.字奲, props, "Recoin friends");
      } catch (IOException e) {
         字奰.warn("Unable to save friends", e);
      }
   }
}
