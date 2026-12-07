package ru.recoin.implement.features.modules.player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ItemPickupAnimationS2CPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.BundleItemSelectedC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.util.Identifier;
import net.minecraft.util.Hand;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.HitResult.Type;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.wardentest.Class_78df06d8;
import ru.recoin.common.util.wardentest.Class_182ebe02;
import ru.recoin.common.util.wardentest.Class_2d5260f7;
import ru.recoin.common.util.other.Instance;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;

public final class KTLeave extends Module {
   private enum Phase { UNEQUIP, OPEN, WAIT_OPEN, ARMOR, SAVE }

   private final SelectSetting serverSetting = new SelectSetting("Режим", "Сервер").value("FunTime");
   private final SelectSetting modeSetting = new SelectSetting("Способ", "Способ выхода из боя")
      .value("Лук", "Моментальный урон").visible(() -> serverSetting.isSelected("FunTime"));
   private static volatile KTLeave active;
   private ClientPlayNetworkHandler connection;
   private int airborneTicks;
   private volatile int pickups;
   private volatile long lastPickupAt;
   private long lastHubCommandAt;
   private boolean readyToLeave;
   private volatile boolean velocityReceived;
   private boolean requestedGlide;
   private int previousSlot = -1;
   private int potionCooldown;
   private volatile boolean deathSeen;
   private int deathTicks;
   private float potionPitch = Float.NaN;
   private Phase phase = Phase.SAVE;
   private int phaseTicks;
   private int inventoryOpenedAt;
   private final Set<Integer> triedShulkers = new HashSet<>();
   private static final String[] HIDDEN_CHAT = new String[] {"Помянем", "Вы погибли", "Вас убил", "Смерть на координатах", "Вы подобрали"};
   private static volatile Vec3d cameraAnchor;
   private static volatile float hudHealth;

