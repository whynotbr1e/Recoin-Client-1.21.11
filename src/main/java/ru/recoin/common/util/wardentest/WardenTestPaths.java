package ru.recoin.common.util.wardentest;

import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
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

   public static void cleanupLegacyFiles() {
      try {
         if (!Files.isDirectory(ROOT)) return;
         Files.deleteIfExists(ROOT.resolve("nightix-warden-chests.properties"));
         Files.deleteIfExists(ROOT.resolve("nightix-warden-homes.properties"));
         try (DirectoryStream<Path> tmpFiles = Files.newDirectoryStream(ROOT, ".nightix-*.tmp")) {
            for (Path tmp : tmpFiles) Files.deleteIfExists(tmp);
         }
         try (DirectoryStream<Path> entries = Files.newDirectoryStream(ROOT)) {
            if (!entries.iterator().hasNext()) Files.deleteIfExists(ROOT);
         }
      } catch (Exception ignored) {
      }
   }
}
