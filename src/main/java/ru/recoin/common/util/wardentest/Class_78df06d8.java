package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.BundleItemSelectedC2SPacket;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.BundleItem;
import net.minecraft.item.ItemStack;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.BundleContentsComponent.Builder;
import net.minecraft.component.EnchantmentEffectComponentTypes;
import net.minecraft.enchantment.EnchantmentHelper;
import ru.recoin.implement.features.modules.movement.ScreenWalk;

public final class Class_78df06d8 {
   public static boolean 方廌(MinecraftClient client, Runnable action) {
      return runInventoryAction(client, action, true);
   }

   public static boolean runImmediateInventoryAction(MinecraftClient client, Runnable action) {
      return runInventoryAction(client, action, false);
   }

   private static boolean runInventoryAction(MinecraftClient client, Runnable action, boolean queueWithScreenWalk) {
      ClientPlayerEntity player = client.player;
      ClientPlayNetworkHandler handler = client.getNetworkHandler();
      if (player == null || client.interactionManager == null || handler == null
         || !handler.isLoaded() || !handler.getConnection().isOpen() || player.isDead()
         || player.currentScreenHandler != player.playerScreenHandler
         || !player.playerScreenHandler.getCursorStack().isEmpty() || client.currentScreen != null) {
         return false;
      }

      ScreenWalk screenWalk = ScreenWalk.getInstance();
      if (screenWalk != null && screenWalk.isInventorySyncBusy()) {
         return false;
      }
      if (queueWithScreenWalk && screenWalk != null && screenWalk.isState()
         && screenWalk.getBypass().isSelected("Default")) {
         return screenWalk.runWardenInventoryAction(action);
      }

      action.run();
      handler.sendPacket(new CloseHandledScreenC2SPacket(player.playerScreenHandler.syncId));
      return true;
   }

   public static void 方庯(MinecraftClient var0, int var1, int var2, SlotActionType var3) {
      var0.interactionManager.clickSlot(var0.player.playerScreenHandler.syncId, var1, var2, var3, var0.player);
   }

   public static int 方庰(int var0) {
      if (var0 != 40) {
         return !PlayerInventory.isValidHotbarIndex(var0) ? var0 : var0 + 36;
      } else {
         return 45;
      }
   }

