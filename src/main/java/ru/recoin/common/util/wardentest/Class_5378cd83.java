package ru.recoin.common.util.wardentest;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

public final class Class_5378cd83 {
   public static Properties 方呥(Path path) throws IOException {
      Properties props = new Properties();
      try (InputStream in = Files.newInputStream(path)) {
         props.load(in);
      }
      return props;
   }

   public static void 方呦(Path path, Properties props, String comments) throws IOException {
      Files.createDirectories(path.getParent());
      Path tmp = Files.createTempFile(path.getParent(), ".recoin-", ".tmp");
      try {
         try (OutputStream out = Files.newOutputStream(tmp)) {
            props.store(out, comments);
         }
         try {
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally {
         Files.deleteIfExists(tmp);
      }
   }
}
