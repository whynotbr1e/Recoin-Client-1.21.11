package ru.recoin.common.script;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScriptStorageFile {
    private final Path path;
    private final Map<String, String> values = new LinkedHashMap<>();

    public ScriptStorageFile(String owner, String name) {
        this.path = ScriptPaths.data(owner).resolve(name + ".txt");
        load();
    }

    public String get(String key) {
        return key == null || key.isEmpty() ? null : values.get(key);
    }

    public void put(String key, String value) {
        if (key == null || key.isEmpty()) return;
        if (value == null) values.remove(key);
        else values.put(key, value);
    }

    public String[] keys() {
        return values.keySet().toArray(new String[0]);
    }

    public void clear() {
        values.clear();
    }

    public void save() {
        try {
            Files.createDirectories(path.getParent());
            List<String> lines = new ArrayList<>(values.size());
            for (Map.Entry<String, String> entry : values.entrySet()) {
                lines.add(entry.getKey() + "=" + escape(entry.getValue()));
            }
            Files.write(path, lines, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    private void load() {
        if (!Files.isRegularFile(path)) return;
        try {
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                int split = line.indexOf('=');
                if (split > 0) values.put(line.substring(0, split), unescape(line.substring(split + 1)));
            }
        } catch (IOException ignored) {
        }
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "");
    }

    private String unescape(String value) {
        StringBuilder builder = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                builder.append(next == 'n' ? '\n' : next);
            } else {
                builder.append(c);
            }
        }
        return builder.toString();
    }
}
