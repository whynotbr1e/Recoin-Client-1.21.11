package ru.recoin.implement.features.modules.player;

import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BundleItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.BundleItemSelectedC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.ItemPickupAnimationS2CPacket;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.InstantSmoothMode;

import java.util.HashSet;
import java.util.Set;

public final class KTLeave extends Module {
    private enum Stage { UNEQUIP, OPEN, WAIT_OPEN, ARMOR, SAVE }

    private final SelectSetting server = new SelectSetting("Сервер", "Сервер для выхода из КТ")
            .value("FunTime").selected("FunTime");
    private final SelectSetting method = new SelectSetting("Способ", "Предмет для выхода из КТ")
            .value("Лук", "Моментальный урон").selected("Лук");
    private final RotationConfig rotationConfig = new RotationConfig(new InstantSmoothMode(), true, true);
    private final Set<Integer> openedShulkers = new HashSet<>();
    private Stage stage = Stage.SAVE;
    private int stageTicks;
    private int inventoryOpenedAt;
    private int originalSlot = -1;
    private int throwCooldown;
    private int respawnTicks;
    private int airborneTicks;
    private volatile boolean receivedVelocity;
    private boolean glidingRequested;
    private volatile boolean died;
    private boolean returning;
    private volatile int pickups;
    private volatile long lastPickup;
    private long lastHub;
    private Float throwPitch;
    private ClientPlayNetworkHandler connection;

    public KTLeave() {
        super("KTLeave", "KT Leave", ModuleCategory.PLAYER);
        setup(server, method);
    }

    public static KTLeave getInstance() {
        return Instance.get(KTLeave.class);
    }

    @Override
    public void activate() {
        connection = mc.getNetworkHandler();
        openedShulkers.clear();
        originalSlot = -1;
        throwCooldown = respawnTicks = pickups = 0;
        lastPickup = lastHub = 0L;
        died = returning = false;
        throwPitch = null;
        resetFlight();
        changeStage(Stage.UNEQUIP);
    }

