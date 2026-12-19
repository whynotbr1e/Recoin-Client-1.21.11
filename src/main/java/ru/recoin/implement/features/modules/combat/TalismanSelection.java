package ru.recoin.implement.features.modules.combat;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.common.util.item.VortexTalismanMatcher;
import java.util.Locale;

final class TalismanSelection {
    private TalismanSelection() {}

    static boolean matches(ItemStack stack, MultiSelectSetting selection) {
        if (stack == null || stack.isEmpty() || !stack.isOf(Items.TOTEM_OF_UNDYING) || selection.getSelected().isEmpty()) {
            return false;
        }
        String name = normalizeText(stack.getName().getString());
        String lore = getNormalizedLore(stack);
        if (selection.isSelected("Vihrya") && VortexTalismanMatcher.matches(stack)) return true;
        if (selection.isSelected("Mraka") && matchesMrakaTalisman(stack, name, lore)) {
            return true;
        }
        if (selection.isSelected("Tirana") && matchesTiranaTalisman(stack, name, lore)) {
            return true;
        }
        return selection.isSelected("Demona") && matchesDemonaTalisman(stack, name, lore);
    }

    private static boolean matchesMrakaTalisman(ItemStack stack, String name, String lore) {
        if (name.contains("мрак") || name.contains("mrak") || name.contains("gloom") || lore.contains("мрак сгущается рядом")) {
            return true;
        }
        return hasOffhandAttribute(stack, EntityAttributes.ARMOR, 1.5D, false)
                && hasOffhandAttribute(stack, EntityAttributes.MAX_HEALTH, 1.5D, false);
    }

    private static boolean matchesTiranaTalisman(ItemStack stack, String name, String lore) {
        if (name.contains("тиран") || name.contains("tiran") || name.contains("tyrant") || lore.contains("тиран подавляет слабых")) {
            return true;
        }
        return hasOffhandAttribute(stack, EntityAttributes.ATTACK_DAMAGE, 2.0D, false)
                && hasOffhandAttribute(stack, EntityAttributes.ARMOR, 2.0D, false)
                && hasOffhandAttribute(stack, EntityAttributes.MAX_HEALTH, -4.0D, false);
    }

    private static boolean matchesDemonaTalisman(ItemStack stack, String name, String lore) {
        if (name.contains("демон") || name.contains("demon") || lore.contains("печать разжигает ярость")) {
            return true;
        }
        return hasOffhandAttribute(stack, EntityAttributes.ATTACK_DAMAGE, 2.5D, false)
                && hasOffhandAttribute(stack, EntityAttributes.ATTACK_SPEED, 0.10D, true);
    }

    private static boolean hasOffhandAttribute(ItemStack stack, RegistryEntry<EntityAttribute> attribute, double expectedValue, boolean multiplied) {
        AttributeModifiersComponent modifiers = stack.getOrDefault(
                DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        for (AttributeModifiersComponent.Entry entry : modifiers.modifiers()) {
            if (!entry.slot().matches(EquipmentSlot.OFFHAND) || !entry.attribute().equals(attribute)) {
                continue;
            }
            EntityAttributeModifier.Operation op = entry.modifier().operation();
            boolean opMatches = multiplied
                    ? (op == EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE
                    || op == EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    : op == EntityAttributeModifier.Operation.ADD_VALUE;
            if (opMatches && Math.abs(entry.modifier().value() - expectedValue) < 0.005D) {
                return true;
            }
        }
        return false;
    }

    private static String getNormalizedLore(ItemStack stack) {
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore == null || lore.lines().isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (Text line : lore.lines()) {
            builder.append(' ').append(line.getString());
        }
        return normalizeText(builder.toString());
    }

    private static String normalizeText(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String stripped = Formatting.strip(raw);
        if (stripped == null) {
            return "";
        }
        return stripped.toLowerCase(Locale.ROOT)
                .replace('ё', 'е')
                .replace('\u00A0', ' ')
                .replace('\u202F', ' ')
                .replaceAll("\\s+", " ");
    }
}
