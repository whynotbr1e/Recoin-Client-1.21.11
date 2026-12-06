package ru.recoin.common.util.wardentest;
import net.minecraft.util.math.Vec3d;

public record Class_2aa199ad(Vec3d chest, Vec3d approach, Vec3d safe) {

   public Vec3d approach() {
      return this.approach;
   }
}
