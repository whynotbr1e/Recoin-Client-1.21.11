package ru.recoin.implement.features.modules.combat;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Hand;
import net.minecraft.client.util.InputUtil;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.keyboard.KeyEvent;

public class SpearBoost extends Module {
    private transient ClientPlayerEntity owner;
    private transient ItemStack spear;
    private transient ItemStack bufferStack;
    private transient int originalSlot = -1;
    private transient int fastSlot = -1;
    private transient int spearIndex = -1;
    private transient int startedAt;
    private transient boolean repeatRequested;
    private transient boolean swapping;
    private transient boolean inventorySwapped;
    private transient int generation;

    public SpearBoost() {
        super("SpearBoost", "Spear Boost", ModuleCategory.COMBAT);
    }

    public static SpearBoost getInstance() {
        return Instance.get(SpearBoost.class);
    }

    public boolean handleAttackClick() {
        if (!isState() || mc.player == null || mc.world == null || mc.interactionManager == null
                || mc.currentScreen != null || mc.player.isSpectator() || mc.player.isRiding()
                || mc.player.isUsingItem()) return false;
        if (owner != null) {
            if (mc.player == owner && mc.player.getInventory().getSelectedSlot() == fastSlot) {
                repeatRequested = true;
                return true;
            }
            restore();
        }
        if (PlayerInventoryComponent.isInventoryActionBusy()
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler) return false;
        int source = findSpear();
        if (source < 0) return false;
        ItemStack held = mc.player.getInventory().getStack(source);
        int candidate = fastestSlot(held, source);
        if (candidate < 0) return false;
        owner = mc.player;
        spear = held.copy();
        originalSlot = mc.player.getInventory().getSelectedSlot();
        fastSlot = candidate;
        spearIndex = source;
        bufferStack = mc.player.getInventory().getStack(fastSlot).copy();
        startedAt = mc.player.age;
        repeatRequested = false;
        select(fastSlot);
        return true;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (owner == null) return;
        if (mc.player != owner || mc.world == null || mc.interactionManager == null) {
            clear();
            return;
        }
        if (!mc.options.attackKey.isPressed()) repeatRequested = false;
        if (mc.currentScreen != null || mc.player.isUsingItem() || mc.player.getInventory().getSelectedSlot() != fastSlot) {
            restore();
            return;
        }
        if (swapping || PlayerInventoryComponent.isInventoryActionBusy()) return;
        if (!mc.player.getInventory().getStack(spearIndex).isOf(spear.getItem())
                || !ItemStack.areItemsAndComponentsEqual(bufferStack, mc.player.getInventory().getStack(fastSlot))) {
            restore();
            return;
        }
        if (mc.player.age - startedAt < 1) return;
        if (mc.player.age - startedAt > 40) {
            restore();
            return;
        }
        if (mc.player.isBelowMinimumAttackCharge(spear, 0)) return;
        if (spearIndex < 9) {
            select(spearIndex);
            jab();
            finishClick();
            return;
        }
        Slot source = inventorySlot(owner, spearIndex);
        if (source == null || !owner.currentScreenHandler.getCursorStack().isEmpty()) {
            restore();
            return;
        }
        swapping = true;
        int token = generation;
        ClientPlayerEntity player = owner;
        int sourceIndex = spearIndex, buffer = fastSlot, selected = originalSlot;
        ItemStack expectedSpear = spear, expectedBuffer = bufferStack;
        ScreenWalkInventorySync.swapSlot(source, fastSlot, false, () -> {
            if (token != generation || mc.player != owner) {
                restoreInventory(player, sourceIndex, buffer, selected, expectedSpear, expectedBuffer, null);
                return;
            }
            inventorySwapped = owner.getInventory().getStack(fastSlot).isOf(spear.getItem());
            if (inventorySwapped && isState() && mc.currentScreen == null
                    && owner.getInventory().getSelectedSlot() == fastSlot) jab();
            restoreInventory(player, sourceIndex, buffer, selected, expectedSpear, expectedBuffer, () -> {
                if (token != generation || mc.player != owner) return;
                inventorySwapped = false;
                swapping = false;
                finishClick();
            });
        });
    }

