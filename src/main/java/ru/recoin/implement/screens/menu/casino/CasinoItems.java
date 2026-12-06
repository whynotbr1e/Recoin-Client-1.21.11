package ru.recoin.implement.screens.menu.casino;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import ru.recoin.implement.screens.menu.MenuKit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CasinoItems {
    private static final Map<String, CasinoItem> ITEMS = new LinkedHashMap<>();

    public static final CasinoItem FLESH = add("flesh", "Тухлая плоть", "Rotten Flesh", Items.ROTTEN_FLESH, 15);
    public static final CasinoItem STICK = add("stick", "Палка-копалка", "Digging Stick", Items.STICK, 40);
    public static final CasinoItem ROD = add("rod", "Удочка без лески", "Stringless Rod", Items.FISHING_ROD, 90);
    public static final CasinoItem PUFFER = add("puffer", "Злой пуфер", "Angry Pufferfish", Items.PUFFERFISH, 160);
    public static final CasinoItem GAPPLE = add("gapple", "Золотое яблочко", "Golden Apple", Items.GOLDEN_APPLE, 350);
    public static final CasinoItem PEARL = add("pearl", "Пёрл", "Ender Pearl", Items.ENDER_PEARL, 600);
    public static final CasinoItem CARROT = add("carrot", "Морковка на удочке", "Carrot on a Stick", Items.CARROT_ON_A_STICK, 1_000);
    public static final CasinoItem CHARKA = add("charka", "Чарка", "Enchanted Apple", Items.ENCHANTED_GOLDEN_APPLE, 2_500);
    public static final CasinoItem CAP = add("cap", "Кожаная кепка", "Leather Cap", Items.LEATHER_HELMET, 120);
    public static final CasinoItem IRON_SWORD = add("iron_sword", "Железный меч", "Iron Sword", Items.IRON_SWORD, 300);
    public static final CasinoItem CROSSBOW = add("crossbow", "Арбалет", "Crossbow", Items.CROSSBOW, 600);
    public static final CasinoItem TOTEM = add("totem", "Тотем", "Totem", Items.TOTEM_OF_UNDYING, 1_100);
    public static final CasinoItem PICKAXE = add("pickaxe", "Алмазная кирка", "Diamond Pickaxe", Items.DIAMOND_PICKAXE, 1_800);
    public static final CasinoItem TURTLE = add("turtle", "Черепаший шлем", "Turtle Shell", Items.TURTLE_HELMET, 2_600);
    public static final CasinoItem TRIDENT = add("trident", "Трезубец", "Trident", Items.TRIDENT, 4_000);
    public static final CasinoItem ELYTRA = add("elytra", "Элитры", "Elytra", Items.ELYTRA, 9_000);
    public static final CasinoItem SCRAP = add("scrap", "Незеритовый лом", "Netherite Scrap", Items.NETHERITE_SCRAP, 900);
    public static final CasinoItem INGOT = add("ingot", "Незеритовый слиток", "Netherite Ingot", Items.NETHERITE_INGOT, 2_400);
    public static final CasinoItem DRAGON_HEAD = add("dragon_head", "Голова дракона", "Dragon Head", Items.DRAGON_HEAD, 4_000);
    public static final CasinoItem SHULKER = add("shulker", "Шалкер с хламом", "Junk Shulker", Items.SHULKER_BOX, 6_000);
    public static final CasinoItem MACE = add("mace", "Булава", "Mace", Items.MACE, 9_000);
    public static final CasinoItem STAR = add("star", "Звезда Незера", "Nether Star", Items.NETHER_STAR, 15_000);
    public static final CasinoItem EGG = add("egg", "Яйцо дракона", "Dragon Egg", Items.DRAGON_EGG, 30_000);
    public static final CasinoItem DUBINKA = add("dubinka", "Дубинка NEVERDIE", "NEVERDIE Baton",
            model(Items.NETHERITE_SWORD, "casino_dubinka"), 75_000);
    public static final CasinoItem BARRIER = add("barrier", "Барьер", "Barrier", Items.BARRIER, 150_000);
    public static final CasinoItem COMMAND_BLOCK = add("command_block", "Командный блок", "Command Block", Items.COMMAND_BLOCK, 250_000);
    public static final CasinoItem DEBUG_STICK = add("debug_stick", "Палка разраба", "Debug Stick", Items.DEBUG_STICK, 500_000);
    public static final CasinoItem COAL = add("coal", "Уголёк", "Coal", Items.COAL, 12);
    public static final CasinoItem REDSTONE = add("redstone", "Редстоун", "Redstone", Items.REDSTONE, 25);
    public static final CasinoItem LAPIS = add("lapis", "Лазурит", "Lapis Lazuli", Items.LAPIS_LAZULI, 40);
    public static final CasinoItem IRON = add("iron", "Железный слиток", "Iron Ingot", Items.IRON_INGOT, 70);
    public static final CasinoItem GOLD = add("gold", "Золотой слиток", "Gold Ingot", Items.GOLD_INGOT, 150);
    public static final CasinoItem EMERALD = add("emerald", "Изумруд", "Emerald", Items.EMERALD, 420);
    public static final CasinoItem DIAMOND = add("diamond", "Алмаз", "Diamond", Items.DIAMOND, 750);
    public static final CasinoItem DIAMOND_BLOCK = add("diamond_block", "Алмазный блок", "Diamond Block", Items.DIAMOND_BLOCK, 4_500);
    public static final CasinoItem SHIELD = add("shield", "Щит", "Shield", Items.SHIELD, 180);
    public static final CasinoItem BOW = add("bow", "Лук", "Bow", Items.BOW, 220);
    public static final CasinoItem CRYSTAL = add("crystal", "Кристалл Края", "End Crystal", Items.END_CRYSTAL, 850);
    public static final CasinoItem DIAMOND_SWORD = add("diamond_sword", "Алмазный меч", "Diamond Sword", Items.DIAMOND_SWORD, 1_300);
    public static final CasinoItem NETHERITE_CHEST = add("netherite_chest", "Незеритовый нагрудник", "Netherite Chestplate", Items.NETHERITE_CHESTPLATE, 7_000);

    public static final List<Case> CASES = List.of(
            new Case("Копеечный", "Penny", 40, new ItemStack(Items.COMPOSTER),
                    List.of(FLESH, COAL, REDSTONE, STICK, LAPIS, ROD, PUFFER, GAPPLE),
                    new float[]{20, 20, 16, 14, 12, 9, 6, 3}),
            new Case("Мусорный", "Junk", 150, new ItemStack(Items.BARREL),
                    List.of(FLESH, STICK, ROD, PUFFER, GAPPLE, PEARL, CARROT, CHARKA),
                    new float[]{30, 22, 16, 12, 10, 6, 3, 1}),
            new Case("Шахтёрский", "Miner", 300, new ItemStack(Items.CHEST_MINECART),
                    List.of(COAL, REDSTONE, IRON, GOLD, EMERALD, DIAMOND, PICKAXE, DIAMOND_BLOCK),
                    new float[]{22, 20, 18, 14, 11, 8, 5, 2}),
            new Case("Боевой", "Combat", 650, new ItemStack(Items.TRAPPED_CHEST),
                    List.of(SHIELD, BOW, IRON_SWORD, CRYSTAL, TOTEM, DIAMOND_SWORD, INGOT, NETHERITE_CHEST),
                    new float[]{24, 20, 17, 13, 11, 8, 5, 2}),
            new Case("Обычный", "Standard", 800, new ItemStack(Items.CHEST),
                    List.of(CAP, IRON_SWORD, CROSSBOW, TOTEM, PICKAXE, TURTLE, TRIDENT, ELYTRA),
                    new float[]{26, 22, 16, 14, 10, 7, 4, 1}),
            new Case("Элитный", "Elite", 4_200, new ItemStack(Items.ENDER_CHEST),
                    List.of(SCRAP, INGOT, DRAGON_HEAD, SHULKER, MACE, STAR, EGG, DUBINKA),
                    new float[]{28, 24, 18, 13, 9, 5, 2.4F, 0.6F}),
            new Case("Мифический", "Mythic", 22_000, new ItemStack(Items.PURPLE_SHULKER_BOX),
                    List.of(NETHERITE_CHEST, ELYTRA, STAR, EGG, DUBINKA, BARRIER, COMMAND_BLOCK, DEBUG_STICK),
                    new float[]{30, 25, 20, 13, 7, 3, 1.5F, 0.5F}));

    private CasinoItems() {
    }

    private static ItemStack model(Item base, String model) {
        ItemStack stack = new ItemStack(base);
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("minecraft", model));
        return stack;
    }

    private static CasinoItem add(String id, String nameRu, String nameEn, Item item, long value) {
        return add(id, nameRu, nameEn, new ItemStack(item), value);
    }

    private static CasinoItem add(String id, String nameRu, String nameEn, ItemStack icon, long value) {
        CasinoItem item = new CasinoItem(id, nameRu, nameEn, icon, value);
        ITEMS.put(id, item);
        return item;
    }

    public static CasinoItem byId(String id) {
        return id == null ? null : ITEMS.get(id);
    }

    public static List<CasinoItem> above(long value) {
        List<CasinoItem> list = new ArrayList<>();
        for (CasinoItem item : ITEMS.values()) if (item.value() > value) list.add(item);
        list.sort((a, b) -> Long.compare(a.value(), b.value()));
        return Collections.unmodifiableList(list);
    }

    public record CasinoItem(String id, String nameRu, String nameEn, ItemStack icon, long value) {
        public String name() {
            return MenuKit.tr(nameRu, nameEn);
        }

        public String rarity() {
            if (value < 100) return MenuKit.tr("Ширпотреб", "Consumer");
            if (value < 500) return MenuKit.tr("Обычное", "Common");
            if (value < 2_000) return MenuKit.tr("Редкое", "Rare");
            if (value < 10_000) return MenuKit.tr("Эпическое", "Epic");
            if (value < 50_000) return MenuKit.tr("Легендарное", "Legendary");
            return MenuKit.tr("Мифическое", "Mythic");
        }

        public int color() {
            if (value < 100) return 0xFF9AA0AA;
            if (value < 500) return 0xFF5B8CFF;
            if (value < 2_000) return 0xFFA86BFF;
            if (value < 10_000) return 0xFFFF5CA8;
            if (value < 50_000) return 0xFFFF8A3D;
            return 0xFFFFC94D;
        }
    }

    public record Case(String nameRu, String nameEn, long price, ItemStack icon, List<CasinoItem> items, float[] weights) {
        public String name() {
            return MenuKit.tr(nameRu, nameEn);
        }

        public float chance(int index) {
            float total = 0;
            for (float w : weights) total += w;
            return weights[index] / total;
        }
    }
}
