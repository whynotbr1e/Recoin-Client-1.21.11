package wtf.wyvern.utility.neuro;

import java.io.File;
import java.nio.file.Path;
import net.minecraft.client.MinecraftClient;
import wtf.wyvern.Wyvern;

public final class NeuroPaths {
   public static final String STRING = "neuro_v2_sessions";
   public static final String STRING2 = "ai_models";
   public static final String STRING3 = "djl";

   private NeuroPaths() {
   }

   public static Path getPath3() {
      File file = Wyvern.DIRECTORY;
      if (file == null) {
         file = new File(MinecraftClient.getInstance().runDirectory, "Wyvern");
      }

      return file.toPath();
   }

   public static Path getPath2() {
      return getPath3().resolve("neuro_v2_sessions");
   }

   public static Path getPath() {
      return getPath3().resolve("ai_models");
   }

   public static Path getPath4() {
      return getPath3().resolve("djl");
   }
}
