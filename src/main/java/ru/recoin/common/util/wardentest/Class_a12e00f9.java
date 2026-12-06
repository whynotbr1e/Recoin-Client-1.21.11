package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.util.Formatting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.text.Text;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class Class_a12e00f9 {
   public Map<Vec3d, List<String>> 字憋 = new HashMap<>();
   public Map<Vec3d, Box> 字憌 = new HashMap<>();
   public Class_214346eb 字憍 = new Class_214346eb();
   public ClientWorld 字憎;
   public int 字憏;
   public boolean 字憐 = true;

   public Class_a12e00f9() {
      for (Class_2aa199ad var2 : Class_af401e0f.字慰) {
         this.字憌.put(var2.chest(), new Box(BlockPos.ofFloored(var2.chest()).down()).expand(1.0, 4.0, 1.0));
      }
   }

   public void 方崍() {
      this.字憎 = null;
      this.字憋.clear();
      this.字憐 = true;
   }

   public void 方崉() {
      this.字憐 = true;
   }

   public void 方崎(MinecraftClient var1, Class_b0f82e7a var2, int var3) {
      if (var1.world != null && var3 > 100) {
         if (this.字憎 != var1.world || this.字憏 != var3) {
            this.字憋.clear();
            this.字憎 = var1.world;
            this.字憏 = var3;
            this.字憐 = true;
         }

         double var4 = var2.方崓(this.字憏);
         boolean var6 = !Double.isNaN(var4) && var4 < 5.0;
         if (this.字憐 || var6 || this.字憍.方怄(100L)) {
            this.字憐 = false;
            this.字憍.方怈();
            var2.方崚(this.字憏);
            this.字憋.values().forEach(List::clear);

            for (Class_2aa199ad var8 : Class_af401e0f.字慰) {
               BlockPos var9 = BlockPos.ofFloored(var8.chest()).down();
               if (this.字憎.isChunkLoaded(var9)) {
                  var2.方崕(this.字憏, var9, this.字憎.getBlockState(var9), var1.player != null && var1.player.getEntityPos().squaredDistanceTo(Vec3d.ofCenter(var9)) < 25.0);
               }
            }

            for (Entity var16 : this.字憎.getEntities()) {
               this.方崊(var16);
            }

            for (Class_2aa199ad var17 : Class_af401e0f.字慰) {
               Vec3d var18 = var17.chest();
               BlockPos var10 = BlockPos.ofFloored(var18).down();
               if (this.字憎.isChunkLoaded(var10)) {
                  List var11 = this.字憋.get(var18);
                  Class_356c1bf9 var12 = var2.方崐(this.字憏).get(var18);
                  if (var11 != null && 方崌(var11)) {
                     var12.方屒();
                  } else {
                     Class_028c8ba6 var13 = var11 != null && !var11.isEmpty() ? Class_028c8ba6.read(var11) : null;
                     if (var13 == null) {
                        if (var1.player != null && var1.player.getEntityPos().squaredDistanceTo(var18) < 400.0) {
                           var12.方屗();
                        }
                     } else {
                        var12.方展(var13);
                     }
                  }
               }
            }
         }
      }
   }

   public static boolean 方崌(List<String> var0) {
      for (String var2 : var0) {
         String var3 = Formatting.strip(var2);
         if (var3 != null && var3.toLowerCase(Locale.ROOT).contains("испытани")) {
            return true;
         }
      }

      return false;
   }

   public void 方崊(Entity var1) {
      if (!var1.isRemoved()) {
         Text var2;
         if (!(var1 instanceof TextDisplayEntity var3)) {
            if (!(var1 instanceof ArmorStandEntity)) {
               return;
            }

            var2 = var1.getCustomName();
         } else {
            var2 = var3.getText();
         }

         if (var2 != null) {
            Vec3d var4 = this.方崋(var1.getEntityPos());
            if (var4 != null) {
               this.字憋.computeIfAbsent(var4, var0 -> new ArrayList<>()).add(var2.getString());
            }
         }
      }
   }

   public Vec3d 方崋(Vec3d var1) {
      Vec3d var2 = Vec3d.ofCenter(BlockPos.ofFloored(var1));
      if (Class_af401e0f.方峥(var2) == null) {
         Vec3d var3 = null;
         double var4 = Double.POSITIVE_INFINITY;

         for (Entry var7 : this.字憌.entrySet()) {
            double var8 = var1.squaredDistanceTo((Vec3d)var7.getKey());
            if (var8 < var4 && ((Box)var7.getValue()).contains(var1)) {
               var3 = (Vec3d)var7.getKey();
               var4 = var8;
            }
         }

         return var3;
      } else {
         return var2;
      }
   }
}
