package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.LoreComponent;
import org.apache.commons.lang3.StringUtils;

public final class Class_99a94486 {
   public Map<Item, Class_214346eb> 字慡 = new HashMap<>();
   public Map<Item, Integer> 字慢 = Map.of(Items.ENDER_PEARL, 86400000, Items.FEATHER, 10800000);
   public List<Class_214346eb> 字慣 = new ArrayList<>();
   public Set<Item> 字慤 = new HashSet<>();
   public Item 字慥;

   public Class_99a94486() {
      this.字慡.put(Items.ENDER_PEARL, new Class_214346eb());
      this.字慡.put(Items.FEATHER, new Class_214346eb());
   }

   public Class_214346eb 方峘(Item var1) {
      return this.字慡.get(var1);
   }

   public boolean 方峒(Item var1) {
      return this.字慤.contains(var1) && !this.字慡.get(var1).方怇();
   }

   public void 方峑(Item var1) {
      this.字慥 = var1;
   }

   public void 方峖(String var1) {
      if (!var1.equals("[✔]  Модификатор активирован успешно!")) {
         if (var1.startsWith("● ")) {
            String var7 = StringUtils.substringBetween(var1, " Модификатор ", " - осталось: ");
            if (var7 != null) {
               Item var3 = switch (var7) {
                  case "телепортации" -> Items.ENDER_PEARL;
                  case "полёта" -> Items.FEATHER;
                  default -> null;
               };
               if (var3 != null) {
                  String var8 = StringUtils.substringBetween(var1, " - осталось:", "с");
                  if (var8 != null) {
                     String[] var9 = var8.replace("д", "").replace("ч", "").replace("м", "").replace("с", "").strip().split("\\s+");
                     int var6 = ((方峕(var9, 4) * 24 + 方峕(var9, 3)) * 60 + 方峕(var9, 2)) * 60 + 方峕(var9, 1);
                     this.字慡.get(var3).方怉(-var6 * 1000);
                     if (var6 <= 0) {
                        this.字慤.remove(var3);
                     } else {
                        this.字慤.add(var3);
                     }
                  }
               }
            }
         }
      } else {
         Class_214346eb var2 = new Class_214346eb();
         var2.方怉(-100L);
         this.字慣.add(var2);
         if (this.字慥 != null) {
            this.字慡.get(this.字慥).方怉(-this.字慢.get(this.字慥));
            this.字慤.add(this.字慥);
            this.字慥 = null;
         }
      }
   }

   public void 方峗(ItemStack var1, ItemStack var2) {
      if (this.字慡.containsKey(var2.getItem()) && 方峓(var2)) {
         List var9 = ((LoreComponent)var2.getOrDefault(DataComponentTypes.LORE, LoreComponent.DEFAULT)).lines().stream().map(net.minecraft.text.Text::getString).toList();
         if (var9.size() >= 13) {
            String var4 = (String)var9.getLast();
            if (var4.startsWith("Осталось: ")) {
               String var5 = StringUtils.substringBetween(var4, " ", "д");
               String var6 = StringUtils.substringBetween(var4, String.valueOf(var5 != null ? var5 : "").concat(" "), "ч");
               String var7 = StringUtils.substringBetween(var4, String.valueOf(var6 != null ? var6 : "").concat(" "), "м");
               int var8 = 方峔(var5) * 1440 + 方峔(var6) * 60 + 方峔(var7);
               this.字慡.get(var2.getItem()).方怉(-var8 * 60000);
            }
         }
      } else if (var2.isEmpty() && 方峓(var1) && this.字慣.removeIf(t -> !t.方怄(5000L))) {
         Class_214346eb var3 = this.字慡.get(var1.getItem());
         if (var3 != null) {
            var3.方怉(-this.字慢.get(var1.getItem()));
         }
      }
   }

   public static boolean 方峓(ItemStack var0) {
      NbtCompound var1 = ((NbtComponent)var0.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT)).copyNbt();
      return var1.getCompound("PublicBukkitValues").map(c -> !c.isEmpty()).orElse(false);
   }

   public static int 方峕(String[] var0, int var1) {
      return var0.length < var1 ? 0 : Integer.parseInt(var0[var0.length - var1]);
   }

   public static int 方峔(String var0) {
      return var0 != null && !var0.isEmpty() ? Integer.parseInt(var0) : 0;
   }
}
