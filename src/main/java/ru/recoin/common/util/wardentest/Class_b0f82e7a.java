package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class Class_b0f82e7a {
   public Map<Integer, List<Class_8de6077a>> 字憑 = new HashMap<>();
   public Map<Integer, Map<Vec3d, Class_356c1bf9>> 字憒 = new HashMap<>();
   public Box 字憓 = new Box(-2079.5, -90.0, -2079.5, -1918.5, 11.0, -1918.5);
   public int 字憔;
   public Map<Class_214346eb, Class_8de6077a> 字憕 = new HashMap<>();
   public Runnable 字憖 = () -> {};

   public List<Class_8de6077a> 方崒(int var1) {
      return this.字憑.computeIfAbsent(var1, var0 -> new ArrayList<>());
   }

   public Map<Vec3d, Class_356c1bf9> 方崐(int var1) {
      return this.字憒.computeIfAbsent(var1, var0 -> new HashMap<>());
   }

   public void 方崕(int var1, BlockPos var2, BlockState var3, boolean var4) {
      if (var1 > 100) {
         Vec3d var5 = Vec3d.ofCenter(var2.up());
         if (Class_af401e0f.方峥(var5) != null) {
            if (!var3.isOf(Blocks.VOID_AIR)) {
               Class_356c1bf9 var6 = this.方崐(var1).computeIfAbsent(var5, var0 -> new Class_356c1bf9());
               var6.方屖(var3.isOf(Blocks.CHEST) || var3.isOf(Blocks.TRAPPED_CHEST) || var3.isOf(Blocks.BARREL), var3.getBlock().getName().getString(), var4);
            }
         }
      }
   }

   public void 方崚(int var1) {
      Map<Vec3d, Class_356c1bf9> var2 = this.方崐(var1);

      for (Class_2aa199ad var4 : Class_af401e0f.字慰) {
         Class_356c1bf9 var5 = var2.computeIfAbsent(var4.chest(), var0 -> new Class_356c1bf9());
         var5.字悽 = var1 + "@" + (int)Math.floor(var4.chest().x) + "," + (int)Math.floor(var4.chest().y) + "," + (int)Math.floor(var4.chest().z);
      }
   }

   public int 方崜(int var1) {
      return (int)this.方崐(var1).values().stream().filter(var0 -> !var0.字悾 && var0.方屐()).count();
   }

   public double 方崓(int var1) {
      return this.方崐(var1).values().stream().filter(Class_356c1bf9::方屇).mapToDouble(var0 -> Math.max(0.0, var0.方屚())).min().orElse(Double.NaN);
   }

   public void 方崑(int var1, Vec3d var2, int var3, boolean var4, boolean var5) {
      Class_356c1bf9 var6 = this.方崐(var1).get(var2);
      if (var6 != null && var6.方屎(var3, var4, var5)) {
         this.字憔++;
      }
   }

   public void 方崘(Runnable var1) {
      this.字憖 = var1;
   }

   public void 方崙(Class_8de6077a var1) {
      List<Class_8de6077a> var2 = this.方崒(var1.anarchy());
      var2.removeIf(var1x -> var1x.name().equals(var1.name()));
      var2.add(var1);
      this.字憖.run();
   }

   public void 方崏() {
      this.字憕.clear();
   }

   public void 方崖(String var1, Vec3d var2, int var3) {
      String[] var4 = var1.split(" ");
      if (var4.length >= 2 && var4[0].equals("sethome") && !var4[1].isBlank()) {
         String var5 = var4[1];
         this.字憕.values().removeIf(var1x -> var1x.name().equals(var5));
         Class_214346eb var6 = new Class_214346eb();
         var6.方怉(-15000L);
         this.字憕.put(var6, new Class_8de6077a(var5, var2, var3, new Class_214346eb()));
      }
   }

   public void 方崗(String var1, int var2) {
      String var3 = "[⚝] Точка дома ";
      String var4 = " удалена";
      if (var1.startsWith(var3) && var1.endsWith(var4)) {
         String var6 = var1.replace(var3, "").replace(var4, "");
         if (!var6.isEmpty() && this.方崒(var2).removeIf(var1x -> var1x.name().equals(var6))) {
            this.字憖.run();
         }
      } else if (var1.equals("⚡ Точка дома установлена.") && !this.字憕.isEmpty()) {
         String var5 = this.字憕.values().iterator().next().name();
         this.字憕.values().removeIf(var2x -> this.方崔(var2x, var5));
      }
   }

   public void 方崛() {
      this.字憕.keySet().removeIf(Class_214346eb::方怇);

      for (Map<Vec3d, Class_356c1bf9> var2 : this.字憒.values()) {
         var2.values().forEach(Class_356c1bf9::方屜);
      }
   }

   public boolean 方崔(Class_8de6077a var1, String var2) {
      if (var1.name().equals(var2)) {
         this.方崙(var1);
         return true;
      } else {
         return false;
      }
   }
}
