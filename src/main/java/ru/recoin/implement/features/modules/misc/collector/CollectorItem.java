package ru.recoin.implement.features.modules.misc.collector;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import ru.recoin.implement.features.modules.player.AutoBuy;
import ru.recoin.implement.screens.autobuy.SpecialItemIconRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class CollectorItem {
    static final String[] ROMAN_LEVELS = {"I", "II", "III", "IV", "V", "VI", "VII"};
    private final Item item;
    private final String name;
    private final List<Filter> filters = new ArrayList<>();
    private List<Effect> effects = List.of();
    private int color;
    private final boolean scanPages;
    private final AutoBuy.CatalogItem accessory;
    private Predicate<ItemStack> bundleItem;
    private boolean enabled;
    private int target;

    CollectorItem(Item item, String name, int target, boolean scanPages) {
        this(item, name, target, scanPages, null);
    }

    static CollectorItem bundle(String name, int quantity, Predicate<ItemStack> contents) {
        var bundle = new CollectorItem(Items.BUNDLE, name, quantity, false).enabled(false);
        bundle.bundleItem = contents;
        return bundle;
    }

    CollectorItem(AutoBuy.CatalogItem accessory) {
        this(accessory.item(), accessory.name(), 1, false, accessory);
        enabled = false;
    }

    private CollectorItem(Item item, String name, int target, boolean scanPages, AutoBuy.CatalogItem accessory) {
        this.item = item;
        this.name = name;
        this.target = target;
        this.scanPages = scanPages;
        this.accessory = accessory;
        enabled = true;
    }

    CollectorItem filters(Filter... rules) {
        filters.addAll(List.of(rules));
        return this;
    }

    CollectorItem potion(int color, Effect... rules) {
        this.color = color;
        effects = List.of(rules);
        return this;
    }

    public Item item() { return item; }
    public String name() { return name; }
    public int target() { return target; }
    public boolean enabled() { return enabled; }
    public boolean scanPages() { return scanPages; }
    public List<Filter> filters() { return List.copyOf(filters); }

    public CollectorItem withTarget(int quantity) {
        var copy = new CollectorItem(item, name, target, scanPages, accessory);
        copy.effects = effects;
        copy.color = color;
        copy.bundleItem = bundleItem;
        for (Filter filter : filters) {
            copy.filters.add(new Filter(filter.id, filter.enchantment, filter.level,
                    filter.maxLevel, filter.enabled, filter.excluded));
        }
        copy.setTarget(quantity);
        return copy;
    }

    public CollectorItem enabled(boolean value) { enabled = value; return this; }
    public void setTarget(int value) { target = Math.clamp(value, 1, maxTarget()); }

    public int maxTarget() {
        if (accessory != null) return 1;
        if (bundleItem != null) return 36;
        if (item == Items.POTION) return 16;
        if (item == Items.TOTEM_OF_UNDYING || item == Items.SPLASH_POTION) return 6;
        return item.getMaxCount();
    }

    public boolean requiresMending() {
        return filters.stream().anyMatch(rule -> rule.enabled && !rule.excluded
                && net.minecraft.enchantment.Enchantments.MENDING.equals(rule.enchantment));
    }

    public ItemStack icon() {
        if (accessory != null) return SpecialItemIconRenderer.resolve(accessory);
        ItemStack stack = new ItemStack(item);
        if (!effects.isEmpty()) {
            var preview = effects.stream().map(effect -> new StatusEffectInstance(effect.type,
                    effect.duration, effect.level - 1)).toList();
            stack.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Optional.empty(),
                    color == 0 ? Optional.empty() : Optional.of(color), preview, Optional.empty()));
        }
        return stack;
    }

    public boolean matches(ItemStack stack, List<Text> tooltip) {
        if (bundleItem != null) {
            var contents = stack.get(DataComponentTypes.BUNDLE_CONTENTS);
            return contents != null && !contents.isEmpty()
                    && contents.stream().allMatch(bundleItem);
        }
        if (!stack.isOf(item)) return false;
        if (accessory != null) return AutoBuy.matchesSpookyListing(accessory, stack, tooltip);
        if (item == Items.TOTEM_OF_UNDYING
                && (stack.hasGlint() || normalize(stack.getName().getString()).contains("талисман"))) return false;
        List<String> lore = filters.stream().anyMatch(rule -> rule.enchantment == null)
                ? tooltip.stream().skip(1).map(line -> normalize(line.getString())).toList() : List.of();
        for (Filter filter : filters) {
            if (!filter.matches(stack, lore)) return false;
        }
        if (effects.isEmpty()) return true;
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return false;
        for (Effect rule : effects) {
            boolean found = false;
            for (StatusEffectInstance effect : contents.getEffects()) {
                if (effect.getEffectType().equals(rule.type) && effect.getAmplifier() + 1 == rule.level
                        && effect.getDuration() >= rule.duration) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    public boolean acceptsType(ItemStack stack) {
        return bundleItem != null ? stack.contains(DataComponentTypes.BUNDLE_CONTENTS) : stack.isOf(item);
    }

    public static String normalize(String value) {
        return value.replaceAll("§.", "").toLowerCase(Locale.ROOT).replace('ё', 'е')
                .replace('\u00a0', ' ').replace('\u202f', ' ').replaceAll("\\s+", " ").strip();
    }

    record Effect(RegistryEntry<StatusEffect> type, int level, int duration) {}

    public static final class Filter {
        private final String id;
        private final RegistryKey<Enchantment> enchantment;
        private final boolean excluded;
        private final int maxLevel;
        private final Pattern lorePattern;
        private boolean enabled;
        private int level;

        Filter(String lore, RegistryKey<Enchantment> enchantment, int level, int maxLevel,
               boolean enabled, boolean excluded) {
            this.id = enchantment == null ? lore : enchantment.getValue().toString();
            this.enchantment = enchantment;
            this.level = level;
            this.maxLevel = maxLevel;
            this.enabled = enabled;
            this.excluded = excluded;
            lorePattern = enchantment == null && maxLevel > 0 ? Pattern.compile("(?<![\\p{L}\\p{N}])"
                    + Pattern.quote(normalize(lore)) + "(?![\\p{L}\\p{N}])(?:\\s+([ivx]+|\\d+)(?![\\p{L}\\p{N}]))?") : null;
        }

        String id() { return id; }
        boolean enchantment() { return enchantment != null; }
        public boolean enabled() { return enabled; }
        public boolean excluded() { return excluded; }
        public boolean hasLevel() { return maxLevel > 0; }
        public int level() { return level; }

        public String label() {
            if (enchantment == null) return id;
            return Text.translatable(enchantment.getValue().toTranslationKey("enchantment")).getString();
        }

        public void setEnabled(boolean value) { if (!excluded) enabled = value; }
        public void setLevel(int value) { if (hasLevel()) level = Math.clamp(value, 1, maxLevel); }

        private boolean matches(ItemStack stack, List<String> lore) {
            if (!enabled) return true;
            boolean found = enchantment == null ? lore.stream().anyMatch(this::matchesLore) : matchesEnchant(stack);
            return excluded != found;
        }

        private boolean matchesEnchant(ItemStack stack) {
            var enchantments = stack.getEnchantments();
            return enchantments.getEnchantments().stream().anyMatch(entry -> entry.matchesKey(enchantment)
                    && enchantments.getLevel(entry) >= Math.max(1, level));
        }

        private boolean matchesLore(String line) {
            if (lorePattern == null) return line.contains(normalize(id));
            var match = lorePattern.matcher(line);
            while (match.find()) {
                String rank = match.group(1);
                if (rank == null && level <= 1) return true;
                if (rank != null && observedLevel(rank) >= level) return true;
            }
            return false;
        }

        private static int observedLevel(String rank) {
            for (int i = 0; i < ROMAN_LEVELS.length; i++) {
                if (ROMAN_LEVELS[i].equalsIgnoreCase(rank)) return i + 1;
            }
            try { return Integer.parseInt(rank); } catch (NumberFormatException ignored) { return 0; }
        }
    }
}
