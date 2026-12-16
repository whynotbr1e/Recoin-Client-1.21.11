package ru.recoin.implement.features.modules.misc.collector;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ru.recoin.implement.features.modules.player.AutoBuy;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import ru.recoin.api.file.SafeFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class CollectorCatalog {
    private CollectorCatalog() {}

    public static List<CollectorItem> defaults() {
        var catalog = new java.util.ArrayList<>(List.of(
                gear(Items.NETHERITE_SWORD, "Незеритовый меч", enchant(Enchantments.SHARPNESS, 7, 7),
                        enchant(Enchantments.FIRE_ASPECT, 2, 2)).filters(deniedLore("Попрыгун"), deniedLore("Нестабильный"),
                        lore("Яд", 3, 3), lore("Вампиризм", 2, 2), lore("Окисление", 2, 2),
                        new CollectorItem.Filter("Опытный", null, 3, 3, false, false), lore("Детекция", 3, 3)),
                gear(Items.MACE, "Булава", enchant(Enchantments.SHARPNESS, 7, 7), enchant(Enchantments.BREACH, 3, 4),
                        enchant(Enchantments.DENSITY, 5, 5)).filters(deniedLore("Попрыгун"), deniedLore("Нестабильный")),
                new CollectorItem(Items.TRIDENT, "Трезубец", 1, true).filters(deniedLore("Попрыгун"),
                        deniedLore("Нестабильный"), lore("Ступор", 3, 3), lore("Притяжение", 2, 3),
                        lore("Скаут", 3, 3), lore("Возвращение", 0, 0), lore("Подрывник", 0, 0)),
                armor(Items.NETHERITE_HELMET, "Незеритовый шлем").filters(enchant(Enchantments.RESPIRATION, 3, 3)),
                armor(Items.NETHERITE_CHESTPLATE, "Незеритовый нагрудник"),
                armor(Items.NETHERITE_LEGGINGS, "Незеритовые поножи"),
                armor(Items.NETHERITE_BOOTS, "Незеритовые ботинки").filters(enchant(Enchantments.DEPTH_STRIDER, 3, 3)),
                item(Items.POPPED_CHORUS_FRUIT, "Трапка", 8).filters(lore("Каст: Нерушимая клетка", 0, 0)),
                item(Items.GLOWSTONE_DUST, "Явная пыль", 12).filters(lore("Каст: Световая вспышка", 0, 0)),
                item(Items.PHANTOM_MEMBRANE, "Божья аура", 4).filters(lore("Каст: Божественная аура", 0, 0)),
                item(Items.POTION, "Дезориентация", 16).filters(lore("Каст: Звуковая волна", 0, 0)),
                item(Items.WIND_CHARGE, "Заряд ветра", 32),
                item(Items.DRIED_KELP, "Пласт", 16).filters(lore("Каст: Нерушимая стена", 0, 0)),
                item(Items.SNOWBALL, "Снежок заморозка", 4).filters(lore("Каст: Ледяная сфера", 0, 0)),
                item(Items.ENDER_PEARL, "Перка", 16), item(Items.TOTEM_OF_UNDYING, "Тотем бессмертия", 1),
                item(Items.CROSSBOW, "Арбалет", 1).filters(deniedEnchant(Enchantments.THORNS),
                        deniedEnchant(Enchantments.KNOCKBACK), deniedEnchant(Enchantments.BINDING_CURSE),
                        deniedEnchant(Enchantments.VANISHING_CURSE), enchant(Enchantments.QUICK_CHARGE, 3, 3),
                        enchant(Enchantments.MENDING, 0, 0), enchant(Enchantments.MULTISHOT, 0, 0)),
                item(Items.GOLDEN_APPLE, "Золотое яблоко", 16),
                item(Items.ENCHANTED_GOLDEN_APPLE, "Зачарованное золотое яб", 8),
                item(Items.GOLDEN_CARROT, "Золотая морковь", 64), item(Items.CHORUS_FRUIT, "Хорус", 64),
                item(Items.ELYTRA, "Элитры", 1), item(Items.FIREWORK_ROCKET, "Фейерверк", 64),
                splash("Хлопушка", false, 0xFF0000, effect(StatusEffects.SLOWNESS, 10, 200),
                        effect(StatusEffects.SPEED, 5, 300), effect(StatusEffects.BLINDNESS, 10, 100),
                        effect(StatusEffects.GLOWING, 1, 3600)),
                splash("Святая вода", false, 0xFFFFFF, effect(StatusEffects.REGENERATION, 2, 900),
                        effect(StatusEffects.INVISIBILITY, 2, 12000), effect(StatusEffects.INSTANT_HEALTH, 2, 0)),
                splash("Зелье Гнева", true, 0x993333, effect(StatusEffects.STRENGTH, 5, 600),
                        effect(StatusEffects.SLOWNESS, 4, 600)),
                splash("Зелье Палладина", false, 0x00FFFF, effect(StatusEffects.RESISTANCE, 1, 12000),
                        effect(StatusEffects.FIRE_RESISTANCE, 1, 12000), effect(StatusEffects.HEALTH_BOOST, 3, 1200),
                        effect(StatusEffects.INVISIBILITY, 1, 18000)),
                splash("Зелье Ассасина", false, 0x333333, effect(StatusEffects.STRENGTH, 4, 1200),
                        effect(StatusEffects.SPEED, 3, 6000), effect(StatusEffects.HASTE, 1, 1200),
                        effect(StatusEffects.INSTANT_DAMAGE, 2, 0)),
                splash("Зелье Радиации", false, 0x32CD32, effect(StatusEffects.POISON, 2, 300),
                        effect(StatusEffects.WITHER, 2, 300), effect(StatusEffects.SLOWNESS, 3, 300),
                        effect(StatusEffects.HUNGER, 5, 300), effect(StatusEffects.GLOWING, 1, 300)),
                splash("Снотворное", false, 0x484848, effect(StatusEffects.WEAKNESS, 2, 1800),
                        effect(StatusEffects.MINING_FATIGUE, 2, 200), effect(StatusEffects.WITHER, 3, 1800),
                        effect(StatusEffects.BLINDNESS, 1, 200)),
                item(Items.POTION, "Зелье", 1).potion(0, effect(StatusEffects.STRENGTH, 3, 3600),
                        effect(StatusEffects.SPEED, 3, 3600)),
                item(Items.POTION, "Зелье регенерации", 1).potion(0, effect(StatusEffects.INSTANT_HEALTH, 2, 0),
                        effect(StatusEffects.REGENERATION, 1, 900)),
                item(Items.TIPPED_ARROW, "Кровавая стрела", 32).potion(0, effect(StatusEffects.WEAKNESS, 3, 60),
                        effect(StatusEffects.BLINDNESS, 1, 40), effect(StatusEffects.MINING_FATIGUE, 1, 40),
                        effect(StatusEffects.NAUSEA, 1, 100)),
                item(Items.TIPPED_ARROW, "Стрела обледенения", 64).enabled(false).potion(0,
                        effect(StatusEffects.SLOWNESS, 10, 100), effect(StatusEffects.MINING_FATIGUE, 3, 40)),
                item(Items.TIPPED_ARROW, "Мучительная стрела", 64).enabled(false).potion(0,
                        effect(StatusEffects.SLOWNESS, 3, 100), effect(StatusEffects.WITHER, 3, 100), effect(StatusEffects.POISON, 3, 100))));
        AutoBuy.spookyAccessories().forEach(item -> catalog.add(new CollectorItem(item)));
        catalog.add(new CollectorItem(AutoBuy.spookyItem("Меч Крушителя")));
        catalog.add(new CollectorItem(AutoBuy.spookyItem("Булава Крушителя")));
        catalog.add(item(Items.BUNDLE, "Мешок", 1).enabled(false));
        catalog.add(CollectorItem.bundle("Мешок опыта", 2, stack -> stack.isOf(Items.EXPERIENCE_BOTTLE)));
        CollectorItem paladin = catalog.stream().filter(item -> item.name().equals("Зелье Палладина"))
                .findFirst().orElseThrow();
        catalog.add(CollectorItem.bundle("Мешок зелий Паладина", 1, stack -> paladin.matches(stack, List.of())));
        for (var entry : catalog) {
            if (entry.crusherName() == null) continue;
            boolean branded = entry.name().equals(entry.crusherName());
            if (branded) {
                var base = catalog.stream().filter(other -> other.item() == entry.item() && other != entry)
                        .findFirst().orElseThrow().withTarget(1);
                entry.filters(base.filters().toArray(CollectorItem.Filter[]::new));
            } else entry.filters(new CollectorItem.Filter("Крушителя", null, 0, 0, false, false));
            for (var rule : entry.filters()) if (rule.brand()) rule.setEnabled(branded);
        }
        return List.copyOf(catalog);
    }

    private static CollectorItem item(Item item, String name, int target) {
        return new CollectorItem(item, name, target, false);
    }

    private static CollectorItem gear(Item item, String name, CollectorItem.Filter... allowed) {
        var knockback = item == Items.NETHERITE_SWORD
                ? new CollectorItem.Filter(null, Enchantments.KNOCKBACK, 0, 0, false, false)
                : deniedEnchant(Enchantments.KNOCKBACK);
        return new CollectorItem(item, name, 1, true).filters(deniedEnchant(Enchantments.THORNS),
                knockback, deniedEnchant(Enchantments.BINDING_CURSE),
                deniedEnchant(Enchantments.VANISHING_CURSE)).filters(allowed);
    }

    private static CollectorItem armor(Item item, String name) {
        return gear(item, name, enchant(Enchantments.PROTECTION, 5, 5), enchant(Enchantments.UNBREAKING, 5, 5),
                enchant(Enchantments.MENDING, 0, 0));
    }

    private static CollectorItem splash(String name, boolean scan, int color, CollectorItem.Effect... effects) {
        return new CollectorItem(Items.SPLASH_POTION, name, 1, scan).potion(color, effects);
    }

    private static CollectorItem.Filter enchant(RegistryKey<Enchantment> key, int level, int max) {
        return new CollectorItem.Filter(null, key, level, max, true, false);
    }

    private static CollectorItem.Filter deniedEnchant(RegistryKey<Enchantment> key) {
        return new CollectorItem.Filter(null, key, 0, 0, true, true);
    }

    private static CollectorItem.Filter lore(String name, int level, int max) {
        return new CollectorItem.Filter(name, null, level, max, true, false);
    }

    private static CollectorItem.Filter deniedLore(String name) {
        return new CollectorItem.Filter(name, null, 0, 0, true, true);
    }

    private static CollectorItem.Effect effect(RegistryEntry<StatusEffect> type, int level, int duration) {
        return new CollectorItem.Effect(type, level, duration);
    }

    public static void load(Path path, List<CollectorItem> items) throws IOException {
        if (!Files.isRegularFile(path)) return;
        try (var reader = Files.newBufferedReader(path)) {
            for (JsonElement element : JsonParser.parseReader(reader).getAsJsonArray()) {
                JsonObject data = element.getAsJsonObject();
                if (!data.has("name")) continue;
                for (CollectorItem item : items) {
                    if (item.name().equals(data.get("name").getAsString())) readItem(data, item);
                }
            }
        } catch (RuntimeException malformed) {
            throw new IOException("Некорректные настройки Collector", malformed);
        }
    }

    private static void readItem(JsonObject data, CollectorItem item) {
        if (data.has("active")) item.enabled(data.get("active").getAsBoolean());
        if (data.has("count")) item.setTarget(data.get("count").getAsInt());
        for (CollectorItem.Filter filter : item.filters()) {
            if (!item.configurable(filter)) continue;
            JsonObject group = data.getAsJsonObject(filter.enchantment() ? "enchantments" : "descriptions");
            if (group == null || !group.has(filter.id())) continue;
            JsonObject rule = group.getAsJsonObject(filter.id());
            if (rule.has("level")) filter.setLevel(rule.get("level").getAsInt());
            if (rule.has("enabled")) filter.setEnabled(rule.get("enabled").getAsBoolean());
            else if (rule.has("type")) filter.setEnabled(!"OFF".equals(rule.get("type").getAsString()));
        }
    }

    public static void save(Path path, List<CollectorItem> items) throws IOException {
        JsonArray data = new JsonArray();
        for (CollectorItem item : items) {
            JsonObject entry = new JsonObject();
            entry.addProperty("name", item.name());
            entry.addProperty("active", item.enabled());
            entry.addProperty("count", item.target());
            JsonObject enchantments = new JsonObject();
            JsonObject descriptions = new JsonObject();
            for (CollectorItem.Filter filter : item.filters()) {
                if (!item.configurable(filter)) continue;
                JsonObject rule = new JsonObject();
                rule.addProperty("level", filter.level());
                rule.addProperty("type", filter.enabled() ? "ON" : "OFF");
                (filter.enchantment() ? enchantments : descriptions).add(filter.id(), rule);
            }
            if (!enchantments.isEmpty()) entry.add("enchantments", enchantments);
            if (!descriptions.isEmpty()) entry.add("descriptions", descriptions);
            data.add(entry);
        }
        SafeFile.write(path, writer -> new GsonBuilder().setPrettyPrinting().create().toJson(data, writer));
    }
}
