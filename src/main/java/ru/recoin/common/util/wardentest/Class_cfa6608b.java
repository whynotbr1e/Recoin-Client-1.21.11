package ru.recoin.common.util.wardentest;

import net.minecraft.util.math.Vec3d;

public final class Class_cfa6608b {
   public Class_2aa199ad 字悫;
   public Vec3d 字悬;
   public Vec3d 字悭;
   public int 字悮;
   public boolean 字悯;
   public boolean 字悰;

   public Class_cfa6608b(Class_2aa199ad var1, int var2, Vec3d var3, Vec3d var4) {
      this.字悫 = var1;
      this.字悮 = var2;
      this.字悬 = var3;
      this.字悭 = var4;
   }

   public Class_cfa6608b(Class_2aa199ad var1, int var2, Vec3d var3) {
      this(var1, var2, new Vec3d(var3.x, -25.0, var3.z), var3);
   }

   public boolean 方层(Vec3d var1, int var2) {
      return var2 != this.字悮 ? false : this.字悫.chest().equals(var1);
   }

   public boolean 方居() {
      return !this.字悯 ? false : !this.字悰;
   }

   public boolean 方尾() {
      return this.字悰;
   }

   public void 方局() {
      this.字悯 = true;
      this.字悰 = true;
   }

   public Vec3d 方屃() {
      return this.字悬;
   }

   public Vec3d 方屁() {
      return this.字悭;
   }

   public void 方屄(Vec3d var1, Vec3d var2) {
      this.字悭 = var2;
      if (!this.字悰) {
         this.字悬 = var1;
      }
   }

   public Vec3d 方尿(Vec3d var1, double var2, double var4) {
      if (this.字悯) {
         if (!this.字悰 && var2 > var4) {
            return this.字悬;
         }

         this.字悰 = true;
         return this.字悭;
      } else if (!(var1.squaredDistanceTo(this.字悬) > 0.01)) {
         this.字悯 = true;
         if (!this.字悰 && var2 > var4) {
            return this.字悬;
         }

         this.字悰 = true;
         return this.字悭;
      } else {
         return this.字悬;
      }
   }
}
