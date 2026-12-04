package ru.recoin.common.script.mcp;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import hex.script.api.Setting;
import net.minecraft.client.MinecraftClient;
import ru.recoin.common.script.LoadedScript;
import ru.recoin.common.script.ScriptFiles;
import ru.recoin.common.script.ScriptJar;
import ru.recoin.common.script.ScriptLog;
import ru.recoin.common.script.ScriptPaths;
import ru.recoin.common.script.ScriptRuntime;
import ru.recoin.common.script.ScriptSettingsStore;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;

public final class McpTools {
    private static final Gson GSON = new Gson();
    private static final java.time.format.DateTimeFormatter TIME = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss");
    private final Map<String, Tool> tools = new LinkedHashMap<>();
    private final java.util.ArrayDeque<Call> recent = new java.util.ArrayDeque<>();

    McpTools() {
        add("scripts_list", "Список загруженных скриптов: имя, файл, включён ли, упал ли, описание, число настроек.", schema(), args -> main(this::scripts));
        add("script_read", "Исходники и список ресурсов скрипта. name — имя скрипта или имя файла без расширения.",
                schema(property("name", "string", "Имя скрипта"), "name"), args -> main(() -> read(text(args, "name"))));
        add("script_write", """
                Записать файлы скрипта и сразу перезагрузить скрипты. Если скрипт — одиночный .java в папке scripts
                (или нового скрипта ещё нет и передан один .java без ресурсов), пишется файл scripts/<Имя>.java, где имя
                файла должно совпадать с public-классом. Иначе правится jar: пути java/pkg/Foo.java (или pkg/Foo.java)
                для исходников и resources/... для ресурсов, остальное содержимое jar сохраняется.
                Возвращает ошибки компиляции этого скрипта и новые строки консоли.""",
                schema(property("name", "string", "Имя скрипта или файла без расширения"),
                        property("files", "object", "Объект путь → содержимое файла (текст)"),
                        array("remove", "Пути, которые удалить из jar"), "name", "files"),
                args -> main(() -> write(text(args, "name"), args.getAsJsonObject("files"), args.has("remove") ? args.getAsJsonArray("remove") : new JsonArray())));
        add("scripts_reload", "Перезагрузить все скрипты из папки scripts. Возвращает число загруженных и проблемы компиляции.",
                schema(), args -> main(this::reload));
        add("script_toggle", "Включить или выключить скрипт.",
                schema(property("name", "string", "Имя скрипта"), property("enabled", "boolean", "true — включить"), "name", "enabled"),
                args -> main(() -> toggle(text(args, "name"), args.get("enabled").getAsBoolean())));
        add("script_settings", "Настройки скрипта: id, имя, тип, текущее значение, видимость.",
                schema(property("name", "string", "Имя скрипта"), "name"), args -> main(() -> settings(text(args, "name"))));
        add("script_setting_set", "Задать значение настройки скрипта по id. Значение — строка в том виде, в каком его отдаёт script_settings.",
                schema(property("name", "string", "Имя скрипта"), property("id", "string", "id настройки"),
                        property("value", "string", "Новое значение"), "name", "id", "value"),
                args -> main(() -> setting(text(args, "name"), text(args, "id"), text(args, "value"))));
        add("console_read", "Журнал консоли скриптов. since — строки с seq больше указанного, limit — не больше N последних, level — info|warn|error.",
                schema(property("since", "integer", "Последний уже прочитанный seq"), property("limit", "integer", "Максимум строк"),
                        property("level", "string", "Фильтр уровня")),
                args -> console(args.has("since") ? args.get("since").getAsLong() : 0L, args.has("limit") ? args.get("limit").getAsInt() : 200,
                        args.has("level") ? args.get("level").getAsString() : ""));
        add("console_clear", "Очистить консоль скриптов.", schema(), args -> {
            ScriptLog.INSTANCE.clear();
            JsonObject result = new JsonObject();
            result.addProperty("cleared", true);
            return result;
        });
        add("api_docs", "Справка по API скриптов. Без path — гайд и список файлов исходников SDK; с path — текст файла (например hex/script/api/Script.java).",
                schema(property("path", "string", "Путь внутри script-api-sources.jar")), args -> docs(args.has("path") ? args.get("path").getAsString() : ""));
        add("client_state", "Состояние клиента: игрок, сервер, позиция, здоровье, открытый экран, активные скрипты.", schema(), args -> main(this::state));
    }