    @Override
    public void deactivate() {
        mc.options.jumpKey.setPressed(false);
        mc.options.useKey.setPressed(false);
        if (mc.player != null && mc.player.isUsingItem() && mc.interactionManager != null) {
            mc.interactionManager.stopUsingItem(mc.player);
        }
        if (mc.player != null && connection == mc.getNetworkHandler() && originalSlot >= 0) selectSlot(originalSlot);
        originalSlot = -1;
        throwPitch = null;
        connection = null;
        RotationController.INSTANCE.release(this);
        resetFlight();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || connection != mc.getNetworkHandler()) {
            setState(false);
            return;
        }
        if (inHub()) {
            setState(false);
            return;
        }
        if (!mc.player.isAlive() || mc.currentScreen instanceof DeathScreen) {
            died = true;
            throwPitch = null;
            if (respawnTicks++ % 20 == 0) mc.player.requestRespawn();
            return;
        }
        respawnTicks = 0;
        if (stage != Stage.SAVE) {
            if (PlayerInventoryComponent.isInventoryActionBusy()) return;
            stageTicks++;
            switch (stage) {
                case UNEQUIP -> unequip();
                case OPEN -> openShulker();
                case WAIT_OPEN -> waitForShulker();
                case ARMOR -> finishStoring();
            }
            return;
        }
        long now = System.currentTimeMillis();
        if (!returning && pickups > 0 && (nearbyDropsGone() || now - lastPickup > 1000L)) {
            returning = true;
            mc.options.jumpKey.setPressed(false);
            mc.options.useKey.setPressed(false);
            if (mc.player.isUsingItem()) mc.interactionManager.stopUsingItem(mc.player);
        }
        if (returning) {
            if (now - lastHub > 3000L) {
                lastHub = now;
                connection.sendChatCommand("hub");
            }
            return;
        }
        mc.options.jumpKey.setPressed(true);
        if (method.isSelected("Лук")) useBow();
        else usePotion();
        if (!isState()) return;
        if (!mc.player.isGliding() && !mc.player.isOnGround()) {
            airborneTicks++;
            if (receivedVelocity || airborneTicks >= 3) glidingRequested = true;
            if (glidingRequested) connection.sendPacket(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.START_FALL_FLYING));
        } else resetFlight();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isReceive() || mc.player == null) return;
        if (event.getPacket() instanceof EntityVelocityUpdateS2CPacket velocity && velocity.getEntityId() == mc.player.getId()) {
            receivedVelocity = true;
        } else if (event.getPacket() instanceof ItemPickupAnimationS2CPacket pickup && pickup.getCollectorEntityId() == mc.player.getId()) {
            recordPickup();
        } else if (event.getPacket() instanceof GameMessageS2CPacket chat) {
            String message = chat.content().getString();
            if (message.contains("Вы погибли") || message.contains("Вас убил")) died = true;
            if (message.contains("Вы подобрали")) recordPickup();
        }
    }

    private void recordPickup() {
        if (died) {
            pickups++;
            lastPickup = System.currentTimeMillis();
        }
    }

    private void changeStage(Stage next) {
        stage = next;
        stageTicks = 0;
    }

    private boolean playerInventoryOpen() {
        return mc.player.currentScreenHandler == mc.player.playerScreenHandler;
    }

    private void unequip() {
        if (!playerInventoryOpen()) {
            changeStage(Stage.OPEN);
            return;
        }
        ScreenHandler handler = mc.player.playerScreenHandler;
        if (!handler.getCursorStack().isEmpty()) return;
        if (handler.getSlot(45).hasStack()) {
            int empty = emptySlot();
            if (empty >= 0) inventoryAction(() -> {
                click(45, 0, SlotActionType.PICKUP);
                click(toSlotId(empty), 0, SlotActionType.PICKUP);
            });
            else fail("Освободите место для предмета из второй руки");
            return;
        }
        for (int slot = 5; slot <= 8; slot++) {
            if (handler.getSlot(slot).hasStack()) {
                if (emptySlot() < 0) {
                    fail("Освободите место для брони перед запуском");
                    return;
                }
                int armorSlot = slot;
                inventoryAction(() -> click(armorSlot, 0, SlotActionType.QUICK_MOVE));
                return;
            }
        }
        changeStage(Stage.OPEN);
    }

    private void openShulker() {
        if (!playerInventoryOpen()) {
            storeInShulker();
            return;
        }
        if (!mc.player.playerScreenHandler.getCursorStack().isEmpty()) return;
        if (!(mc.currentScreen instanceof InventoryScreen)) {
            mc.setScreen(new InventoryScreen(mc.player));
            inventoryOpenedAt = stageTicks;
            return;
        }
        if (stageTicks - inventoryOpenedAt < 2) return;
        int best = -1;
        long fewestItems = Long.MAX_VALUE;
        for (int index = 0; index < 36; index++) {
            ItemStack stack = mc.player.getInventory().getStack(index);
            if (!isShulker(stack) || openedShulkers.contains(index)) continue;
            var contents = stack.get(DataComponentTypes.CONTAINER);
            long items = contents == null ? 0 : contents.streamNonEmpty().count();
            if (items < fewestItems) {
                best = index;
                fewestItems = items;
            }
        }
        if (best >= 0 && openedShulkers.size() < 3) {
            openedShulkers.add(best);
            int slot = best;
            inventoryAction(() -> click(toSlotId(slot), 1, SlotActionType.PICKUP));
            changeStage(Stage.WAIT_OPEN);
        } else {
            mc.setScreen(null);
            changeStage(Stage.ARMOR);
        }
    }

    private void waitForShulker() {
        if (!playerInventoryOpen()) storeInShulker();
        else if (stageTicks >= 40) {
            mc.player.closeHandledScreen();
            fail("Не удалось открыть шалкер на сервере");
        }
    }

    private void storeInShulker() {
        ScreenHandler handler = mc.player.currentScreenHandler;
        int storageSlots = handler.slots.size() - 36;
        if (storageSlots <= 0 || !handler.getCursorStack().isEmpty()) return;
        for (int index = storageSlots; index < handler.slots.size(); index++) {
            var slot = handler.getSlot(index);
            if (slot.inventory == mc.player.getInventory() && slot.hasStack() && !keep(slot.getStack())
                    && accepts(handler, storageSlots, slot.getStack())) {
                mc.interactionManager.clickSlot(handler.syncId, index, 0, SlotActionType.QUICK_MOVE, mc.player);
                return;
            }
        }
        boolean remaining = handler.slots.stream().anyMatch(slot -> slot.inventory == mc.player.getInventory()
                && slot.hasStack() && !keep(slot.getStack()));
        mc.player.closeHandledScreen();
        changeStage(remaining && openedShulkers.size() < 3 ? Stage.OPEN : Stage.ARMOR);
    }

    private void finishStoring() {
        if (!playerInventoryOpen()) mc.player.closeHandledScreen();
        if (mc.currentScreen instanceof InventoryScreen) mc.setScreen(null);
        if (!mc.player.playerScreenHandler.getCursorStack().isEmpty()) return;
        for (int slot = 5; slot <= 8; slot++) {
            if (mc.player.playerScreenHandler.getSlot(slot).hasStack()) {
                fail("Не удалось снять броню");
                return;
            }
        }
        changeStage(Stage.SAVE);
    }

    private boolean keep(ItemStack stack) {
        return isShulker(stack) || isDamagePotion(stack) || stack.contains(DataComponentTypes.BUNDLE_CONTENTS)
                || method.isSelected("Лук") && (stack.isOf(Items.BOW) || isArrow(stack));
    }

    private static boolean accepts(ScreenHandler handler, int storageSlots, ItemStack stack) {
        for (int index = 0; index < storageSlots; index++) {
            var slot = handler.getSlot(index);
            if (!slot.canInsert(stack)) continue;
            ItemStack existing = slot.getStack();
            if (existing.isEmpty() || ItemStack.areItemsAndComponentsEqual(existing, stack)
                    && existing.getCount() < slot.getMaxItemCount(stack)) return true;
        }
        return false;
    }

    private void useBow() {
        int bow = hotbarItem(Items.BOW);
        boolean arrows = false;
        for (int index = 0; index < mc.player.getInventory().size(); index++) arrows |= isArrow(mc.player.getInventory().getStack(index));
        if (bow < 0 || !arrows) {
            fail("Для способа «Лук» нужны лук на панели и стрелы");
            return;
        }
        rememberSlot();
        selectSlot(bow);
        aim(-90.0F);
        mc.options.useKey.setPressed(true);
        if (!mc.player.isUsingItem()) mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        else if (mc.player.getItemUseTime() >= 4) {
            mc.options.useKey.setPressed(false);
            mc.interactionManager.stopUsingItem(mc.player);
        }
    }

    private void usePotion() {
        if (throwCooldown > 0) {
            throwCooldown--;
            return;
        }
        if (!playerInventoryOpen() || PlayerInventoryComponent.isInventoryActionBusy()) return;
        for (int slot = 0; slot < 9; slot++) {
            if (isDamagePotion(mc.player.getInventory().getStack(slot))) {
                if (throwPitch == null) throwPitch = potionHitScore(true) > potionHitScore(false) ? -90.0F : 90.0F;
                aim(throwPitch);
                return;
            }
        }
        int destination = emptyHotbarSlot();
        for (int index = 9; index < 36; index++) {
            if (isDamagePotion(mc.player.getInventory().getStack(index))) {
                int slot = index;
                inventoryAction(() -> click(slot, destination, SlotActionType.SWAP));
                return;
            }
        }
        extractPotionFromBundle();
    }

    @EventHandler
    public void onPostMotion(PostMotionEvent event) {
        if (throwPitch == null || !method.isSelected("Моментальный урон") || mc.player == null
                || !mc.player.isAlive() || returning || stage != Stage.SAVE || mc.interactionManager == null
                || !playerInventoryOpen() || PlayerInventoryComponent.isInventoryActionBusy()) return;
        Angle angle = RotationController.INSTANCE.getRotation();
        if (Math.abs(angle.getPitch() - throwPitch) > 1.0F) return;
        for (int index = 0; index < 9; index++) {
            if (!isDamagePotion(mc.player.getInventory().getStack(index))) continue;
            int selected = mc.player.getInventory().getSelectedSlot();
            rememberSlot();
            selectSlot(index);
            RotationController.setForcedInteractAngle(angle);
            try { mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND); }
            finally {
                RotationController.setForcedInteractAngle(null);
                selectSlot(selected);
            }
            throwCooldown = 12;
            throwPitch = null;
            return;
        }
    }

    private void extractPotionFromBundle() {
        int destination = emptySlot();
        if (destination < 0) return;
        for (int slot = 0; slot < 36; slot++) {
            var contents = mc.player.getInventory().getStack(slot).get(DataComponentTypes.BUNDLE_CONTENTS);
            if (contents == null) continue;
            for (int index = 0; index < contents.size(); index++) {
                if (!isDamagePotion(contents.get(index))) continue;
                int bundleSlot = slot;
                int itemIndex = index;
                inventoryAction(() -> {
                    BundleItem.setSelectedStackIndex(mc.player.getInventory().getStack(bundleSlot), itemIndex);
                    connection.sendPacket(new BundleItemSelectedC2SPacket(toSlotId(bundleSlot), itemIndex));
                    click(toSlotId(bundleSlot), 1, SlotActionType.PICKUP);
                    click(toSlotId(destination), 0, SlotActionType.PICKUP);
                });
                return;
            }
        }
        fail("Зелья моментального урона закончились");
    }

    private void aim(float pitch) {
        RotationController.INSTANCE.rotateTo(new Angle(mc.player.getYaw(), pitch), 2, rotationConfig,
                TaskPriority.CRUCIAL_FOR_PLAYER_LIFE, this);
    }

    private void rememberSlot() {
        if (originalSlot < 0) originalSlot = mc.player.getInventory().getSelectedSlot();
    }

    private void selectSlot(int slot) {
        if (mc.player.getInventory().getSelectedSlot() == slot) return;
        mc.player.getInventory().setSelectedSlot(slot);
        connection.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
    }

    private void inventoryAction(Runnable action) {
        if (PlayerInventoryComponent.isInventoryActionBusy()) return;
        var player = mc.player;
        var currentConnection = connection;
        PlayerInventoryComponent.addTask(() -> {
            if (isState() && mc.player == player && connection == currentConnection
                    && connection == mc.getNetworkHandler() && playerInventoryOpen()
                    && player.playerScreenHandler.getCursorStack().isEmpty()) action.run();
        });
    }

    private void click(int slot, int button, SlotActionType type) {
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot, button, type, mc.player);
    }

    private int hotbarItem(Item item) {
        for (int index = 0; index < 9; index++) if (mc.player.getInventory().getStack(index).isOf(item)) return index;
        return -1;
    }

    private int emptySlot() {
        for (int index = 0; index < 36; index++) if (mc.player.getInventory().getStack(index).isEmpty()) return index;
        return -1;
    }

    private int emptyHotbarSlot() {
        int selected = mc.player.getInventory().getSelectedSlot();
        for (int index = 0; index < 9; index++) if (index != selected && mc.player.getInventory().getStack(index).isEmpty()) return index;
        return selected != 8 ? 8 : 7;
    }

    private static int toSlotId(int inventoryIndex) {
        return inventoryIndex < 9 ? inventoryIndex + 36 : inventoryIndex;
    }

    private static boolean isShulker(ItemStack stack) {
        return stack.getItem() instanceof BlockItem block && block.getBlock() instanceof ShulkerBoxBlock;
    }

    private static boolean isArrow(ItemStack stack) {
        return stack.isOf(Items.ARROW) || stack.isOf(Items.SPECTRAL_ARROW) || stack.isOf(Items.TIPPED_ARROW);
    }

    private static boolean isDamagePotion(ItemStack stack) {
        if (!stack.isOf(Items.SPLASH_POTION) && !stack.isOf(Items.LINGERING_POTION)) return false;
        var contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return false;
        boolean found = false;
        for (var effect : contents.getEffects()) {
            if (!effect.getEffectType().equals(StatusEffects.INSTANT_DAMAGE)) return false;
            found = true;
        }
        return found;
    }

    private boolean inHub() {
        if (Math.abs(mc.player.getX()) > 3 || Math.abs(mc.player.getZ()) > 3 || Math.abs(mc.player.getY() - 70) > 3) return false;
        for (int index = 0; index < mc.player.getInventory().size(); index++) {
            var stack = mc.player.getInventory().getStack(index);
            if (stack.isOf(Items.COMPASS) && stack.getName().getString().contains("Выбор сервера")) return true;
        }
        return false;
    }

    private boolean nearbyDropsGone() {
        return mc.world.getEntitiesByClass(ItemEntity.class, mc.player.getBoundingBox().expand(8.0), Entity::isAlive).isEmpty();
    }

    private double potionHitScore(boolean up) {
        Vec3d velocity = mc.player.getVelocity();
        Vec3d projectile = new Vec3d(mc.player.getX(), mc.player.getEyeY() - 0.1, mc.player.getZ());
        Vec3d motion = new Vec3d(velocity.x, (up ? 0.5 : -0.5) + (mc.player.isOnGround() ? 0 : velocity.y), velocity.z);
        Vec3d position = mc.player.getEntityPos();
        Box playerBox = mc.player.getBoundingBox();
        boolean grounded = mc.player.isOnGround();
        boolean leftPlayer = false;
        for (int tick = 0; tick < 100; tick++) {
            Vec3d next = projectile.add(motion);
            if (!grounded) {
                Vec3d nextPlayer = position.add(velocity);
                var hit = mc.world.raycast(new RaycastContext(position, nextPlayer, RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, mc.player));
                if (hit.getType() == HitResult.Type.BLOCK) {
                    nextPlayer = hit.getPos();
                    grounded = true;
                    velocity = Vec3d.ZERO;
                } else velocity = new Vec3d(velocity.x * 0.91, (velocity.y - 0.08) * 0.98, velocity.z * 0.91);
                playerBox = playerBox.offset(nextPlayer.subtract(position));
                position = nextPlayer;
            }
            Box projectileBox = new Box(next.x - 0.125, next.y, next.z - 0.125, next.x + 0.125, next.y + 0.25, next.z + 0.125);
            if (leftPlayer && projectileBox.intersects(playerBox)) return 1.0;
            if (!projectileBox.intersects(playerBox)) leftPlayer = true;
            var impact = mc.world.raycast(new RaycastContext(projectile, next, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, mc.player));
            if (impact.getType() == HitResult.Type.BLOCK) {
                Vec3d hit = impact.getPos();
                double x = Math.max(0.0, Math.max(playerBox.minX - hit.x - 0.125, hit.x - 0.125 - playerBox.maxX));
                double y = Math.max(0.0, Math.max(playerBox.minY - hit.y - 0.25, hit.y - playerBox.maxY));
                double z = Math.max(0.0, Math.max(playerBox.minZ - hit.z - 0.125, hit.z - 0.125 - playerBox.maxZ));
                return Math.max(0.0, 1.0 - Math.sqrt(x * x + y * y + z * z) / 4.0);
            }
            projectile = next;
            motion = new Vec3d(motion.x * 0.99, motion.y * 0.99 - 0.05, motion.z * 0.99);
        }
        return 0.0;
    }

    private void resetFlight() {
        airborneTicks = 0;
        receivedVelocity = glidingRequested = false;
    }

    private void fail(String reason) {
        mc.player.sendMessage(Text.literal("[KTLeave] " + reason), false);
        setState(false);
    }
}
