package wtf.wyvern.utility.neuro;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

public final class NeuroNormalizer {
   private static final float FLOAT_CONST = 0.001F;
   private final float[] floatArray;
   private final float[] floatArray2;

   public NeuroNormalizer(float[] fs, float[] fs2) {
      if (fs.length == 52 && fs2.length == 52) {
         this.floatArray = fs;
         this.floatArray2 = fs2;
      } else {
         throw new IllegalArgumentException("Normalizer size mismatch");
      }
   }

   public static NeuroNormalizer getInstance() {
      float[] fs = new float[52];
      float[] fs2 = new float[52];
      Arrays.fill(fs2, 1.0F);
      return new NeuroNormalizer(fs, fs2);
   }

   public static NeuroNormalizer createFromList(List<float[]> floatList) {
      byte b = 52;
      float[] fs = new float[b];
      float[] fs2 = new float[b];

      for (float[] fs3 : floatList) {
         for (int i = 0; i < b; i++) {
            float f = fs3[i];
            fs[i] += f;
            fs2[i] += f * f;
         }
      }

      int i2 = Math.max(1, floatList.size());
      float[] fs4 = new float[b];
      float[] fs5 = new float[b];

      for (int i3 = 0; i3 < b; i3++) {
         fs4[i3] = fs[i3] / i2;
         float f2 = fs2[i3] / i2 - fs4[i3] * fs4[i3];
         fs5[i3] = (float)Math.sqrt(Math.max(f2, 1.0E-8));
         if (fs5[i3] < 0.001F) {
            fs5[i3] = 1.0F;
         }
      }

      return new NeuroNormalizer(fs4, fs5);
   }

   public float[] computeFloatArray(float[] fs) {
      float[] fs2 = new float[fs.length];

      for (int i = 0; i < fs.length; i++) {
         float f = (fs[i] - this.floatArray[i]) / this.floatArray2[i];
         fs2[i] = Float.isFinite(f) ? f : 0.0F;
      }

      return fs2;
   }

   public void handlePath(Path path) throws IOException {
      Files.createDirectories(path.getParent());
      StringBuilder stringBuilder = new StringBuilder();
      StringBuilder stringBuilder2 = new StringBuilder();

      for (int i = 0; i < this.floatArray.length; i++) {
         if (i > 0) {
            stringBuilder.append(',');
            stringBuilder2.append(',');
         }

         stringBuilder.append(this.floatArray[i]);
         stringBuilder2.append(this.floatArray2[i]);
      }

      Files.writeString(path, stringBuilder + "\n" + stringBuilder2 + "\n", StandardCharsets.UTF_8);
   }

   public static NeuroNormalizer createFromPath(Path path) throws IOException {
      List list = Files.readAllLines(path, StandardCharsets.UTF_8);
      if (list.size() < 2) {
         throw new IOException("Malformed normalizer: " + path);
      }

      float[] fs = computeFloatArray((String)list.get(0));
      float[] fs2 = computeFloatArray((String)list.get(1));
      return new NeuroNormalizer(fs, fs2);
   }

   private static float[] computeFloatArray(String text) throws IOException {
      String[] texts = text.split(",", -1);
      if (texts.length != 52) {
         throw new IOException("Malformed normalizer row: " + texts.length + " values");
      }

      float[] fs = new float[texts.length];

      for (int i = 0; i < texts.length; i++) {
         fs[i] = Float.parseFloat(texts[i]);
      }

      return fs;
   }
}
