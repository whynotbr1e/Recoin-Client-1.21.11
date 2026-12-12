package ru.recoin.common.util.item;

import lombok.experimental.UtilityClass;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SplashPotionItem;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@UtilityClass
public class PotionTrackerUtil {
    private final Map<Integer, String> DONATION_BY_COLOR = new HashMap<>();

    public boolean matchesDonationPotion(String expectedName, ItemStack stack) {
        String display = stack.getName().getString().toLowerCase(Locale.ROOT);
        String expected = expectedName.toLowerCase(Locale.ROOT);
        String keyword = expected
                .replace("\u0437\u0435\u043b\u044c\u0435 ", "")
                .replace("\u0441\u0432\u044f\u0442\u0430\u044f ", "")
                .replace("\u0445\u043b\u043e\u043f\u0443\u0448\u043a\u0430", "\u0445\u043b\u043e\u043f\u0443\u0448")
                .replace("\u0441\u043d\u043e\u0442\u0432\u043e\u0440\u043d\u043e\u0435", "\u0441\u043d\u043e\u0442\u0432\u043e\u0440")
                .replace("\u0430\u0441\u0441\u0430\u0441\u0438\u043d\u0430", "\u0430\u0441\u0441\u0430\u0441\u0438\u043d");
        if (display.contains(keyword)) return true;

        String resolved = resolveDonationPotionNameStrict(stack);
        if (expectedName.equals(resolved)) return true;
        if (resolved == null) return false;
        try {
            String repaired = new String(resolved.getBytes("windows-1251"), StandardCharsets.UTF_8);
            return expectedName.equals(repaired);
        } catch (java.io.UnsupportedEncodingException ignored) {
            return false;
        }
    }

    public boolean isSplashLikePotion(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getItem() instanceof SplashPotionItem) return true;

