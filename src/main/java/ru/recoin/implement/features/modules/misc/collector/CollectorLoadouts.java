package ru.recoin.implement.features.modules.misc.collector;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import ru.recoin.api.file.SafeFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CollectorLoadouts {
    private static final Gson JSON = new Gson();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("recoin/collector-loadouts.json");

    private CollectorLoadouts() {}

    public static List<Loadout> builtIns() {
        return List.of(preset("Гидра+Ареса", "Сфера Гидры", "Сфера Ареса"),
                preset("Хаоса+Ярость", "Сфера Хаоса", "Талисман Ярости"));
    }

    private static Loadout preset(String name, String first, String second) {
        Map<String, Integer> items = new LinkedHashMap<>();
        items.put("Незеритовый шлем", 1);
        items.put("Незеритовый нагрудник", 1);
        items.put("Незеритовые поножи", 1);
        items.put("Незеритовые ботинки", 1);
        items.put("Булава Крушителя", 1);
        items.put("Меч Крушителя", 1);
        items.put(first, 1);
        items.put(second, 1);
        items.put("Мешок опыта", 2);
        items.put("Мешок зелий Паладина", 1);
        items.put("Трапка", 8);
        items.put("Явная пыль", 12);
        items.put("Божья аура", 4);
        items.put("Тотем бессмертия", 2);
        items.put("Золотое яблоко", 40);
        items.put("Зачарованное золотое яб", 12);
        items.put("Святая вода", 4);
        items.put("Зелье Палладина", 2);
        items.put("Зелье Ассасина", 4);
        items.put("Кровавая стрела", 32);
        items.put("Элитры", 1);
        items.put("Фейерверк", 64);
        items.put("Перка", 16);
        items.put("Арбалет", 1);
        items.put("Заряд ветра", 32);
        items.put("Золотая морковь", 64);
        items.put("Снежок заморозка", 4);
        items.put("Трезубец", 1);
        items.put("Зелье Радиации", 3);
        return new Loadout(name, items);
    }

    public static List<Loadout> read() throws IOException {
        if (!Files.isRegularFile(FILE)) return List.of();
        try (var reader = Files.newBufferedReader(FILE)) {
            Loadout[] data = JSON.fromJson(reader, Loadout[].class);
            return data == null ? List.of() : List.of(data);
        } catch (JsonParseException | IllegalArgumentException | NullPointerException malformed) {
            throw new IOException("Некорректный файл сборок Collector", malformed);
        }
    }

    public static void save(List<Loadout> loadouts) throws IOException {
        SafeFile.write(FILE, writer -> JSON.toJson(loadouts, writer));
    }

    public record Loadout(String name, Map<String, Integer> items, Map<String, Map<String, Integer>> options,
                          Map<Integer, String> positions) {
        public Loadout(String name, Map<String, Integer> items) { this(name, items, Map.of(), Map.of()); }
        public Loadout {
            if (name == null || name.isBlank() || items == null) throw new IllegalArgumentException();
            options = options == null ? Map.of() : Map.copyOf(options);
            items = Collections.unmodifiableMap(new LinkedHashMap<>(items));
            positions = positions == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(positions));
        }

        public List<CollectorItem> resolve(Map<String, CollectorItem> catalog) {
            List<CollectorItem> result = new ArrayList<>();
            items.forEach((name, quantity) -> {
                CollectorItem item = catalog.get(name);
                if (item != null && quantity != null && quantity > 0) {
                    var copy = item.withTarget(quantity);
                    copy.apply(options.get(name));
                    result.add(copy);
                }
            });
            return result;
        }
    }
}
