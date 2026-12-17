package wtf.wyvern.utility.neuro;

public interface NeuroPredictor extends AutoCloseable {
   boolean isFlag();

   void update();

   NeuroPredictor.a computeA(float[] var1);

   @Override
   void close();

   static final class a {
      private final float floatValue;
      private final float floatValue2;
      private final float floatValue3;
      private final float floatValue4;
      private final float floatValue5;
      public static final NeuroPredictor.a INSTANCE = new NeuroPredictor.a(0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

      public a(float f, float f2, float f3, float f4, float f5) {
         this.floatValue = f;
         this.floatValue2 = f2;
         this.floatValue3 = f3;
         this.floatValue4 = f4;
         this.floatValue5 = f5;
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
   }
}