   public KTLeave() {
      super("KTLeave", ModuleCategory.PLAYER);
      setup(serverSetting, modeSetting);
      ClientTickEvents.START_CLIENT_TICK.register(KTLeave::tickActive);
      ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
         KTLeave module = active;
         if (module != null && module.connection == handler) {
            module.setState(false);
            if (active == module) module.deactivate();
         }
      });
   }

   public static void onPacket(Packet<?> packet) {
      KTLeave module = active;
      if (module != null) {
         ClientPlayerEntity player = MinecraftClient.getInstance().player;
         if (player != null) {
            if (!(packet instanceof EntityVelocityUpdateS2CPacket motion)) {
               if (packet instanceof ItemPickupAnimationS2CPacket pickup && pickup.getCollectorEntityId() == player.getId()) {
                  module.recordPickup();
               }
            } else if (motion.getEntityId() == player.getId()) {
               module.velocityReceived = true;
            }
         }
      }
   }

   public static KTLeave getInstance() {
      return Instance.get(KTLeave.class);
   }

   private static void tickActive(MinecraftClient client) {
      KTLeave module = active;
      if (module != null) {
         module.tick(client);
      }
   }

   private void tick(MinecraftClient client) {
      ClientPlayerEntity player = client.player;
      if (player != null) {
         if (isInHub(player)) {
            this.setState(false);
         } else if (!player.isDead() && !(client.currentScreen instanceof DeathScreen)) {
            this.deathTicks = 0;
            if (this.phase != Phase.SAVE) {
               this.tickPreparation(client, player);
            } else {
               long now = System.currentTimeMillis();
               if (!this.readyToLeave && this.pickups > 0 && (!hasNearbyItems(player) || now - this.lastPickupAt > 1000L)) {
                  this.readyToLeave = true;
                  this.lastHubCommandAt = 0L;
                  client.options.jumpKey.setPressed(false);
                  client.options.useKey.setPressed(false);
                  if (player.isUsingItem() && client.interactionManager != null) {
                     client.interactionManager.stopUsingItem(player);
                  }
               }

               if (!this.readyToLeave) {
                  this.updateCameraAnchor(player);
                  client.options.jumpKey.setPressed(true);
                  if (!"Моментальный урон".equals(this.modeSetting.getSelected())) {
                     this.useBow(client, player);
                  } else {
                     this.usePotion(client, player);
                  }

                  if (!player.isGliding() && !player.isOnGround()) {
                     this.airborneTicks++;
                     if (!this.requestedGlide && (this.velocityReceived || this.airborneTicks >= 3)) {
                        this.requestedGlide = true;
                     }

                     if (this.requestedGlide) {
                        player.networkHandler.sendPacket(new ClientCommandC2SPacket(player, Mode.START_FALL_FLYING));
                     }
                  } else {
                     this.resetGlide();
                  }
               } else {
                  if (now - this.lastHubCommandAt > 3000L) {
                     this.lastHubCommandAt = now;
                     if (!Class_2d5260f7.方忨(player.networkHandler, "hub")) {
                        player.networkHandler.sendChatCommand("hub");
                     }
                  }
               }
            }
         } else {
            this.deathSeen = true;
            this.potionPitch = Float.NaN;
            if (this.deathTicks++ % 20 == 0) {
               player.requestRespawn();
            }
         }
      }
   }

   @Override
   public void activate() {
      this.pickups = 0;
      this.readyToLeave = false;
      this.potionCooldown = 0;
      cameraAnchor = null;
      this.phase = Phase.UNEQUIP;
      this.deathSeen = false;
      this.deathTicks = 0;
      this.potionPitch = Float.NaN;
      this.triedShulkers.clear();
      this.phaseTicks = 0;
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      hudHealth = player != null ? player.getHealth() : 20.0F;
      this.resetGlide();
      connection = MinecraftClient.getInstance().getNetworkHandler();
      active = this;
   }

   @Override
   public void deactivate() {
      active = null;
      connection = null;
      cameraAnchor = null;
      if (MinecraftClient.getInstance().player != null && Class_182ebe02.方彸(MinecraftClient.getInstance().player)) {
         Class_182ebe02.方彿(MinecraftClient.getInstance().player);
      }

      MinecraftClient client = MinecraftClient.getInstance();
      client.options.jumpKey.setPressed(false);
      client.options.useKey.setPressed(false);
      if (client.player != null && this.previousSlot >= 0) {
         client.player.getInventory().setSelectedSlot(this.previousSlot);
      }

      this.previousSlot = -1;
      this.pickups = 0;
      this.readyToLeave = false;
      this.resetGlide();
   }

   private void tickPreparation(MinecraftClient client, ClientPlayerEntity player) {
      if (client.interactionManager != null) {
         this.phaseTicks++;
         switch (this.phase) {
            case UNEQUIP:
               this.unequip(client, player);
               break;
            case OPEN:
               this.openShulker(client, player);
               break;
            case WAIT_OPEN:
               this.waitForShulker(client, player);
               break;
            case ARMOR:
               this.finishArmorPhase(client, player);
         }
      }
   }

   private void switchPhase(Phase nextPhase) {
      this.phase = nextPhase;
      this.phaseTicks = 0;
   }

   private void unequip(MinecraftClient client, ClientPlayerEntity player) {
      if (player.currentScreenHandler != player.playerScreenHandler) {
         this.switchPhase(Phase.OPEN);
         this.openShulker(client, player);
      } else {
         List<Integer> armorSlots = new ArrayList<>();

         for (int armorSlot = 5; armorSlot <= 8; armorSlot++) {
            if (player.playerScreenHandler.getSlot(armorSlot).hasStack()) {
               armorSlots.add(armorSlot);
            }
         }

         boolean equipmentInOffhand = player.playerScreenHandler.getSlot(45).hasStack();
         int offhandDestination = -1;

         for (int inventorySlot = 9; inventorySlot < 45 && offhandDestination < 0 && equipmentInOffhand; inventorySlot++) {
            if (!player.playerScreenHandler.getSlot(inventorySlot).hasStack()) {
               offhandDestination = inventorySlot;
            }
         }

         int destination = offhandDestination;
         boolean moved = armorSlots.isEmpty() && !equipmentInOffhand || Class_78df06d8.runImmediateInventoryAction(client, () -> {
            if (destination >= 0) {
               Class_78df06d8.方庯(client, 45, 0, SlotActionType.PICKUP);
               Class_78df06d8.方庯(client, destination, 0, SlotActionType.PICKUP);
            }

            for (int armorSlot : armorSlots) {
               Class_78df06d8.方庯(client, armorSlot, 0, SlotActionType.QUICK_MOVE);
            }
         });
         if (moved || this.phaseTicks > 20) {
            this.switchPhase(Phase.OPEN);
            this.openShulker(client, player);
         }
      }
   }

   private void finishArmorPhase(MinecraftClient client, ClientPlayerEntity player) {
      if (player.currentScreenHandler != player.playerScreenHandler) {
         player.closeHandledScreen();
      }

      if (client.currentScreen instanceof InventoryScreen) {
         client.setScreen(null);
      }

      List<Integer> armorSlots = new ArrayList<>();

      for (int armorSlot = 5; armorSlot <= 8; armorSlot++) {
         if (player.playerScreenHandler.getSlot(armorSlot).hasStack()) {
            armorSlots.add(armorSlot);
         }
      }

      if (!armorSlots.isEmpty() && this.phaseTicks <= 20) {
         boolean hasSpace = false;

         for (int inventorySlot = 9; inventorySlot < 45 && !hasSpace; inventorySlot++) {
            hasSpace = !player.playerScreenHandler.getSlot(inventorySlot).hasStack();
         }

         if (hasSpace) {
            Class_78df06d8.runImmediateInventoryAction(client, () -> {
               for (int armorSlot : armorSlots) {
                  Class_78df06d8.方庯(client, armorSlot, 0, SlotActionType.QUICK_MOVE);
               }
            });
         } else {
            this.switchPhase(Phase.SAVE);
         }
      } else {
         this.switchPhase(Phase.SAVE);
      }
   }

   private void openShulker(MinecraftClient client, ClientPlayerEntity player) {
      if (!hasStorage(player)) {
         if (player.currentScreenHandler == player.playerScreenHandler && player.playerScreenHandler.getCursorStack().isEmpty()) {
            if (this.triedShulkers.isEmpty() || this.phaseTicks > 2) {
               if (client.currentScreen instanceof InventoryScreen) {
                  if (this.phaseTicks - this.inventoryOpenedAt >= 2) {
                     int shulkerSlot = -1;
                     long smallestContents = Long.MAX_VALUE;

                     for (int slot = 0; slot < 36; slot++) {
                        ItemStack shulker = player.getInventory().getStack(slot);
                        if (isShulkerBox(shulker) && !this.triedShulkers.contains(slot)) {
                           ContainerComponent contents = shulker.get(DataComponentTypes.CONTAINER);
                           long occupiedSlots = contents != null ? contents.streamNonEmpty().count() : 0L;
                           if (occupiedSlots < smallestContents) {
                              smallestContents = occupiedSlots;
                              shulkerSlot = slot;
                           }
                        }
                     }

                     if (shulkerSlot >= 0 && this.triedShulkers.size() < 3) {
                        this.triedShulkers.add(shulkerSlot);
                        Class_78df06d8.方庯(client, Class_78df06d8.方庰(shulkerSlot), 1, SlotActionType.PICKUP);
                        this.switchPhase(Phase.WAIT_OPEN);
                     } else {
                        client.setScreen(null);
                        this.switchPhase(Phase.ARMOR);
                     }
                  }
               } else {
                  client.setScreen(new InventoryScreen(player));
                  this.inventoryOpenedAt = this.phaseTicks;
               }
            }
         } else {
            if (this.phaseTicks > 20) {
               this.switchPhase(Phase.ARMOR);
            }
         }
      } else {
         this.packInventory(client, player);
      }
   }

   private void waitForShulker(MinecraftClient client, ClientPlayerEntity player) {
      if (!hasStorage(player)) {
         if (this.phaseTicks >= 40) {
            player.closeHandledScreen();
            this.switchPhase(Phase.ARMOR);
         }
      } else {
         this.packInventory(client, player);
      }
   }

   private void packInventory(MinecraftClient client, ClientPlayerEntity player) {
      ScreenHandler handler = player.currentScreenHandler;
      int inventoryStart = handler.slots.size() - 36;

      for (int index = inventoryStart; index < handler.slots.size(); index++) {
         Slot slot = handler.getSlot(index);
         if (slot.inventory == player.getInventory()) {
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty() && !this.keepItem(stack) && canPack(handler, inventoryStart, stack)) {
               client.interactionManager.clickSlot(handler.syncId, index, 0, SlotActionType.QUICK_MOVE, player);
            }
         }
      }

      boolean itemsRemain = false;

      for (int nextIndex = inventoryStart; nextIndex < handler.slots.size() && !itemsRemain; nextIndex++) {
         Slot nextSlot = handler.getSlot(nextIndex);
         itemsRemain = nextSlot.inventory == player.getInventory() && nextSlot.hasStack() && !this.keepItem(nextSlot.getStack());
      }

      player.closeHandledScreen();
      this.switchPhase(itemsRemain && this.triedShulkers.size() < 3 ? Phase.OPEN : Phase.ARMOR);
   }

   private boolean keepItem(ItemStack stack) {
      return !isShulkerBox(stack) && !isDamagePotion(stack) && stack.get(DataComponentTypes.BUNDLE_CONTENTS) == null
         ? "Лук".equals(this.modeSetting.getSelected()) && (stack.isOf(Items.BOW) || stack.isOf(Items.ARROW) || stack.isOf(Items.SPECTRAL_ARROW) || stack.isOf(Items.TIPPED_ARROW))
         : true;
   }

   private static boolean hasStorage(ClientPlayerEntity player) {
      return player.currentScreenHandler != player.playerScreenHandler && player.currentScreenHandler.slots.size() > 36;
   }

   private static boolean canPack(ScreenHandler handler, int storageSlots, ItemStack stack) {
      for (int index = 0; index < storageSlots; index++) {
         Slot slot = handler.getSlot(index);
         ItemStack stackToMerge = slot.getStack();
         if (stackToMerge.isEmpty()) {
            return slot.canInsert(stack);
         }

         if (ItemStack.areItemsAndComponentsEqual(stackToMerge, stack) && stackToMerge.getCount() < stackToMerge.getMaxCount()) {
            return true;
         }
      }

      return false;
   }

   private static boolean isShulkerBox(ItemStack stack) {
      return stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock;
   }

   private void recordPickup() {
      if (this.deathSeen) {
         this.pickups++;
         this.lastPickupAt = System.currentTimeMillis();
      }
   }

   public static boolean hideChat(String message) {
      KTLeave module = active;
      if (module == null) {
         return false;
      }

      if (message.contains("Вы погибли") || message.contains("Вас убил")) {
         module.deathSeen = true;
      }

      if (message.contains("Вы подобрали")) {
         module.recordPickup();
      }

      for (String hiddenPart : HIDDEN_CHAT) {
         if (message.contains(hiddenPart)) {
            return true;
         }
      }

      return false;
   }

   public static boolean muteSound(Identifier sound) {
      if (active == null) {
         return false;
      }

      String path = sound.getPath();
      return path.equals("entity.splash_potion.throw")
         || path.equals("entity.splash_potion.break")
         || path.equals("entity.lingering_potion.throw")
         || path.equals("entity.player.hurt")
         || path.equals("entity.player.death");
   }

   public static boolean isActive() {
      return active != null;
   }

   public static float getHudHealth() {
      return hudHealth;
   }

   public static boolean controlsCamera(ClientPlayerEntity player) {
      return active != null && Class_182ebe02.方彸(player);
   }

   public static Vec3d getCameraAnchor() {
      return active != null ? cameraAnchor : null;
   }

   private void updateCameraAnchor(ClientPlayerEntity player) {
      Vec3d eyePosition = player.getEyePos();
      if (cameraAnchor == null || cameraAnchor.squaredDistanceTo(eyePosition) > 64.0) {
         cameraAnchor = eyePosition;
      }
   }

   private static boolean isInHub(ClientPlayerEntity player) {
      if (!(Math.abs(player.getX()) > 3.0) && !(Math.abs(player.getZ()) > 3.0) && !(Math.abs(player.getY() - 70.0) > 3.0)) {
         PlayerInventory inventory = player.getInventory();

         for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStack(slot);
            if (stack.isOf(Items.COMPASS) && stack.getName().getString().contains("Выбор сервера")) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static boolean hasNearbyItems(ClientPlayerEntity player) {
      Box area = player.getBoundingBox().expand(8.0);
      return !player.getEntityWorld().getEntitiesByClass(ItemEntity.class, area, Entity::isAlive).isEmpty();
   }

   private void useBow(MinecraftClient client, ClientPlayerEntity player) {
      PlayerInventory inventory = player.getInventory();
      int bowSlot = findHotbarItem(inventory, Items.BOW);
      if (client.interactionManager != null && bowSlot >= 0 && hasArrows(inventory)) {
         if (this.previousSlot < 0) {
            this.previousSlot = inventory.getSelectedSlot();
         }

         if (inventory.getSelectedSlot() != bowSlot) {
            inventory.setSelectedSlot(bowSlot);
         }

         Class_182ebe02.方彻(player, player.getYaw(), -90.0F, 2);
         if (player.isUsingItem()) {
            if (player.getItemUseTime() < 4) {
               client.options.useKey.setPressed(true);
            } else {
               client.options.useKey.setPressed(false);
               client.interactionManager.stopUsingItem(player);
            }
         } else {
            client.options.useKey.setPressed(true);
            client.interactionManager.interactItem(player, Hand.MAIN_HAND);
         }
      }
   }

   private static int findHotbarItem(PlayerInventory inventory, Item item) {
      for (int slot = 0; slot < 9; slot++) {
         if (inventory.getStack(slot).isOf(item)) {
            return slot;
         }
      }

      return -1;
   }

   private static boolean hasArrows(PlayerInventory inventory) {

      for (int slot = 0; slot < inventory.size(); slot++) {
         ItemStack stack = inventory.getStack(slot);
         if (stack.isOf(Items.ARROW) || stack.isOf(Items.SPECTRAL_ARROW) || stack.isOf(Items.TIPPED_ARROW)) {
            return true;
         }
      }

      return false;
   }

   private void usePotion(MinecraftClient client, ClientPlayerEntity player) {
      if (this.potionCooldown > 0) {
         this.potionCooldown--;
      } else if (client.interactionManager != null && player.currentScreenHandler == player.playerScreenHandler) {
         PlayerInventory inventory = player.getInventory();
         int potionSlot = -1;

         for (int hotbarIndex = 0; hotbarIndex < 9 && potionSlot < 0; hotbarIndex++) {
            if (isDamagePotion(inventory.getStack(hotbarIndex))) {
               potionSlot = hotbarIndex;
            }
         }

         if (potionSlot >= 0) {
            if (Float.isNaN(this.potionPitch)) {
               this.potionPitch = !(simulatePotion(player, true) > simulatePotion(player, false)) ? 90.0F : -90.0F;
            }

            float desiredPitch = this.potionPitch;
            Class_182ebe02.方彼(player, player.getYaw(), desiredPitch, 2);
            if (Class_182ebe02.方徉(player)) {
               int selectedSlot = inventory.getSelectedSlot();
               float previousYaw = player.getYaw();
               float previousPitch = player.getPitch();
               float previousYawTick = player.lastYaw;
               float previousPitchTick = player.lastPitch;
               inventory.setSelectedSlot(potionSlot);
               player.setYaw(Class_182ebe02.方徊());
               player.setPitch(Class_182ebe02.方徃());
               client.interactionManager.interactItem(player, Hand.MAIN_HAND);
               player.setYaw(previousYaw);
               player.setPitch(previousPitch);
               player.lastYaw = previousYawTick;
               player.lastPitch = previousPitchTick;
               inventory.setSelectedSlot(selectedSlot);
               this.potionCooldown = 12;
               this.potionPitch = Float.NaN;
            }
         } else {
            int inventoryPotionSlot = -1;

            for (int inventoryIndex = 9; inventoryIndex < 36 && inventoryPotionSlot < 0; inventoryIndex++) {
               if (isDamagePotion(inventory.getStack(inventoryIndex))) {
                  inventoryPotionSlot = inventoryIndex;
               }
            }

            if (inventoryPotionSlot >= 0) {
               int swapTarget = choosePotionHotbarSlot(inventory);
               int sourceSlot = inventoryPotionSlot;
               Class_78df06d8.runImmediateInventoryAction(client, () -> Class_78df06d8.方庯(client, sourceSlot, swapTarget, SlotActionType.SWAP));
            } else {
               this.unpackPotion(client, player);
            }
         }
      }
   }

   private void unpackPotion(MinecraftClient client, ClientPlayerEntity player) {
      if (player.playerScreenHandler.getCursorStack().isEmpty()) {
         PlayerInventory inventory = player.getInventory();
         int destinationSlot = -1;
         int selectedSlot = inventory.getSelectedSlot();

         for (int slot = 0; slot < 9 && destinationSlot < 0; slot++) {
            if (slot != selectedSlot && inventory.getStack(slot).isEmpty()) {
               destinationSlot = slot;
            }
         }

         for (int mainSlot = 9; mainSlot < 36 && destinationSlot < 0; mainSlot++) {
            if (inventory.getStack(mainSlot).isEmpty()) {
               destinationSlot = mainSlot;
            }
         }

         if (destinationSlot >= 0) {
            for (int bundleSlot = 0; bundleSlot < 36; bundleSlot++) {
               BundleContentsComponent bundle = inventory.getStack(bundleSlot).get(DataComponentTypes.BUNDLE_CONTENTS);
               if (bundle != null) {
                  for (int itemIndex = 0; itemIndex < bundle.size(); itemIndex++) {
                     if (isDamagePotion(bundle.get(itemIndex))) {
                        int bundleMenuSlot = Class_78df06d8.方庰(bundleSlot);
                        int destinationMenuSlot = Class_78df06d8.方庰(destinationSlot);
                        int selectedItem = itemIndex;
                        Class_78df06d8.runImmediateInventoryAction(client, () -> {
                           player.playerScreenHandler.selectBundleStack(bundleMenuSlot, selectedItem);
                           player.networkHandler.sendPacket(new BundleItemSelectedC2SPacket(bundleMenuSlot, selectedItem));
                           Class_78df06d8.方庯(client, bundleMenuSlot, 1, SlotActionType.PICKUP);
                           Class_78df06d8.方庯(client, destinationMenuSlot, 0, SlotActionType.PICKUP);
                        });
                        return;
                     }
                  }
               }
            }
         }
      }
   }

   private static int choosePotionHotbarSlot(PlayerInventory inventory) {
      int selectedSlot = inventory.getSelectedSlot();

      for (int slot = 0; slot < 9; slot++) {
         if (slot != selectedSlot && inventory.getStack(slot).isEmpty()) {
            return slot;
         }
      }

      return selectedSlot != 8 ? 8 : 7;
   }

   public static boolean isDamagePotion(ItemStack stack) {
      if (!stack.isOf(Items.SPLASH_POTION) && !stack.isOf(Items.LINGERING_POTION)) {
         return false;
      }

      PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
      if (contents == null) {
         return false;
      }

      boolean damagePresent = false;

      for (StatusEffectInstance effect : contents.getEffects()) {
         if (!effect.getEffectType().equals(StatusEffects.INSTANT_DAMAGE)) {
            return false;
         }

         damagePresent = true;
      }

      return damagePresent;
   }

   private static double simulatePotion(ClientPlayerEntity player, boolean throwUp) {
      Vec3d playerVelocity = player.getVelocity();
      Vec3d potionPosition = new Vec3d(player.getX(), player.getEyeY() - 0.1, player.getZ());
      Vec3d potionVelocity = new Vec3d(playerVelocity.x, (!throwUp ? -0.5 : 0.5) + (!player.isOnGround() ? playerVelocity.y : 0.0), playerVelocity.z);
      Vec3d playerPosition = player.getEntityPos();
      Vec3d nextPlayerVelocity = playerVelocity;
      boolean grounded = player.isOnGround();
      Box playerBox = player.getBoundingBox();
      boolean outsidePlayerBox = false;

      for (int tick = 0; tick < 100; tick++) {
         Vec3d nextPotionPosition = potionPosition.add(potionVelocity);
         if (!grounded) {
            Vec3d nextPlayerPosition = playerPosition.add(nextPlayerVelocity);
            BlockHitResult playerHit = player.getEntityWorld().raycast(new RaycastContext(playerPosition, nextPlayerPosition, ShapeType.COLLIDER, FluidHandling.NONE, player));
            if (playerHit.getType() != Type.BLOCK) {
               nextPlayerVelocity = new Vec3d(nextPlayerVelocity.x * 0.91, (nextPlayerVelocity.y - 0.08) * 0.98, nextPlayerVelocity.z * 0.91);
            } else {
               nextPlayerPosition = playerHit.getPos();
               grounded = true;
               nextPlayerVelocity = Vec3d.ZERO;
            }

            playerBox = playerBox.offset(nextPlayerPosition.subtract(playerPosition));
            playerPosition = nextPlayerPosition;
         }

         Box potionBox = new Box(nextPotionPosition.x - 0.125, nextPotionPosition.y, nextPotionPosition.z - 0.125, nextPotionPosition.x + 0.125, nextPotionPosition.y + 0.25, nextPotionPosition.z + 0.125);
         if (outsidePlayerBox && potionBox.intersects(playerBox)) {
            return 1.0;
         }

         if (!potionBox.intersects(playerBox)) {
            outsidePlayerBox = true;
         }

         BlockHitResult potionHit = player.getEntityWorld().raycast(new RaycastContext(potionPosition, nextPotionPosition, ShapeType.COLLIDER, FluidHandling.NONE, player));
         if (potionHit.getType() == Type.BLOCK) {
            return splashScore(potionHit.getPos(), playerBox);
         }

         potionPosition = nextPotionPosition;
         potionVelocity = new Vec3d(potionVelocity.x * 0.99, potionVelocity.y * 0.99 - 0.05, potionVelocity.z * 0.99);
      }

      return 0.0;
   }

   private static double splashScore(Vec3d impact, Box playerBox) {
      Box potionBox = new Box(impact.x - 0.125, impact.y, impact.z - 0.125, impact.x + 0.125, impact.y + 0.25, impact.z + 0.125);
      if (potionBox.expand(4.0, 2.0, 4.0).intersects(playerBox)) {
         double dx = Math.max(0, Math.max(potionBox.minX - playerBox.maxX, playerBox.minX - potionBox.maxX));
         double dy = Math.max(0, Math.max(potionBox.minY - playerBox.maxY, playerBox.minY - potionBox.maxY));
         double dz = Math.max(0, Math.max(potionBox.minZ - playerBox.maxZ, playerBox.minZ - potionBox.maxZ));
         double distanceSquared = dx * dx + dy * dy + dz * dz;
         return distanceSquared < 16.0 ? 1.0 - Math.sqrt(distanceSquared) / 4.0 : 0.0;
      } else {
         return 0.0;
      }
   }

   private void resetGlide() {
      this.airborneTicks = 0;
      this.velocityReceived = false;
      this.requestedGlide = false;
   }
}
