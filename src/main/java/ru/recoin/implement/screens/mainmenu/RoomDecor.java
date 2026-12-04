package ru.recoin.implement.screens.mainmenu;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class RoomDecor {
    static final String PREFIX = "furn:";
    static final String WINDOW_PREFIX = "window:";
    static final Map<String, Def> ALL = new LinkedHashMap<>();
    static final Map<String, Scene> WINDOWS = new LinkedHashMap<>();
    private static final int WHITE = 0xFFFFFFFF;

    static {
        def("table", "Стол", Items.OAK_PRESSURE_PLATE, 120L, Kind.NONE, false, 0,
                b(0.05F, 0.7F, 0.05F, 0.95F, 0.8F, 0.95F, "oak_planks"), legs(0.08F, 0.7F, "dark_oak_planks"));
        def("chair", "Стул", Items.OAK_STAIRS, 80L, Kind.SEAT, false, 0,
                b(0.2F, 0.42F, 0.2F, 0.8F, 0.5F, 0.8F, "oak_planks"), b(0.2F, 0.5F, 0.2F, 0.8F, 1.05F, 0.28F, "oak_planks"), legsInset(0.2F, 0.42F, "dark_oak_planks"));
        def("armchair", "Кресло", Items.RED_WOOL, 260L, Kind.SEAT, false, 0,
                b(0.08F, 0.12F, 0.08F, 0.92F, 0.45F, 0.92F, "red_wool"), b(0.08F, 0.45F, 0.08F, 0.92F, 1.05F, 0.3F, "red_wool"),
                b(0.08F, 0.45F, 0.3F, 0.22F, 0.68F, 0.92F, "red_wool"), b(0.78F, 0.45F, 0.3F, 0.92F, 0.68F, 0.92F, "red_wool"));
        def("sofa", "Диван", Items.BLUE_WOOL, 340L, Kind.SEAT, false, 0,
                b(0.0F, 0.12F, 0.1F, 1.0F, 0.45F, 0.92F, "blue_wool"), b(0.0F, 0.45F, 0.1F, 1.0F, 1.0F, 0.32F, "blue_wool"));
        def("rug_red", "Красный ковёр", Items.RED_CARPET, 90L, Kind.RUG, false, 0, b(0.0F, 0.0F, 0.0F, 1.0F, 0.05F, 1.0F, "red_wool"));
        def("rug_blue", "Синий ковёр", Items.BLUE_CARPET, 90L, Kind.RUG, false, 0, b(0.0F, 0.0F, 0.0F, 1.0F, 0.05F, 1.0F, "blue_wool"));
        def("rug_purple", "Фиолет. ковёр", Items.PURPLE_CARPET, 120L, Kind.RUG, false, 0, b(0.0F, 0.0F, 0.0F, 1.0F, 0.05F, 1.0F, "purple_wool"));
        def("rug_white", "Белый ковёр", Items.WHITE_CARPET, 90L, Kind.RUG, false, 0, b(0.0F, 0.0F, 0.0F, 1.0F, 0.05F, 1.0F, "white_wool"));
        def("wardrobe", "Шкаф с косметикой", Items.ARMOR_STAND, 900L, Kind.WARDROBE, false, 0,
                b(0.05F, 0.0F, 0.1F, 0.95F, 2.1F, 0.22F, "dark_oak_planks"), b(0.05F, 0.0F, 0.1F, 0.13F, 2.1F, 0.95F, "dark_oak_planks"),
                b(0.87F, 0.0F, 0.1F, 0.95F, 2.1F, 0.95F, "dark_oak_planks"), b(0.05F, 2.02F, 0.1F, 0.95F, 2.1F, 0.95F, "dark_oak_planks"),
                b(0.05F, 0.0F, 0.1F, 0.95F, 0.1F, 0.95F, "dark_oak_planks"));
        def("floor_lamp", "Торшер", Items.END_ROD, 260L, Kind.LIGHT, true, 0xFFFFD08A,
                b(0.3F, 0.0F, 0.3F, 0.7F, 0.08F, 0.7F, "dark_oak_planks"), b(0.46F, 0.08F, 0.46F, 0.54F, 1.5F, 0.54F, "dark_oak_planks"),
                b(0.26F, 1.5F, 0.26F, 0.74F, 1.95F, 0.74F, "shroomlight"));
        def("plant", "Растение", Items.FLOWER_POT, 110L, Kind.NONE, false, 0,
                b(0.3F, 0.0F, 0.3F, 0.7F, 0.38F, 0.7F, "terracotta"), b(0.14F, 0.38F, 0.14F, 0.86F, 1.1F, 0.86F, "azalea_leaves"));
        def("fireplace", "Камин", Items.CAMPFIRE, 2_000L, Kind.FIREPLACE, true, 0xFFFF8A3D,
                b(0.0F, 0.0F, 0.0F, 1.0F, 1.5F, 0.3F, "bricks"), b(0.0F, 0.0F, 0.3F, 0.18F, 1.1F, 0.8F, "bricks"), b(0.82F, 0.0F, 0.3F, 1.0F, 1.1F, 0.8F, "bricks"),
                b(0.0F, 1.1F, 0.3F, 1.0F, 1.3F, 0.85F, "bricks"), b(0.18F, 0.0F, 0.3F, 0.82F, 0.08F, 0.8F, "netherrack"), b(0.3F, 0.08F, 0.45F, 0.7F, 0.2F, 0.65F, "oak_log"));
        def("tv", "Телевизор", Items.PAINTING, 1_500L, Kind.TV, true, 0xFF9AC8FF,
                b(0.3F, 0.0F, 0.35F, 0.7F, 0.08F, 0.65F, "black_concrete"), b(0.45F, 0.08F, 0.46F, 0.55F, 0.45F, 0.54F, "black_concrete"), b(0.02F, 0.45F, 0.44F, 0.98F, 1.05F, 0.54F, "black_concrete"));
        def("cushion", "Лежанка", Items.PINK_WOOL, 200L, Kind.CUSHION, false, 0, b(0.1F, 0.0F, 0.1F, 0.9F, 0.16F, 0.9F, "pink_wool"));
        def("bowl", "Миска для еды", Items.BOWL, 90L, Kind.BOWL, false, 0,
                b(0.28F, 0.0F, 0.28F, 0.72F, 0.12F, 0.72F, "light_blue_concrete"));
        def("ball", "Мячик", Items.SLIME_BALL, 70L, Kind.BALL, false, 0, b(0.36F, 0.0F, 0.36F, 0.64F, 0.28F, 0.64F, "red_concrete"));

        painting("kebab", "Картина: кебаб", 150L);
        painting("aztec", "Картина: ацтеки", 150L);
        painting("alban", "Картина: албанец", 150L);
        painting("bomb", "Картина: бомба", 200L);
        painting("plant", "Картина: растение", 150L);
        painting("wasteland", "Картина: пустошь", 200L);
        window("rain", "Окно: дождь", 500L, "window_rain", true, false);
        window("snow", "Окно: снег", 500L, "window_snow", false, true);
        window("sunset", "Окно: закат", 400L, "window_sunset", false, false);
        window("forest", "Окно: лес", 400L, "window_forest", false, false);
        window("night", "Окно: звёзды", 700L, "window_night", false, false);
        window("space", "Окно: космос", 1_500L, "window_space", false, false);
    }

    private RoomDecor() {
    }

    private static Box b(float x0, float y0, float z0, float x1, float y1, float z1, String texture) {
        return new Box(x0, y0, z0, x1, y1, z1, texture, WHITE);
    }

    private static Box[] legs(float width, float height, String texture) {
        return new Box[]{
                b(0.08F, 0.0F, 0.08F, 0.08F + width, height, 0.08F + width, texture),
                b(0.92F - width, 0.0F, 0.08F, 0.92F, height, 0.08F + width, texture),
                b(0.08F, 0.0F, 0.92F - width, 0.08F + width, height, 0.92F, texture),
                b(0.92F - width, 0.0F, 0.92F - width, 0.92F, height, 0.92F, texture)};
    }

    private static Box[] legsInset(float inset, float height, String texture) {
        float w = 0.07F;
        return new Box[]{
                b(inset, 0.0F, inset, inset + w, height, inset + w, texture),
                b(1.0F - inset - w, 0.0F, inset, 1.0F - inset, height, inset + w, texture),
                b(inset, 0.0F, 1.0F - inset - w, inset + w, height, 1.0F - inset, texture),
                b(1.0F - inset - w, 0.0F, 1.0F - inset - w, 1.0F - inset, height, 1.0F - inset, texture)};
    }

    private static void def(String id, String name, Item icon, long price, Kind kind, boolean glow, int glowColor, Object... parts) {
        List<Box> boxes = new ArrayList<>();
        for (Object part : parts) {
            if (part instanceof Box box) boxes.add(box);
            else if (part instanceof Box[] list) boxes.addAll(List.of(list));
        }
        ALL.put(PREFIX + id, new Def(PREFIX + id, name, icon, price, kind, glow, glowColor, boxes));
    }

    private static void window(String id, String name, long price, String texture, boolean rain, boolean snow) {
        WINDOWS.put(WINDOW_PREFIX + id, new Scene(WINDOW_PREFIX + id, name, price, texture, rain, snow, false));
    }

    private static void painting(String id, String name, long price) {
        WINDOWS.put(WINDOW_PREFIX + "painting_" + id, new Scene(WINDOW_PREFIX + "painting_" + id, name, price, id, false, false, true));
    }

    static Def of(String id) {
        return ALL.get(id);
    }

    enum Kind {
        NONE, SEAT, RUG, WARDROBE, LIGHT, FIREPLACE, TV, CUSHION, BOWL, BALL
    }

    record Box(float x0, float y0, float z0, float x1, float y1, float z1, String texture, int color) {
    }

    record Def(String id, String name, Item icon, long price, Kind kind, boolean glow, int glowColor, List<Box> boxes) {
    }

    record Scene(String id, String name, long price, String texture, boolean rain, boolean snow, boolean painting) {
    }
}
