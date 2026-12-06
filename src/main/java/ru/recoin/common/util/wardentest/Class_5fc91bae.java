package ru.recoin.common.util.wardentest;

import com.google.common.primitives.Shorts;
import com.google.common.primitives.SignedBytes;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.screen.sync.ItemStackHash;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.ItemStack;

public final class Class_5fc91bae {
   public static void 方忊(ClientPlayerEntity var0, Slot var1, int var2, SlotActionType var3, boolean var4) {
      if (var1 != null) {
         ScreenHandler var5 = var0.currentScreenHandler;
         if (var4) {
            var5.onSlotClick(var1.id, var2, var3, var0);
         }

         var0.networkHandler.sendPacket(方忏(var0, var5.syncId, var1.id, var2, var3, var5.getCursorStack()));
      }
   }

   public static void 方忑(ClientPlayerEntity var0, Slot var1, boolean var2) {
      方忊(var0, var1, 40, SlotActionType.SWAP, var2);
   }

   public static void 方忐(ClientPlayerEntity var0, Slot var1, int var2, boolean var3) {
      if (var1 != null && var1.id != var2) {
         ScreenHandler var4 = var0.currentScreenHandler;
         int var5 = var4.slots.size() - 10;
         Slot var6 = var4.getSlot(var2);
         if (var1.id >= var5 && var5 == 36) {
            方忊(var0, var6, var1.id - var5, SlotActionType.SWAP, var3);
         } else {
            方忊(var0, var1, 8, SlotActionType.SWAP, var3);
            方忊(var0, var6, 8, SlotActionType.SWAP, var3);
            方忊(var0, var1, 8, SlotActionType.SWAP, var3);
         }
      }
   }

   public static void 方忌(ClientPlayerEntity var0, int var1, int var2, int var3, SlotActionType var4) {
      var0.networkHandler.sendPacket(方忏(var0, var1, var2, var3, var4, var0.currentScreenHandler.getCursorStack()));
   }

   public static void 方忋(ClientPlayerEntity var0, int var1, int var2, int var3, int var4, SlotActionType var5) {
      var0.networkHandler.sendPacket(方忎(var0, var1, var2, var3, var4, var5, var0.currentScreenHandler.getCursorStack()));
   }

   public static ClickSlotC2SPacket 方忏(ClientPlayerEntity var0, int var1, int var2, int var3, SlotActionType var4, ItemStack var5) {
      return 方忎(var0, var1, 0, var2, var3, var4, var5);
   }

   public static ClickSlotC2SPacket 方忎(ClientPlayerEntity var0, int var1, int var2, int var3, int var4, SlotActionType var5, ItemStack var6) {
      ItemStackHash var7 = ItemStackHash.fromItemStack(var6, var0.networkHandler.getComponentHasher());
      return new ClickSlotC2SPacket(var1, var2, Shorts.checkedCast(var3), SignedBytes.checkedCast(var4), var5, Int2ObjectMaps.emptyMap(), var7);
   }

   public static void 方忍(ClientPlayerEntity var0, int var1) {
      var0.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(var1));
   }
}
