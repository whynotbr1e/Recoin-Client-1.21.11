package ru.recoin.common.util.wardentest;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

public final class Class_37a00848 {
   public static void 方邁颩(Path var0, Properties var1, String var2) throws IOException {
      Files.createDirectories(var0.getParent());
      Path var3 = Files.createTempFile(var0.getParent(), ".nightix-", ".tmp");

      try {
         try (OutputStream var4 = Files.newOutputStream(var3)) {
            var1.store(var4, var2);
         }

         try {
            Files.move(var3, var0, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (AtomicMoveNotSupportedException var13) {
            Files.move(var3, var0, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally {
         Files.deleteIfExists(var3);
      }
   }
}
