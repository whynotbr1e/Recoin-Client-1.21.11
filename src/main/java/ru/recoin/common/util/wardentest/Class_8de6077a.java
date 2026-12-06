package ru.recoin.common.util.wardentest;
import net.minecraft.util.math.Vec3d;

public record Class_8de6077a(String name, Vec3d position, int anarchy, Class_214346eb cooldown) {

   public String name() {
      return this.name;
   }

   public int anarchy() {
      return this.anarchy;
   }

   public Class_214346eb cooldown() {
      return this.cooldown;
   }
}
