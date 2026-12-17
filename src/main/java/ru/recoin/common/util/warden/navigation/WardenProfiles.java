package ru.recoin.common.util.warden.navigation;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import ru.recoin.common.util.logger.LoggerUtil;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class WardenProfiles {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("recoin/autowarden.json");
    private static final WardenRoute ROUTE = new WardenRoute();
    private static final Set<Long> IGNORED = Collections.synchronizedSet(new LinkedHashSet<>());
    private static final int[][] DEFAULT_IGNORED = {{-1965, -2042}, {-1986, -1995}, {-2042, -2000}, {-1993, -2045}};

    static { load(); }

    private WardenProfiles() {}

    public static List<Integer> anarchies() { return ROUTE.values(); }
    public static int mainAnarchy() { return ROUTE.base(); }
    public static int farmAnarchy() { return ROUTE.farm(); }
    public static boolean configured() { return ROUTE.complete(); }
    public static boolean allowsPotions(int currentAnarchy, boolean onArena, boolean farming) {
        return ROUTE.allowsPotions(currentAnarchy, onArena, farming);
    }

    public static boolean addAnarchy(int anarchy) {
        if (!ROUTE.add(anarchy)) return false;
        save();
        return true;
    }

    public static boolean removeAnarchy(int anarchy) {
        if (!ROUTE.remove(anarchy)) return false;
        save();
        return true;
    }

    public static void clearAnarchies() { ROUTE.clear(); save(); }

    private static long column(int x, int z) { return (long) x << 32 ^ z & 0xFFFFFFFFL; }

    public static boolean ignored(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (IGNORED.contains(column(x + dx, z + dz))) return true;
        }
        return false;
    }

    public static boolean ignore(int x, int z) {
        if (!IGNORED.add(column(x, z))) return false;
        save();
        return true;
    }

    public static boolean unignore(int x, int z) {
        if (!IGNORED.remove(column(x, z))) return false;
        save();
        return true;
    }

    public static void clearIgnored() { IGNORED.clear(); save(); }

    public static List<int[]> ignoredColumns() {
        List<int[]> values = new ArrayList<>();
        synchronized (IGNORED) {
            for (long packed : IGNORED) values.add(new int[]{(int) (packed >> 32), (int) packed});
        }
        return values;
    }

    private static void load() {
        boolean hasIgnored = false;
        try {
            if (Files.isRegularFile(FILE)) {
                JsonObject object = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
                if (object.has("anarchies")) {
                    for (JsonElement value : object.getAsJsonArray("anarchies")) ROUTE.add(value.getAsInt());
                } else {
                    if (object.has("main")) ROUTE.add(object.get("main").getAsInt());
                    if (object.has("bots")) for (var entry : object.getAsJsonObject("bots").entrySet()) ROUTE.add(entry.getValue().getAsInt());
                }
                if (object.has("ignore")) {
                    hasIgnored = true;
                    for (JsonElement value : object.getAsJsonArray("ignore")) {
                        String[] coordinates = value.getAsString().split(" ");
                        IGNORED.add(column(Integer.parseInt(coordinates[0]), Integer.parseInt(coordinates[1])));
                    }
                }
            }
        } catch (Exception error) {
            LoggerUtil.error("[AutoWarden] Не удалось прочитать маршрут", error);
        }
        if (!hasIgnored) for (int[] position : DEFAULT_IGNORED) IGNORED.add(column(position[0], position[1]));
        save();
    }

    private static void save() {
        try {
            JsonObject object = new JsonObject();
            object.add("anarchies", GSON.toJsonTree(ROUTE.values()));
            JsonArray ignored = new JsonArray();
            for (int[] position : ignoredColumns()) ignored.add(position[0] + " " + position[1]);
            object.add("ignore", ignored);
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(object), StandardCharsets.UTF_8);
        } catch (Exception error) {
            LoggerUtil.error("[AutoWarden] Не удалось сохранить маршрут", error);
        }
    }
}