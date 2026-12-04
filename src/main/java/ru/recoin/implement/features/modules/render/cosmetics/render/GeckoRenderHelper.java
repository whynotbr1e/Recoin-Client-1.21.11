package ru.recoin.implement.features.modules.render.cosmetics.render;

import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.recoin.implement.features.modules.render.cosmetics.geo.GeoBone;
import ru.recoin.implement.features.modules.render.cosmetics.geo.GeoCube;

public class GeckoRenderHelper {
   private static final Vector3f POSITIVE_X = new Vector3f(1.0F, 0.0F, 0.0F);
   private static final Vector3f POSITIVE_Y = new Vector3f(0.0F, 1.0F, 0.0F);
   private static final Vector3f POSITIVE_Z = new Vector3f(0.0F, 0.0F, 1.0F);

   public static void translate(GeoBone bone, MatrixStack stack) {
      stack.translate(-bone.getPositionX() / 16.0F, bone.getPositionY() / 16.0F, bone.getPositionZ() / 16.0F);
   }

   public static void moveToPivot(GeoBone bone, MatrixStack stack) {
      stack.translate(bone.getPivotX() / 16.0F, bone.getPivotY() / 16.0F, bone.getPivotZ() / 16.0F);
   }

   public static void moveBackFromPivot(GeoBone bone, MatrixStack stack) {
      stack.translate(-bone.getPivotX() / 16.0F, -bone.getPivotY() / 16.0F, -bone.getPivotZ() / 16.0F);
   }

   public static void rotate(GeoBone bone, MatrixStack stack) {
      if (bone.getRotationZ() != 0.0F) {
         stack.multiply(getRadialQuaternion(POSITIVE_Z, bone.getRotationZ()));
      }
      if (bone.getRotationY() != 0.0F) {
         stack.multiply(getRadialQuaternion(POSITIVE_Y, bone.getRotationY()));
      }
      if (bone.getRotationX() != 0.0F) {
         stack.multiply(getRadialQuaternion(POSITIVE_X, bone.getRotationX()));
      }
   }

   public static void scale(GeoBone bone, MatrixStack stack) {
      stack.scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ());
   }

   public static void moveToPivot(GeoCube cube, MatrixStack stack) {
      stack.translate(cube.pivot.getX() / 16.0F, cube.pivot.getY() / 16.0F, cube.pivot.getZ() / 16.0F);
   }

   public static void moveBackFromPivot(GeoCube cube, MatrixStack stack) {
      stack.translate(-cube.pivot.getX() / 16.0F, -cube.pivot.getY() / 16.0F, -cube.pivot.getZ() / 16.0F);
   }

   public static void rotate(GeoCube cube, MatrixStack stack) {
      if (cube.rotation.getZ() != 0.0F) {
         stack.multiply(getRadialQuaternion(POSITIVE_Z, cube.rotation.getZ()));
      }
      if (cube.rotation.getY() != 0.0F) {
         stack.multiply(getRadialQuaternion(POSITIVE_Y, cube.rotation.getY()));
      }
      if (cube.rotation.getX() != 0.0F) {
         stack.multiply(getRadialQuaternion(POSITIVE_X, cube.rotation.getX()));
      }
   }

   public static Quaternionf getRadialQuaternion(Vector3f axis, float angleRad) {
      float s = (float) Math.sin(angleRad / 2.0F);
      float x = axis.x() * s;
      float y = axis.y() * s;
      float z = axis.z() * s;
      float w = (float) Math.cos(angleRad / 2.0F);
      return new Quaternionf(x, y, z, w);
   }
}
