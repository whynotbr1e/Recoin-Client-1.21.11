package ru.recoin.common.util.crystal;
import com.google.common.collect.Lists;
import com.mojang.text2speech.Narrator;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.block.BlockState;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.client.util.InputUtil.Type;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.sync.ItemStackHash;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult.Success;
import net.minecraft.util.ActionResult.SwingSource;
import net.minecraft.util.collection.DefaultedList;
import org.lwjgl.glfw.GLFW;
public final class CombatInventoryHelper implements ru.recoin.common.QuickImports {
   public static int findBestChestplate() {
      if (mc.player == null) {
         return -1;
      } else {
         int count = -1;
         double distance = (-1.0);

         for (int index = 0; index < 36; index++) {
            ItemStack stack = mc.player.getInventory().getStack(index);
            if (stack.isIn(ItemTags.CHEST_ARMOR)) {
               EquippableComponent value = (EquippableComponent)stack.get(DataComponentTypes.EQUIPPABLE);
               if (value != null && value.slot() == EquipmentSlot.CHEST) {
                  int count2 = getEnchantmentLevel(stack, Enchantments.PROTECTION);
                  int count3 = getEnchantmentLevel(stack, Enchantments.UNBREAKING);
                  int count4 = getEnchantmentLevel(stack, Enchantments.MENDING);
                  int count5 = getChestplateTier(stack.getItem());
                  int count6 = stack.getMaxDamage();
                  int count7 = stack.getDamage();
                  double distance2 = count6 == 0 ? 1.0 : (double)(count6 - count7) / count6;
                  double distance3 = count5 * 10000.0 + count2 * 100.0 + count3 * 10.0 + (count4 > 0 ? 1 : 0) + distance2 * 10.0;
                  if (distance3 > distance) {
                     distance = distance3;
                     count = index;
                  }
               }
            }
         }

         return count;
      }
   }
   public static int getChestplateTier(Item item) {
      if (item == Items.NETHERITE_CHESTPLATE) {
         return 5;
      } else if (item == Items.DIAMOND_CHESTPLATE) {
         return 4;
      } else if (item == Items.IRON_CHESTPLATE) {
         return 3;
      } else if (item == Items.GOLDEN_CHESTPLATE) {
         return 2;
      } else if (item == Items.CHAINMAIL_CHESTPLATE) {
         return 2;
      } else {
         return item == Items.LEATHER_CHESTPLATE ? 1 : 0;
      }
   }
   public static int getEnchantmentLevel(ItemStack stack, RegistryKey<Enchantment> value) {
      ItemEnchantmentsComponent value2 = (ItemEnchantmentsComponent)stack.getOrDefault(DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);

      for (RegistryEntry value3 : value2.getEnchantments()) {
         if (value3.matchesKey(value)) {
            return value2.getLevel(value3);
         }
      }

      return 0;
   }
   public static float getMiningSpeed(BlockState state, ItemStack stack) {
      float amount = stack.getMiningSpeedMultiplier(state);
      if (amount > 1.0F) {
         amount += (float)mc.player.getAttributeValue(EntityAttributes.MINING_EFFICIENCY);
      }

      if (StatusEffectUtil.hasHaste(mc.player)) {
         amount *= 1.0F + (StatusEffectUtil.getHasteAmplifier(mc.player) + 1) * 0.2F;
      }

      if (mc.player.hasStatusEffect(StatusEffects.MINING_FATIGUE)) {
         amount *= switch (mc.player.getStatusEffect(StatusEffects.MINING_FATIGUE).getAmplifier()) {
            case 0 -> 0.3F;
            case 1 -> 0.09F;
            case 2 -> 0.0027F;
            default -> 8.1E-4F;
         };
      }

      amount *= (float)mc.player.getAttributeValue(EntityAttributes.BLOCK_BREAK_SPEED);
      if (mc.player.isSubmergedIn(FluidTags.WATER)) {
         amount *= (float)mc.player.getAttributeInstance(EntityAttributes.SUBMERGED_MINING_SPEED).getValue();
      }

      if (!mc.player.isOnGround()) {
         amount /= 5.0F;
      }

      return amount;
   }
   public static boolean swapSlots(int count, int count2, int count3, SlotActionType value) {
      mc.interactionManager.clickSlot(0, count, count3, value, mc.player);
      if (count2 != -1) {
         mc.interactionManager.clickSlot(0, count2, count3, value, mc.player);
         mc.interactionManager.clickSlot(0, count, count3, value, mc.player);
      }

      if (!(mc.getCurrentServerEntry() != null && mc.getCurrentServerEntry().address.contains("bravo"))) {
         mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
      }

      return true;
   }
}
