package wtf.wyvern.utility.neuro;

public final class NeuroSessionInfo {
   private final NeuroInputFeatures neuroInputFeatures;
   private final NeuroOutputLabels neuroOutputLabels;
   private final long longValue;
   private final int intValue;
   private final int intValue2;
   private final String text;
   public static final String STRING = getString();

   public NeuroSessionInfo(NeuroInputFeatures neuroInputFeatures, NeuroOutputLabels neuroOutputLabels, long l, int i, int i2, String text) {
      this.neuroInputFeatures = neuroInputFeatures;
      this.neuroOutputLabels = neuroOutputLabels;
      this.longValue = l;
      this.intValue = i;
      this.intValue2 = i2;
      this.text = text;
   }

   private static String getString() {
      StringBuilder stringBuilder = new StringBuilder(512);

      for (String text : NeuroInputFeatures.STRING_ARRAY) {
         stringBuilder.append(text).append(',');
      }

      for (String text2 : NeuroOutputLabels.STRING_ARRAY) {
         stringBuilder.append(text2).append(',');
      }

      stringBuilder.append("tick,segment_id,target_id,source");
      return stringBuilder.toString();
   }

   public String getString2() {
      StringBuilder stringBuilder = new StringBuilder(768);
      float[] fs = this.neuroInputFeatures.getFloatArray();

      for (float f : fs) {
         handleStringBuilder(stringBuilder, f);
         stringBuilder.append(',');
      }

      handleStringBuilder(stringBuilder, this.neuroOutputLabels.getFloatValue());
      stringBuilder.append(',');
      handleStringBuilder(stringBuilder, this.neuroOutputLabels.getFloatValue2());
      stringBuilder.append(',');
      handleStringBuilder(stringBuilder, this.neuroOutputLabels.getFloatValue3());
      stringBuilder.append(',');
      handleStringBuilder(stringBuilder, this.neuroOutputLabels.getFloatValue4());
      stringBuilder.append(',');
      handleStringBuilder(stringBuilder, this.neuroOutputLabels.getFloatValue5());
      stringBuilder.append(',');
      handleStringBuilder(stringBuilder, this.neuroOutputLabels.getFloatValue6());
      stringBuilder.append(',');
      stringBuilder.append(this.longValue).append(',');
      stringBuilder.append(this.intValue).append(',');
      stringBuilder.append(this.intValue2).append(',');
      stringBuilder.append(this.text == null ? "unknown" : this.text.replace(',', '_'));
      return stringBuilder.toString();
   }

   private static void handleStringBuilder(StringBuilder stringBuilder, float f) {
      if (!Float.isFinite(f)) {
         f = 0.0F;
      }

      stringBuilder.append(f);
   }

   public NeuroInputFeatures getNeuroInputFeatures() {
      return this.neuroInputFeatures;
   }

   public NeuroOutputLabels getNeuroOutputLabels() {
      return this.neuroOutputLabels;
   }

   public long getLongValue() {
      return this.longValue;
   }

   public int getIntValue() {
      return this.intValue;
   }

   public int getIntValue2() {
      return this.intValue2;
   }

   public String getText() {
      return this.text;
   }
}
