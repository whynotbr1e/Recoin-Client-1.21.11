package ru.recoin.implement.features.modules.misc.funpay;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ru.recoin.api.file.SafeFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class DeliveryJournal {
    private static final Gson GSON = new Gson();

    private DeliveryJournal() {}

    static JsonObject read(Path file) throws IOException {
        if (!Files.exists(file)) return new JsonObject();
        try {
            return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (RuntimeException malformed) {
            throw new IOException("Повреждён журнал " + file.getFileName() + ".", malformed);
        }
    }

    static void write(Path file, JsonObject document) throws IOException {
        SafeFile.writeString(file, GSON.toJson(document));
    }

    static String text(JsonObject json, String field) {
        return json.has(field) ? json.get(field).getAsString() : "";
    }

    static long number(JsonObject json, String field) {
        return json.has(field) ? json.get(field).getAsLong() : 0L;
    }
}