    private void jab() {
        try {
            var piercing = mc.player.getMainHandStack().get(DataComponentTypes.PIERCING_WEAPON);
            if (piercing != null) {
                mc.interactionManager.attackWithPiercingWeapon(piercing);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        } finally {
            if (spearIndex < 9) select(fastSlot);
        }
    }

    private void finishClick() {
        if (repeatRequested && isState() && mc.options.attackKey.isPressed()) {
            repeatRequested = false;
            select(fastSlot);
            startedAt = mc.player.age;
        } else {
            select(originalSlot);
            clear();
        }
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (event.action() != 0 || owner == null) return;
        InputUtil.Key key = InputUtil.fromTranslationKey(mc.options.attackKey.getBoundKeyTranslationKey());
        if (event.type() == key.getCategory() && event.key() == key.getCode()) repeatRequested = false;
    }

    private int findSpear() {
        int selected = mc.player.getInventory().getSelectedSlot();
        if (mc.player.getMainHandStack().contains(DataComponentTypes.PIERCING_WEAPON)) return selected;
        int fallback = -1;
        for (int index = 0; index < 36; index++) {
            ItemStack stack = mc.player.getInventory().getStack(index);
            if (!stack.contains(DataComponentTypes.PIERCING_WEAPON)) continue;
            if (hasLunge(stack)) return index;
            if (fallback < 0) fallback = index;
        }
        return fallback;
    }

    private int fastestSlot(ItemStack held, int source) {
        double base = mc.player.getAttributeBaseValue(EntityAttributes.ATTACK_SPEED);
        double best = attackSpeed(held, base);
        int result = -1;
        for (int slot = 0; slot < 9; slot++) {
            if (slot == source) continue;
            ItemStack stack = mc.player.getInventory().getStack(slot);
            double speed = attackSpeed(stack, base);
            if (speed > best) {
                best = speed;
                result = slot;
            }
        }
        return result;
    }

    private double attackSpeed(ItemStack stack, double base) {
        return stack.getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT)
                .applyOperations(EntityAttributes.ATTACK_SPEED, base, EquipmentSlot.MAINHAND);
    }

    private boolean hasLunge(ItemStack stack) {
        if (!stack.contains(DataComponentTypes.PIERCING_WEAPON)) return false;
        var lunge = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT)
                .getEntry(Enchantments.LUNGE.getValue()).orElse(null);
        return lunge != null && EnchantmentHelper.getLevel(lunge, stack) > 0;
    }

    private void select(int slot) {
        mc.player.getInventory().setSelectedSlot(slot);
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
    }

    private void restore() {
        ClientPlayerEntity player = owner;
        int buffer = fastSlot, source = spearIndex, selected = originalSlot;
        ItemStack expectedSpear = spear, expectedBuffer = bufferStack;
        if (mc.player == player && inventorySwapped) {
            restoreInventory(player, source, buffer, selected, expectedSpear, expectedBuffer, null);
        } else if (mc.player == owner && originalSlot >= 0 && mc.player.getInventory().getSelectedSlot() == fastSlot) {
            select(originalSlot);
        }
        clear();
    }

    private void restoreInventory(ClientPlayerEntity player, int source, int buffer, int selected,
                                  ItemStack expectedSpear, ItemStack expectedBuffer, Runnable completion) {
        ScreenWalkInventorySync.whenIdle(() -> {
            if (mc.player != player || source < 9 || !player.currentScreenHandler.getCursorStack().isEmpty()) return;
            ItemStack current = player.getInventory().getStack(buffer);
            if (!current.isEmpty() && !current.isOf(expectedSpear.getItem())
                    || !ItemStack.areItemsAndComponentsEqual(player.getInventory().getStack(source), expectedBuffer)) {
                if (completion != null) completion.run();
                return;
            }
            ScreenWalkInventorySync.swapSlot(inventorySlot(player, source), buffer, false, () -> {
                if (mc.player != player) return;
                if (completion != null) completion.run();
                else if (player.getInventory().getSelectedSlot() == buffer) select(selected);
            });
        });
    }

    private Slot inventorySlot(ClientPlayerEntity player, int index) {
        return player.currentScreenHandler.slots.stream()
                .filter(slot -> slot.inventory == player.getInventory() && slot.getIndex() == index)
                .findFirst().orElse(null);
    }

    private void clear() {
        owner = null;
        spear = null;
        bufferStack = null;
        originalSlot = fastSlot = spearIndex = -1;
        repeatRequested = false;
        swapping = inventorySwapped = false;
        generation++;
    }

    @Override
    public void deactivate() {
        restore();
        super.deactivate();
    }
}
