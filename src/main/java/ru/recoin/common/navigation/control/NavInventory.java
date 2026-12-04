package ru.recoin.common.navigation.control;

import java.util.function.Predicate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public final class NavInventory {
   private static final MinecraftClient mc = MinecraftClient.getInstance();

   private NavInventory() {
   }

   public static void selectHotbarSlot(int slotId) {
      if (mc.player != null && mc.player.getInventory() != null && mc.getNetworkHandler() != null && slotId >= 0 && slotId <= 8) {
         mc.player.getInventory().setSelectedSlot(slotId);
         mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slotId));
      }
   }

   public static int findItem(Item item) {
      if (mc.player == null) {
         return -1;
      }

      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
         if (stack.getItem() == item) {
            return i;
         }
      }

      return -1;
   }

   public static int countItem(Item item) {
      if (mc.player == null) {
         return 0;
      }

      int count = 0;

      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (stack.getItem() == item) {
            count += stack.getCount();
         }
      }

      return count;
   }

   public static int findItemInContainer(Predicate<ItemStack> predicate) {
      if (mc.player != null && mc.player.currentScreenHandler != null) {
         for (int i = 0; i < mc.player.currentScreenHandler.slots.size(); i++) {
            ItemStack stack = mc.player.currentScreenHandler.getSlot(i).getStack();
            if (predicate.test(stack)) {
               return i;
            }
         }
      }

      return -1;
   }

   public static int findItemInContainer(Item item) {
      return findItemInContainer(stack -> stack.getItem() == item);
   }

   public static void quickMove(int from) {
      if (mc.getNetworkHandler() != null && mc.player != null && mc.interactionManager != null) {
         mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, from, 0, SlotActionType.QUICK_MOVE, mc.player);
      }
   }

   public static void moveItem(int from, int to) {
      moveItem(from, to, false);
   }

   public static void moveItem(int from, int to, boolean back) {
      if (mc.getNetworkHandler() != null && mc.player != null && mc.interactionManager != null) {
         mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, from, 0, SlotActionType.PICKUP, mc.player);
         mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, to, 0, SlotActionType.PICKUP, mc.player);
         if (back) {
            mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, from, 0, SlotActionType.PICKUP, mc.player);
         }
      }
   }

   public static void hotbarSwap(int from, int to) {
      if (mc.getNetworkHandler() != null && mc.player != null && mc.interactionManager != null) {
         if (from < 0 || from == 45 && to == 40) {
            return;
         }

         mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, from, to, SlotActionType.SWAP, mc.player);
      }
   }

   public static void useItem(Item item) {
      if (mc.player != null && mc.interactionManager != null) {
         if (mc.player.getOffHandStack().getItem() == item) {
            mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);
         } else {
            for (int i = 0; i < 9; i++) {
               if (mc.player.getInventory().getStack(i).getItem() == item) {
                  int prev = mc.player.getInventory().getSelectedSlot();
                  selectHotbarSlot(i);
                  mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                  selectHotbarSlot(prev);
                  return;
               }
            }
         }
      }
   }
}
