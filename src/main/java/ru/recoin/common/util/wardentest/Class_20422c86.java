package ru.recoin.common.util.wardentest;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public record Class_20422c86(Vec3d origin, Vec3d target, Box bounds, int priority) {

   public Class_4e44cff2 rotation() {
      return Class_4e44cff2.between(this.origin, this.target);
   }

   public Vec3d endpoint(double var1) {
      return this.origin.add(this.rotation().direction(0.0).multiply(var1));
   }

   public Vec3d target() {
      return this.target;
   }

   public Box bounds() {
      return this.bounds;
   }

   public int priority() {
      return this.priority;
   }
}
