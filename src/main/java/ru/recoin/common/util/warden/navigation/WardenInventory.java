package ru.recoin.common.util.warden.navigation;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.util.function.Predicate;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.sync.ItemStackHash;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.GameMode;

public class WardenInventory implements ru.recoin.common.QuickImports {
   public static void updateStateForCount(int countHGG, int countHGH) {
      if (mc.player != null && mc.interactionManager != null && countHGG != -1 && countHGH >= 0 && countHGH <= 8) {
         mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, getCountForCount(countHGG), countHGH, SlotActionType.SWAP, mc.player);
      }
   }

   public static int getCountForCount(int countHGI) {
      if (mc.player == null) {
         return countHGI;
      }

      for (Slot slotBI : mc.player.currentScreenHandler.slots) {
         if (slotBI.inventory == mc.player.getInventory() && slotBI.getIndex() == countHGI) {
            return slotBI.id;
         }
      }

      return -1;
   }

   public static boolean checkStateForItem(Item itemBA) {
      if (mc.player != null && mc.currentScreen == null) {
         for (int countHGJ = 0; countHGJ < 36; countHGJ++) {
            BundleContentsComponent bundleContentsComponentA = (BundleContentsComponent)mc.player
               .getInventory()
               .getStack(countHGJ)
               .get(DataComponentTypes.BUNDLE_CONTENTS);
            if (bundleContentsComponentA != null && !bundleContentsComponentA.isEmpty()) {
               int countHGK = -1;
               int countHGL = 0;

               for (ItemStack itemStackMN : bundleContentsComponentA.iterate()) {
                  if (itemStackMN.getItem() == itemBA) {
                     countHGK = countHGL;
                     break;
                  }

                  countHGL++;
               }

               if (countHGK != -1) {
                  for (int countHGM = 0; countHGM <= countHGK && getCountForCountA(0, 35) != -1; countHGM++) {
                     updateStateForCountF(getCountForCount(countHGJ), 1, SlotActionType.PICKUP, false);
                     updateStateForCountF(getCountForCount(getCountForCountA(0, 35)), 0, SlotActionType.PICKUP, false);
                  }

                  return true;
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static int getCountForItem(Item itemBB) {
      if (mc.player == null) {
         return 0;
      }

      int countHGN = 0;

      for (int countHGO = 0; countHGO < mc.player.getInventory().size(); countHGO++) {
         if (mc.player.getInventory().getStack(countHGO).isOf(itemBB)) {
            countHGN += mc.player.getInventory().getStack(countHGO).getCount();
         }
      }

      return countHGN;
   }

   public static void updateStateForCountA(int countHGP, Hand handN) {
      if (mc.player != null && mc.interactionManager != null && countHGP != -1) {
         mc.interactionManager
            .clickSlot(
               mc.player.currentScreenHandler.syncId, getCountForCount(countHGP), handN == Hand.OFF_HAND ? 40 : getCount(), SlotActionType.SWAP, mc.player
            );
      }
   }

   public static void updateStateForCountB(int countHGQ, int countHGR, boolean enabledXU) {
      if (countHGQ != countHGR && countHGQ != -1 && countHGR != -1) {
         updateStateForCountF(getCountForCount(countHGQ), 0, SlotActionType.PICKUP, enabledXU);
         updateStateForCountF(getCountForCount(countHGR), 0, SlotActionType.PICKUP, enabledXU);
         updateStateForCountF(getCountForCount(countHGQ), 0, SlotActionType.PICKUP, enabledXU);
      }
   }

   public static void updateStateForCountC(int countHGS) {
      updateStateForCountD(countHGS, Hand.MAIN_HAND);
   }

   public static int getCountForItemA(Item itemBC) {
      return getCountForPredicateA(itemStackMO -> itemStackMO.getItem() == itemBC, 0, 8);
   }

   public static void updateState() {
      updateStateForCountF(0, 0, SlotActionType.PICKUP_ALL, true);
   }

   public static ActionResult getActionResultForHand(Hand handO) {
      if (mc.player != null && mc.interactionManager != null) {
         return (ActionResult)(mc.interactionManager.getCurrentGameMode() == GameMode.SPECTATOR
            ? ActionResult.PASS
            : mc.interactionManager.interactItem(mc.player, handO));
      } else {
         return ActionResult.PASS;
      }
   }

   public static void updateStateForCountD(int countHGT, Hand handP) {
      if (mc.player != null && mc.interactionManager != null && countHGT != -1) {
         updateStateForCountA(countHGT, handP);
         getActionResultForHand(handP);
         updateStateForCountA(countHGT, handP);
      }
   }

   public static void updateStateForSlot(Slot slotBJ, int countHGU, SlotActionType slotActionTypeF, boolean enabledXV) {
      if (slotBJ != null) {
         updateStateForCountF(slotBJ.id, countHGU, slotActionTypeF, enabledXV);
      }
   }

   public static void updateStateForCountE(int countHGV, int countHGW, boolean enabledXW) {
      if (countHGV != -1 && countHGW >= 0 && countHGW <= 8) {
         updateStateForCountF(countHGV, countHGW, SlotActionType.SWAP, enabledXW);
      }
   }

   public static int getCountForCountA(int countHGX, int countHGY) {
      return getCountForPredicateA(itemStackMP -> itemStackMP.isEmpty(), countHGX, countHGY);
   }

   public static void updateStateForCountF(int countHGZ, int countHHA, SlotActionType slotActionTypeG, boolean enabledXX) {
      if (mc.player != null) {
         updateStateForCountG(mc.player.currentScreenHandler.syncId, countHGZ, countHHA, slotActionTypeG, enabledXX);
      }
   }

   public static void updateStateForEnabled(boolean enabledXY) {
      if (mc.player != null) {
         if (enabledXY) {
            if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
               return;
            }

            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.currentScreenHandler.syncId));
         } else {
            mc.player.closeHandledScreen();
         }
      }
   }

   public static void updateStateForCountG(int countHHB, int countHHC, int countHHD, SlotActionType slotActionTypeH, boolean enabledXZ) {
      if (mc.player != null && mc.interactionManager != null && countHHC != -1) {
         if (enabledXZ) {
            mc.player
               .networkHandler
               .sendPacket(
                  new ClickSlotC2SPacket(
                     countHHB,
                     mc.player.currentScreenHandler.getRevision(),
                     (short)countHHC,
                     (byte)countHHD,
                     slotActionTypeH,
                     Int2ObjectMaps.emptyMap(),
                     ItemStackHash.EMPTY
                  )
               );
         } else {
            mc.interactionManager.clickSlot(countHHB, countHHC, countHHD, slotActionTypeH, mc.player);
         }
      }
   }

   public static int getCountForItemB(Item itemBD) {
      return getCountForPredicateA(itemStackMQ -> itemStackMQ.getItem() == itemBD, 9, 35);
   }

   public static void updateStateForCountH(int countHHE, boolean enabledYA) {
      if (mc.player != null && countHHE >= 0 && countHHE <= 8) {
         if (enabledYA) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(countHHE));
         } else {
            mc.player.getInventory().setSelectedSlot(countHHE);
         }
      }
   }

   public static int getCount() {
      return mc.player == null ? -1 : mc.player.getInventory().getSelectedSlot();
   }

   public static int getCountForPredicate(Predicate<ItemStack> predicateG) {
      return getCountForPredicateA(predicateG, 0, 35);
   }

   public static int getCountForPredicateA(Predicate<ItemStack> predicateH, int countHHF, int countHHG) {
      if (mc.player == null) {
         return -1;
      }

      for (int countHHH = countHHG; countHHH >= countHHF; countHHH--) {
         if (predicateH.test(mc.player.getInventory().getStack(countHHH))) {
            return countHHH;
         }
      }

      return -1;
   }

   public static int getCountForItemC(Item itemBE) {
      return getCountForPredicateA(itemStackMR -> itemStackMR.getItem() == itemBE, 0, 35);
   }
}
