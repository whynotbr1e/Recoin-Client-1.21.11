package wtf.wyvern.utility.neuro;

import java.util.Optional;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import wtf.wyvern.utility.player.rotation.VecHelper2;

public final class VecHelper1 {
   public static final double DOUBLE_CONST = 0.1;
   public static final float FLOAT_CONST = 6.0F;

   private VecHelper1() {
   }

   public static VecHelper1.a computeA(LivingEntity livingEntity, Vec3d vec3d, VecHelper2 vecHelper2) {
      Box box = livingEntity.getBoundingBox().expand(0.1);
      double d = box.maxX - box.minX;
      double d2 = box.maxY - box.minY;
      if (!(d <= 1.0E-6) && !(d2 <= 1.0E-6)) {
         Vec3d vec3d2 = vecHelper2.getVec3d2();
         Vec3d vec3d3 = vec3d.add(vec3d2.multiply(6.0));
         Optional optional = box.raycast(vec3d, vec3d3);
         if (optional.isPresent()) {
            Vec3d vec3d4 = (Vec3d)optional.get();
            float f = (float)((vec3d4.x - box.minX) / d);
            float f2 = (float)((vec3d4.y - box.minY) / d2);
            return new VecHelper1.a(
               MathHelper.clamp(f * 2.0F - 1.0F, -1.0F, 1.0F), MathHelper.clamp(f2 * 2.0F - 1.0F, -1.0F, 1.0F), true, 0.0F
            );
         } else {
            Vec3d vec3d5 = box.getCenter();
            Vec3d vec3d6 = vec3d5.subtract(vec3d);
            double d3 = Math.max(0.0, vec3d6.dotProduct(vec3d2));
            double d4 = vec3d6.subtract(vec3d2.multiply(d3)).length();
            return new VecHelper1.a(0.0F, 0.0F, false, (float)d4);
         }
      } else {
         return new VecHelper1.a(0.0F, 0.0F, false, 1.0F);
      }
   }

   public static final class a {
      private final float floatValue;
      private final float floatValue2;
      private final boolean flag;
      private final float floatValue3;

      public a(float f, float f2, boolean flag, float f3) {
         this.floatValue = f;
         this.floatValue2 = f2;
         this.flag = flag;
         this.floatValue3 = f3;
      }

      public float getFloatValue() {
         return this.floatValue;
      }

      public float getFloatValue2() {
         return this.floatValue2;
      }

      public boolean isFlag() {
         return this.flag;
      }

      public float getFloatValue3() {
         return this.floatValue3;
      }
   }
}
