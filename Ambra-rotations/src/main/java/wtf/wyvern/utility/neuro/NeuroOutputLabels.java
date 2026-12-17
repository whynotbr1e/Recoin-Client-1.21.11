package wtf.wyvern.utility.neuro;

public final class NeuroOutputLabels {
   private final float floatValue;
   private final float floatValue2;
   private final float floatValue3;
   private final float floatValue4;
   private final float floatValue5;
   private final float floatValue6;
   public static final int INT_CONST = 6;
   public static final int INT_CONST2 = 0;
   public static final int INT_CONST3 = 1;
   public static final int INT_CONST4 = 2;
   public static final int INT_CONST5 = 3;
   public static final int INT_CONST6 = 4;
   public static final int INT_CONST7 = 5;
   public static final String[] STRING_ARRAY = new String[]{"dyaw_next", "dpitch_next", "click", "click_uv_x", "click_uv_y", "swing_hit"};

   public NeuroOutputLabels(float f, float f2, float f3, float f4, float f5, float f6) {
      this.floatValue = f;
      this.floatValue2 = f2;
      this.floatValue3 = f3;
      this.floatValue4 = f4;
      this.floatValue5 = f5;
      this.floatValue6 = f6;
   }

   public static NeuroOutputLabels getInstance() {
      return new NeuroOutputLabels(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
   }

   public float[] getFloatArray() {
      return new float[]{this.floatValue, this.floatValue2, this.floatValue3, this.floatValue4, this.floatValue5, this.floatValue6};
   }

   public float getFloatValue() {
      return this.floatValue;
   }

   public float getFloatValue2() {
      return this.floatValue2;
   }

   public float getFloatValue3() {
      return this.floatValue3;
   }

   public float getFloatValue4() {
      return this.floatValue4;
   }

   public float getFloatValue5() {
      return this.floatValue5;
   }

   public float getFloatValue6() {
      return this.floatValue6;
   }
}
