package ru.recoin.common.util.wardentest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.loader.api.FabricLoader;

final class WardenRotationModel {
   public static final int 字巓 = 17;
   private static final Path PROFILE_DIRECTORY = FabricLoader.getInstance().getGameDir().resolve("nightix").resolve("neuro");
   static final Path SAMPLE_DIRECTORY = PROFILE_DIRECTORY.resolve("data");
   private static final String DEFAULT_MODEL = "assets/recoin/rotation/funtime-default.json";
   public String 字巘;
   public boolean 字巙;
   public float[][] 字巚;
   public float[][] 字巛;
   public float[] 字巜;
   public float[] 字川;
   public float[][] 字州;
   public float[] 字巟;
   public float[] 字巠;
   public int 字巡;
   public int 字巢;
   public int 字巣;
   public float 字巤;
   public float 字工;

   public WardenRotationModel(String var1, boolean var2, JsonObject var3) {
      this.字巘 = var1;
      this.字巙 = var2;
      this.字巡 = var3.get("hidden").getAsInt();
      this.字巢 = var3.get("mix").getAsInt();
      this.字巣 = var3.has("freezeCut") ? var3.get("freezeCut").getAsInt() : 12;
      JsonArray var4 = var3.getAsJsonArray("limits");
      this.字巤 = var4.get(0).getAsFloat();
      this.字工 = var4.get(1).getAsFloat();
      this.字巠 = var3.has("error") ? 方娨(var3.getAsJsonArray("error")) : new float[0];
      JsonObject var5 = var3.getAsJsonObject("gru");
      this.字巚 = 方娢(var5.getAsJsonArray("wi"));
      this.字巛 = 方娢(var5.getAsJsonArray("wh"));
      this.字巜 = 方娨(var5.getAsJsonArray("bi"));
      this.字川 = 方娨(var5.getAsJsonArray("bh"));
      JsonObject var6 = var3.getAsJsonObject("out");
      this.字州 = 方娢(var6.getAsJsonArray("w"));
      this.字巟 = 方娨(var6.getAsJsonArray("b"));
      this.方娤();
   }

   static WardenRotationModel loadSelected() {
      String name = "default";
      Path selection = PROFILE_DIRECTORY.resolve("active.txt");
      try {
         if (Files.isRegularFile(selection)) {
            String saved = Files.readString(selection, StandardCharsets.UTF_8).trim();
            if (!saved.isEmpty()) name = saved;
         }
      } catch (java.io.IOException ignored) {
      }

      WardenRotationModel selected = null;
      WardenRotationModel aim = null;
      WardenRotationModel fallback = 方娟("default");
      String selectedName = name.toLowerCase(Locale.ROOT);
      try (var entries = Files.list(PROFILE_DIRECTORY)) {
         for (Path entry : entries.sorted().toList()) {
            String file = entry.getFileName().toString();
            if (!file.endsWith(".json")) continue;
            String profile = file.substring(0, file.length() - ".json".length());
            String key = profile.toLowerCase(Locale.ROOT);
            if (!key.equals(selectedName) && !key.equals("aim") && !key.equals("default")) continue;
            WardenRotationModel model = 方娟(profile);
            if (model == null) continue;
            if (key.equals(selectedName)) selected = model;
            if (key.equals("aim")) aim = model;
            if (key.equals("default")) fallback = model;
         }
      } catch (java.io.IOException | java.io.UncheckedIOException ignored) {
      }
      if (selected != null) return selected;
      if (selectedName.equals("default") && fallback != null) return fallback;
      return aim != null ? aim : fallback;
   }

   public static WardenRotationModel 方娟(String var0) {
      if (!方娞(var0)) {
         return null;
      }

      try {
         Path var1 = 方娙(var0);
         boolean var3 = "default".equals(var0) && !Files.isRegularFile(var1);
         JsonObject var2;
         if (var3) {
            try (InputStream var4 = WardenRotationModel.class.getClassLoader().getResourceAsStream(DEFAULT_MODEL)) {
               if (var4 == null) {
                  return null;
               }

               var2 = JsonParser.parseReader(new InputStreamReader(var4, StandardCharsets.UTF_8)).getAsJsonObject();
            }
         } else {
            if (!Files.isRegularFile(var1)) {
               return null;
            }

            var2 = JsonParser.parseString(Files.readString(var1, StandardCharsets.UTF_8)).getAsJsonObject();
         }

         if (!var2.has("features") || var2.get("features").getAsInt() != 17 || !var2.has("mix")) {
            return null;
         } else {
            return var2.has("units") && "deg".equals(var2.get("units").getAsString()) ? new WardenRotationModel(var0, var3, var2) : null;
         }
      } catch (Exception var9) {
         return null;
      }
   }

   public float[] 方娠() {
      return new float[this.字巡];
   }

