package ru.recoin.common.util.wardentest;
import java.util.List;
import net.minecraft.item.ItemStack;

public record Class_78df06d8Support_e8e88acd(
   int slot,
   int bundle,
   Class_78df06d8Support_71a41094 kind,
   int parkingMenuSlot,
   int swapMenuSlot,
   ItemStack parked,
   ItemStack swappedHotbar,
   List<Class_78df06d8Support_b3a7025a> bundleParts
) {

   public boolean needsRestore() {
      return this.kind != Class_78df06d8Support_71a41094.NONE;
   }

   public int bundle() {
      return this.bundle;
   }

   public ItemStack swappedHotbar() {
      return this.swappedHotbar;
   }
}
