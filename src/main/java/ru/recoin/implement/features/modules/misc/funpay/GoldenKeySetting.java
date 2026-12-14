package ru.recoin.implement.features.modules.misc.funpay;

import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.api.file.SafeFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

// A session cookie must never be serialized as a text setting.
public final class GoldenKeySetting extends Setting {
    static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9_-]{16,256}");
    private final Path file;
    private String feedback;

    public GoldenKeySetting(Path folder) {
        super("Golden Key", "Ctrl+V — вставить ключ, Delete — удалить. Для применения перезапустите модуль.");
        file = folder.resolve("golden_key.txt");
        feedback = Files.isRegularFile(file) ? "Ключ сохранён" : "Вставьте ключ (Ctrl+V)";
    }

    public String feedback() {
        return feedback;
    }

    String read() throws IOException {
        return Files.isRegularFile(file) ? Files.readString(file).strip() : "";
    }

    public void paste(String clipboard) {
        String key = clipboard.strip();
        if (!FORMAT.matcher(key).matches()) {
            feedback = "Неверный формат. Ключ не изменён";
            return;
        }
        try {
            SafeFile.writeString(file, key);
            feedback = "Ключ сохранён";
        } catch (IOException failure) {
            feedback = "Не удалось сохранить ключ";
        }
    }

    public void clear() {
        try {
            Files.deleteIfExists(file);
            feedback = "Вставьте ключ (Ctrl+V)";
        } catch (IOException failure) {
            feedback = "Не удалось удалить ключ";
        }
    }
}