    JsonObject list() {
        JsonArray array = new JsonArray();
        for (Tool tool : tools.values()) {
            JsonObject description = new JsonObject();
            description.addProperty("name", tool.name);
            description.addProperty("description", tool.description);
            description.add("inputSchema", tool.schema);
            array.add(description);
        }
        JsonObject result = new JsonObject();
        result.add("tools", array);
        return result;
    }

    JsonObject call(JsonObject params) {
        if (!params.has("name")) throw new IllegalArgumentException("нужно имя инструмента");
        Tool tool = tools.get(params.get("name").getAsString());
        if (tool == null) throw new IllegalArgumentException("нет инструмента " + params.get("name").getAsString());
        JsonObject args = params.has("arguments") && params.get("arguments").isJsonObject() ? params.getAsJsonObject("arguments") : new JsonObject();
        String subject = args.has("name") && args.get("name").isJsonPrimitive() ? args.get("name").getAsString()
                : args.has("path") && args.get("path").isJsonPrimitive() ? args.get("path").getAsString() : "";
        try {
            JsonElement result = tool.handler.apply(args);
            String summary = subject;
            if (result.isJsonObject()) {
                JsonObject object = result.getAsJsonObject();
                if (object.has("problems") && object.get("problems").isJsonArray() && !object.getAsJsonArray("problems").isEmpty()) {
                    int count = object.getAsJsonArray("problems").size();
                    remember(tool.name, subject.isEmpty() ? "ошибок: " + count : subject + " · ошибок: " + count, false);
                    return content(GSON.toJson(result), false);
                }
                if (summary.isEmpty() && object.has("lines") && object.get("lines").isJsonArray()) summary = object.getAsJsonArray("lines").size() + " строк";
                if (summary.isEmpty() && object.has("scripts") && object.get("scripts").isJsonArray()) summary = object.getAsJsonArray("scripts").size() + " скриптов";
            }
            remember(tool.name, summary, true);
            return content(GSON.toJson(result), false);
        } catch (ToolError e) {
            remember(tool.name, e.getMessage(), false);
            return content(e.getMessage(), true);
        } catch (Throwable e) {
            Throwable cause = e.getCause() instanceof ToolError ? e.getCause() : e;
            String message = cause instanceof ToolError ? cause.getMessage() : cause.getClass().getSimpleName() + ": " + cause.getMessage();
            remember(tool.name, message, false);
            return content(message, true);
        }
    }

    private void remember(String tool, String summary, boolean ok) {
        synchronized (recent) {
            recent.addFirst(new Call(tool, summary == null ? "" : summary, ok, TIME.format(java.time.LocalTime.now())));
            while (recent.size() > 20) recent.removeLast();
        }
    }

    List<Call> recent() {
        synchronized (recent) {
            return new ArrayList<>(recent);
        }
    }

    public record Call(String tool, String summary, boolean ok, String time) {
    }

    private JsonObject content(String text, boolean error) {
        JsonObject part = new JsonObject();
        part.addProperty("type", "text");
        part.addProperty("text", text);
        JsonArray array = new JsonArray();
        array.add(part);
        JsonObject result = new JsonObject();
        result.add("content", array);
        result.addProperty("isError", error);
        return result;
    }

    private void add(String name, String description, JsonObject schema, Function<JsonObject, JsonElement> handler) {
        tools.put(name, new Tool(name, description, schema, handler));
    }

