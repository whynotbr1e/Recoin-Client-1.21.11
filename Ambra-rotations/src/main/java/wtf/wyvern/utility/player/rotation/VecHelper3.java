package wtf.wyvern.utility.player.rotation;

import net.minecraft.util.math.Vec2f;

public class VecHelper3 {
   private final float floatValue;
   private final float floatValue2;

   public VecHelper3(float f, float f2) {
      this.floatValue = f;
      this.floatValue2 = f2;
   }

   public float getFloatValue3() {
      return (float)Math.sqrt(this.floatValue * this.floatValue + this.floatValue2 * this.floatValue2);
   }

   public float getFloatValue() {
      return this.floatValue;
   }

   public float getFloatValue2() {
      return this.floatValue2;
   }

   public Vec2f getVec2f() {
      return new Vec2f(this.floatValue, this.floatValue2);
   }

   public boolean checkFloat(float f) {
      return this.checkFloat(f, f);
   }

   public boolean checkFloat(float f, float f2) {
      return Math.abs(this.floatValue) < f && Math.abs(this.floatValue2) < f2;
   }
}
