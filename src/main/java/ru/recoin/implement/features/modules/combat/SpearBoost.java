package ru.recoin.implement.features.modules.combat;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.PiercingWeaponComponent;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.TickEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SpearBoost extends Module {
    static int LATCH_TICKS = 30;

    BooleanSetting autoJump = new BooleanSetting("Прыгать при использовании", "Прыгать во время рывка копьём").setValue(true);
    BooleanSetting rapid = new BooleanSetting("Быстрый", "Рывок без ожидания перезарядки").setValue(false);
    BindSetting boostKey = new BindSetting("Кнопка ускорения", "Удерживайте для рывков копьём");

    @NonFinal boolean jumpPending;
    @NonFinal boolean keyHeld;
    @NonFinal boolean latched;
    @NonFinal int latchTicks;
    @NonFinal boolean started;
    @NonFinal int phase;
    @NonFinal int originalSlot = -1;

    public SpearBoost() {
        super("SpearBoost", "Spear Boost", ModuleCategory.COMBAT);
        setup(autoJump, rapid, boostKey);
    }

    @Override
    public void activate() {
        reset();
        super.activate();
    }

    @Override
    public void deactivate() {
        reset();
        super.deactivate();
    }

    @EventHandler
    public void onKey(KeyEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (e.isKeyDown(boostKey.getKey())) {
            keyHeld = true;
            latched = true;
        } else if (e.isKeyReleased(boostKey.getKey())) {
            keyHeld = false;
        }
    }

    @EventHandler
    public void onInput(InputEvent e) {
        if (!jumpPending && !keyHeld) return;
        if (autoJump.isValue() && spearSlot() != -1) e.setJumping(true);
        jumpPending = false;
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        boolean active = keyHeld || latched || phase != 0;
        if (!active || !canLunge()) {
            restoreSlot();
            started = false;
            latched = false;
            phase = 0;
            latchTicks = 0;
            return;
        }

        if (latched && !keyHeld) {
            if (++latchTicks > LATCH_TICKS) latched = false;
        } else {
            latchTicks = 0;
        }

        if (!started) {
            if (spearReady()) {
                lunge();
                phase = 2 % period();
                return;
            }
            started = true;
        }

        if (phase == 0) {
            swapAway();
        } else if (phase == 1 && (rapid.isValue() || spearReady())) {
            lunge();
        }
        phase = (phase + 1) % period();
    }

    private int period() {
        return 2;
    }

    private boolean canLunge() {
        return spearSlot() != -1 && (mc.player.getHungerManager().canSprint() || mc.player.getAbilities().allowFlying);
    }

    private boolean spearReady() {
        int slot = spearSlot();
        return slot != -1 && !mc.player.isBelowMinimumAttackCharge(mc.player.getInventory().getStack(slot), 0);
    }

    private int spearSlot() {
        if (mc.player == null || mc.world == null) return -1;
        for (int slot = 0; slot < 9; slot++) {
            if (isLungeSpear(mc.player.getInventory().getStack(slot))) return slot;
        }
        return -1;
    }

    private boolean isLungeSpear(ItemStack stack) {
        if (!stack.contains(DataComponentTypes.PIERCING_WEAPON)) return false;
        var lunge = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getEntry(Enchantments.LUNGE.getValue()).orElse(null);
        return lunge != null && EnchantmentHelper.getLevel(lunge, stack) > 0;
    }

    private void lunge() {
        int slot = spearSlot();
        if (slot == -1) return;
        PiercingWeaponComponent weapon = mc.player.getInventory().getStack(slot).get(DataComponentTypes.PIERCING_WEAPON);
        if (weapon == null) return;
        if (autoJump.isValue()) jumpPending = true;
        select(slot);
        mc.interactionManager.attackWithPiercingWeapon(weapon);
        mc.player.swingHand(Hand.MAIN_HAND);
        started = true;
        latched = false;
        latchTicks = 0;
    }

    private void swapAway() {
        int spear = spearSlot();
        int current = mc.player.getInventory().getSelectedSlot();
        int best = -1;
        int bestDistance = Integer.MAX_VALUE;
        double bestDamage = -Double.MAX_VALUE;
        for (int slot = 0; slot < 9; slot++) {
            if (slot == spear) continue;
            int distance = Math.abs(slot - current);
            distance = Math.min(distance, 9 - distance);
            double damage = attackDamage(mc.player.getInventory().getStack(slot));
            if (distance < bestDistance || distance == bestDistance && damage > bestDamage) {
                best = slot;
                bestDistance = distance;
                bestDamage = damage;
            }
        }
        if (best != -1) select(best);
    }

    private double attackDamage(ItemStack stack) {
        double sum = 0.0D;
        for (AttributeModifiersComponent.Entry entry : stack.getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT).modifiers()) {
            if (entry.attribute().equals(EntityAttributes.ATTACK_DAMAGE) && entry.slot().matches(EquipmentSlot.MAINHAND)
                    && entry.modifier().operation() == EntityAttributeModifier.Operation.ADD_VALUE) {
                sum += entry.modifier().value();
            }
        }
        return sum;
    }

    private void select(int slot) {
        if (originalSlot == -1) originalSlot = mc.player.getInventory().getSelectedSlot();
        if (mc.player.getInventory().getSelectedSlot() == slot) return;
        mc.player.getInventory().setSelectedSlot(slot);
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
    }

    private void restoreSlot() {
        if (originalSlot == -1) return;
        int slot = originalSlot;
        originalSlot = -1;
        if (mc.player != null && mc.player.getInventory().getSelectedSlot() != slot) {
            mc.player.getInventory().setSelectedSlot(slot);
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        }
    }

    private void reset() {
        restoreSlot();
        jumpPending = false;
        keyHeld = false;
        latched = false;
        latchTicks = 0;
        started = false;
        phase = 0;
    }
}
