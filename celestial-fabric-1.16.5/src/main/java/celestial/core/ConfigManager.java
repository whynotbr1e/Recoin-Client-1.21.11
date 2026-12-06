package celestial.core;

import celestial.CelestialClient;
import celestial.modules.render.Notifications;
import celestial.render.HudWidget;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path dir;

    public ConfigManager() {
        this.dir = FabricLoader.getInstance().getConfigDir().resolve("celestial").resolve("configs");
        try {
            Files.createDirectories(dir);
        } catch (IOException ignored) {
        }
    }

    public Path getDir() {
        return dir;
    }

    public List<String> listConfigs() {
        List<String> list = new ArrayList<>();
        try {
            if (!Files.exists(dir)) return list;
            Files.list(dir).forEach(p -> {
                String fn = p.getFileName().toString();
                if (fn.endsWith(".json")) {
                    list.add(fn.substring(0, fn.length() - 5));
                }
            });
        } catch (IOException ignored) {
        }
        Collections.sort(list);
        return list;
    }

    public void save(String name) {
        save(name, true);
    }

    public void save(String name, boolean notify) {
        if (name == null || name.trim().isEmpty()) name = "default";
        JsonObject root = new JsonObject();
        root.addProperty("theme", CelestialClient.INSTANCE.themeManager.getCurrent().name);
        root.addProperty("customPrimary", CelestialClient.INSTANCE.themeManager.custom.primary);
        root.addProperty("customSecondary", CelestialClient.INSTANCE.themeManager.custom.secondary);

        JsonArray friendsArr = new JsonArray();
        for (String f : CelestialClient.INSTANCE.friendManager.getAll()) friendsArr.add(f);
        root.add("friends", friendsArr);

        JsonObject modulesObj = new JsonObject();
        for (Module m : CelestialClient.INSTANCE.moduleManager.getAll()) {
            JsonObject mObj = new JsonObject();
            mObj.addProperty("enabled", m.isEnabled());
            mObj.addProperty("key", m.getKey());
            JsonObject sObj = new JsonObject();
            for (Setting<?> s : m.getSettings()) {
                sObj.add(s.name, s.serialize());
            }
            mObj.add("settings", sObj);
            modulesObj.add(m.name, mObj);
        }
        root.add("modules", modulesObj);

        JsonObject hudObj = new JsonObject();
        for (HudWidget w : CelestialClient.INSTANCE.hudManager.getWidgets()) {
            JsonObject wObj = new JsonObject();
            wObj.addProperty("x", w.x);
            wObj.addProperty("y", w.y);
            hudObj.add(w.id, wObj);
        }
        root.add("hud", hudObj);

        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve(name + ".json"), GSON.toJson(root).getBytes(StandardCharsets.UTF_8));
            if (notify) {
                Notifications.push("Configs", "Конфиг '" + name + "' сохранён", Notifications.Type.SUCCESS);
            }
        } catch (IOException ignored) {
        }
    }

    public boolean load(String name) {
        if (name == null || name.trim().isEmpty()) name = "default";
        Path file = dir.resolve(name + ".json");
        if (!Files.isRegularFile(file)) return false;
        try {
            String raw = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            JsonObject root = new JsonParser().parse(raw).getAsJsonObject();
            if (root.has("customPrimary")) CelestialClient.INSTANCE.themeManager.custom.primary = root.get("customPrimary").getAsInt();
            if (root.has("customSecondary")) CelestialClient.INSTANCE.themeManager.custom.secondary = root.get("customSecondary").getAsInt();
            if (root.has("theme")) CelestialClient.INSTANCE.themeManager.setByName(root.get("theme").getAsString());

            if (root.has("friends") && root.get("friends").isJsonArray()) {
                for (JsonElement e : root.getAsJsonArray("friends")) {
                    CelestialClient.INSTANCE.friendManager.add(e.getAsString());
                }
            }

            if (root.has("modules") && root.get("modules").isJsonObject()) {
                JsonObject modulesObj = root.getAsJsonObject("modules");
                for (Module m : CelestialClient.INSTANCE.moduleManager.getAll()) {
                    if (!modulesObj.has(m.name)) continue;
                    JsonObject mObj = modulesObj.getAsJsonObject(m.name);
                    if (mObj.has("key")) m.setKey(mObj.get("key").getAsInt());
                    if (mObj.has("settings") && mObj.get("settings").isJsonObject()) {
                        JsonObject sObj = mObj.getAsJsonObject("settings");
                        for (Setting<?> s : m.getSettings()) {
                            if (sObj.has(s.name)) s.deserialize(sObj.get(s.name));
                        }
                    }
                    if (mObj.has("enabled")) m.setEnabled(mObj.get("enabled").getAsBoolean(), false);
                }
            }

            if (root.has("hud") && root.get("hud").isJsonObject()) {
                JsonObject hudObj = root.getAsJsonObject("hud");
                for (HudWidget w : CelestialClient.INSTANCE.hudManager.getWidgets()) {
                    if (!hudObj.has(w.id)) continue;
                    JsonObject wObj = hudObj.getAsJsonObject(w.id);
                    if (wObj.has("x")) w.x = wObj.get("x").getAsFloat();
                    if (wObj.has("y")) w.y = wObj.get("y").getAsFloat();
                }
            }
            Notifications.push("Configs", "Конфиг '" + name + "' загружен", Notifications.Type.SUCCESS);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public boolean delete(String name) {
        try {
            boolean ok = Files.deleteIfExists(dir.resolve(name + ".json"));
            if (ok) Notifications.push("Configs", "Конфиг '" + name + "' удалён", Notifications.Type.INFO);
            return ok;
        } catch (IOException ignored) {
            return false;
        }
    }
}
