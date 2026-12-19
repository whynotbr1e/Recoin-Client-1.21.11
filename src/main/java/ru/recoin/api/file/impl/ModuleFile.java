package ru.recoin.api.file.impl;

import ru.recoin.api.file.SafeFile;
import com.google.gson.*;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.feature.draggable.DraggableRepository;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleRepository;
import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.api.file.ClientFile;
import ru.recoin.api.file.exception.FileLoadException;
import ru.recoin.api.file.exception.FileSaveException;
import ru.recoin.implement.features.modules.combat.killaura.rotation.frame.SpookyTestSmoothMode;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.HoweMineSmoothMode;
import ru.recoin.implement.features.modules.render.Hud;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ModuleFile extends ClientFile {
    private static final int LAYOUT_VERSION = 2;
    private static final String LEGACY_WARDEN_FLY_KEY = "autowarden test";
    private static final Map<String, String> WARDEN_FLY_SETTINGS = Map.of(
            "Анархия", "Анархия фарма",
            "Клан хом склада", "Клановый склад",
            "Хом для вардена", "Дом Вардена",
            "Сундук снабжения", "Табличка припасов",
            "Сундук для добычи", "Табличка добычи",
            "Информация на экране", "Статус в HUD",
            "Сундуки с табличками", "Метки сундуков");
    Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    ModuleRepository moduleRepository;
    DraggableRepository draggableRepository;
    JsonObject factoryDefaults;

    public ModuleFile(ModuleRepository moduleRepository, DraggableRepository draggableRepository) {
        super("autoCfg");
        this.moduleRepository = moduleRepository;
        this.draggableRepository = draggableRepository;
        this.factoryDefaults = createJsonObjectFromModules();
    }

    public void resetToFactoryDefaults() {
        updateModulesFromJsonObject(factoryDefaults);
    }

    public String exportJson() {
        return GSON.toJson(createJsonObjectFromModules());
    }

    public void importJson(String content) {
        if (content == null || content.length() > 4 * 1024 * 1024) {
            throw new IllegalArgumentException("Конфиг отсутствует или превышает 4 МБ");
        }
        JsonObject config;
        try {
            config = JsonParser.parseString(content).getAsJsonObject();
            boolean compatible = config.has(LEGACY_WARDEN_FLY_KEY) || moduleRepository.modules().stream()
                    .anyMatch(module -> config.has(module.getName().toLowerCase(java.util.Locale.ROOT)));
            if (!compatible) throw new IllegalArgumentException();
        } catch (RuntimeException error) {
            throw new IllegalArgumentException("Это не конфиг Recoin или формат несовместим");
        }
        JsonObject previous = createJsonObjectFromModules();
        try {
            updateModulesFromJsonObject(config);
        } catch (RuntimeException error) {
            updateModulesFromJsonObject(previous);
            throw new IllegalArgumentException("Не удалось применить конфиг: настройки восстановлены");
        }
    }

    @Override
    public void saveToFile(File path) throws FileSaveException {
        saveToFile(path, getName() + ".json");
    }

    @Override
    public Runnable prepareSave(File path) {
        JsonObject functionObject = createJsonObjectFromModules();
        File file = new File(path, getName() + ".json");
        return () -> {
            try {
                writeJsonToFile(functionObject, file);
            } catch (FileSaveException e) {
                ru.recoin.common.util.logger.LoggerUtil.error("Failed to auto-save modules: " + e.getMessage());
            }
        };
    }

    @Override
    public void loadFromFile(File path) throws FileLoadException {
        loadFromFile(path, getName() + ".json");
    }

    @Override
    public void saveToFile(File path, String fileName) throws FileSaveException {
        JsonObject functionObject = createJsonObjectFromModules();
        File file = new File(path, fileName);
        writeJsonToFile(functionObject, file);
        super.saveToFile(path, fileName);
    }

    @Override
    public void loadFromFile(File path, String fileName) throws FileLoadException {
        File file = new File(path, fileName);
        if (!file.exists()) return;
        JsonObject functionObject = readJsonFromFile(file);
        if (functionObject != null) {
            updateModulesFromJsonObject(functionObject);
        }
        super.loadFromFile(path, fileName);
    }

    private JsonObject createJsonObjectFromModules() {
        JsonObject functionObject = new JsonObject();
        for (Module module : moduleRepository.modules()) {
            JsonObject moduleObject = new JsonObject();
            moduleObject.addProperty("bind", module.getKey());
            moduleObject.addProperty("type", module.getType());
            moduleObject.addProperty("state", module.isState());
            module.settings().forEach(setting -> addSettingToJsonObject(moduleObject, setting));
            functionObject.add(module.getName().toLowerCase(), moduleObject);
        }

        for (AbstractDraggable draggable : draggableRepository.draggable()) {
            JsonObject draggableObject = new JsonObject();
            draggableObject.addProperty("posX", draggable.getPreferredX());
            draggableObject.addProperty("posY", draggable.getPreferredY());
            draggableObject.addProperty("scale", draggable.getElementScale());
            draggableObject.addProperty("layout", LAYOUT_VERSION);
            functionObject.add(draggable.getName().toLowerCase(), draggableObject);
        }

        return functionObject;
    }

    private void addSettingToJsonObject(JsonObject moduleObject, Setting setting) {
        if (setting instanceof BooleanSetting booleanSetting) {
            JsonObject booleanObject = new JsonObject();
            booleanObject.addProperty("value", booleanSetting.getConfiguredValue());
            booleanObject.addProperty("bind", booleanSetting.getKey());
            booleanObject.addProperty("type", booleanSetting.getType());
            moduleObject.add(setting.getName(), booleanObject);
        }
        if (setting instanceof ValueSetting valueSetting) {
            moduleObject.addProperty(setting.getName(), valueSetting.getConfiguredValue());
        }
        if (setting instanceof ColorSetting colorSetting) {
            moduleObject.addProperty(setting.getName(), colorSetting.getColor());
        }
        if (setting instanceof MultiColorSetting multiColorSetting) {
            JsonObject colorObject = new JsonObject();
            for (ColorSetting colorSetting : multiColorSetting.getAllColors()) {
                colorObject.addProperty(colorSetting.getName(), colorSetting.getColor());
            }
            moduleObject.add(setting.getName(), colorObject);
        }
        if (setting instanceof BindSetting bindSetting) {
            moduleObject.addProperty(setting.getName(), bindSetting.getKey());
        }
        if (setting instanceof TextSetting textSetting) {
            moduleObject.addProperty(setting.getName(), textSetting.getText());
        }
        if (setting instanceof SelectSetting selectSetting) {
            moduleObject.addProperty(setting.getName(), selectSetting.getConfiguredSelection());
        }
        if (setting instanceof MultiSelectSetting multiSelectSetting) {
            List<String> selected = multiSelectSetting.getConfiguredSelection();
            String selectedAsString = String.join(",", selected);
            moduleObject.addProperty(setting.getName(), selectedAsString);
        }
        if (setting instanceof GroupSetting groupSetting) {
            JsonObject groupObject = new JsonObject();
            groupObject.addProperty("state", groupSetting.isValue());
            for (Setting subSetting : groupSetting.getSubSettings()) {
                addSettingToJsonObject(groupObject, subSetting);
            }
            moduleObject.add(setting.getName(), groupObject);
        }
    }

    private void writeJsonToFile(JsonObject functionObject, File file) throws FileSaveException {
        try {
            SafeFile.write(file, writer -> {
                GSON.toJson(functionObject, writer);
                writer.flush();
            });
        } catch (IOException e) {
            throw new FileSaveException("Failed to save module to file", e);
        }
    }

    private JsonObject readJsonFromFile(File file) throws FileLoadException {
        if (!file.exists() || file.length() == 0) return null;
        try (FileReader reader = new FileReader(file)) {
            JsonElement element = JsonParser.parseReader(reader);
            if (element != null && element.isJsonObject()) {
                return element.getAsJsonObject();
            }
            file.delete();
            return null;
        } catch (IOException e) {
            throw new FileLoadException("Failed to load module from file", e);
        } catch (JsonSyntaxException | JsonIOException | IllegalStateException e) {
            file.delete();
            return null;
        }
    }

    private void updateModulesFromJsonObject(JsonObject functionObject) {
        for (Module module : moduleRepository.modules()) {
            JsonObject moduleObject = getModuleObject(functionObject, module);
            if (moduleObject == null) continue;

            if (!moduleObject.has("Время жизни")) {
                String oldLifetime = switch (module.getName()) {
                    case "HitBubble" -> "Длительность";
                    case "JumpCircle" -> "Duration";
                    default -> null;
                };
                if (oldLifetime != null && moduleObject.has(oldLifetime)) {
                    moduleObject.add("Время жизни", moduleObject.get(oldLifetime));
                }
            }

            if (moduleObject.has("bind")) module.setKey(moduleObject.get("bind").getAsInt());
            if (moduleObject.has("type")) module.setType(moduleObject.get("type").getAsInt());
            // AncientBot's first activation prints the configured homes and chest labels.
            boolean guideUsesSettings = module instanceof ru.recoin.implement.features.modules.misc.AncientBot;
            if (!guideUsesSettings && moduleObject.has("state")) module.setState(moduleObject.get("state").getAsBoolean());
            module.settings().forEach(setting -> updateSettingFromJsonObject(moduleObject, setting));
            if (guideUsesSettings && moduleObject.has("state")) module.setState(moduleObject.get("state").getAsBoolean());
            if (module instanceof Hud hud) {
                // Custom is saved as a theme but isn't a selectable preset.
                JsonElement theme = moduleObject.get(hud.themeSetting.getName());
                if (theme != null && theme.isJsonPrimitive()
                        && ("Custom".equals(theme.getAsString()) || hud.themeSetting.getList().contains(theme.getAsString()))) {
                    hud.applyThemePreset(theme.getAsString());
                } else {
                    hud.themeColor();
                }
            }
            if (module instanceof ru.recoin.implement.features.modules.misc.AnyDesk anyDesk) {
                anyDesk.loadConfig(moduleObject);
            }
        }

        for (AbstractDraggable draggable : draggableRepository.draggable()) {
            JsonObject draggableObject = functionObject.getAsJsonObject(draggable.getName().toLowerCase());
            if (draggableObject == null) continue;

            if (draggableObject.has("posX") && draggableObject.has("posY")) {
                draggable.setX(draggableObject.get("posX").getAsInt());
                draggable.setY(draggableObject.get("posY").getAsInt());
            }
            if (draggableObject.has("scale")) {
                draggable.setElementScale(draggableObject.get("scale").getAsFloat());
            }
        }

        String ancientHud = ru.recoin.implement.features.draggables.AncientBotHud.NAME;
        if (!functionObject.has(ancientHud.toLowerCase())) {
            var hud = ru.recoin.implement.features.modules.render.Hud.getInstance();
            if (hud != null && !hud.interfaceSettings.isSelected(ancientHud)) {
                hud.interfaceSettings.getSelected().add(ancientHud);
            }
        }
        if (!functionObject.has(ru.recoin.implement.features.draggables.WardenFlyHud.NAME.toLowerCase())) {
            ru.recoin.implement.features.modules.misc.WardenFly wardenFly =
                    ru.recoin.implement.features.modules.misc.WardenFly.getInstance();
            ru.recoin.implement.features.modules.render.Hud hud =
                    ru.recoin.implement.features.modules.render.Hud.getInstance();
            if (wardenFly != null && wardenFly.isShowHud() && hud != null
                    && !hud.interfaceSettings.isSelected(ru.recoin.implement.features.draggables.WardenFlyHud.NAME)) {
                hud.interfaceSettings.getSelected().add(ru.recoin.implement.features.draggables.WardenFlyHud.NAME);
            }
        }
    }

    private JsonObject getModuleObject(JsonObject functionObject, Module module) {
        String moduleName = module.getName().toLowerCase();
        JsonObject moduleObject = functionObject.getAsJsonObject(moduleName);
        if ("attack aura".equals(moduleName) && moduleObject != null
                && !moduleObject.has("Correction Type") && moduleObject.has("Move correction")
                && moduleObject.get("Move correction").isJsonObject()) {
            JsonObject previousCorrection = moduleObject.getAsJsonObject("Move correction");
            if (previousCorrection.has("Correction Type")) {
                moduleObject = moduleObject.deepCopy();
                moduleObject.add("Correction Type", previousCorrection.get("Correction Type").deepCopy());
            }
        }
        if ("clickaction".equals(moduleName) && (moduleObject == null || !moduleObject.has("AutoDebuff"))) {
            JsonObject previous = functionObject.getAsJsonObject("serverhelper");
            if (previous != null && previous.has("AutoDebuff")) {
                moduleObject = moduleObject == null ? new JsonObject() : moduleObject.deepCopy();
                moduleObject.add("AutoDebuff", previous.get("AutoDebuff").deepCopy());
            }
        }
        if (moduleObject == null && "interface".equals(moduleName)) {
            moduleObject = functionObject.getAsJsonObject("hud");
        }
        if (moduleObject == null && "wardenfly".equals(moduleName)) {
            JsonObject previous = functionObject.getAsJsonObject(LEGACY_WARDEN_FLY_KEY);
            if (previous != null) {
                JsonObject migrated = previous.deepCopy();
                WARDEN_FLY_SETTINGS.forEach((oldName, newName) -> {
                    if (previous.has(oldName) && !migrated.has(newName)) {
                        migrated.add(newName, previous.get(oldName));
                    }
                });
                moduleObject = migrated;
            }
        }
        if (moduleObject != null && "targetesp".equals(moduleName) && moduleObject.has("Ghost Type")
                && moduleObject.get("Ghost Type").isJsonPrimitive()
                && "Красный".equals(moduleObject.get("Ghost Type").getAsString())) {
            moduleObject = moduleObject.deepCopy();
            moduleObject.addProperty("Ghost Type", "Вид 2");
            if (!moduleObject.has("Red Ghosts")) moduleObject.addProperty("Red Ghosts", true);
        }
        if (moduleObject == null && "saturation".equals(moduleName)) {
            JsonObject previous = functionObject.getAsJsonObject("contrast");
            if (previous != null) {
                moduleObject = previous.deepCopy();
                if (!moduleObject.has("Насыщенность") && moduleObject.has("Strength")) {
                    float value = moduleObject.get("Strength").getAsFloat();
                    moduleObject.addProperty("Насыщенность", Math.max(0.0F, Math.min(3.0F, 1.0F + value / 100.0F)));
                }
            }
        }
        return moduleObject;
    }

    private void updateSettingFromJsonObject(JsonObject moduleObject, Setting setting) {
        JsonElement settingElement = moduleObject.get(setting.getName());
        if (settingElement == null) {
            String previousName = switch (setting.getName()) {
                case "Репортить обидчиков" -> "Репортить киллеров";
                case "Compact ServerHelper Binds Style" -> "Nursultan ServerHelper Binds Style";
                case "Compact Watermark Parts" -> "Nursultan Watermark Parts";
                case "Custom Effect Color" -> "Pulse Custom Color";
                case "Effect Color" -> "Pulse Color";
                case "Effect Sound" -> "Pulse Sound";
                default -> null;
            };
            if (previousName != null) settingElement = moduleObject.get(previousName);
        }
        if (settingElement == null || settingElement.isJsonNull()) return;

        if (setting instanceof GroupSetting groupSetting) {
            if (!settingElement.isJsonObject()) {
                return;
            }

            JsonObject groupObject = settingElement.getAsJsonObject();

            if (groupObject.has("state")) {
                groupSetting.setValue(groupObject.get("state").getAsBoolean());
                String enabledName = switch (groupSetting.getName()) {
                    case "Мечи" -> "Включить мечи";
                    case "Булавы" -> "Включить булавы";
                    default -> "";
                };
                if (!groupSetting.isCheckbox() && !groupObject.has(enabledName)
                        && groupSetting.getSubSetting(enabledName) instanceof BooleanSetting enabled) {
                    enabled.setValue(groupSetting.isValue());
                }
            }
            for (Setting subSetting : groupSetting.getSubSettings()) {
                updateSettingFromJsonObject(groupObject, subSetting);
            }
            return;
        }

        if (setting instanceof MultiColorSetting multiColorSetting) {
            if (!settingElement.isJsonObject()) {
                return;
            }

            JsonObject colorObject = settingElement.getAsJsonObject();
            for (ColorSetting colorSetting : multiColorSetting.getAllColors()) {
                JsonElement colorElement = colorObject.get(colorSetting.getName());
                if (colorElement != null && colorElement.isJsonPrimitive()) {
                    colorSetting.setColor(colorElement.getAsInt());
                }
            }
            return;
        }

        if (setting instanceof BooleanSetting booleanSetting) {
            if (settingElement.isJsonObject()) {
                JsonObject booleanObject = settingElement.getAsJsonObject();
                if (booleanObject.has("value")) booleanSetting.setValue(booleanObject.get("value").getAsBoolean());
                if (booleanObject.has("bind")) booleanSetting.setKey(booleanObject.get("bind").getAsInt());
                if (booleanObject.has("type")) booleanSetting.setType(booleanObject.get("type").getAsInt());
            } else if (settingElement.isJsonPrimitive()) {
                booleanSetting.setValue(settingElement.getAsBoolean());
            }
            return;
        }

        if (!settingElement.isJsonPrimitive()) {
            return;
        }

        if (setting instanceof ValueSetting valueSetting) {
            valueSetting.setValue(settingElement.getAsFloat());
        }
        if (setting instanceof ColorSetting colorSetting) {
            colorSetting.setColor(settingElement.getAsInt());
        }
        if (setting instanceof BindSetting bindSetting) {
            bindSetting.setKey(settingElement.getAsInt());
        }
        if (setting instanceof TextSetting textSetting) {
            textSetting.setText(settingElement.getAsString());
        }
        if (setting instanceof SelectSetting selectSetting) {
            String selected = settingElement.getAsString();
            if ("Режим сервера".equals(setting.getName())
                    && selectSetting.getList().equals(List.of("FunTime", "SpookyTime"))
                    && ("FunTime Classic".equals(selected) || "FunTime Nightix".equals(selected))) {
                selected = "FunTime";
            }
            if (("Nursultan HUD".equals(selected) || "Compact HUD".equals(selected)) && selectSetting.getList().contains("Блюр")) {
                selected = "Блюр";
            } else if ("Ghost Type".equals(setting.getName()) && "Вид 4 (Debuda)".equals(selected)) {
                selected = "Вид 4";
            } else if ("Jump Mode".equals(setting.getName()) && "Debuda".equals(selected)) {
                selected = "Instant";
            } else if ("Питомец".equals(setting.getName()) && "Клод Recoin".equals(selected)
                    && selectSetting.getList().contains("Клод")) {
                selected = "Клод";
            } else if ("Wind Charge Type".equals(setting.getName()) && "FunTime".equals(selected)
                    && selectSetting.getList().contains("WindHop")) {
                selected = "WindHop";
            } else if ("Bypass".equals(setting.getName())
                    && selectSetting.getList().equals(List.of("Default", "Vanilla"))) {
                selected = "Vanilla".equalsIgnoreCase(selected) ? "Vanilla" : "Default";
            } else if ("Sprint Reset".equals(setting.getName()) && selectSetting.getList().contains("Packet")) {
                selected = switch (selected) {
                    case "Old" -> "Legit";
                    case "TEST" -> "Fast";
                    case "SpookyTime", "New" -> "Off";
                    default -> selected;
                };
            } else if ("Mode".equals(setting.getName())
                    && selectSetting.getList().equals(List.of("Normal", "Universal", "HolyTime/BigCraft", "SpookyTime"))) {
                selected = switch (selected) {
                    case "SpookyTime Old", "SpookyTime Test", "Test", "test" -> "SpookyTime";
                    default -> selected;
                };
            } else if ("Mode".equals(setting.getName())
                    && selectSetting.getList().equals(List.of("Normal", "Universal"))
                    && ("RW 1.16".equals(selected) || "RW 1.21".equals(selected))) {
                selected = "Normal";
            } else if ("Rotation Type".equals(setting.getName())) {
                selected = switch (selected) {
                    case "Shard 1" -> "HolyFake";
                    case "Shard", "Shard 2" -> "Shard Old";
                    case "AI", "FunTime (AI)" -> "Neuro";
                    case "ShardSecret" -> HoweMineSmoothMode.MODE;
                    case "test", "Test", "Shard Test", "Mimical", "Human" -> selectSetting.getList().getFirst();
                    case "Spooky Test", "HolyTime/BigCraft", "spookytime all" -> SpookyTestSmoothMode.NAME;
                    default -> selected;
                };
            }
            if ("Type".equals(setting.getName()) && selectSetting.getList().contains("Type 18")) {
                int oldIndex = List.of("Default", "Puk", "Pum", "DeltaPuk", "Cin", "Tutu", "Bubbles",
                        "Classic", "Slide", "Droplet", "Heavy", "Pop", "VL", "On-Off", "Client").indexOf(selected);
                if (oldIndex >= 0) selected = "Type " + (oldIndex + 4);
            }
            if (selectSetting.getList().contains(selected)) {
                selectSetting.setSelected(selected);
            }
        }
        if (setting instanceof MultiSelectSetting multiSelectSetting) {
            String asString = settingElement.getAsString();
            List<String> selectedList = new ArrayList<>(Arrays.asList(asString.split(",")));
            selectedList.removeIf(s -> !multiSelectSetting.getList().contains(s));
            multiSelectSetting.setSelected(selectedList);
        }
    }
}
