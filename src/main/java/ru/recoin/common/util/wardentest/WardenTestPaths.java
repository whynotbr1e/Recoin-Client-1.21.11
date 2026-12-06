package ru.recoin.common.util.wardentest;

import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public final class WardenTestPaths {
   private static final Path ROOT = FabricLoader.getInstance().getGameDir().resolve("recoin").resolve("autowarden-test");

   private WardenTestPaths() {
   }

   public static Path resolve(String first, String... more) {
      try {
         Files.createDirectories(ROOT);
      } catch (Exception ignored) {
      }
      Path path = ROOT.resolve(first);
      for (String part : more) {
         path = path.resolve(part);
      }
      return path;
   }
}