   public static Class_78df06d8Support_e8e88acd takeFrom(MinecraftClient var0, Predicate<ItemStack> var1) {
      ClientPlayerEntity var2 = 方廄(var0);
      if (var2 != null) {
         List var3 = 方庴(var2, var1);
         if (!var3.isEmpty()) {
            Class_78df06d8Support_e8e88acd var4 = 方庽(var0, var2, var3);
            if (var4 == null) {
               var4 = 方廁(var0, var2, var3, var1);
               if (var4 == null) {
                  var4 = 方庶(var0, var2, var3, var1);
                  if (var4 == null) {
                     var4 = 方庹(var0, var2, var3);
                     if (var4 == null) {
                        var4 = 方庳(var0, var2, var3, var1);
                        return var4 == null ? 方廃(var0, var2, var3) : var4;
                     } else {
                        return var4;
                     }
                  } else {
                     return var4;
                  }
               } else {
                  return var4;
               }
            } else {
               return var4;
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public static List<Class_78df06d8Support_d1f59415> 方庴(ClientPlayerEntity var0, Predicate<ItemStack> var1) {
      ArrayList var2 = new ArrayList();

      for (Class_78df06d8Support_d1f59415 var4 : 方康(var0)) {
         if (var1.test(var4.stack()) && var4.stack().getCount() <= var4.stack().getMaxCount() && !var0.getItemCooldownManager().isCoolingDown(var4.stack())) {
            var2.add(var4);
         }
      }

      return var2;
   }

   public static Class_78df06d8Support_e8e88acd 方庽(MinecraftClient var0, ClientPlayerEntity var1, List<Class_78df06d8Support_d1f59415> var2) {
      PlayerInventory var3 = var1.getInventory();
      int var4 = 方廋(var3);
      if (var4 >= 0 && var4 < 9) {
         Class_78df06d8Support_d1f59415 var10 = (Class_78df06d8Support_d1f59415)var2.getFirst();
         return !方廌(var0, () -> {
               方廅(var0, var1, var10.slot(), var10.index());
               方庯(var0, 方庰(var4), 0, SlotActionType.PICKUP);
            })
            ? null
            : new Class_78df06d8Support_e8e88acd(var4, var10.slot(), Class_78df06d8Support_71a41094.NONE, -1, -1, ItemStack.EMPTY, ItemStack.EMPTY, List.of());
      }

      int var5 = var4 < 9 ? (!var1.getOffHandStack().isEmpty() ? -1 : 45) : 方庰(var4);
      if (var5 < 0) {
         return null;
      }

      for (Class_78df06d8Support_d1f59415 var7 : var2) {
         int var8 = 方庸(var1, var7.slot(), -1);
         if (var8 >= 0) {
            ItemStack var9 = var3.getStack(var8).copy();
            return !方廌(var0, () -> {
               方庯(var0, var5, var8, SlotActionType.SWAP);
               方廅(var0, var1, var7.slot(), var7.index());
               方庯(var0, 方庰(var8), 0, SlotActionType.PICKUP);
            }) ? null : new Class_78df06d8Support_e8e88acd(var8, var7.slot(), Class_78df06d8Support_71a41094.SLOT, var5, -1, var9, ItemStack.EMPTY, List.of());
         }
      }

      if (var4 < 9) {
         return null;
      }

      Class_78df06d8Support_d1f59415 var11 = (Class_78df06d8Support_d1f59415)var2.getFirst();
      return !方廌(var0, () -> {
            方廅(var0, var1, var11.slot(), var11.index());
            方庯(var0, 方庰(var4), 0, SlotActionType.PICKUP);
         })
         ? null
         : new Class_78df06d8Support_e8e88acd(var4, var11.slot(), Class_78df06d8Support_71a41094.NONE, -1, -1, ItemStack.EMPTY, ItemStack.EMPTY, List.of());
   }

   public static Class_78df06d8Support_e8e88acd 方廁(MinecraftClient var0, ClientPlayerEntity var1, List<Class_78df06d8Support_d1f59415> var2, Predicate<ItemStack> var3) {
      PlayerInventory var4 = var1.getInventory();
      int[] var5 = 方庺(var4);

      for (int var6 = 0; var6 < 2; var6++) {
         boolean var7 = var6 == 0;

         for (Class_78df06d8Support_d1f59415 var9 : var2) {
            List<Integer> var10 = 方庿(var1, var9.slot());

            for (int var14 : var5) {
               if (var14 < 9 == var7) {
                  ItemStack var15 = var4.getStack(var14);
                  if (方廊(var15, var9, var3)) {
                     for (int var17 : var10) {
                        BundleContentsComponent var18 = 方廆(var1, var9, var17);
                        if (方庵(var18, var15)) {
                           int var19 = !var7 ? 方庸(var1, var9.slot(), var17) : var14;
                           if (var19 >= 0) {
                              int var20 = !var7 ? var14 : -1;
                              ItemStack var21 = var15.copy();
                              ItemStack var22 = var20 < 0 ? ItemStack.EMPTY : var4.getStack(var19).copy();
                              List var23 = List.of(new Class_78df06d8Support_b3a7025a(var17, var21.getCount()));
                              return !方廌(var0, () -> {
                                    if (var20 >= 0) {
                                       方庯(var0, var20, var19, SlotActionType.SWAP);
                                    }

                                    方廅(var0, var1, var9.slot(), var9.index());
                                    方庯(var0, 方庰(var19), 0, SlotActionType.PICKUP);
                                    方庯(var0, var17, 0, SlotActionType.PICKUP);
                                 })
                                 ? null
                                 : new Class_78df06d8Support_e8e88acd(var19, var9.slot(), Class_78df06d8Support_71a41094.BUNDLE, -1, var20, var21, var22, var23);
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return null;
   }

   public static Class_78df06d8Support_e8e88acd 方庶(MinecraftClient var0, ClientPlayerEntity var1, List<Class_78df06d8Support_d1f59415> var2, Predicate<ItemStack> var3) {
      PlayerInventory var4 = var1.getInventory();
      int[] var5 = 方庺(var4);

      for (Class_78df06d8Support_d1f59415 var7 : var2) {
         List<Integer> var8 = 方庿(var1, var7.slot());
         if (var8.size() >= 2) {
            for (int var12 : var5) {
               ItemStack var13 = var4.getStack(var12);
               if (方廊(var13, var7, var3) && var13.isStackable() && var13.getCount() >= 2) {
                  ArrayList<Class_78df06d8Support_b3a7025a> var14 = new ArrayList<>();
                  ItemStack var15 = var13.copy();

                  for (int var17 : var8) {
                     if (var15.isEmpty()) {
                        break;
                     }

                     BundleContentsComponent var18 = 方廆(var1, var7, var17);
                     if (var18 != null && 方廉(var18, var15) < 0) {
                        int var19 = new Builder(var18).add(var15);
                        if (var19 > 0) {
                           var14.add(new Class_78df06d8Support_b3a7025a(var17, var19));
                        }
                     }
                  }

                  if (var15.isEmpty() && var14.size() >= 2) {
                     boolean var22 = var12 < 9;
                     int var23 = !var22 ? 方廀(var1, var7.slot(), var14) : var12;
                     if (var23 >= 0) {
                        int var24 = !var22 ? var12 : -1;
                        ItemStack var25 = var13.copy();
                        ItemStack var20 = var24 < 0 ? ItemStack.EMPTY : var4.getStack(var23).copy();
                        List<Class_78df06d8Support_b3a7025a> var21 = List.copyOf(var14);
                        return !方廌(var0, () -> {
                              if (var24 >= 0) {
                                 方庯(var0, var24, var23, SlotActionType.SWAP);
                              }

                              方廅(var0, var1, var7.slot(), var7.index());
                              方庯(var0, 方庰(var23), 0, SlotActionType.PICKUP);

                              for (Class_78df06d8Support_b3a7025a var7x : var21) {
                                 方庯(var0, var7x.bundleMenuSlot(), 0, SlotActionType.PICKUP);
                              }
                           })
                           ? null
                           : new Class_78df06d8Support_e8e88acd(var23, var7.slot(), Class_78df06d8Support_71a41094.BUNDLE, -1, var24, var25, var20, var21);
                     }
                  }
               }
            }
         }
      }

      return null;
   }

   public static Class_78df06d8Support_e8e88acd 方庹(MinecraftClient var0, ClientPlayerEntity var1, List<Class_78df06d8Support_d1f59415> var2) {
      PlayerInventory var3 = var1.getInventory();
      int[] var4 = 方庺(var3);

      for (Class_78df06d8Support_d1f59415 var6 : var2) {
         List<Integer> var7 = 方庿(var1, var6.slot());
         if (var7.size() >= 2) {
            ArrayList<Integer> var8 = new ArrayList();

            for (int var12 : var4) {
               int var13 = 方庰(var12);
               if (var13 != var6.slot() && 方庼(var1.playerScreenHandler.getSlot(var13).getStack())) {
                  var8.add(var13);
               }
            }

            if (var6.slot() != 45 && 方庼(var1.playerScreenHandler.getSlot(45).getStack())) {
               var8.add(45);
            }

            for (int var21 : var8) {
               ItemStack var22 = var1.playerScreenHandler.getSlot(var21).getStack();

               for (int var24 : var7) {
                  if (var24 != var21 && 方庻(方庱(var1, var24), var22)) {
                     boolean var14 = var21 >= 36 && var21 < 45;
                     int var15 = !var14 ? 方庸(var1, var6.slot(), var24) : var21 - 36;
                     if (var15 >= 0) {
                        int var16 = !var14 ? var21 : -1;
                        ItemStack var17 = var22.copy();
                        ItemStack var18 = var16 < 0 ? ItemStack.EMPTY : var3.getStack(var15).copy();
                        int var19 = var24 != var6.slot() ? var6.index() : var6.index() + 1;
                        return !方廌(var0, () -> {
                              if (var16 >= 0) {
                                 方庯(var0, var16, var15, SlotActionType.SWAP);
                              }

                              方庯(var0, var24, 0, SlotActionType.PICKUP);
                              方庯(var0, 方庰(var15), 0, SlotActionType.PICKUP);
                              方庯(var0, var24, 0, SlotActionType.PICKUP);
                              方廅(var0, var1, var6.slot(), var19);
                              方庯(var0, 方庰(var15), 0, SlotActionType.PICKUP);
                           })
                           ? null
                           : new Class_78df06d8Support_e8e88acd(
                              var15, var6.slot(), Class_78df06d8Support_71a41094.NESTED_BUNDLE, var24, var16, var17, var18, List.of()
                           );
                     }
                  }
               }
            }
         }
      }

      return null;
   }

   public static Class_78df06d8Support_e8e88acd 方庳(MinecraftClient var0, ClientPlayerEntity var1, List<Class_78df06d8Support_d1f59415> var2, Predicate<ItemStack> var3) {
      ArrayList<Integer> var4 = new ArrayList<>();

      for (int var5 = 5; var5 < 9; var5++) {
         if (!var1.playerScreenHandler.getSlot(var5).hasStack()) {
            var4.add(var5);
         }
      }

      if (var4.isEmpty()) {
         return null;
      }

      PlayerInventory var22 = var1.getInventory();
      int[] var6 = 方庺(var22);

      for (Class_78df06d8Support_d1f59415 var8 : var2) {
         for (int var12 : var6) {
            ItemStack var13 = var22.getStack(var12);
            if (!var13.isEmpty()
               && !(var13.getItem() instanceof BundleItem)
               && !var13.contains(DataComponentTypes.BUNDLE_CONTENTS)
               && !var3.test(var13)
               && !ItemStack.areItemsAndComponentsEqual(var13, var8.stack())
               && (var1.isCreative() || !EnchantmentHelper.hasAnyEnchantmentsWith(var13, EnchantmentEffectComponentTypes.PREVENT_ARMOR_CHANGE))) {
               for (int var15 : var4) {
                  Slot var16 = var1.playerScreenHandler.getSlot(var15);
                  if (var16.canInsert(var13) && var13.getCount() <= var16.getMaxItemCount(var13)) {
                     boolean var17 = var12 < 9;
                     int var18 = !var17 ? 方庸(var1, var8.slot(), -1) : var12;
                     if (var18 >= 0) {
                        int var19 = !var17 ? var12 : -1;
                        ItemStack var20 = var13.copy();
                        ItemStack var21 = var19 < 0 ? ItemStack.EMPTY : var22.getStack(var18).copy();
                        return !方廌(var0, () -> {
                              if (var19 >= 0) {
                                 方庯(var0, var19, var18, SlotActionType.SWAP);
                              }

                              方庯(var0, var15, var18, SlotActionType.SWAP);
                              方廅(var0, var1, var8.slot(), var8.index());
                              方庯(var0, 方庰(var18), 0, SlotActionType.PICKUP);
                           })
                           ? null
                           : new Class_78df06d8Support_e8e88acd(var18, var8.slot(), Class_78df06d8Support_71a41094.SLOT, var15, var19, var20, var21, List.of());
                     }
                  }
               }
            }
         }
      }

      return null;
   }

   public static Class_78df06d8Support_e8e88acd 方廃(MinecraftClient var0, ClientPlayerEntity var1, List<Class_78df06d8Support_d1f59415> var2) {
      PlayerInventory var3 = var1.getInventory();
      int[] var4 = 方庺(var3);
      int var5 = -1;
      int var6 = -1;

      label77:
      for (int var7 = 0; var7 < var4.length; var7++) {
         int var8 = var4[var7];
         ItemStack var9 = var3.getStack(var8);
         if (!var9.isEmpty() && var9.isStackable() && !(var9.getItem() instanceof BundleItem) && var9.getCount() < var9.getMaxCount()) {
            for (int var10 = var7 + 1; var10 < var4.length; var10++) {
               int var11 = var4[var10];
               ItemStack var12 = var3.getStack(var11);
               if (!var12.isEmpty() && ItemStack.areItemsAndComponentsEqual(var9, var12) && var9.getCount() + var12.getCount() <= var9.getMaxCount()) {
                  var5 = var8;
                  var6 = var11;
                  break label77;
               }
            }
         }
      }

      if (var5 >= 0) {
         Class_78df06d8Support_d1f59415 var13 = (Class_78df06d8Support_d1f59415)var2.getFirst();
         int var14 = 方庰(var5);
         int var15 = 方庰(var6);
         if (var5 >= 9) {
            int var17 = 方庸(var1, var13.slot(), var15);
            if (var17 >= 0) {
               ItemStack var19 = var3.getStack(var17).copy();
               return !方廌(var0, () -> {
                     方庯(var0, var14, 0, SlotActionType.PICKUP);
                     方庯(var0, var15, 0, SlotActionType.PICKUP);
                     方庯(var0, var14, var17, SlotActionType.SWAP);
                     方廅(var0, var1, var13.slot(), var13.index());
                     方庯(var0, 方庰(var17), 0, SlotActionType.PICKUP);
                  })
                  ? null
                  : new Class_78df06d8Support_e8e88acd(var17, var13.slot(), Class_78df06d8Support_71a41094.SLOT, var14, -1, var19, ItemStack.EMPTY, List.of());
            } else {
               int var18 = var5;
               return !方廌(var0, () -> {
                     方庯(var0, var14, 0, SlotActionType.PICKUP);
                     方庯(var0, var15, 0, SlotActionType.PICKUP);
                     方廅(var0, var1, var13.slot(), var13.index());
                     方庯(var0, var14, 0, SlotActionType.PICKUP);
                  })
                  ? null
                  : new Class_78df06d8Support_e8e88acd(
                     var18, var13.slot(), Class_78df06d8Support_71a41094.NONE, -1, -1, ItemStack.EMPTY, ItemStack.EMPTY, List.of()
                  );
            }
         } else {
            int var16 = var5;
            return !方廌(var0, () -> {
                  方庯(var0, var14, 0, SlotActionType.PICKUP);
                  方庯(var0, var15, 0, SlotActionType.PICKUP);
                  方廅(var0, var1, var13.slot(), var13.index());
                  方庯(var0, var14, 0, SlotActionType.PICKUP);
               })
               ? null
               : new Class_78df06d8Support_e8e88acd(
                  var16, var13.slot(), Class_78df06d8Support_71a41094.NONE, -1, -1, ItemStack.EMPTY, ItemStack.EMPTY, List.of()
               );
         }
      } else {
         return null;
      }
   }

   public static boolean restoreFromBundle(MinecraftClient var0, Class_78df06d8Support_e8e88acd var1, Predicate<ItemStack> var2) {
      if (!var1.needsRestore()) {
         return true;
      }

      ClientPlayerEntity var3 = 方廄(var0);
      if (var3 != null) {
         int var4 = var1.slot();
         var1.bundle();
         ItemStack var6 = var3.getInventory().getStack(var4);
         if (!var6.isEmpty() && !var2.test(var6)) {
            return true;
         }

         boolean var7 = var1.swapMenuSlot() >= 0 && ItemStack.areEqual(var3.playerScreenHandler.getSlot(var1.swapMenuSlot()).getStack(), var1.swappedHotbar());

         return switch (var1.kind()) {
            case NONE -> true;
            case SLOT -> 方庲(var0, var3, var1, var6, var7);
            case BUNDLE -> 方廇(var0, var3, var1, var6, var7);
            case NESTED_BUNDLE -> 方廈(var0, var3, var1, var6, var7);
         };
      } else {
         return false;
      }
   }

   public static boolean 方庲(MinecraftClient var0, ClientPlayerEntity var1, Class_78df06d8Support_e8e88acd var2, ItemStack var3, boolean var4) {
      int var5 = var2.slot();
      int var6 = var2.bundle();
      int var7 = var2.parkingMenuSlot();
      Slot var8 = var1.playerScreenHandler.getSlot(var7);
      if (var8.canTakeItems(var1) && ItemStack.areEqual(var8.getStack(), var2.parked())) {
         boolean var9 = var7 >= 5 && var7 < 9;
         boolean var10 = var7 == 45;
         boolean var11 = !var3.isEmpty() && (var9 || var10);
         if (var11 && (!方庼(var1.playerScreenHandler.getSlot(var6).getStack()) || !方庻(方庱(var1, var6), var3))) {
            if (var9) {
               return true;
            }

            var11 = false;
         }

         boolean var12 = var11;
         return 方廌(var0, () -> {
            if (var12) {
               方庯(var0, 方庰(var5), 0, SlotActionType.PICKUP);
               方庯(var0, var6, 0, SlotActionType.PICKUP);
            }

            方庯(var0, var7, var5, SlotActionType.SWAP);
            if (var4) {
               方庯(var0, var2.swapMenuSlot(), var5, SlotActionType.SWAP);
            }
         });
      } else {
         return true;
      }
   }

   public static boolean 方廇(MinecraftClient var0, ClientPlayerEntity var1, Class_78df06d8Support_e8e88acd var2, ItemStack var3, boolean var4) {
      int var5 = var2.slot();
      int var6 = var2.bundle();
      List<Class_78df06d8Support_b3a7025a> var7 = var2.bundleParts();
      if (var7.isEmpty()) {
         return true;
      }

      int[] var8 = new int[var7.size()];

      for (int var9 = 0; var9 < var7.size(); var9++) {
         Class_78df06d8Support_b3a7025a var10 = (Class_78df06d8Support_b3a7025a)var7.get(var9);
         ItemStack var11 = var1.playerScreenHandler.getSlot(var10.bundleMenuSlot()).getStack();
         if (!方庼(var11)) {
            return true;
         }

         BundleContentsComponent var12 = (BundleContentsComponent)var11.get(DataComponentTypes.BUNDLE_CONTENTS);
         int var13 = var12 != null ? 方庾(var12, var2.parked(), var10.count()) : -1;
         if (var13 < 0) {
            return true;
         }

         var8[var9] = var13;
      }

      if (!var3.isEmpty()) {
         if (!方庼(var1.playerScreenHandler.getSlot(var6).getStack())) {
            return true;
         }

         Builder var14 = ((Class_78df06d8Support_b3a7025a)var7.getFirst()).bundleMenuSlot() != var6
            ? 方庱(var1, var6)
            : 方廂(
               var1, new Class_78df06d8Support_d1f59415(var6, var8[0], var2.parked().copyWithCount(((Class_78df06d8Support_b3a7025a)var7.getFirst()).count()))
            );
         if (!方庻(var14, var3)) {
            return true;
         }
      }

      return 方廌(var0, () -> {
         方廅(var0, var1, ((Class_78df06d8Support_b3a7025a)var7.getFirst()).bundleMenuSlot(), var8[0]);
         方庯(var0, 方庰(var5), 0, SlotActionType.PICKUP);
         if (!var1.playerScreenHandler.getCursorStack().isEmpty()) {
            方庯(var0, var6, 0, SlotActionType.PICKUP);
         }

         for (int var8x = 1; var8x < var7.size(); var8x++) {
            方廅(var0, var1, ((Class_78df06d8Support_b3a7025a)var7.get(var8x)).bundleMenuSlot(), var8[var8x]);
            方庯(var0, 方庰(var5), 0, SlotActionType.PICKUP);
         }

         if (var4) {
            方庯(var0, var2.swapMenuSlot(), var5, SlotActionType.SWAP);
         }
      });
   }

   public static boolean 方廈(MinecraftClient var0, ClientPlayerEntity var1, Class_78df06d8Support_e8e88acd var2, ItemStack var3, boolean var4) {
      int var5 = var2.slot();
      int var6 = var2.bundle();
      int var7 = var2.parkingMenuSlot();
      ItemStack var8 = var1.playerScreenHandler.getSlot(var7).getStack();
      if (!方庼(var8)) {
         return true;
      }

      BundleContentsComponent var9 = (BundleContentsComponent)var8.get(DataComponentTypes.BUNDLE_CONTENTS);
      if (var9 != null && 方庾(var9, var2.parked(), 1) >= 0) {
         if (var3.isEmpty() || 方庼(var1.playerScreenHandler.getSlot(var6).getStack()) && 方庻(方庱(var1, var6), var3)) {
            boolean var10 = !var3.isEmpty();
            return 方廌(var0, () -> {
               if (var10) {
                  方庯(var0, 方庰(var5), 0, SlotActionType.PICKUP);
                  方庯(var0, var6, 0, SlotActionType.PICKUP);
               }

               BundleContentsComponent var8x = (BundleContentsComponent)var1.playerScreenHandler.getSlot(var7).getStack().get(DataComponentTypes.BUNDLE_CONTENTS);
               int var9x = var8x == null ? -1 : 方庾(var8x, var2.parked(), 1);
               if (var9x >= 0) {
                  方廅(var0, var1, var7, var9x);
                  方庯(var0, 方庰(var5), 0, SlotActionType.PICKUP);
                  if (var4) {
                     方庯(var0, var2.swapMenuSlot(), var5, SlotActionType.SWAP);
                  }
               }
            });
         } else {
            return true;
         }
      } else {
         return true;
      }
   }

   public static int[] 方庺(PlayerInventory var0) {
      int[] var1 = new int[36];
      int var2 = var0.getSelectedSlot();

      for (int var3 = 0; var3 < 9; var3++) {
         var1[var3] = (var2 + 1 + var3) % 9;
      }

      int var4 = 9;

      while (var4 < 36) {
         var1[var4] = var4++;
      }

      return var1;
   }

   public static int 方庸(ClientPlayerEntity var0, int var1, int var2) {
      PlayerInventory var3 = var0.getInventory();
      int var4 = var3.getSelectedSlot();

      for (int var5 = 0; var5 < 9; var5++) {
         int var6 = (var4 + 1 + var5) % 9;
         int var7 = 方庰(var6);
         if (var7 != var1 && var7 != var2) {
            ItemStack var8 = var3.getStack(var6);
            if (var8.getCount() <= var8.getMaxCount()) {
               return var6;
            }
         }
      }

      return -1;
   }

   public static int 方廀(ClientPlayerEntity var0, int var1, List<Class_78df06d8Support_b3a7025a> var2) {
      PlayerInventory var3 = var0.getInventory();
      int var4 = var3.getSelectedSlot();

      label30:
      for (int var5 = 0; var5 < 9; var5++) {
         int var6 = (var4 + 1 + var5) % 9;
         int var7 = 方庰(var6);
         if (var7 != var1) {
            for (Class_78df06d8Support_b3a7025a var9 : var2) {
               if (var9.bundleMenuSlot() == var7) {
                  continue label30;
               }
            }

            ItemStack var10 = var3.getStack(var6);
            if (var10.getCount() <= var10.getMaxCount()) {
               return var6;
            }
         }
      }

      return -1;
   }

   public static boolean 方廊(ItemStack var0, Class_78df06d8Support_d1f59415 var1, Predicate<ItemStack> var2) {
      return !var0.isEmpty()
         && !(var0.getItem() instanceof BundleItem)
         && !var0.contains(DataComponentTypes.BUNDLE_CONTENTS)
         && var0.getCount() <= var0.getMaxCount()
         && BundleContentsComponent.canBeBundled(var0)
         && !var2.test(var0)
         && !ItemStack.areItemsAndComponentsEqual(var0, var1.stack());
   }

   public static List<Integer> 方庿(ClientPlayerEntity var0, int var1) {
      ArrayList var2 = new ArrayList();
      if (方庼(var0.playerScreenHandler.getSlot(var1).getStack())) {
         var2.add(var1);
      }

      for (int var3 = 9; var3 <= 45; var3++) {
         if (var3 != var1 && 方庼(var0.playerScreenHandler.getSlot(var3).getStack())) {
            var2.add(var3);
         }
      }

      return var2;
   }

   public static BundleContentsComponent 方廆(ClientPlayerEntity var0, Class_78df06d8Support_d1f59415 var1, int var2) {
      ItemStack var3 = var0.playerScreenHandler.getSlot(var2).getStack();
      if (方庼(var3)) {
         if (var2 == var1.slot()) {
            Builder var5 = 方廂(var0, var1);
            return var5 != null ? var5.build() : null;
         } else {
            BundleContentsComponent var4 = (BundleContentsComponent)var3.get(DataComponentTypes.BUNDLE_CONTENTS);
            return var4 != null  ? var4 : null;
         }
      } else {
         return null;
      }
   }

   public static boolean 方庵(BundleContentsComponent var0, ItemStack var1) {
      if (var0 == null) {
         return false;
      } else {
         return var1.isStackable() && 方廉(var0, var1) >= 0 ? false : new Builder(var0).add(var1.copy()) == var1.getCount();
      }
   }

   public static boolean 方庼(ItemStack var0) {
      return var0.getItem() instanceof BundleItem && var0.getCount() == 1 && var0.contains(DataComponentTypes.BUNDLE_CONTENTS);
   }

   public static int 方廉(BundleContentsComponent var0, ItemStack var1) {

      for (int var2 = 0; var2 < var0.size(); var2++) {
         if (ItemStack.areItemsAndComponentsEqual(var0.get(var2), var1)) {
            return var2;
         }
      }

      return -1;
   }

   public static int 方庾(BundleContentsComponent var0, ItemStack var1, int var2) {
      for (int var3 = 0; var3 < var0.size(); var3++) {
         ItemStack var4 = var0.get(var3);
         if (var4.getCount() == var2 && ItemStack.areItemsAndComponentsEqual(var4, var1)) {
            return var3;
         }
      }

      return -1;
   }

   public static boolean equipFromBundle(MinecraftClient var0, int var1, ToIntFunction<ItemStack> var2) {
      ClientPlayerEntity var3 = 方廄(var0);
      if (var3 == null) {
         return false;
      }

      Slot var4 = var3.playerScreenHandler.getSlot(var1);
      if (!var4.canTakeItems(var3)) {
         return false;
      }

      ItemStack var5 = var4.getStack();
      Class_78df06d8Support_d1f59415 var6 = null;
      int var7 = -1;

      for (Class_78df06d8Support_d1f59415 var9 : 方康(var3)) {
         int var10 = var2.applyAsInt(var9.stack());
         if (var10 > var7
            && !ItemStack.areItemsAndComponentsEqual(var5, var9.stack())
            && var4.canInsert(var9.stack())
            && var9.stack().getCount() <= var4.getMaxItemCount(var9.stack())
            && (var5.isEmpty() || 方庻(方廂(var3, var9), var5))) {
            var6 = var9;
            var7 = var10;
         }
      }

      if (var6 != null) {
         Class_78df06d8Support_d1f59415 var11 = var6;
         return 方廌(var0, () -> {
            方廅(var0, var3, var11.slot(), var11.index());
            方庯(var0, var1, 0, SlotActionType.PICKUP);
            if (!var5.isEmpty()) {
               方庯(var0, var11.slot(), 0, SlotActionType.PICKUP);
            }
         });
      } else {
         return false;
      }
   }

   public static ClientPlayerEntity 方廄(MinecraftClient var0) {
      ClientPlayerEntity var1 = var0.player;
      return var1 != null
            && var0.interactionManager != null
            && var0.currentScreen == null
            && var1.currentScreenHandler == var1.playerScreenHandler
            && var1.playerScreenHandler.getCursorStack().isEmpty()
         ? var1
         : null;
   }

   public static List<Class_78df06d8Support_d1f59415> 方康(ClientPlayerEntity var0) {
      ArrayList var1 = new ArrayList();

      for (int var2 = 9; var2 <= 45; var2++) {
         ItemStack var3 = var0.playerScreenHandler.getSlot(var2).getStack();
         if (方庼(var3)) {
            BundleContentsComponent var4 = (BundleContentsComponent)var3.get(DataComponentTypes.BUNDLE_CONTENTS);
            if (var4 != null) {
               for (int var5 = 0; var5 < var4.size(); var5++) {
                  var1.add(new Class_78df06d8Support_d1f59415(var2, var5, var4.get(var5)));
               }
            }
         }
      }

      return var1;
   }

   public static int 方廋(PlayerInventory var0) {
      int var1 = var0.getSelectedSlot();

      for (int var2 = 0; var2 < 36; var2++) {
         if (var2 != var1 && var0.getStack(var2).isEmpty()) {
            return var2;
         }
      }

      return !var0.getStack(var1).isEmpty() ? -1 : var1;
   }

   public static Builder 方庱(ClientPlayerEntity var0, int var1) {
      BundleContentsComponent var2 = (BundleContentsComponent)var0.playerScreenHandler.getSlot(var1).getStack().get(DataComponentTypes.BUNDLE_CONTENTS);
      return var2 != null ? new Builder(var2) : null;
   }

   public static Builder 方廂(ClientPlayerEntity var0, Class_78df06d8Support_d1f59415 var1) {
      Builder var2 = 方庱(var0, var1.slot());
      if (var2 != null) {
         var2.setSelectedStackIndex(-1);
         var2.setSelectedStackIndex(var1.index());
         return var2.removeSelected() != null ? var2 : null;
      } else {
         return null;
      }
   }

   public static boolean 方庻(Builder var0, ItemStack var1) {
      return var0 != null && var0.add(var1.copy()) == var1.getCount();
   }

   public static void 方廅(MinecraftClient var0, ClientPlayerEntity var1, int var2, int var3) {
      var1.playerScreenHandler.selectBundleStack(var2, -1);
      var1.networkHandler.sendPacket(new BundleItemSelectedC2SPacket(var2, -1));
      var1.playerScreenHandler.selectBundleStack(var2, var3);
      var1.networkHandler.sendPacket(new BundleItemSelectedC2SPacket(var2, var3));
      方庯(var0, var2, 1, SlotActionType.PICKUP);
   }
}
