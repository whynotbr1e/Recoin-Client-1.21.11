package ru.recoin.common.util.wardentest;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.util.math.Vec3d;

public final class Class_5afa6c64 {
   public Map<Integer, Set<Vec3d>> 字慧 = new HashMap<>();
   public Map<Integer, Integer> 字慨 = new HashMap<>();
   public Class_214346eb 字慩 = new Class_214346eb();
   public Class_214346eb 字慪 = new Class_214346eb();
   public int 字慫 = -1;
   public Class_2aa199ad 字慬;
   public double 字慭 = Double.POSITIVE_INFINITY;
   public boolean 字慮;
   public Vec3d 字慯;

   public Vec3d 方峢() {
      return this.字慯;
   }

   public boolean 方峞(Vec3d var1) {
      if (!this.字慮) {
         return false;
      } else {
         return this.字慬 == null ? false : this.字慬.chest().equals(var1);
      }
   }

   public void 方峜(Vec3d var1) {
      this.字慯 = var1;
      this.字慭 = Double.POSITIVE_INFINITY;
   }

   public int 方峤(int var1) {
      return this.字慨.getOrDefault(var1, 0);
   }

   public void 方峣() {
      this.字慨.clear();
      this.字慧.clear();
      this.方峟();
   }

   public void 方峟() {
      this.字慫 = -1;
      this.字慬 = null;
      this.字慮 = false;
   }

   public static boolean 方峡(Class_356c1bf9 var0) {
      if (var0.字悾) {
         return true;
      } else if (var0.方屆()) {
         return true;
      } else {
         return var0.方屙() ? true : var0.方屝();
      }
   }

   public int 方峝(int var1) {
      return this.字慧.getOrDefault(var1, Set.of()).size();
   }

   public Class_2aa199ad 方峠(Class_b0f82e7a var1, int var2, Vec3d var3) {
      Set var4 = this.字慧.computeIfAbsent(var2, var0 -> new HashSet<>());

      for (Entry var6 : var1.方崐(var2).entrySet()) {
         if (方峡((Class_356c1bf9)var6.getValue())) {
            var4.add((Vec3d)var6.getKey());
         }
      }

      if (this.字慫 != var2) {
         this.方峟();
         this.字慫 = var2;
      }

      if (this.字慬 != null) {
         double var8 = Class_e3998c54.方峙(var3, this.字慯);
         if (var8 < this.字慭 - 0.05) {
            this.字慭 = var8;
            this.字慪.方怈();
         }

         if (!this.字慮 && var3.squaredDistanceTo(this.字慯) < 4.0) {
            this.字慮 = true;
            this.字慩.方怈();
         }

         if (var4.contains(this.字慬.chest()) || this.字慮 && this.字慩.方怄(750L) || this.字慪.方怄(2500L)) {
            Class_356c1bf9 var7 = var1.方崐(var2).get(this.字慬.chest());
            if (var7 != null && this.字慮 && this.字慩.方怄(750L)) {
               var7.方屑();
            }

            var4.add(this.字慬.chest());
            this.字慬 = null;
         }
      }

      if (this.字慬 != null) {
         return this.字慬;
      }

      if (var4.size() == Class_af401e0f.字慰.size()) {
         this.字慨.merge(var2, 1, Integer::sum);
         var4.clear();

         for (Entry var10 : var1.方崐(var2).entrySet()) {
            if (方峡((Class_356c1bf9)var10.getValue())) {
               var4.add((Vec3d)var10.getKey());
            }
         }
      }

      this.字慬 = Class_af401e0f.字慰
         .stream()
         .filter(var1x -> !var4.contains(var1x.chest()))
         .min(Comparator.comparingDouble(var1x -> var3.squaredDistanceTo(var1x.safe())))
         .orElse(null);
      if (this.字慬 != null) {
         this.字慯 = this.字慬.safe();
         this.字慭 = Class_e3998c54.方峙(var3, this.字慯);
         this.字慪.方怈();
         this.字慮 = false;
         return this.字慬;
      } else {
         return null;
      }
   }
}
