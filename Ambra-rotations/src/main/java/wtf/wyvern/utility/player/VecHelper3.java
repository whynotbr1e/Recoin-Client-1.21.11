package wtf.wyvern.utility.player;

import java.util.Objects;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import wtf.wyvern.utility.wrapper.IWyvern;

public final class VecHelper3 implements IWyvern {
   public static BlockHitResult computeBlockHitResult(double d, wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, boolean flag) {
      return computeBlockHitResult(Objects.requireNonNull(af.player).getCameraPosVec(1.0F), d, vecHelper2, flag);
   }

   public static BlockHitResult computeBlockHitResult(Vec3d vec3d, double d, wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, boolean flag) {
      Entity entity = af.cameraEntity;
      if (entity == null) {
         return null;
      }

      Vec3d vec3d2 = vecHelper2.getVec3d2();
      Vec3d vec3d3 = vec3d.add(vec3d2.x * d, vec3d2.y * d, vec3d2.z * d);
      ClientWorld clientWorld = af.world;
      if (clientWorld == null) {
         return null;
      }

      FluidHandling fluidHandling = flag ? FluidHandling.field_1347 : FluidHandling.field_1348;
      RaycastContext raycastContext = new RaycastContext(vec3d, vec3d3, ShapeType.field_17559, fluidHandling, entity);
      return clientWorld.raycast(raycastContext);
   }

   public static BlockHitResult computeBlockHitResult(Vec3d vec3d, Vec3d vec3d2, ShapeType shapeType) {
      return computeBlockHitResult(vec3d, vec3d2, shapeType, af.player);
   }

   public static BlockHitResult computeBlockHitResult(Vec3d vec3d, Vec3d vec3d2, ShapeType shapeType, Entity entity) {
      return af.world.raycast(new RaycastContext(vec3d, vec3d2, shapeType, FluidHandling.field_1348, entity));
   }

   public static EntityHitResult computeEntityHitResult(double d, wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, Predicate<Entity> predicate) {
      Entity entity = af.cameraEntity;
      if (entity == null) {
         return null;
      }

      Vec3d vec3d = entity.getCameraPosVec(1.0F);
      Vec3d vec3d2 = vecHelper2.getVec3d2();
      Vec3d vec3d3 = vec3d.add(vec3d2.x * d, vec3d2.y * d, vec3d2.z * d);
      Box box = entity.getBoundingBox().stretch(vec3d2.multiply(d)).expand(1.0, 1.0, 1.0);
      return ProjectileUtil.raycast(entity, vec3d, vec3d3, box, lambdaArg -> !lambdaArg.isSpectator() && predicate.test(lambdaArg), d * d);
   }

   public static boolean checkVec3d(Vec3d vec3d, double d, Box box) {
      Vec3d vec3d2 = Objects.requireNonNull(af.player).getEyePos();
      return box.contains(vec3d2) || box.raycast(vec3d2, vec3d2.add(vec3d.multiply(d))).isPresent();
   }

   private VecHelper3() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
