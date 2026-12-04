package ru.recoin.implement.features.modules.render.cosmetics.custom;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.MinecraftClient;
import ru.recoin.common.util.logger.LoggerUtil;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public final class UserCosmeticRepository {
    public static final String PREFIX = "» ";
    private static final UserCosmeticRepository INSTANCE = new UserCosmeticRepository();

    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final Map<String, UserCosmetic> models = new LinkedHashMap<>();
    private final Map<String, String> files = new HashMap<>();
    private volatile Map<String, UserCosmetic> lookup = Map.of();
    private volatile boolean loaded;
    private final Map<String, ImportedModel> importedModels = new ConcurrentHashMap<>();
    private final Map<String, String> importErrors = new ConcurrentHashMap<>();
    private static final ImportedModel EMPTY_MODEL = new ImportedModel(new float[0][], List.of(), Map.of());
    private static final String BUILTIN_PREFIX = "builtin:";
    private static final Map<String, UserCosmetic> BUILTIN = Map.of(
            "Anchor Mace", builtinMace("Anchor Mace", "anchor_mace"),
            "Bell Mace", builtinMace("Bell Mace", "bell_mace"),
            "Brazier Mace", builtinMace("Brazier Mace", "brazier_mace"),
            "Geode Mace", builtinMace("Geode Mace", "geode_mace"),
            "Jester Mace", builtinMace("Jester Mace", "jester_mace"),
            "Lollipop Mace", builtinMace("Lollipop Mace", "lollipop_mace"),
            "Mushroom Mace", builtinMace("Mushroom Mace", "mushroom_mace"),
            "Skull Mace", builtinMace("Skull Mace", "skull_mace"),
            "Solar Mace", builtinMace("Solar Mace", "solar_mace"),
            "Urchin Mace", builtinMace("Urchin Mace", "urchin_mace")
    );

    private UserCosmeticRepository() {
    }

    private static UserCosmetic builtinMace(String name, String resource) {
        UserCosmetic cosmetic = new UserCosmetic(name, UserCosmeticType.MACE);
        cosmetic.model = BUILTIN_PREFIX + resource;
        return cosmetic;
    }

    public static UserCosmeticRepository getInstance() {
        return INSTANCE;
    }

    public File directory() {
        return new File(new File(MinecraftClient.getInstance().runDirectory, "recoin"), "cosmetics");
    }

    public Path modelsDirectory() {
        return directory().toPath().resolve("models");
    }

    public ImportedModel imported(UserCosmetic cosmetic) {
        String path = cosmetic == null ? null : cosmetic.model;
        if (path == null) return null;
        ImportedModel cached = importedModels.get(path);
        if (cached == null) {
            synchronized (importedModels) {
                cached = importedModels.get(path);
                if (cached == null) {
                    cached = loadImported(path);
                    importedModels.put(path, cached);
                }
            }
        }
        return cached.isEmpty() ? null : cached;
    }

    public String importError(UserCosmetic cosmetic) {
        return cosmetic == null || cosmetic.model == null ? null : importErrors.get(cosmetic.model);
    }

    public synchronized UserCosmetic importModel(Path source, UserCosmeticType type) throws IOException {
        ensureLoaded();
        if (!Files.isRegularFile(source)) throw new IOException("Файл не найден");
        if (!ImportedModelLoader.isSupported(source)) throw new IOException("Нужен файл .bbmodel или .json из Blockbench");
        ImportedModelLoader.load(source);
        String fileName = source.getFileName().toString();
        String base = fileName.substring(0, fileName.lastIndexOf('.'));
        String folderBase = base.replaceAll("[^\\p{L}\\p{N} _-]", "_").strip();
        if (folderBase.isEmpty()) folderBase = "model";
        Path root = modelsDirectory();
        String folder = folderBase;
        int index = 2;
        while (Files.exists(root.resolve(folder))) folder = folderBase + "_" + index++;
        Path target = root.resolve(folder);
        Files.createDirectories(target);
        Files.copy(source, target.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
        for (Path texture : ImportedModelLoader.textureFiles(source)) {
            Files.copy(texture, target.resolve(texture.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING);
        }
        UserCosmetic cosmetic = new UserCosmetic(base.isBlank() ? type.getTitle() : base, type);
        cosmetic.model = folder + "/" + fileName;
        return get(save(cosmetic, null));
    }

    public synchronized void reloadImported() {
        synchronized (importedModels) {
            for (ImportedModel model : importedModels.values()) model.release();
            importedModels.clear();
            importErrors.clear();
        }
    }

    private ImportedModel loadImported(String path) {
        if (path.startsWith(BUILTIN_PREFIX)) {
            try {
                return ImportedModelLoader.loadWardrobe(path.substring(BUILTIN_PREFIX.length()));
            } catch (Exception exception) {
                importErrors.put(path, exception.getMessage() == null ? "Ошибка загрузки" : exception.getMessage());
                LoggerUtil.error("Unable to load builtin cosmetic " + path, exception);
                return EMPTY_MODEL;
            }
        }
        Path root = modelsDirectory().toAbsolutePath().normalize();
        Path file = root.resolve(path).normalize();
        try {
            if (!file.startsWith(root)) throw new IOException("Неверный путь модели");
            ImportedModel model = ImportedModelLoader.load(file);
            importErrors.remove(path);
            return model;
        } catch (Exception exception) {
            importErrors.put(path, exception.getMessage() == null ? "Ошибка загрузки" : exception.getMessage());
            LoggerUtil.error("Unable to load imported cosmetic " + path, exception);
            return EMPTY_MODEL;
        }
    }

    private void deleteImported(UserCosmetic cosmetic) {
        if (cosmetic == null || cosmetic.model == null) return;
        ImportedModel model = importedModels.remove(cosmetic.model);
        if (model != null) model.release();
        int slash = cosmetic.model.indexOf('/');
        if (slash <= 0) return;
        Path root = modelsDirectory().toAbsolutePath().normalize();
        Path folder = root.resolve(cosmetic.model.substring(0, slash)).normalize();
        if (!folder.startsWith(root) || folder.equals(root) || !Files.isDirectory(folder)) return;
        try (Stream<Path> stream = Files.walk(folder)) {
            for (Path path : stream.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        } catch (Exception exception) {
            LoggerUtil.error("Unable to delete imported cosmetic " + cosmetic.model, exception);
        }
    }

    public synchronized void reload() {
        reloadImported();
        models.clear();
        files.clear();
        File[] list = directory().listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".json"));
        if (list != null) {
            Arrays.sort(list);
            for (File file : list) {
                try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
                    UserCosmetic model = gson.fromJson(reader, UserCosmetic.class);
                    if (model == null || !model.sanitize()) continue;
                    String key = key(model.name);
                    if (models.containsKey(key)) continue;
                    models.put(key, model);
                    files.put(key, file.getName());
                } catch (Exception exception) {
                    LoggerUtil.error("Unable to read user cosmetic " + file.getName(), exception);
                }
            }
        }
        loaded = true;
        rebuildLookup();
    }

    public synchronized List<UserCosmetic> list(UserCosmeticType type) {
        ensureLoaded();
        List<UserCosmetic> result = new ArrayList<>();
        for (UserCosmetic model : models.values()) {
            if (model.type == type) result.add(model);
        }
        result.sort(Comparator.comparing(model -> model.name.toLowerCase(Locale.ROOT)));
        return result;
    }

    public synchronized List<String> displayNames(UserCosmeticType type) {
        List<String> names = new ArrayList<>();
        for (UserCosmetic model : list(type)) names.add(model.displayName());
        return names;
    }

    public UserCosmetic find(String value, UserCosmeticType type) {
        if (value == null) return null;
        UserCosmetic builtin = BUILTIN.get(value);
        if (builtin != null) return type == null || builtin.type == type ? builtin : null;
        if (!value.startsWith(PREFIX)) return null;
        if (!loaded) {
            synchronized (this) {
                ensureLoaded();
            }
        }
        UserCosmetic model = lookup.get(value);
        return model != null && (type == null || model.type == type) ? model : null;
    }

    public synchronized UserCosmetic get(String name) {
        ensureLoaded();
        return name == null ? null : models.get(key(name));
    }

    public synchronized String uniqueName(String base, String ignoredName) {
        ensureLoaded();
        String clean = base == null || base.isBlank() ? "Модель" : base.strip();
        if (clean.length() > 28) clean = clean.substring(0, 28).strip();
        String ignoredKey = ignoredName == null ? null : key(ignoredName);
        String candidate = clean;
        int index = 2;
        while (models.containsKey(key(candidate)) && !key(candidate).equals(ignoredKey)) {
            candidate = clean + " " + index++;
        }
        return candidate;
    }

    public synchronized String save(UserCosmetic edited, String previousName) {
        ensureLoaded();
        UserCosmetic stored = edited.copy();
        stored.sanitize();
        stored.name = uniqueName(stored.name, previousName);
        String key = key(stored.name);
        String previousKey = previousName == null ? null : key(previousName);
        String fileName = files.get(previousKey != null ? previousKey : key);
        if (previousKey != null && !previousKey.equals(key)) {
            models.remove(previousKey);
            String oldFile = files.remove(previousKey);
            if (oldFile != null) delete(oldFile);
            fileName = null;
        }
        if (fileName == null) fileName = fileName(stored.name);
        try {
            File directory = directory();
            Files.createDirectories(directory.toPath());
            Path target = directory.toPath().resolve(fileName);
            Path temp = target.resolveSibling(fileName + ".tmp");
            Files.writeString(temp, gson.toJson(stored), StandardCharsets.UTF_8);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception exception) {
            LoggerUtil.error("Unable to save user cosmetic " + stored.name, exception);
        }
        models.put(key, stored);
        files.put(key, fileName);
        rebuildLookup();
        return stored.name;
    }

    public synchronized void remove(String name) {
        ensureLoaded();
        if (name == null) return;
        String key = key(name);
        deleteImported(models.remove(key));
        String file = files.remove(key);
        if (file != null) delete(file);
        rebuildLookup();
    }

    private void ensureLoaded() {
        if (!loaded) reload();
    }

    private void rebuildLookup() {
        Map<String, UserCosmetic> next = new HashMap<>();
        for (UserCosmetic model : models.values()) next.put(model.displayName(), model);
        lookup = Map.copyOf(next);
    }

    private void delete(String fileName) {
        try {
            Files.deleteIfExists(directory().toPath().resolve(fileName));
        } catch (Exception exception) {
            LoggerUtil.error("Unable to delete user cosmetic " + fileName, exception);
        }
    }

    private String fileName(String name) {
        String base = name.replaceAll("[^\\p{L}\\p{N} _-]", "_").strip();
        if (base.isEmpty()) base = "model";
        String candidate = base + ".json";
        int index = 2;
        while (files.containsValue(candidate) || new File(directory(), candidate).exists()) {
            candidate = base + "_" + index++ + ".json";
        }
        return candidate;
    }

    private static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }
}
