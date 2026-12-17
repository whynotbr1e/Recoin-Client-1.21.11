package wtf.wyvern.utility.player.rotation;

import net.minecraft.util.math.Vec3d;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

public class VecHelper2 {
   private final float floatValue;
   private final float floatValue2;
   private boolean flag;
   public static final VecHelper2 INSTANCE = new VecHelper2(0.0F, 0.0F);

   public VecHelper2(float f, float f2) {
      this(f, f2, false);
   }

   public VecHelper2(float f, float f2, boolean flag) {
      this.floatValue = f;
      this.floatValue2 = f2;
      this.flag = flag;
   }

   public static VecHelper2 createFromVec3d(Vec3d vec3d, Vec3d vec3d2) {
      return createFromVec3d2(vec3d.subtract(vec3d2));
   }

   public static VecHelper2 createFromVec3d2(Vec3d vec3d) {
      double d = vec3d.x;
      double d2 = vec3d.y;
      double d3 = vec3d.z;
      return new VecHelper2(
         (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(d3, d)) - 90.0),
         (float)MathHelper.wrapDegrees(-Math.toDegrees(Math.atan2(d2, Math.sqrt(d * d + d3 * d3))))
      );
   }

   public static VecHelper2 createFromVec3d(Vec3d vec3d) {
      double d = vec3d.x - MinecraftClient.getInstance().player.getX();
      double d2 = vec3d.y - MinecraftClient.getInstance().player.getEyeY();
      double d3 = vec3d.z - MinecraftClient.getInstance().player.getZ();
      double d4 = MathHelper.sqrt((float)(d * d + d3 * d3));
      float f = (float)(MathHelper.atan2(d3, d) * (180.0 / Math.PI) - 90.0);
      float f2 = (float)(-MathHelper.atan2(d2, d4) * (180.0 / Math.PI));
      return new VecHelper2(f, f2);
   }

   public float computeFloatValue2(VecHelper2 vecHelper2) {
      return Math.min(this.computeVecHelper3(vecHelper2).getFloatValue3(), 180.0F);
   }

   public VecHelper3 computeVecHelper3(VecHelper2 vecHelper2) {
      return new VecHelper3(this.computeFloatValue(vecHelper2.floatValue, this.floatValue), this.computeFloatValue(vecHelper2.floatValue2, this.floatValue2));
   }

   public float computeFloatValue(VecHelper2 vecHelper2) {
      float f = MathHelper.wrapDegrees(vecHelper2.getFloatValue() - this.floatValue);
      float f2 = vecHelper2.getFloatValue22() - this.floatValue2;
      return (float)Math.hypot(Math.abs(f), Math.abs(f2));
   }

   private float computeFloatValue(float f, float f2) {
      return MathHelper.wrapDegrees(f - f2);
   }

   public boolean checkVecHelper2(VecHelper2 vecHelper2, float f) {
      return this.computeFloatValue2(vecHelper2) <= f;
   }

   public boolean isFlag() {
      return this.flag;
   }

   public Vec3d getVec3d() {
      return Vec3d.fromPolar(this.floatValue2, this.floatValue);
   }

   public final Vec3d getVec3d2() {
      float f = this.floatValue2 * (float) (Math.PI / 180.0);
      float f2 = -this.floatValue * (float) (Math.PI / 180.0);
      float f3 = MathHelper.cos(f2);
      float f4 = MathHelper.sin(f2);
      float f5 = MathHelper.cos(f);
      float f6 = MathHelper.sin(f);
      return new Vec3d(f4 * f5, -f6, f3 * f5);
   }

   public VecHelper2 computeVecHelper2(VecHelper2 vecHelper2, float f, float f2) {
      VecHelper3 vecHelper3 = this.computeVecHelper3(vecHelper2);
      float f3 = vecHelper3.getFloatValue3();
      float f4 = Math.abs(vecHelper3.getFloatValue() / f3) * f;
      float f5 = Math.abs(vecHelper3.getFloatValue2() / f3) * f2;
      float f6 = MathHelper.clamp(vecHelper3.getFloatValue(), -f4, f4);
      float f7 = MathHelper.clamp(vecHelper3.getFloatValue2(), -f5, f5);
      return new VecHelper2(this.floatValue + f6, this.floatValue2 + f7);
   }

   public boolean check() {
      return Float.isInfinite(this.floatValue) || Float.isNaN(this.floatValue) || Float.isInfinite(this.floatValue2) || Float.isNaN(this.floatValue2);
   }

   public static float getFloatValue2() {
      double d = (Double)MinecraftClient.getInstance().options.getMouseSensitivity().getValue() * 0.6F + 0.2F;
      return (float)(d * d * d * 8.0 * 0.15F);
   }

   public VecHelper2 computeVecHelper2(VecHelper2 vecHelper2) {
      if (!this.flag && !this.equals(vecHelper2)) {
         VecHelper3 vecHelper3 = vecHelper2.computeVecHelper3(this);
         double d = getFloatValue2();
         int i = (int)(vecHelper3.getFloatValue() / d);
         int i2 = (int)(vecHelper3.getFloatValue2() / d);
         return new VecHelper2((float)(vecHelper2.getFloatValue() + i * d), (float)(vecHelper2.getFloatValue22() + i2 * d), true);
      } else {
         return this;
      }
   }

   public VecHelper2 computeVecHelper2(VecHelper3 vecHelper3) {
      return new VecHelper2(this.floatValue + vecHelper3.getFloatValue(), this.floatValue2 + vecHelper3.getFloatValue2());
   }

   @Override
   public boolean equals(Object object) {
      return !(object instanceof VecHelper2 vecHelper2) ? false : vecHelper2.floatValue == this.floatValue && vecHelper2.floatValue2 == this.floatValue2;
   }

   public float getFloatValue() {
      return this.floatValue;
   }

   public float getFloatValue22() {
      return this.floatValue2;
   }
}
