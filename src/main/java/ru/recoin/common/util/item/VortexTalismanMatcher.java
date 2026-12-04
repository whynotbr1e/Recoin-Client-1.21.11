package ru.recoin.common.util.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Formatting;

import java.util.Locale;

public final class VortexTalismanMatcher {
    private VortexTalismanMatcher() {
    }

    public static boolean matches(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.isOf(Items.TOTEM_OF_UNDYING)) return false;
        String name = Formatting.strip(stack.getName().getString()).toLowerCase(Locale.ROOT)
                .replace('ё', 'е').replace('\u00A0', ' ').replace('\u202F', ' ').replaceAll("\\s+", " ");
        if (name.contains("талисман вихря") || name.contains("vortex talisman")) return true;

        boolean health = false;
        boolean speed = false;
        boolean attackSpeed = false;
        AttributeModifiersComponent modifiers = stack.getOrDefault(
                DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        for (AttributeModifiersComponent.Entry entry : modifiers.modifiers()) {
            if (!entry.slot().matches(EquipmentSlot.OFFHAND)) continue;
            EntityAttributeModifier.Operation operation = entry.modifier().operation();
            double value = entry.modifier().value();
            if (entry.attribute().equals(EntityAttributes.MAX_HEALTH)
                    && operation == EntityAttributeModifier.Operation.ADD_VALUE && Math.abs(value - 2.0D) < 0.001D) {
                health = true;
            }
            if ((operation == EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE
                    || operation == EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    && Math.abs(value - 0.15D) < 0.001D) {
                if (entry.attribute().equals(EntityAttributes.MOVEMENT_SPEED)) speed = true;
                if (entry.attribute().equals(EntityAttributes.ATTACK_SPEED)) attackSpeed = true;
            }
        }
        return health && speed && attackSpeed;
    }
}
