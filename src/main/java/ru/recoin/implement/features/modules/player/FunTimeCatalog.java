package ru.recoin.implement.features.modules.player;

import net.minecraft.item.Items;

import java.util.List;
import java.util.Map;
import java.util.Comparator;
import java.util.Set;
import java.util.stream.Collectors;

final class FunTimeCatalog {
    static final List<AutoBuy.CatalogItem> ITEMS = List.of(
            new AutoBuy.CatalogItem("Хлопушка", Items.SPLASH_POTION),
            new AutoBuy.CatalogItem("Святая вода", Items.SPLASH_POTION),
            new AutoBuy.CatalogItem("Зелье Гнева", Items.SPLASH_POTION),
            new AutoBuy.CatalogItem("Зелье Палладина", Items.SPLASH_POTION),
            new AutoBuy.CatalogItem("Зелье Ассасина", Items.SPLASH_POTION),
            new AutoBuy.CatalogItem("Зелье Радиации", Items.SPLASH_POTION),
            new AutoBuy.CatalogItem("Снотворное", Items.SPLASH_POTION),
            new AutoBuy.CatalogItem("Талисман Крушителя", Items.TOTEM_OF_UNDYING),
            new AutoBuy.CatalogItem("Талисман Раздора", Items.TOTEM_OF_UNDYING),
            new AutoBuy.CatalogItem("Талисман Тирана", Items.TOTEM_OF_UNDYING),
            new AutoBuy.CatalogItem("Талисман Ярости", Items.TOTEM_OF_UNDYING),
            new AutoBuy.CatalogItem("Талисман Вихря", Items.TOTEM_OF_UNDYING),
            new AutoBuy.CatalogItem("Талисман Мрака", Items.TOTEM_OF_UNDYING),
            new AutoBuy.CatalogItem("Талисман Демона", Items.TOTEM_OF_UNDYING),
            new AutoBuy.CatalogItem("Талисман Карателя", Items.TOTEM_OF_UNDYING),
            new AutoBuy.CatalogItem("Сфера Хаоса", Items.PLAYER_HEAD),
            new AutoBuy.CatalogItem("Сфера Сатира", Items.PLAYER_HEAD),
            new AutoBuy.CatalogItem("Сфера Бестии", Items.PLAYER_HEAD),
            new AutoBuy.CatalogItem("Сфера Ареса", Items.PLAYER_HEAD),
            new AutoBuy.CatalogItem("Сфера Гидры", Items.PLAYER_HEAD),
            new AutoBuy.CatalogItem("Сфера Икара", Items.PLAYER_HEAD),
            new AutoBuy.CatalogItem("Сфера Эрида", Items.PLAYER_HEAD),
            new AutoBuy.CatalogItem("Сфера Титана", Items.PLAYER_HEAD),
            new AutoBuy.CatalogItem("Трапка", Items.NETHERITE_SCRAP),
            new AutoBuy.CatalogItem("Явная пыль", Items.SUGAR),
            new AutoBuy.CatalogItem("Снежок заморозка", Items.SNOWBALL),
            new AutoBuy.CatalogItem("Божья аура", Items.PHANTOM_MEMBRANE),
            new AutoBuy.CatalogItem("Дезориентация", Items.ENDER_EYE),
            new AutoBuy.CatalogItem("Пласт", Items.DRIED_KELP),
            new AutoBuy.CatalogItem("Меч Крушителя", Items.NETHERITE_SWORD),
            new AutoBuy.CatalogItem("Булава Крушителя", Items.MACE),
            new AutoBuy.CatalogItem("Трезубец Крушителя", Items.TRIDENT),
            new AutoBuy.CatalogItem("Кирка Крушителя", Items.NETHERITE_PICKAXE),
            new AutoBuy.CatalogItem("Арбалет Крушителя", Items.CROSSBOW),
            new AutoBuy.CatalogItem("Шлем Крушителя", Items.NETHERITE_HELMET),
            new AutoBuy.CatalogItem("Нагрудник Крушителя", Items.NETHERITE_CHESTPLATE),
            new AutoBuy.CatalogItem("Поножи Крушителя", Items.NETHERITE_LEGGINGS),
            new AutoBuy.CatalogItem("Ботинки Крушителя", Items.NETHERITE_BOOTS),
            new AutoBuy.CatalogItem("Зловещий ключ", Items.OMINOUS_TRIAL_KEY),
            new AutoBuy.CatalogItem("Божье касание", Items.GOLDEN_PICKAXE),
            new AutoBuy.CatalogItem("Мощный удар", Items.GOLDEN_PICKAXE),
            new AutoBuy.CatalogItem("Обычный мист", Items.CAMPFIRE),
            new AutoBuy.CatalogItem("Богатый мист", Items.CAMPFIRE),
            new AutoBuy.CatalogItem("Легендарный мист", Items.SOUL_CAMPFIRE),
            new AutoBuy.CatalogItem("Неизбежный скин", Items.PAPER),
            new AutoBuy.CatalogItem("Драконий скин", Items.PAPER),
            new AutoBuy.CatalogItem("Прогрузчик чанков [1x1]", Items.STRUCTURE_BLOCK),
            new AutoBuy.CatalogItem("Прогрузчик чанков [3x3]", Items.STRUCTURE_BLOCK),
            new AutoBuy.CatalogItem("Прогрузчик чанков [5x5]", Items.STRUCTURE_BLOCK),
            new AutoBuy.CatalogItem("Регион 25x25", Items.CHAIN_COMMAND_BLOCK),
            new AutoBuy.CatalogItem("Аирдроп", Items.REDSTONE_TORCH),
            new AutoBuy.CatalogItem("Блок дамагер", Items.JIGSAW),
            new AutoBuy.CatalogItem("Модификатор полёта", Items.FEATHER),
            new AutoBuy.CatalogItem("Модификатор починки", Items.AMETHYST_SHARD),
            new AutoBuy.CatalogItem("Ключ от кейса с Привилегиями", Items.TRIAL_KEY),
            new AutoBuy.CatalogItem("Ключ от кейса с Токенами", Items.TRIAL_KEY),
            new AutoBuy.CatalogItem("Вайт", Items.TNT),
            new AutoBuy.CatalogItem("Блэк", Items.TNT),
            new AutoBuy.CatalogItem("Кровавая стрела", Items.TIPPED_ARROW),
            new AutoBuy.CatalogItem("Стрела обледенения", Items.TIPPED_ARROW),
            new AutoBuy.CatalogItem("Мучительная стрела", Items.TIPPED_ARROW),
            new AutoBuy.CatalogItem("Золотое яблоко", Items.GOLDEN_APPLE),
            new AutoBuy.CatalogItem("Чарка", Items.ENCHANTED_GOLDEN_APPLE),
            new AutoBuy.CatalogItem("Спавнер", Items.SPAWNER),
            new AutoBuy.CatalogItem("Изумрудная руда", Items.EMERALD_ORE),
            new AutoBuy.CatalogItem("Голова дракона", Items.DRAGON_HEAD),
            new AutoBuy.CatalogItem("Яйцо дракона", Items.DRAGON_EGG),
            new AutoBuy.CatalogItem("Элитры", Items.ELYTRA),
            new AutoBuy.CatalogItem("Маяк", Items.BEACON),
            new AutoBuy.CatalogItem("Яйцо призыва крестьянина", Items.VILLAGER_SPAWN_EGG),
            new AutoBuy.CatalogItem("Яйцо призыва эндермена", Items.ENDERMAN_SPAWN_EGG),
            new AutoBuy.CatalogItem("Отделка незеритовая", Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
            new AutoBuy.CatalogItem("Алмаз", Items.DIAMOND),
            new AutoBuy.CatalogItem("Звезда Незера", Items.NETHER_STAR),
            new AutoBuy.CatalogItem("Древние обломки", Items.ANCIENT_DEBRIS),
            new AutoBuy.CatalogItem("Незеритовый слиток", Items.NETHERITE_INGOT),
            new AutoBuy.CatalogItem("Лук Крушителя", Items.BOW),
            new AutoBuy.CatalogItem("Элитры Крушителя", Items.ELYTRA),
            new AutoBuy.CatalogItem("Удочка Крушителя", Items.FISHING_ROD)
    );
    private static final Set<String> CONSUMABLES = Set.of("Трапка", "Явная пыль", "Снежок заморозка",
            "Божья аура", "Дезориентация", "Пласт");
    static final List<AutoBuy.CatalogItem> ORDERED_ITEMS = ITEMS.stream()
            .sorted(Comparator.comparingInt(item -> order(item.name()))).toList();
    static final Map<String, AutoBuy.CatalogItem> BY_NAME = ITEMS.stream()
            .collect(Collectors.toUnmodifiableMap(AutoBuy.CatalogItem::name, item -> item));

    private static int order(String name) {
        if (name.startsWith("Талисман ")) return 0;
        if (name.startsWith("Сфера ")) return 1;
        if (name.endsWith(" Крушителя")) return 2;
        if (CONSUMABLES.contains(name)) return 3;
        return 4;
    }

    private FunTimeCatalog() {
    }
}
