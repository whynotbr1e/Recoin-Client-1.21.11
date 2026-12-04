package ru.recoin.implement.features.modules.combat.killaura.attack;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.implement.features.modules.combat.Aura;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

final class DamageAccessorySwap implements QuickImports {
    private static final Pattern ACCESSORY_NAME = Pattern.compile("(?U)\\b(?:сфера|талисман|шар|sphere|talisman|orb)\\b");
    private static final Pattern LORE_DAMAGE = Pattern.compile(
            "^([+\\-−]?)\\s*([0-9]+(?:[.,][0-9]+)?)\\s*(%)?\\s*(?:урон(?: при атаке| атаки)?|attack damage)$");

    private Swap active;
    private boolean restoring;

    void prepare(Aura aura, LivingEntity target) {
        if (active != null || aura == null || !aura.getMaxDamage().isValue() || aura.getTarget() != target
                || mc.player == null || mc.world == null || mc.interactionManager == null || mc.currentScreen != null
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler || mc.player.isSpectator()
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty() || mc.player.isUsingItem()) return;

        ClientPlayerEntity player = mc.player;
        Slot source = select(player);
        if (source == null) return;
        ItemStack accessory = source.getStack().copy();
        ItemStack previous = player.getOffHandStack().copy();
        PlayerInventoryUtil.clickSlot(source.id, PlayerInventory.OFF_HAND_SLOT, SlotActionType.SWAP, false);
        if (!ItemStack.areEqual(source.getStack(), previous) || !ItemStack.areEqual(player.getOffHandStack(), accessory)) return;

        long now = System.nanoTime();
        long tickMillis = Math.clamp(Math.round(mc.world.getTickManager().getMillisPerTick()), 50, 500);
        long readyAt = now + TimeUnit.MILLISECONDS.toNanos(tickMillis + 10);
        active = new Swap(aura, target, player, mc.world, source, previous, accessory, readyAt,
                readyAt + TimeUnit.MILLISECONDS.toNanos(2 * tickMillis));
    }

    boolean isWaiting(Aura aura, LivingEntity target) {
        return matches(aura, target) && System.nanoTime() < active.readyAt();
    }

    boolean matches(Aura aura, LivingEntity target) {
        return active != null && !restoring && active.aura() == aura && active.target() == target;
    }

    void tick() {
        if (active == null) return;
        if (restoring || !active.aura().isState() || !active.aura().getMaxDamage().isValue()
                || mc.player != active.player() || mc.world != active.world() || active.aura().getTarget() != active.target()
                || !ItemStack.areEqual(active.player().getOffHandStack(), active.accessory())
                || !active.target().isAlive() || mc.currentScreen != null || System.nanoTime() >= active.expiresAt()) {
            restore();
        }
    }

    void restore() {
        Swap swap = active;
        if (swap == null) return;
        ClientPlayerEntity player = mc.player;
        if (player != swap.player() || !ItemStack.areEqual(player.getOffHandStack(), swap.accessory())) {
            active = null;
            restoring = false;
            return;
        }
        restoring = true;
        if (mc.interactionManager == null || !player.currentScreenHandler.getCursorStack().isEmpty()) return;
        Slot source = PlayerInventoryUtil.resolveSlot(swap.source());
        if (source == null) return;
        if (ItemStack.areEqual(source.getStack(), swap.previous())) {
            PlayerInventoryUtil.clickSlot(source.id, PlayerInventory.OFF_HAND_SLOT, SlotActionType.SWAP, false);
            if (ItemStack.areEqual(player.getOffHandStack(), swap.accessory())) return;
        }
        active = null;
        restoring = false;
    }

    static Slot select(ClientPlayerEntity player) {
        var attribute = player.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        Map<Identifier, EntityAttributeModifier> equipment = new HashMap<>();
        if (attribute != null) {
            for (EntityAttributeModifier modifier : attribute.getModifiers()) equipment.put(modifier.id(), modifier);
        }
        ItemStack current = player.getOffHandStack();
        current.applyAttributeModifiers(EquipmentSlot.OFFHAND, (type, modifier) -> {
            if (type.equals(EntityAttributes.ATTACK_DAMAGE)) equipment.remove(modifier.id());
        });
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (slot == EquipmentSlot.OFFHAND) continue;
            player.getEquippedStack(slot).applyAttributeModifiers(slot, (type, modifier) -> {
                if (type.equals(EntityAttributes.ATTACK_DAMAGE)) equipment.put(modifier.id(), modifier);
            });
        }