        if (resolveDonationPotionNameByDisplay(stack.getName().getString()) != null) return true;
        List<StatusEffectInstance> effects = rawPotionEffects(stack);
        return (matches(effects, StatusEffects.SLOWNESS, 9, 200) && matches(effects, StatusEffects.SPEED, 4, 400))
                || (matches(effects, StatusEffects.REGENERATION, 1, 900) && matches(effects, StatusEffects.INVISIBILITY, 1, 12000))
                || (matches(effects, StatusEffects.STRENGTH, 4, 600) && matches(effects, StatusEffects.SLOWNESS, 3, 600))
                || (matches(effects, StatusEffects.RESISTANCE, 0, 12000) && matches(effects, StatusEffects.HEALTH_BOOST, 2, 1200))
                || (matches(effects, StatusEffects.STRENGTH, 3, 1200) && matches(effects, StatusEffects.SPEED, 2, 6000))
                || (matches(effects, StatusEffects.POISON, 1, 2000) && matches(effects, StatusEffects.WITHER, 1, 1200))
                || (matches(effects, StatusEffects.WEAKNESS, 1, 1800) && matches(effects, StatusEffects.WITHER, 2, 1800));
    }

    public String getPotionDisplayName(ItemStack stack) {
        String donationName = resolveDonationPotionName(stack);
        return donationName != null ? donationName : stack.getName().getString();
    }

    public List<StatusEffectInstance> getPotionEffects(ItemStack stack) {
        String donationName = resolveDonationPotionName(stack);
        if (donationName != null) return donationEffects(donationName);
        return rawPotionEffects(stack);
    }

    public String resolveDonationPotionName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        String byName = resolveDonationPotionNameByDisplay(stack.getName().getString());
        if (byName != null) {
            rememberDonationColor(stack, byName);
            return byName;
        }

        String byColor = resolveDonationPotionNameByColor(stack);
        if (byColor != null) return byColor;

        return resolveDonationPotionNameByEffects(rawPotionEffects(stack));
    }

    public String resolveDonationPotionNameStrict(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        String byName = resolveDonationPotionNameByDisplay(stack.getName().getString());
        if (byName != null) return byName;
        return resolveDonationPotionNameByEffects(rawPotionEffects(stack));
    }

    private String resolveDonationPotionNameByEffects(List<StatusEffectInstance> effects) {
        if (matches(effects, StatusEffects.SLOWNESS, 9, 200)
                && matches(effects, StatusEffects.SPEED, 4, 400)) return "Хлопушка";
        if (matches(effects, StatusEffects.REGENERATION, 1, 900)
                && matches(effects, StatusEffects.INVISIBILITY, 1, 12000)) return "Святая вода";
        if (matches(effects, StatusEffects.STRENGTH, 4, 600)
                && matches(effects, StatusEffects.SLOWNESS, 3, 600)) return "Зелье Гнева";
        if (matches(effects, StatusEffects.RESISTANCE, 0, 12000)
                && matches(effects, StatusEffects.HEALTH_BOOST, 2, 1800)) return "Зелье Палладина";
        if (matches(effects, StatusEffects.STRENGTH, 3, 1200)
                && matches(effects, StatusEffects.SPEED, 2, 6000)) return "Зелье Ассасина";
        if (matches(effects, StatusEffects.POISON, 1, 2000)
                && matches(effects, StatusEffects.WITHER, 1, 1200)) return "Зелье Радиации";
        if (matches(effects, StatusEffects.WEAKNESS, 1, 1800)
                && matches(effects, StatusEffects.WITHER, 2, 1800)) return "Снотворное";
        return null;
    }

    public void observeDonationColor(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        String name = resolveDonationPotionNameByDisplay(stack.getName().getString());
        if (name != null) rememberDonationColor(stack, name);
    }

    private void rememberDonationColor(ItemStack stack, String name) {
        Integer color = potionColor(stack);
        if (color != null) DONATION_BY_COLOR.put(color & 0xFFFFFF, name);
    }

    private String resolveDonationPotionNameByColor(ItemStack stack) {
        Integer color = potionColor(stack);
        if (color == null || DONATION_BY_COLOR.isEmpty()) return null;

        int rgb = color & 0xFFFFFF;
        String nearestName = null;
        int nearestDistance = Integer.MAX_VALUE;
        for (Map.Entry<Integer, String> entry : DONATION_BY_COLOR.entrySet()) {
            int distance = colorDistance(rgb, entry.getKey());
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearestName = entry.getValue();
            }
        }
        return nearestDistance <= 24 * 24 ? nearestName : null;
    }

    private Integer potionColor(ItemStack stack) {
        PotionContentsComponent component = stack.get(DataComponentTypes.POTION_CONTENTS);
        return component == null ? null : component.getColor();
    }

    private int colorDistance(int first, int second) {
        int dr = ((first >> 16) & 0xFF) - ((second >> 16) & 0xFF);
        int dg = ((first >> 8) & 0xFF) - ((second >> 8) & 0xFF);
        int db = (first & 0xFF) - (second & 0xFF);
        return dr * dr + dg * dg + db * db;
    }

    private String resolveDonationPotionNameByDisplay(String displayName) {
        String lower = displayName == null ? "" : displayName.toLowerCase(Locale.ROOT);
        if (lower.contains("хлопуш")) return "Хлопушка";
        if (lower.contains("святая вода")) return "Святая вода";
        if (lower.contains("гнева")) return "Зелье Гнева";
        if (lower.contains("паладин") || lower.contains("палладина")) return "Зелье Палладина";
        if (lower.contains("ассасин")) return "Зелье Ассасина";
        if (lower.contains("радиаци")) return "Зелье Радиации";
        if (lower.contains("снотвор")) return "Снотворное";
        return null;
    }

    public List<StatusEffectInstance> donationEffects(String name) {
        return switch (name) {
            case "Хлопушка" -> List.of(
                    effect(StatusEffects.SLOWNESS, 200, 9), effect(StatusEffects.SPEED, 400, 4),
                    effect(StatusEffects.BLINDNESS, 100, 9), effect(StatusEffects.GLOWING, 3600, 0));
            case "Святая вода" -> List.of(
                    effect(StatusEffects.REGENERATION, 900, 1), effect(StatusEffects.INVISIBILITY, 12000, 1),
                    effect(StatusEffects.INSTANT_HEALTH, 1, 1));
            case "Зелье Гнева" -> List.of(
                    effect(StatusEffects.STRENGTH, 600, 4), effect(StatusEffects.SLOWNESS, 600, 3));
            case "Зелье Палладина" -> List.of(
                    effect(StatusEffects.RESISTANCE, 12000, 0), effect(StatusEffects.FIRE_RESISTANCE, 12000, 0),
                    effect(StatusEffects.HEALTH_BOOST, 1200, 2), effect(StatusEffects.INVISIBILITY, 18000, 2));
            case "Зелье Ассасина" -> List.of(
                    effect(StatusEffects.STRENGTH, 1200, 3), effect(StatusEffects.SPEED, 6000, 2),
                    effect(StatusEffects.HASTE, 1200, 0), effect(StatusEffects.INSTANT_DAMAGE, 1, 1));
            case "Зелье Радиации" -> List.of(
                    effect(StatusEffects.POISON, 1200, 1), effect(StatusEffects.WITHER, 1200, 1),
                    effect(StatusEffects.SLOWNESS, 1800, 2), effect(StatusEffects.HUNGER, 1200, 4),
                    effect(StatusEffects.GLOWING, 2400, 0));
            case "Снотворное" -> List.of(
                    effect(StatusEffects.WEAKNESS, 1800, 1), effect(StatusEffects.NAUSEA, 200, 1),
                    effect(StatusEffects.WITHER, 1800, 2), effect(StatusEffects.BLINDNESS, 200, 0));
            default -> List.of();
        };
    }

    private StatusEffectInstance effect(net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> effect,
                                        int duration, int amplifier) {
        return new StatusEffectInstance(effect, duration, amplifier);
    }

    private List<StatusEffectInstance> rawPotionEffects(ItemStack stack) {
        PotionContentsComponent component = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (component == null) return List.of();
        List<StatusEffectInstance> effects = new ArrayList<>();
        component.getEffects().forEach(effects::add);
        return effects;
    }

    private boolean matches(List<StatusEffectInstance> effects,
                            net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> type,
                            int amplifier, int duration) {
        return effects.stream().anyMatch(effect -> effect.getEffectType().equals(type)
                && effect.getAmplifier() == amplifier && effect.getDuration() == duration);
    }
}
