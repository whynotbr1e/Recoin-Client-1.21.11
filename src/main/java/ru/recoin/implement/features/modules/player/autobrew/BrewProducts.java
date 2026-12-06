package ru.recoin.implement.features.modules.player.autobrew;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Locale;
import java.util.regex.Pattern;

final class BrewProducts {
    private static final Pattern LEVEL_FIFTEEN = Pattern.compile(
            "(?:уров(?:ень|ня|ней)|ур\\.?|лвл\\.?|level|lvl)\\s*[:\\[(-]*\\s*15(?!\\d)"
                    + "|(?<!\\d)15\\s*(?:уров(?:ень|ня|ней)|ур\\b|лвл\\b|level\\b|lvl\\b)");
    private static final Pattern NAMED_XP_FIFTEEN = Pattern.compile("(?:опыт|experience).*?(?:[\\[(]\\s*15\\s*[)\\]]|\\b15$)");

    private BrewProducts() {
    }

    static boolean singleEffect(ItemStack stack, RegistryEntry<StatusEffect> effect, int level) {
        PotionContentsComponent contents = stack.isOf(Items.POTION) ? stack.get(DataComponentTypes.POTION_CONTENTS) : null;
        if (contents == null) return false;
        var effects = contents.getEffects().iterator();
        return effects.hasNext() && matches(effects.next(), effect, level) && !effects.hasNext();
    }

    static boolean combined(ItemStack stack) {
        PotionContentsComponent contents = stack.isOf(Items.POTION) ? stack.get(DataComponentTypes.POTION_CONTENTS) : null;
        if (contents == null) return false;
        boolean strength = false;
        boolean speed = false;
        for (StatusEffectInstance effect : contents.getEffects()) {
            if (!strength && matches(effect, StatusEffects.STRENGTH, 3)) strength = true;
            else if (!speed && matches(effect, StatusEffects.SPEED, 3)) speed = true;
            else return false;
        }
        return strength && speed;
    }

    private static boolean matches(StatusEffectInstance effect, RegistryEntry<StatusEffect> type, int level) {
        return effect.getEffectType().equals(type) && effect.getAmplifier() == level - 1;
    }

    static boolean xpBottle(ItemStack stack) {
        if (!stack.isOf(Items.EXPERIENCE_BOTTLE)) return false;
        String name = normalize(stack.getName().getString());
        if (LEVEL_FIFTEEN.matcher(name).find() || NAMED_XP_FIFTEEN.matcher(name).find()) return true;
        var lore = stack.get(DataComponentTypes.LORE);
        if (lore == null) return false;
        for (Text line : lore.lines()) {
            if (LEVEL_FIFTEEN.matcher(normalize(line.getString())).find()) return true;
        }
        return false;
    }

    static String normalize(String text) {
        return Formatting.strip(text).toLowerCase(Locale.ROOT).replace('ё', 'е').trim();
    }
}