        double base = player.getAttributeBaseValue(EntityAttributes.ATTACK_DAMAGE);
        Map<Identifier, EntityAttributeModifier> modifiers = new HashMap<>();
        Map<Identifier, EntityAttributeModifier> accessory = new HashMap<>();
        double bestDamage = damage(current, base, equipment, modifiers, accessory, isDamageAccessory(current));
        Slot best = null;
        PlayerInventory inventory = player.getInventory();
        for (Slot slot : player.playerScreenHandler.slots) {
            int index = slot.getIndex();
            if (slot.inventory != inventory || index < 0 || index >= PlayerInventory.MAIN_SIZE
                    || index == inventory.getSelectedSlot() || !slot.canTakeItems(player) || !slot.canInsert(current)) continue;
            ItemStack stack = slot.getStack();
            if (!isDamageAccessory(stack)) continue;
            double damage = damage(stack, base, equipment, modifiers, accessory, true);
            if (damage > bestDamage) {
                bestDamage = damage;
                best = slot;
            }
        }
        return best;
    }

    private static boolean isDamageAccessory(ItemStack stack) {
        if (stack.isEmpty() || stack.shouldBreak()) return false;
        if (ACCESSORY_NAME.matcher(normalize(stack.getName().getString())).find()) return true;
        var component = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (component == null) return false;
        var data = component.copyNbt();
        String id = data.getString("don-item").orElse("").toLowerCase(Locale.ROOT);
        return id.startsWith("sphere-") || id.startsWith("talisman-") || id.startsWith("orb-")
                || !id.isEmpty() && data.getInt("tslevel").orElse(0) > 0;
    }

    private static double damage(ItemStack stack, double base, Map<Identifier, EntityAttributeModifier> equipment,
                                 Map<Identifier, EntityAttributeModifier> modifiers,
                                 Map<Identifier, EntityAttributeModifier> accessory, boolean allowLore) {
        modifiers.clear();
        modifiers.putAll(equipment);
        accessory.clear();
        stack.applyAttributeModifiers(EquipmentSlot.OFFHAND, (type, modifier) -> {
            if (type.equals(EntityAttributes.ATTACK_DAMAGE)) accessory.put(modifier.id(), modifier);
        });
        modifiers.putAll(accessory);

        double flat = 0.0D, scale = 1.0D, multiplier = 1.0D;
        for (EntityAttributeModifier modifier : modifiers.values()) {
            switch (modifier.operation()) {
                case ADD_VALUE -> flat += modifier.value();
                case ADD_MULTIPLIED_BASE -> scale += modifier.value();
                case ADD_MULTIPLIED_TOTAL -> multiplier *= 1.0D + modifier.value();
            }
        }
        if (accessory.isEmpty() && allowLore) {
            var lore = stack.get(DataComponentTypes.LORE);
            if (lore != null) {
                boolean offhand = true;
                for (var text : lore.lines()) {
                    String line = normalize(text.getString());
                    if (line.startsWith("когда ") || line.startsWith("when in ")) {
                        offhand = line.contains("второй руке") || line.contains("второстепенной руке")
                                || line.contains("любой руке") || line.contains("off hand") || line.contains("offhand")
                                || line.contains("either hand");
                    } else if (offhand) {
                        var match = LORE_DAMAGE.matcher(line);
                        if (!match.matches()) continue;
                        double value = Double.parseDouble(match.group(2).replace(',', '.'));
                        if (match.group(1).equals("-") || match.group(1).equals("−")) value = -value;
                        if (match.group(3) == null) flat += value;
                        else scale += value / 100.0D;
                    }
                }
            }
        }
        return EntityAttributes.ATTACK_DAMAGE.value().clamp((base + flat) * scale * multiplier);
    }

    private static String normalize(String text) {
        return Formatting.strip(text).toLowerCase(Locale.ROOT).replace('ё', 'е').replace('\u00A0', ' ').replace('\u202F', ' ').trim();
    }

    private record Swap(Aura aura, LivingEntity target, ClientPlayerEntity player, ClientWorld world, Slot source,
                        ItemStack previous, ItemStack accessory, long readyAt, long expiresAt) {}
}