    private static JsonElement main(Supplier<JsonElement> body) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.isOnThread()) return body.get();
        try {
            return client.submit(body::get).get(20, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            if (e.getCause() instanceof ToolError error) throw error;
            throw new ToolError(e.getCause() == null ? e.getMessage() : e.getCause().getClass().getSimpleName() + ": " + e.getCause().getMessage());
        } catch (Exception e) {
            throw new ToolError("клиент не ответил: " + e.getMessage());
        }
    }

    private static String text(JsonObject args, String key) {
        if (!args.has(key) || args.get(key).isJsonNull()) throw new ToolError("нужен аргумент " + key);
        return args.get(key).getAsString();
    }

    private static JsonObject schema(Object... parts) {
        JsonObject properties = new JsonObject();
        JsonArray required = new JsonArray();
        for (Object part : parts) {
            if (part instanceof JsonObject property) properties.add(property.remove("__name").getAsString(), property);
            else if (part instanceof String name) required.add(name);
        }
        JsonObject schema = new JsonObject();
        schema.addProperty("type", "object");
        schema.add("properties", properties);
        if (!required.isEmpty()) schema.add("required", required);
        return schema;
    }

    private static JsonObject property(String name, String type, String description) {
        JsonObject property = new JsonObject();
        property.addProperty("__name", name);
        property.addProperty("type", type);
        property.addProperty("description", description);
        return property;
    }

    private static JsonObject array(String name, String description) {
        JsonObject property = new JsonObject();
        property.addProperty("__name", name);
        property.addProperty("type", "array");
        property.addProperty("description", description);
        JsonObject items = new JsonObject();
        items.addProperty("type", "string");
        property.add("items", items);
        return property;
    }

    private LoadedScript find(String name) {
        LoadedScript script = ScriptRuntime.INSTANCE.find(name);
        if (script != null) return script;
        for (LoadedScript candidate : ScriptRuntime.INSTANCE.scripts()) {
            if (candidate.getJar() != null && candidate.getJar().id().equalsIgnoreCase(name)) return candidate;
        }
        throw new ToolError("скрипт не найден: " + name);
    }

    private JsonElement scripts() {
        JsonArray array = new JsonArray();
        for (LoadedScript script : ScriptRuntime.INSTANCE.scripts()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("name", script.getName());
            entry.addProperty("file", script.getJar() == null ? "" : script.getJar().file().getName());
            entry.addProperty("enabled", script.isActive());
            entry.addProperty("failed", script.isFailed());
            entry.addProperty("description", script.description());
            entry.addProperty("settings", ScriptSettingsStore.settings(script.getScript()).size());
            array.add(entry);
        }
        JsonObject result = new JsonObject();
        result.add("scripts", array);
        result.addProperty("folder", ScriptPaths.root().getAbsolutePath());
        JsonArray problems = new JsonArray();
        for (String error : ScriptRuntime.INSTANCE.loader().errors()) problems.add(error);
        result.add("problems", problems);
        return result;
    }

    private File source(String name) {
        for (File file : ScriptJar.list(ScriptPaths.root())) {
            String base = file.getName().substring(0, file.getName().lastIndexOf('.'));
            if (base.equalsIgnoreCase(name)) return file;
        }
        try {
            LoadedScript script = find(name);
            if (script.getJar() != null) return script.getJar().file();
        } catch (ToolError ignored) {
        }
        return null;
    }

    private JsonElement read(String name) {
        File file = source(name);
        if (file == null) throw new ToolError("скрипт не найден: " + name);
        JsonObject result = new JsonObject();
        result.addProperty("file", file.getName());
        JsonObject sources = new JsonObject();
        JsonArray resources = new JsonArray();
        if (file.getName().toLowerCase(Locale.ROOT).endsWith(".java")) {
            sources.addProperty(file.getName(), ScriptFiles.read(file));
        } else {
            try (JarFile jar = new JarFile(file)) {
                for (JarEntry entry : jar.stream().toList()) {
                    if (entry.isDirectory()) continue;
                    String path = entry.getName().replace('\\', '/');
                    if (path.startsWith(ScriptJar.CODE) && path.endsWith(".java")) {
                        try (InputStream input = jar.getInputStream(entry)) {
                            sources.addProperty(path, new String(input.readAllBytes(), StandardCharsets.UTF_8));
                        }
                    } else if (path.startsWith(ScriptJar.RESOURCES)) {
                        resources.add(path);
                    }
                }
            } catch (IOException e) {
                throw new ToolError("jar не читается: " + e.getMessage());
            }
        }
        result.add("sources", sources);
        result.add("resources", resources);
        return result;
    }

    private JsonElement write(String name, JsonObject files, JsonArray remove) {
        if (files == null) throw new ToolError("нужен аргумент files");
        File existing = source(name);
        boolean single = existing != null ? existing.getName().toLowerCase(Locale.ROOT).endsWith(".java") : singleSource(files);
        long since = lastSeq();
        File target;
        if (single) {
            if (files.size() != 1) throw new ToolError("одиночный .java-скрипт принимает ровно один файл; для нескольких файлов нужен jar");
            Map.Entry<String, JsonElement> entry = files.entrySet().iterator().next();
            String fileName = entry.getKey().replace('\\', '/');
            fileName = fileName.substring(fileName.lastIndexOf('/') + 1);
            if (!fileName.toLowerCase(Locale.ROOT).endsWith(".java")) throw new ToolError("для одиночного скрипта нужен файл .java");
            target = existing != null && existing.getName().equalsIgnoreCase(fileName) ? existing : new File(ScriptPaths.root(), fileName);
            String error = ScriptFiles.write(target, entry.getValue().getAsString());
            if (error != null) throw new ToolError("не удалось записать файл: " + error);
            if (existing != null && !existing.equals(target)) ScriptFiles.trash(existing);
        } else {
            target = existing != null ? existing : new File(ScriptPaths.root(), ScriptFiles.clean(name) + ".jar");
            writeJar(target, files, remove);
        }
        ScriptRuntime.INSTANCE.reload();
        JsonObject result = new JsonObject();
        result.addProperty("file", target.getName());
        result.addProperty("loaded", ScriptRuntime.INSTANCE.scripts().size());
        JsonArray problems = new JsonArray();
        String id = target.getName().substring(0, target.getName().lastIndexOf('.')).toLowerCase(Locale.ROOT);
        for (String error : ScriptRuntime.INSTANCE.loader().errors()) {
            if (error.toLowerCase(Locale.ROOT).startsWith(id) || error.toLowerCase(Locale.ROOT).startsWith(target.getName().toLowerCase(Locale.ROOT))) {
                problems.add(error);
            }
        }
        result.add("problems", problems);
        result.add("console", console(since, 50, ""));
        return result;
    }

    private boolean singleSource(JsonObject files) {
        if (files.size() != 1) return false;
        String path = files.keySet().iterator().next();
        return path.toLowerCase(Locale.ROOT).endsWith(".java") && !path.replace('\\', '/').startsWith(ScriptJar.RESOURCES);
    }

    private void writeJar(File target, JsonObject files, JsonArray remove) {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        if (target.isFile()) {
            try (JarFile jar = new JarFile(target)) {
                for (JarEntry entry : jar.stream().toList()) {
                    if (entry.isDirectory()) continue;
                    try (InputStream input = jar.getInputStream(entry)) {
                        entries.put(entry.getName().replace('\\', '/'), input.readAllBytes());
                    }
                }
            } catch (IOException e) {
                throw new ToolError("jar не читается: " + e.getMessage());
            }
        }
        for (JsonElement element : remove) entries.remove(normalize(element.getAsString()));
        for (Map.Entry<String, JsonElement> entry : files.entrySet()) {
            entries.put(normalize(entry.getKey()), entry.getValue().getAsString().getBytes(StandardCharsets.UTF_8));
        }
        File temp = new File(target.getParentFile(), target.getName() + ".tmp");
        try {
            if (!target.getParentFile().isDirectory()) target.getParentFile().mkdirs();
            try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(temp.toPath()))) {
                for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                    output.putNextEntry(new ZipEntry(entry.getKey()));
                    output.write(entry.getValue());
                    output.closeEntry();
                }
            }
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new ToolError("не удалось записать jar: " + e.getMessage());
        }
    }

    private String normalize(String raw) {
        String path = ScriptJar.trim(raw);
        if (path.startsWith(ScriptJar.CODE) || path.startsWith(ScriptJar.RESOURCES)) return path;
        return (path.endsWith(".java") ? ScriptJar.CODE : ScriptJar.RESOURCES) + path;
    }

    private JsonElement reload() {
        long since = lastSeq();
        int count = ScriptRuntime.INSTANCE.reload();
        JsonObject result = new JsonObject();
        result.addProperty("loaded", count);
        JsonArray problems = new JsonArray();
        for (String error : ScriptRuntime.INSTANCE.loader().errors()) problems.add(error);
        result.add("problems", problems);
        result.add("console", console(since, 50, ""));
        return result;
    }

    private JsonElement toggle(String name, boolean enabled) {
        LoadedScript script = find(name);
        if (enabled) ScriptRuntime.INSTANCE.enable(script);
        else ScriptRuntime.INSTANCE.disable(script);
        JsonObject result = new JsonObject();
        result.addProperty("name", script.getName());
        result.addProperty("enabled", script.isActive());
        result.addProperty("failed", script.isFailed());
        return result;
    }

    private JsonElement settings(String name) {
        LoadedScript script = find(name);
        JsonArray array = new JsonArray();
        for (Setting<?> setting : ScriptSettingsStore.settings(script.getScript())) {
            JsonObject entry = new JsonObject();
            entry.addProperty("id", setting.id());
            entry.addProperty("name", setting.name());
            entry.addProperty("type", setting.getClass().getSimpleName());
            entry.addProperty("value", setting.write());
            entry.addProperty("visible", setting.visible());
            array.add(entry);
        }
        JsonObject result = new JsonObject();
        result.addProperty("name", script.getName());
        result.add("settings", array);
        return result;
    }

    private JsonElement setting(String name, String id, String value) {
        LoadedScript script = find(name);
        Setting<?> setting = ScriptSettingsStore.find(script.getScript(), id);
        if (setting == null) throw new ToolError("нет настройки с id " + id);
        boolean changed = ScriptRuntime.INSTANCE.set(script, id, value);
        JsonObject result = new JsonObject();
        result.addProperty("id", id);
        result.addProperty("value", setting.write());
        result.addProperty("changed", changed);
        return result;
    }

    private long lastSeq() {
        List<ScriptLog.Line> lines = ScriptLog.INSTANCE.lines();
        return lines.isEmpty() ? 0L : lines.getLast().seq();
    }

    private JsonElement console(long since, int limit, String level) {
        List<ScriptLog.Line> matching = new ArrayList<>();
        for (ScriptLog.Line line : ScriptLog.INSTANCE.lines()) {
            if (line.seq() <= since) continue;
            if (!level.isEmpty() && !ScriptLog.level(line.level()).equalsIgnoreCase(level)) continue;
            matching.add(line);
        }
        int from = Math.max(0, matching.size() - Math.max(1, limit));
        JsonArray array = new JsonArray();
        for (ScriptLog.Line line : matching.subList(from, matching.size())) {
            JsonObject entry = new JsonObject();
            entry.addProperty("seq", line.seq());
            entry.addProperty("time", line.stamp());
            entry.addProperty("level", ScriptLog.level(line.level()).toLowerCase(Locale.ROOT));
            entry.addProperty("source", line.source());
            entry.addProperty("text", line.text());
            array.add(entry);
        }
        JsonObject result = new JsonObject();
        result.add("lines", array);
        result.addProperty("last_seq", matching.isEmpty() ? since : matching.getLast().seq());
        return result;
    }

    private JsonElement docs(String path) {
        File sources = new File(ScriptPaths.api(), "script-api-sources.jar");
        if (!sources.isFile()) throw new ToolError("исходники SDK не распакованы — перезапусти клиент");
        JsonObject result = new JsonObject();
        try (JarFile jar = new JarFile(sources)) {
            if (path != null && !path.isBlank()) {
                JarEntry entry = jar.getJarEntry(ScriptJar.trim(path));
                if (entry == null) throw new ToolError("нет файла " + path);
                try (InputStream input = jar.getInputStream(entry)) {
                    result.addProperty("path", path);
                    result.addProperty("text", new String(input.readAllBytes(), StandardCharsets.UTF_8));
                }
                return result;
            }
            JsonArray files = new JsonArray();
            for (JarEntry entry : jar.stream().toList()) {
                if (!entry.isDirectory() && entry.getName().endsWith(".java")) files.add(entry.getName());
            }
            File readme = new File(ScriptPaths.api(), "README.txt");
            result.addProperty("guide", readme.isFile() ? ScriptFiles.read(readme) : "");
            result.add("files", files);
            return result;
        } catch (IOException e) {
            throw new ToolError("SDK не читается: " + e.getMessage());
        }
    }

    private JsonElement state() {
        MinecraftClient client = MinecraftClient.getInstance();
        JsonObject result = new JsonObject();
        JsonObject player = new JsonObject();
        if (client.player != null) {
            player.addProperty("name", client.player.getName().getString());
            player.addProperty("x", client.player.getX());
            player.addProperty("y", client.player.getY());
            player.addProperty("z", client.player.getZ());
            player.addProperty("health", client.player.getHealth());
            player.addProperty("dimension", client.world == null ? "" : client.world.getRegistryKey().getValue().toString());
        }
        result.add("player", player);
        result.addProperty("server", client.getCurrentServerEntry() == null ? (client.isInSingleplayer() ? "singleplayer" : "") : client.getCurrentServerEntry().address);
        result.addProperty("screen", client.currentScreen == null ? "" : client.currentScreen.getClass().getSimpleName());
        result.addProperty("scripts_total", ScriptRuntime.INSTANCE.scripts().size());
        result.addProperty("scripts_active", ScriptRuntime.INSTANCE.activeCount());
        return result;
    }

    private record Tool(String name, String description, JsonObject schema, Function<JsonObject, JsonElement> handler) {
    }

    static final class ToolError extends RuntimeException {
        ToolError(String message) {
            super(message);
        }
    }
}