   public float[] 方娚(float[] var1, float[] var2) {
      if (var1.length == 17 && var2.length == this.字巡) {
         float[] var3 = 方娥(this.字巚, this.字巜, var1);
         float[] var4 = 方娥(this.字巛, this.字川, var2);

         for (int var5 = 0; var5 < this.字巡; var5++) {
            float var6 = 方娧(var3[var5] + var4[var5]);
            float var7 = 方娧(var3[this.字巡 + var5] + var4[this.字巡 + var5]);
            float var8 = (float)Math.tanh(var3[2 * this.字巡 + var5] + var6 * var4[2 * this.字巡 + var5]);
            var2[var5] = (1.0F - var7) * var8 + var7 * var2[var5];
         }

         return 方娥(this.字州, this.字巟, var2);
      } else {
         throw new IllegalArgumentException("Invalid Neuro state or feature count");
      }
   }

   public int 方娖(float[] var1, float var2) {
      float var3 = var1[1];

      for (int var4 = 1; var4 < this.字巢; var4++) {
         var3 = Math.max(var3, var1[1 + 6 * var4]);
      }

      float var7 = 0.0F;

      for (int var5 = 0; var5 < this.字巢; var5++) {
         var7 += (float)Math.exp(var1[1 + 6 * var5] - var3);
      }

      float var8 = var2 * var7;

      for (int var6 = 0; var6 < this.字巢; var6++) {
         var8 -= (float)Math.exp(var1[1 + 6 * var6] - var3);
         if (var8 <= 0.0F) {
            return var6;
         }
      }

      return this.字巢 - 1;
   }

   public float 方娘(float var1) {
      if (this.字巠.length != 0) {
         float var2 = Math.max(0.0F, Math.min(1.0F, var1)) * (this.字巠.length - 1);
         int var3 = (int)var2;
         return var3 < this.字巠.length - 1 ? this.字巠[var3] + (this.字巠[var3 + 1] - this.字巠[var3]) * (var2 - var3) : this.字巠[this.字巠.length - 1];
      } else {
         return 0.0F;
      }
   }

   public float 方娦(float var1, float var2, boolean var3, float var4, float var5) {
      float var6 = (float)Math.exp(Math.max(-4.0F, Math.min(1.5F, var2)));
      float var7 = Math.max(-8.0F, Math.min(8.0F, var1 + var4 * var6 * var5));
      float var8 = !var3 ? this.字工 : this.字巤;
      return Math.max(-var8, Math.min(var8, (float)Math.sinh(var7)));
   }

   public static float 方娝() {
      return Class_5963b469.方庨();
   }

   public int 方娛() {
      return this.字巣;
   }

   public static float 方娧(float var0) {
      return 1.0F / (1.0F + (float)Math.exp(-var0));
   }

   public static float 方娗(float var0) {
      return (float)Math.tanh(var0) * 0.95F;
   }

   public static float 方娜() {
      return (float)ThreadLocalRandom.current().nextGaussian();
   }

   public static Path 方娙(String var0) {
      return PROFILE_DIRECTORY.resolve(var0 + ".json");
   }

   public static boolean 方娞(String var0) {
      return var0 != null && var0.matches("[\\p{L}\\p{N}_.-]{1,32}") && !var0.equals(".") && !var0.equals("..");
   }

   public static float[] 方娥(float[][] var0, float[] var1, float[] var2) {
      float[] var3 = new float[var0.length];

      for (int var4 = 0; var4 < var0.length; var4++) {
         float var5 = var1[var4];

         for (int var6 = 0; var6 < var0[var4].length; var6++) {
            var5 += var0[var4][var6] * var2[var6];
         }

         var3[var4] = var5;
      }

      return var3;
   }

   public void 方娤() {
      int var1 = 3 * this.字巡;
      if (this.字巡 > 0 && this.字巢 > 0 && this.字巣 > 0) {
         方娡(this.字巚, var1, 17);
         方娡(this.字巛, var1, this.字巡);
         方娣(this.字巜, var1);
         方娣(this.字川, var1);
         方娡(this.字州, 1 + 6 * this.字巢, this.字巡);
         方娣(this.字巟, 1 + 6 * this.字巢);
      } else {
         throw new IllegalArgumentException("Invalid Neuro dimensions");
      }
   }

   public static void 方娡(float[][] var0, int var1, int var2) {
      if (var0.length != var1) {
         throw new IllegalArgumentException("Invalid Neuro matrix row count");
      }

      for (float[] var6 : var0) {
         if (var6.length != var2) {
            throw new IllegalArgumentException("Invalid Neuro matrix column count");
         }
      }
   }

   public static void 方娣(float[] var0, int var1) {
      if (var0.length != var1) {
         throw new IllegalArgumentException("Invalid Neuro vector length");
      }
   }

   public static float[][] 方娢(JsonArray var0) {
      float[][] var1 = new float[var0.size()][];

      for (int var2 = 0; var2 < var0.size(); var2++) {
         var1[var2] = 方娨(var0.get(var2).getAsJsonArray());
      }

      return var1;
   }

   public static float[] 方娨(JsonArray var0) {
      float[] var1 = new float[var0.size()];

      for (int var2 = 0; var2 < var0.size(); var2++) {
         var1[var2] = var0.get(var2).getAsFloat();
      }

      return var1;
   }
}
