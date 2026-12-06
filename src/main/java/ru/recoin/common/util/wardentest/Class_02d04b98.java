package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.ItemStack;

public final class Class_02d04b98 {
   public static boolean 方忒(ClientPlayerEntity var0, ItemStack var1) {
      if (var1.isEmpty()) {
         return false;
      }

      for (int var2 = 9; var2 < 45; var2++) {
         ItemStack var3 = var0.playerScreenHandler.getSlot(var2).getStack();
         if (var3.isEmpty() || ItemStack.areItemsAndComponentsEqual(var3, var1) && var3.getCount() < var3.getMaxCount()) {
            return true;
         }
      }

      return false;
   }

   public static List<Integer> 方忕(ClientPlayerEntity var0, Predicate<ItemStack> var1) {
      ArrayList var2 = new ArrayList();

      for (int var3 = 0; var3 < 36; var3++) {
         if (var1.test(var0.playerScreenHandler.getSlot(var3 + 9).getStack())) {
            var2.add(var3);
         }
      }

      return var2;
   }

   public static List<Integer> 方忔(ClientPlayerEntity var0) {
      ArrayList var1 = new ArrayList();

      for (int var2 = 0; var2 < 37; var2++) {
         if (var0.playerScreenHandler.getSlot(var2 + 9).getStack().isEmpty()) {
            var1.add(var2);
         }
      }

      return var1;
   }

   public static void 方忓(ClientPlayerEntity var0, AtomicInteger var1, int var2, List<Integer> var3, BiConsumer<Boolean, Integer> var4) {
      int var5 = var1.incrementAndGet();
      var4.accept(false, var2);

      for (int var7 : var3) {
         Class_5fc91bae.方忌(var0, var5, var2 + var7, 0, SlotActionType.PICKUP);
      }

      Class_5fc91bae.方忍(var0, var5);
   }

   public static void 方忖(ClientPlayerEntity var0, AtomicInteger var1, int var2, List<Integer> var3, List<Integer> var4) {
      int var5 = var1.incrementAndGet();

      for (int var7 : var3) {
         Class_5fc91bae.方忌(var0, var5, var2 + var7, 0, SlotActionType.PICKUP);
      }

      for (int var8 = 0; var8 < var2; var8++) {
         Class_5fc91bae.方忌(var0, var5, var8, 0, SlotActionType.PICKUP);
      }

      for (int var10 : var4) {
         Class_5fc91bae.方忌(var0, var5, var2 + var10, 0, SlotActionType.PICKUP);
      }
   }
}
