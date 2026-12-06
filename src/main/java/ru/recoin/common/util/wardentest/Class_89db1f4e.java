package ru.recoin.common.util.wardentest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class Class_89db1f4e {
   public static Properties 方顡蠇(Path var0) throws IOException {
      Properties var1 = new Properties();

      try (InputStream var2 = Files.newInputStream(var0)) {
         var1.load(var2);
      }

      return var1;
   }
}
