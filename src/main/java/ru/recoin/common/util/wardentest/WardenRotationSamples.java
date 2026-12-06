package ru.recoin.common.util.wardentest;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;
import net.minecraft.util.math.MathHelper;

final class WardenRotationSamples {
   private record RotationSample(float dyaw, float dpitch, double distance, boolean onTarget, boolean attack) {}
   public static final int 字市 = 60000;
   public List<RotationSample> 字布;
   public int 字帄;
   public int 字帅;

   public WardenRotationSamples(List<RotationSample> var1) {
      this.字布 = var1;
      this.字帄 = var1.isEmpty() ? 0 : ThreadLocalRandom.current().nextInt(var1.size());
   }

   public static WardenRotationSamples load(String var0) {
      List<RotationSample> var1 = new ArrayList<>();
      Path var2 = WardenRotationModel.SAMPLE_DIRECTORY.resolve(var0 + ".csv");
      if (!Files.isRegularFile(var2)) {
         try {
            try (Stream<Path> var3 = Files.list(WardenRotationModel.SAMPLE_DIRECTORY)) {
               for (Path var5 : var3.filter(path -> Files.isRegularFile(path) && path.getFileName().toString().endsWith(".csv")).sorted().toList()) {
                  方娹(var5, var1);
                  if (var1.size() >= 60000) {
                     break;
                  }
               }
            }
         } catch (Exception var8) {
         }
      } else {
         方娹(var2, var1);
      }

      if (var1.size() > 60000) {
         var1.subList(0, var1.size() - 60000).clear();
      }

      return new WardenRotationSamples(List.copyOf(var1));
   }

   public boolean available() {
      return this.字布.size() >= 40;
   }

   public void blend(float[] var1, float var2, float var3, double var4, boolean var6, float var7) {
      if (this.available()) {
         if (this.字帅 <= 0) {
            this.字帄 = this.方娸(var4, var6, var7 < 2.5F);
            this.字帅 = ThreadLocalRandom.current().nextInt(9, 31);
         }

         RotationSample var8 = this.字布.get(this.字帄);
         this.字帄 = (this.字帄 + 1) % this.字布.size();
         this.字帅--;
         float var9 = (float)Math.hypot(var2 / 25.0F, var3 / 16.0F);
         float var10 = MathHelper.clamp(0.18F + (1.0F - Math.min(1.0F, var9)) * 0.38F + (!var6 ? 0.0F : 0.12F), 0.18F, 0.64F);
         float var11 = MathHelper.clamp(var8.dyaw, -18.0F, 18.0F);
         float var12 = MathHelper.clamp(var8.dpitch, -11.0F, 11.0F);
         if (Math.abs(var2) > 8.0F && Math.signum(var11) != Math.signum(var2)) {
            var10 *= 0.45F;
         }

         if (Math.abs(var3) > 6.0F && Math.signum(var12) != Math.signum(var3)) {
            var10 *= 0.55F;
         }

         float var13 = WardenRotationModel.方娝();
         var1[0] = 方娻(MathHelper.lerp(var10, var1[0], var11), var13);
         var1[1] = 方娻(MathHelper.lerp(var10, var1[1], var12), var13);
      }
   }

   public int 方娸(double var1, boolean var3, boolean var4) {
      ThreadLocalRandom var5 = ThreadLocalRandom.current();
      int var6 = var5.nextInt(this.字布.size());
      float var7 = Float.MAX_VALUE;
      int var8 = Math.min(320, this.字布.size());

      for (int var9 = 0; var9 < var8; var9++) {
         int var10 = var5.nextInt(this.字布.size());
         RotationSample var11 = this.字布.get(var10);
         float var12 = (float)Math.abs(var11.distance - var1) * 0.18F;
         if (var11.onTarget != var3) {
            var12 += 1.2F;
         }

         if (var11.attack != var4) {
            var12 += 0.8F;
         }

         var12 += Math.max(0.0F, Math.abs(var11.dyaw) - 16.0F) * 0.06F;
         if (var12 < var7) {
            var7 = var12;
            var6 = var10;
         }
      }

      return var6;
   }

   public static void 方娹(Path var0, List<RotationSample> var1) {
      try (Stream<String> var2 = Files.lines(var0, StandardCharsets.UTF_8)) {
         for (String var4 : var2.toList()) {
            if (!var4.isBlank() && !var4.startsWith("t,")) {
               String[] var5 = var4.split(",");
               if (var5.length >= 21) {
                  try {
                     float var6 = Float.parseFloat(var5[5]);
                     float var7 = Float.parseFloat(var5[6]);
                     double var8 = Double.parseDouble(var5[14]);
                     boolean var10 = 方娺(var5[16]);
                     boolean var11 = 方娺(var5[17]);
                     if (Float.isFinite(var6) && Float.isFinite(var7) && Double.isFinite(var8)) {
                        var1.add(new RotationSample(var6, var7, var8, var10, var11));
                     }
                  } catch (RuntimeException var13) {
                  }
               }
            }
         }
      } catch (Exception var15) {
      }
   }

   public static boolean 方娺(String var0) {
      return "1".equals(var0) || "true".equalsIgnoreCase(var0);
   }

   public static float 方娻(float var0, float var1) {
      return !(var1 > 0.0F) ? var0 : Math.round(var0 / var1) * var1;
   }
}
