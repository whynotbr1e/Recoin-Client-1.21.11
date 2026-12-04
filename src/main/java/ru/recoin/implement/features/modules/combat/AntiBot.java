package ru.recoin.implement.features.modules.combat;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.common.util.other.Instance;
import ru.recoin.api.repository.friend.FriendUtils;

import com.google.common.collect.Lists;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Uuids;

public class AntiBot extends Module {
   public static AntiBot getInstance() { return Instance.get(AntiBot.class); }
   public static boolean isBot(PlayerEntity player) { return getInstance().isState() && bots.contains(player); }
   public void reset() { bots.clear(); }
   private static boolean onServer(String value) { return mc.getCurrentServerEntry() != null && mc.getCurrentServerEntry().address.contains(value); }
   public static final java.util.Set<PlayerEntity> bots = java.util.concurrent.ConcurrentHashMap.newKeySet();
   private final java.util.Map<java.util.UUID, Boolean> offlineMismatch = new java.util.HashMap<>();
   private final BooleanSetting removeFromWorld;

   public AntiBot() {
      super("AntiBot", "Anti Bot", ModuleCategory.COMBAT);
      this.removeFromWorld = new BooleanSetting("Удалять из мира", "").setValue(false);
      setup(removeFromWorld);
   }

   private void checkOfflineUuids() {
      if (offlineMismatch.size() > 4096) offlineMismatch.clear();
      for (PlayerEntity player2 : mc.world.getPlayers()) {
         if (mc.player != player2 && !bots.contains(player2)
                 && offlineMismatch.computeIfAbsent(player2.getUuid(),
                         uuid -> !uuid.equals(Uuids.getOfflinePlayerUuid(player2.getName().getString())))) {
            bots.add(player2);
         }
      }

      if (this.removeFromWorld.isValue()) {
         try {
            mc.world.getPlayers().removeIf(bots::contains);
         } catch (Exception exception) {
         }
      }
   }

   public static boolean isEmpty() {
      return bots.isEmpty();
   }

   @EventHandler
   private void onTick(TickEvent event) {
      if (mc.world != null && mc.player != null) {
         bots.removeIf(bot -> bot.isRemoved() || bot.getEntityWorld() != mc.world);
         if (onServer("reallyworld")) {
            this.checkReallyWorld();
         } else if (onServer("lonygrief")) {
            this.checkLonyGrief();
         } else {
            this.checkOfflineUuids();
         }
      }
   }

   private boolean hasGlint(ItemStack stack) {
      return stack.isEmpty() ? false : stack.hasGlint();
   }

   public static boolean isBot(LivingEntity entity) {
      return entity instanceof PlayerEntity value ? bots.contains(value) : false;
   }

   private void checkReallyWorld() {
      for (PlayerEntity player2 : mc.world.getPlayers()) {
         if (mc.player != player2) {
            ItemStack stack = player2.getEquippedStack(EquipmentSlot.FEET);
            ItemStack stack2 = player2.getEquippedStack(EquipmentSlot.LEGS);
            ItemStack stack3 = player2.getEquippedStack(EquipmentSlot.CHEST);
            ItemStack stack4 = player2.getEquippedStack(EquipmentSlot.HEAD);
            ItemStack stack5 = player2.getOffHandStack();
            ItemStack stack6 = player2.getMainHandStack();
            boolean flag = !stack.isEmpty() && !stack2.isEmpty() && !stack3.isEmpty() && !stack4.isEmpty();
            boolean flag2 = stack.isEnchantable() && stack2.isEnchantable() && stack3.isEnchantable() && stack4.isEnchantable();
            boolean flag3 = stack.isOf(Items.LEATHER_BOOTS)
               || stack2.isOf(Items.LEATHER_LEGGINGS)
               || stack3.isOf(Items.LEATHER_CHESTPLATE)
               || stack4.isOf(Items.LEATHER_HELMET)
               || stack.isOf(Items.IRON_BOOTS)
               || stack2.isOf(Items.IRON_LEGGINGS)
               || stack3.isOf(Items.IRON_CHESTPLATE)
               || stack4.isOf(Items.IRON_HELMET);
            boolean flag4 = !stack.isDamaged() && !stack2.isDamaged() && !stack3.isDamaged() && !stack4.isDamaged();
            boolean flag5 = player2.getHungerManager().getFoodLevel() == 20;
            if (flag && flag2 && stack5.isEmpty() && flag3 && !stack6.isEmpty() && flag4 && flag5) {
               if (!bots.contains(player2)) {
                  bots.add(player2);
               }

               return;
            }

            bots.remove(player2);
         }
      }
   }

   @Override
   public void deactivate() {
      super.deactivate();
      bots.clear();
   }

   private void checkLonyGrief() {
      for (PlayerEntity player2 : mc.world.getPlayers()) {
         if (mc.player != player2) {
            ItemStack stack = player2.getEquippedStack(EquipmentSlot.FEET);
            ItemStack stack2 = player2.getEquippedStack(EquipmentSlot.LEGS);
            ItemStack stack3 = player2.getEquippedStack(EquipmentSlot.CHEST);
            ItemStack stack4 = player2.getEquippedStack(EquipmentSlot.HEAD);
            boolean flag = stack.isEmpty();
            boolean flag2 = stack2.isEmpty();
            boolean flag3 = stack3.isEmpty();
            boolean flag4 = stack4.isEmpty();
            boolean flag5 = !stack.isEmpty();
            boolean flag6 = !stack2.isEmpty();
            boolean flag7 = !stack3.isEmpty();
            boolean flag8 = !stack4.isEmpty();
            boolean flag9 = this.hasGlint(stack);
            boolean flag10 = this.hasGlint(stack2);
            boolean flag11 = this.hasGlint(stack3);
            boolean flag12 = this.hasGlint(stack4);
            boolean flag13 = flag || flag5 && !flag9;
            boolean flag14 = flag2 || flag6 && !flag10;
            boolean flag15 = flag3 || flag7 && !flag11;
            boolean flag16 = flag4 || flag8 && !flag12;
            boolean flag17 = player2.getArmor() == 0;
            boolean flag18 = FriendUtils.isFriend(player2);
            boolean flag19 = stack.isDamaged() && stack2.isDamaged() && stack3.isDamaged() && stack4.isDamaged();
            boolean flag20 = player2.getName().getString().length() == 6;
            boolean flag21 = flag13 && flag14 && flag15 && flag16;
            if (flag20 && !flag18 && !flag17 && !flag19 && flag21) {
               if (!bots.contains(player2)) {
                  bots.add(player2);
               }

               return;
            }

            bots.remove(player2);
         }
      }
   }

   @Override
   public void activate() {
      super.activate();
      bots.clear();
   }
}
