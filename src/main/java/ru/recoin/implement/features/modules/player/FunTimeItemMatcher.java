package ru.recoin.implement.features.modules.player;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class FunTimeItemMatcher {
    private static final Map<String, List<AttributeRule>> ATTRIBUTES = Map.ofEntries(
            Map.entry("Талисман Крушителя", List.of(new AttributeRule(EntityAttributes.MAX_HEALTH, 4.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.ATTACK_DAMAGE, 3.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.ARMOR_TOUGHNESS, 2.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.ARMOR, 2.0d, EntityAttributeModifier.Operation.ADD_VALUE))),
            Map.entry("Талисман Раздора", List.of(new AttributeRule(EntityAttributes.ATTACK_DAMAGE, 4.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MAX_HEALTH, 2.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MOVEMENT_SPEED, 0.10000001817743467d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE), new AttributeRule(EntityAttributes.ATTACK_SPEED, 0.10000001817743467d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE), new AttributeRule(EntityAttributes.ARMOR, -3.0d, EntityAttributeModifier.Operation.ADD_VALUE))),
            Map.entry("Талисман Тирана", List.of(new AttributeRule(EntityAttributes.ATTACK_DAMAGE, 2.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.ARMOR, 2.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MAX_HEALTH, -4.0d, EntityAttributeModifier.Operation.ADD_VALUE))),
            Map.entry("Талисман Ярости", List.of(new AttributeRule(EntityAttributes.ATTACK_DAMAGE, 5.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MAX_HEALTH, -4.0d, EntityAttributeModifier.Operation.ADD_VALUE))),
            Map.entry("Талисман Вихря", List.of(new AttributeRule(EntityAttributes.MAX_HEALTH, 2.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MOVEMENT_SPEED, 0.1500000347540806d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE), new AttributeRule(EntityAttributes.ATTACK_SPEED, 0.1500000347540806d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE))),
            Map.entry("Талисман Мрака", List.of(new AttributeRule(EntityAttributes.ARMOR, 1.5d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MAX_HEALTH, 1.5d, EntityAttributeModifier.Operation.ADD_VALUE))),
            Map.entry("Талисман Демона", List.of(new AttributeRule(EntityAttributes.ATTACK_DAMAGE, 2.5d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.ATTACK_SPEED, 0.10000001817743467d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE))),
            Map.entry("Талисман Карателя", List.of(new AttributeRule(EntityAttributes.ATTACK_DAMAGE, 7.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MAX_HEALTH, -4.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MOVEMENT_SPEED, 0.10000001817743467d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE))),
            Map.entry("Сфера Хаоса", List.of(new AttributeRule(EntityAttributes.MAX_HEALTH, -4.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.ARMOR, 1.5d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.ATTACK_DAMAGE, 2.5d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MOVEMENT_SPEED, 0.07000004566537438d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE), new AttributeRule(EntityAttributes.ATTACK_SPEED, 0.13000000024761527d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE), new AttributeRule(EntityAttributes.GRAVITY, 0.09000001839414021d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE))),
            Map.entry("Сфера Сатира", List.of(new AttributeRule(EntityAttributes.ATTACK_DAMAGE, 2.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.JUMP_STRENGTH, -0.10000000768432185d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE), new AttributeRule(EntityAttributes.ATTACK_SPEED, 0.1500000347540806d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE))),
            Map.entry("Сфера Бестии", List.of(new AttributeRule(EntityAttributes.ARMOR, 1.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MAX_HEALTH, 4.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MOVEMENT_SPEED, 0.10000001817743467d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE), new AttributeRule(EntityAttributes.ATTACK_SPEED, 0.10000001817743467d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE))),
            Map.entry("Сфера Ареса", List.of(new AttributeRule(EntityAttributes.ATTACK_DAMAGE, 6.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.ARMOR, -2.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MAX_HEALTH, -2.0d, EntityAttributeModifier.Operation.ADD_VALUE))),
            Map.entry("Сфера Гидры", List.of(new AttributeRule(EntityAttributes.MAX_HEALTH, 4.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.ARMOR, 2.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.SUBMERGED_MINING_SPEED, 0.5d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE), new AttributeRule(EntityAttributes.OXYGEN_BONUS, 0.5d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE))),
            Map.entry("Сфера Икара", List.of(new AttributeRule(EntityAttributes.ATTACK_DAMAGE, 2.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MAX_HEALTH, 2.0d, EntityAttributeModifier.Operation.ADD_VALUE))),
            Map.entry("Сфера Эрида", List.of(new AttributeRule(EntityAttributes.LUCK, 1.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MAX_HEALTH, 2.0d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.BLOCK_INTERACTION_RANGE, 1.0d, EntityAttributeModifier.Operation.ADD_VALUE))),
            Map.entry("Сфера Титана", List.of(new AttributeRule(EntityAttributes.ARMOR, 2.5d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.ARMOR_TOUGHNESS, 2.5d, EntityAttributeModifier.Operation.ADD_VALUE), new AttributeRule(EntityAttributes.MOVEMENT_SPEED, -0.15000007945819008d, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE)))
    );
    private static final Map<String, List<TextRule>> DESCRIPTIONS = Map.ofEntries(
            Map.entry("Трапка", List.of(new TextRule("Каст: Нерушимая клетка", 0, false))),
            Map.entry("Явная пыль", List.of(new TextRule("Каст: Световая вспышка", 0, false))),
            Map.entry("Снежок заморозка", List.of(new TextRule("Каст: Ледяная сфера", 0, false))),
            Map.entry("Божья аура", List.of(new TextRule("Каст: Божественная аура", 0, false))),
            Map.entry("Дезориентация", List.of(new TextRule("Каст: Звуковая волна", 0, false))),
            Map.entry("Пласт", List.of(new TextRule("Каст: Нерушимая стена", 0, false))),
            Map.entry("Меч Крушителя", List.of(new TextRule("[★] Оригинальный предмет", 0, false), new TextRule("Опытный", 3, false), new TextRule("Вампиризм", 2, false), new TextRule("Окисление", 2, false), new TextRule("Яд", 3, false), new TextRule("Детекция", 3, false))),
            Map.entry("Булава Крушителя", List.of(new TextRule("[★] Оригинальный предмет", 0, false), new TextRule("Опытный", 3, false), new TextRule("Вампиризм", 2, false), new TextRule("Окисление", 2, false), new TextRule("Яд", 3, false), new TextRule("Детекция", 3, false))),
            Map.entry("Трезубец Крушителя", List.of(new TextRule("[★] Оригинальный предмет", 0, false), new TextRule("Скаут", 3, false), new TextRule("Ступор", 3, false), new TextRule("Притяжение", 2, false), new TextRule("Возвращение", 0, false), new TextRule("Подрывник", 0, false))),
            Map.entry("Кирка Крушителя", List.of(new TextRule("[★] Оригинальный предмет", 0, false), new TextRule("Бульдозер", 2, false), new TextRule("Опытный", 3, false), new TextRule("Магнит", 0, false), new TextRule("Авто-Плавка", 0, false), new TextRule("Паутина", 0, false), new TextRule("Пингер", 0, false))),
            Map.entry("Арбалет Крушителя", List.of(new TextRule("[★] Оригинальный предмет", 0, false))),
            Map.entry("Божье касание", List.of(new TextRule("Может добыть спавнер", 0, false))),
            Map.entry("Мощный удар", List.of(new TextRule("Может разрушить бедрок", 0, false))),
            Map.entry("Обычный мист", List.of(new TextRule("Уровень лута: Обычный", 0, false))),
            Map.entry("Богатый мист", List.of(new TextRule("Уровень лута: Богатый", 0, false))),
            Map.entry("Легендарный мист", List.of(new TextRule("Уровень лута: Легендарный", 0, false))),
            Map.entry("Неизбежный скин", List.of(new TextRule("получаете Неизбежный скин", 0, false))),
            Map.entry("Драконий скин", List.of(new TextRule("получаете Драконий скин", 0, false))),
            Map.entry("Прогрузчик чанков [1x1]", List.of(new TextRule("прогружаемой области (1x1)", 0, false))),
            Map.entry("Прогрузчик чанков [3x3]", List.of(new TextRule("прогружаемой области (3x3)", 0, false))),
            Map.entry("Прогрузчик чанков [5x5]", List.of(new TextRule("прогружаемой области (5x5)", 0, false))),
            Map.entry("Регион 25x25", List.of(new TextRule("Размер: 25x25 блоков", 0, false))),
            Map.entry("Аирдроп", List.of(new TextRule("призыва Аирдропа", 0, false))),
            Map.entry("Блок дамагер", List.of(new TextRule("Каст: Нанесение урона", 0, false))),
            Map.entry("Модификатор полёта", List.of(new TextRule("Доступ к /fly", 0, false))),
            Map.entry("Модификатор починки", List.of(new TextRule("Доступ к /fix", 0, false))),
            Map.entry("Ключ от кейса с Привилегиями", List.of(new TextRule("Открывает: Кейс с Привилегиями", 0, false))),
            Map.entry("Ключ от кейса с Токенами", List.of(new TextRule("Открывает: Кейс с Токенами", 0, false))),
            Map.entry("Вайт", List.of(new TextRule("в 10 раз сильнее обычного", 0, false), new TextRule("способен взорвать обсидиан", 0, true))),
            Map.entry("Блэк", List.of(new TextRule("способен взорвать обсидиан", 0, false)))
    );
    private static final Map<String, List<EffectRule>> EFFECTS = Map.ofEntries(
            Map.entry("Хлопушка", List.of(new EffectRule(StatusEffects.SLOWNESS, 10, 200), new EffectRule(StatusEffects.SPEED, 5, 0), new EffectRule(StatusEffects.BLINDNESS, 10, 100), new EffectRule(StatusEffects.GLOWING, 1, 3600))),
            Map.entry("Святая вода", List.of(new EffectRule(StatusEffects.REGENERATION, 2, 900), new EffectRule(StatusEffects.INVISIBILITY, 2, 12000), new EffectRule(StatusEffects.INSTANT_HEALTH, 2, 0))),
            Map.entry("Зелье Гнева", List.of(new EffectRule(StatusEffects.STRENGTH, 5, 600), new EffectRule(StatusEffects.SLOWNESS, 4, 600))),
            Map.entry("Зелье Палладина", List.of(new EffectRule(StatusEffects.RESISTANCE, 1, 12000), new EffectRule(StatusEffects.FIRE_RESISTANCE, 1, 12000), new EffectRule(StatusEffects.HEALTH_BOOST, 3, 1200), new EffectRule(StatusEffects.INVISIBILITY, 1, 18000))),
            Map.entry("Зелье Ассасина", List.of(new EffectRule(StatusEffects.STRENGTH, 4, 1200), new EffectRule(StatusEffects.SPEED, 3, 6000), new EffectRule(StatusEffects.HASTE, 1, 1200), new EffectRule(StatusEffects.INSTANT_DAMAGE, 2, 0))),
            Map.entry("Зелье Радиации", List.of(new EffectRule(StatusEffects.POISON, 2, 0), new EffectRule(StatusEffects.WITHER, 2, 0), new EffectRule(StatusEffects.SLOWNESS, 3, 0), new EffectRule(StatusEffects.HUNGER, 5, 0), new EffectRule(StatusEffects.GLOWING, 1, 0))),
            Map.entry("Снотворное", List.of(new EffectRule(StatusEffects.WEAKNESS, 2, 1800), new EffectRule(StatusEffects.MINING_FATIGUE, 2, 200), new EffectRule(StatusEffects.WITHER, 3, 1800), new EffectRule(StatusEffects.BLINDNESS, 1, 200))),
            Map.entry("Кровавая стрела", List.of(new EffectRule(StatusEffects.WEAKNESS, 3, 60), new EffectRule(StatusEffects.BLINDNESS, 1, 40), new EffectRule(StatusEffects.MINING_FATIGUE, 1, 40), new EffectRule(StatusEffects.NAUSEA, 1, 100))),
            Map.entry("Стрела обледенения", List.of(new EffectRule(StatusEffects.SLOWNESS, 10, 100), new EffectRule(StatusEffects.MINING_FATIGUE, 3, 40))),
            Map.entry("Мучительная стрела", List.of(new EffectRule(StatusEffects.SLOWNESS, 3, 100), new EffectRule(StatusEffects.WITHER, 3, 100), new EffectRule(StatusEffects.POISON, 3, 100)))
    );
    private static final Map<String, List<EnchantRule>> ENCHANTMENTS = Map.ofEntries(
            Map.entry("Шлем Крушителя", List.of(new EnchantRule("minecraft:protection", 5, false), new EnchantRule("minecraft:fire_protection", 5, false), new EnchantRule("minecraft:blast_protection", 5, false), new EnchantRule("minecraft:projectile_protection", 5, false), new EnchantRule("minecraft:unbreaking", 5, false), new EnchantRule("minecraft:mending", 1, false), new EnchantRule("minecraft:aqua_affinity", 1, false), new EnchantRule("minecraft:respiration", 3, false), new EnchantRule("minecraft:thorns", 1, true))),
            Map.entry("Нагрудник Крушителя", List.of(new EnchantRule("minecraft:protection", 5, false), new EnchantRule("minecraft:fire_protection", 5, false), new EnchantRule("minecraft:blast_protection", 5, false), new EnchantRule("minecraft:projectile_protection", 5, false), new EnchantRule("minecraft:unbreaking", 5, false), new EnchantRule("minecraft:mending", 1, false), new EnchantRule("minecraft:thorns", 1, true))),
            Map.entry("Поножи Крушителя", List.of(new EnchantRule("minecraft:protection", 5, false), new EnchantRule("minecraft:fire_protection", 5, false), new EnchantRule("minecraft:blast_protection", 5, false), new EnchantRule("minecraft:projectile_protection", 5, false), new EnchantRule("minecraft:unbreaking", 5, false), new EnchantRule("minecraft:mending", 1, false), new EnchantRule("minecraft:thorns", 1, true))),
            Map.entry("Ботинки Крушителя", List.of(new EnchantRule("minecraft:protection", 5, false), new EnchantRule("minecraft:fire_protection", 5, false), new EnchantRule("minecraft:blast_protection", 5, false), new EnchantRule("minecraft:projectile_protection", 5, false), new EnchantRule("minecraft:unbreaking", 5, false), new EnchantRule("minecraft:mending", 1, false), new EnchantRule("minecraft:feather_falling", 4, false), new EnchantRule("minecraft:soul_speed", 3, false), new EnchantRule("minecraft:depth_strider", 3, false), new EnchantRule("minecraft:thorns", 1, true)))
    );
    private static final Map<String, String> SPOOKY_LORE = Map.ofEntries(
            Map.entry("Талисман Крушителя", "Легендарный символ"),
            Map.entry("Талисман Раздора", "Раздор жаждет хаоса"),
            Map.entry("Талисман Тирана", "Тиран подавляет слабых"),
            Map.entry("Талисман Ярости", "Чистая, дикая агрессия"),
            Map.entry("Талисман Вихря", "Вихрь не знает покоя"),
            Map.entry("Талисман Мрака", "Мрак сгущается рядом"),
            Map.entry("Талисман Демона", "Печать разжигает ярость"),
            Map.entry("Талисман Карателя", "Несёт строгий приговор"),
            Map.entry("Сфера Хаоса", "Хаос искажает реальность"),
            Map.entry("Сфера Сатира", "Шёпот Сатира звучит"),
            Map.entry("Сфера Бестии", "Звериная дикая мощь"),
            Map.entry("Сфера Ареса", "Дух Ареса пылает внутри"),
            Map.entry("Сфера Гидры", "Живучесть темных глубин"),
            Map.entry("Сфера Икара", "Хранит волю Икара"),
            Map.entry("Сфера Эрида", "Холод Эриды вечен"),
            Map.entry("Сфера Титана", "Мощь Титанов крепка")
    );
    private static final Set<String> CUSTOM_ITEMS = Set.of(
            "Шлем Крушителя", "Нагрудник Крушителя", "Поножи Крушителя", "Ботинки Крушителя",
            "Меч Крушителя", "Булава Крушителя", "Трезубец Крушителя", "Кирка Крушителя",
            "Арбалет Крушителя", "Лук Крушителя", "Элитры Крушителя", "Удочка Крушителя",
            "Талисман Крушителя", "Талисман Раздора", "Талисман Тирана", "Талисман Ярости",
            "Талисман Вихря", "Талисман Мрака", "Талисман Демона", "Талисман Карателя",
            "Сфера Хаоса", "Сфера Сатира", "Сфера Бестии", "Сфера Ареса",
            "Сфера Гидры", "Сфера Икара", "Сфера Эрида", "Сфера Титана",
            "Божье касание", "Мощный удар", "Блок дамагер", "Модификатор полёта", "Модификатор починки",
            "Трапка", "Явная пыль", "Снежок заморозка",
            "Божья аура", "Дезориентация", "Пласт", "Вайт", "Блэк"
    );

    private FunTimeItemMatcher() {
    }

    static boolean matches(AutoBuy.CatalogItem item, ItemStack stack, List<Text> tooltip) {
        if (stack.getItem() != item.item()) return false;
        String name = item.name();

        if (CUSTOM_ITEMS.contains(name)) {
            if (!verifyCustomItem(stack, tooltip, name)) return false;
        }

        List<AttributeRule> attributes = ATTRIBUTES.get(name);
        if (attributes != null) {
            AttributeModifiersComponent component = stack.getOrDefault(
                    DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
            for (AttributeRule rule : attributes) {
                if (component.modifiers().stream().noneMatch(entry -> rule.matches(entry))) return false;
            }
        }
        List<TextRule> descriptions = DESCRIPTIONS.get(name);
        if (descriptions != null) {
            StringBuilder tooltipText = new StringBuilder();
            for (int index = 1; index < tooltip.size(); index++) {
                tooltipText.append(' ').append(tooltip.get(index).getString());
            }
            String text = tooltipText.toString().toLowerCase(Locale.ROOT).replace('ё', 'е');
            for (TextRule rule : descriptions) {
                if (!rule.matches(text)) return false;
            }
        }
        List<EffectRule> effects = EFFECTS.get(name);
        if (effects != null) {
            PotionContentsComponent component = stack.get(DataComponentTypes.POTION_CONTENTS);
            if (component == null) return false;
            for (EffectRule rule : effects) {
                boolean found = false;
                for (var effect : component.getEffects()) {
                    if (rule.matches(effect)) {
                        found = true;
                        break;
                    }
                }
                if (!found) return false;
            }
        }
        List<EnchantRule> enchantments = ENCHANTMENTS.get(name);
        if (enchantments != null) {
            ItemEnchantmentsComponent component = stack.getOrDefault(
                    DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
            for (EnchantRule rule : enchantments) {
                if (!rule.matches(component)) return false;
            }
        }
        if (name.equals("Лук Крушителя") || name.equals("Элитры Крушителя") || name.equals("Удочка Крушителя")) {
            return stack.getName().getString().toLowerCase(Locale.ROOT).replace('ё', 'е')
                    .contains(name.toLowerCase(Locale.ROOT).replace('ё', 'е'));
        }
        return true;
    }

    static boolean matchesSpooky(String name, ItemStack stack, List<Text> tooltip) {
        if (impersonates(name, stack)) return false;
        List<AttributeRule> attributes = ATTRIBUTES.get(name);
        if (attributes != null && !hasAll(stack.getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS,
                AttributeModifiersComponent.DEFAULT), attributes)) return false;
        String lore = SPOOKY_LORE.get(name);
        if (lore == null) return true;
        StringBuilder text = new StringBuilder();
        for (int index = 1; index < tooltip.size(); index++) {
            text.append(' ').append(tooltip.get(index).getString());
        }
        return new TextRule(lore, 0, false).matches(text.toString().toLowerCase(Locale.ROOT).replace('ё', 'е'));
    }

    static boolean impersonates(String name, ItemStack stack) {
        AttributeModifiersComponent component = stack.getOrDefault(
                DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        List<AttributeRule> own = ATTRIBUTES.get(name);
        if (own != null && hasAll(component, own)) return false;
        for (Map.Entry<String, List<AttributeRule>> entry : ATTRIBUTES.entrySet()) {
            if (!entry.getKey().equals(name) && hasAll(component, entry.getValue())) return true;
        }
        return false;
    }

    private static boolean hasAll(AttributeModifiersComponent component, List<AttributeRule> rules) {
        for (AttributeRule rule : rules) {
            if (component.modifiers().stream().noneMatch(rule::matches)) return false;
        }
        return true;
    }

    private static boolean verifyCustomItem(ItemStack stack, List<Text> tooltip, String name) {
        String displayName = stack.getName().getString();
        if (!displayName.contains("✦") && !displayName.contains("★")) return false;
        String normalizedDisplay = displayName.toLowerCase(Locale.ROOT).replace('ё', 'е');
        if (!normalizedDisplay.contains(name.toLowerCase(Locale.ROOT).replace('ё', 'е'))) return false;
        boolean hasOriginalMarker = false;
        for (int i = 1; i < tooltip.size(); i++) {
            String line = tooltip.get(i).getString();
            if (line.contains("[★] Оригинальный предмет") || line.contains("[✦] Оригинальный предмет")) {
                hasOriginalMarker = true;
                break;
            }
        }
        if (!hasOriginalMarker) return false;
        int components = stack.getComponents().size() - (stack.contains(DataComponentTypes.TRIM) ? 1 : 0);
        if (components < 8) return false;
        return true;
    }

    private record AttributeRule(RegistryEntry<EntityAttribute> attribute, double value,
                                 EntityAttributeModifier.Operation operation) {
        boolean matches(AttributeModifiersComponent.Entry entry) {
            return entry.attribute().equals(attribute) && Math.abs(entry.modifier().value() - value) < 0.001
                    && entry.modifier().operation() == operation;
        }
    }

    private record TextRule(String text, int level, boolean denied) {
        boolean matches(String tooltip) {
            String needle = text.toLowerCase(Locale.ROOT).replace('ё', 'е');
            int position = tooltip.indexOf(needle);
            if (denied) return position < 0;
            if (position < 0) return false;
            if (level <= 1) return true;
            String after = tooltip.substring(position + needle.length()).trim();
            Matcher matcher = Pattern.compile("^(\\d+|[ivx]+)", Pattern.CASE_INSENSITIVE).matcher(after);
            if (!matcher.find()) return false;
            String value = matcher.group(1).toUpperCase(Locale.ROOT);
            int found = switch (value) {
                case "I" -> 1;
                case "II" -> 2;
                case "III" -> 3;
                case "IV" -> 4;
                case "V" -> 5;
                default -> {
                    try {
                        yield Integer.parseInt(value);
                    } catch (NumberFormatException exception) {
                        yield 0;
                    }
                }
            };
            return found >= level;
        }
    }

    private record EffectRule(RegistryEntry<StatusEffect> effect, int level, int duration) {
        boolean matches(net.minecraft.entity.effect.StatusEffectInstance current) {
            return current.getEffectType().equals(effect) && current.getAmplifier() + 1 == level
                    && current.getDuration() >= duration;
        }
    }

    private record EnchantRule(String id, int level, boolean denied) {
        boolean matches(ItemEnchantmentsComponent component) {
            int found = 0;
            for (var entry : component.getEnchantmentEntries()) {
                String key = entry.getKey().getKey().map(value -> value.getValue().toString()).orElse("");
                if (key.equals(id)) {
                    found = entry.getIntValue();
                    break;
                }
            }
            return denied ? found < level : found >= level;
        }
    }
}
