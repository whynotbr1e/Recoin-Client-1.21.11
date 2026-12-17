package wtf.wyvern.utility.player.rotation;

import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import wtf.wyvern.utility.wrapper.IMinecraft;

public final class VecHelper4 implements IMinecraft {
   public static VecHelper2 getVecHelper2() {
      return new VecHelper2(af.player.getYaw(), af.player.getPitch());
   }

   public static VecHelper2 computeVecHelper22(Vec3d vec3d) {
      return new VecHelper2(
         (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(vec3d.z, vec3d.x)) - 90.0),
         (float)MathHelper.wrapDegrees(Math.toDegrees(-Math.atan2(vec3d.y, Math.hypot(vec3d.x, vec3d.z))))
      );
   }

   public static VecHelper2 computeVecHelper2(Vec3d vec3d) {
      return computeVecHelper22(vec3d.subtract(af.player.getEyePos()));
   }

   private VecHelper4() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
