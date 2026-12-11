package ru.recoin.common.util.wardentest;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import net.fabricmc.loader.api.FabricLoader;

public final class WardenTestPaths {
   private static final Path ROOT = FabricLoader.getInstance().getGameDir().resolve("recoin").resolve("autowarden-test");

   private WardenTestPaths() {
   }

   public static Path resolve(String first, String... more) {
      Path path = ROOT.resolve(first);
      for (String part : more) path = path.resolve(part);
      return path;
   }

   public static String encodeUrl(String value) {
      return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
   }
}
