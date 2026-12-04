package ru.recoin.implement.features.modules.render.atmosphere;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.GroupSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SystemAtmosphereSettings {
    private static final Map<String, String> MODE_LABELS = Map.of(
            "dawn", "Рассвет", "dust", "Пыль", "snow", "Снег", "japan", "Япония",
            "autumn", "Осень", "fireflies", "Светлячки", "halloween", "Хэллоуин", "storm", "Гроза",
            "aurora", "Северное сияние");
    private final Map<Integer, Setting> values = new LinkedHashMap<>();
    private final Map<Integer, ColorSetting> colors = new LinkedHashMap<>();
    private final List<Setting> roots = new ArrayList<>();
    private final Map<String, GroupSetting> groups = new LinkedHashMap<>();
    private final SelectSetting mode;
    private SelectSetting quality;
    public final ColorSetting auroraPrimary = new ColorSetting("Основной цвет", "Цвет нижней кромки сияния").setColor(0xFF42F5AE);
    public final ColorSetting auroraSecondary = new ColorSetting("Второй цвет", "Цвет верхних переливов сияния").setColor(0xFF7085FF);
    public final ValueSetting auroraBrightness = new ValueSetting("Яркость", "Яркость светящихся лент").range(0, 200).setValue(100);
    public final ValueSetting auroraSpeed = new ValueSetting("Скорость переливов", "Скорость движения сияния").range(0, 200).setValue(35);
    public final ValueSetting auroraStars = new ValueSetting("Звёзды", "Количество и яркость звёзд").range(0, 100).setValue(45);
    public final ValueSetting auroraHaze = new ValueSetting("Дымка", "Холодная дымка у горизонта").range(0, 100).setValue(35);
    public final BooleanSetting auroraNight = new BooleanSetting("Ночное время", "Включать ночь для северного сияния").setValue(true);

    public SystemAtmosphereSettings() {
        JsonArray entries;
        try (var stream = getClass().getResourceAsStream("/assets/minecraft/atmosphere/systemdlc/settings.json")) {
            if (stream == null) throw new IllegalStateException("Missing SystemDLC atmosphere settings");
            entries = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonArray();
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to read SystemDLC atmosphere settings", exception);
        }
        JsonObject modeEntry = entries.get(0).getAsJsonObject();
        mode = new SelectSetting(modeEntry.get("label").getAsString(), modeEntry.get("description").getAsString())
                .value("Рассвет", "Пыль", "Снег", "Япония", "Осень", "Светлячки", "Хэллоуин", "Гроза", "Северное сияние")
                .selected("Рассвет");
        roots.add(mode);
        for (var element : entries) {
            JsonObject entry = element.getAsJsonObject();
            if (!entry.get("type").getAsString().equals("group")) continue;
            String key = entry.get("key").getAsString();
            GroupSetting group = new GroupSetting(entry.get("label").getAsString(), entry.get("description").getAsString(), false);
            group.visible(() -> groupVisible(key));
            groups.put(key, group);
        }
        Map<String, GroupSetting> scopes = new LinkedHashMap<>();
        for (var element : entries) {
            JsonObject entry = element.getAsJsonObject();
            String key = entry.get("key").getAsString();
            String type = entry.get("type").getAsString();
            if (key.equals("mode")) continue;
            if (type.equals("group")) {
                String scope = groupMode(key);
                GroupSetting parent = scopes.get(scope);
                if (parent == null) {
                    parent = new GroupSetting(MODE_LABELS.get(scope), "Настройки атмосферы «" + MODE_LABELS.get(scope) + "»", false)
                            .visible(() -> mode().equals(scope));
                    scopes.put(scope, parent);
                    roots.add(parent);
                }
                parent.settings(groups.get(key));
                continue;
            }
            String name = entry.get("label").getAsString();
            String description = entry.get("description").getAsString();
            int address = entry.get("nativeMemberOffset").getAsInt() + 0xF0;
            Setting setting;
            switch (type) {
                case "number" -> setting = new ValueSetting(name, description)
                        .range(entry.get("min").getAsFloat(), entry.get("max").getAsFloat())
                        .step(entry.get("step").getAsFloat()).setValue(entry.get("default").getAsFloat());
                case "boolean" -> setting = new BooleanSetting(name, description).setValue(entry.get("default").getAsBoolean());
                case "color" -> {
                    ColorSetting color = new ColorSetting(name, description).setColor(parseColor(entry.get("default").getAsString()));
                    colors.put(address, color);
                    setting = color;
                }
                case "toggle_color" -> {
                    BooleanSetting enabled = new BooleanSetting("Включено", description).setValue(entry.get("default").getAsBoolean());
                    ColorSetting color = new ColorSetting("Цвет", description).setColor(parseColor(entry.get("color").getAsString()));
                    values.put(address + 0xF0, enabled);
                    colors.put(address + 0x1E8, color);
                    setting = new GroupSetting(name, description, false).settings(enabled, color);
                }
                case "select" -> {
                    quality = new SelectSetting(name, description).value("Низкое", "Среднее", "Высокое").selected("Среднее");
                    setting = quality;
                }
                default -> throw new IllegalStateException("Unknown atmosphere setting: " + type);
            }
            values.put(address, setting);
            String parent = entry.has("parent") && !entry.get("parent").isJsonNull() ? entry.get("parent").getAsString() : null;
            if (parent != null) groups.get(parent).settings(setting);
            else {
                setting.setVisible(() -> rootVisible(key));
                roots.add(setting);
            }
        }
        roots.add(new GroupSetting("Северное сияние", "Настройки ночного неба и светящихся лент", false)
                .settings(auroraPrimary, auroraSecondary, auroraBrightness, auroraSpeed, auroraStars, auroraHaze, auroraNight)
                .visible(() -> kind() == 8));
    }

    private static int parseColor(String value) {
        return (int) Long.parseUnsignedLong(value.substring(2), 16);
    }

    public String mode() {
        String selected = mode.getSelected();
        for (var entry : MODE_LABELS.entrySet()) if (entry.getValue().equals(selected)) return entry.getKey();
        return switch (selected == null ? "" : selected) {
            case "Snow" -> "snow";
            case "Dust" -> "dust";
            case "Halloween" -> "halloween";
            default -> "dawn";
        };
    }

    public int kind() {
        return switch (mode()) {
            case "dust" -> 0;
            case "snow" -> 1;
            case "japan" -> 3;
            case "autumn" -> 4;
            case "fireflies" -> 5;
            case "halloween" -> 6;
            case "storm" -> 7;
            case "aurora" -> 8;
            default -> -1;
        };
    }

    public int quality() {
        return quality != null && quality.isSelected("Высокое") ? 2 : quality != null && quality.isSelected("Низкое") ? 0 : 1;
    }

    public float number(int address) {
        Setting setting = values.get(address);
        if (setting instanceof ValueSetting number) return number.getValue();
        throw new IllegalArgumentException("Unknown atmosphere numeric field: " + Integer.toHexString(address));
    }

    public float percent(int address) {
        return number(address) * 0.01F;
    }

    public boolean flag(int address) {
        Setting setting = values.get(address);
        if (setting instanceof BooleanSetting bool) return bool.isValue();
        throw new IllegalArgumentException("Unknown atmosphere boolean field: " + Integer.toHexString(address));
    }

    public int color(int address) {
        ColorSetting setting = colors.get(address);
        if (setting != null) return setting.getColor();
        throw new IllegalArgumentException("Unknown atmosphere color field: " + Integer.toHexString(address));
    }

    public Setting[] roots() {
        return roots.toArray(Setting[]::new);
    }

    public SelectSetting modeSetting() {
        return mode;
    }

    private boolean rootVisible(String key) {
        return switch (key) {
            case "density", "scatter_height", "god_rays", "softness", "dawn_color" -> kind() == -1;
            case "gusts" -> kind() == 6;
            case "quality" -> kind() == 6;
            default -> kind() != -1 && kind() != 8;
        };
    }

    private boolean groupVisible(String key) {
        return mode().equals(groupMode(key));
    }

    private static String groupMode(String key) {
        if (key.startsWith("halloween_")) return "halloween";
        if (key.startsWith("japan_")) return "japan";
        if (key.startsWith("autumn_")) return "autumn";
        return key.equals("storm") ? "storm" : "snow";
    }
}
