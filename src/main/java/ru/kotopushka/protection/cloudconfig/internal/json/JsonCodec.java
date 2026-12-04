package ru.kotopushka.protection.cloudconfig.internal.json;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import ru.kotopushka.protection.cloudconfig.error.CloudConfigException;
import ru.kotopushka.protection.cloudconfig.transport.CloudConfigTransport;

import java.io.IOException;

/** Handles the backend's JSON wire format and error responses. */
public final class JsonCodec {
    private final Gson gson = new Gson();

    public String encode(Object body) {
        return gson.toJson(body);
    }

    public <T> T decode(CloudConfigTransport.Response response, Class<T> resultType) throws IOException {
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String message = "Cloud config request failed (HTTP " + response.statusCode() + ")";
            try {
                JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
                if (json.has("error") && json.get("error").isJsonPrimitive()) message = json.get("error").getAsString();
            } catch (RuntimeException ignored) {
                // Preserve the status when the server returns a non-JSON error page.
            }
            throw new CloudConfigException(response.statusCode(), message);
        }
        try {
            T result = gson.fromJson(response.body(), resultType);
            if (result == null) throw new IOException("Cloud config service returned an empty response");
            return result;
        } catch (JsonParseException e) {
            throw new IOException("Cloud config service returned invalid JSON", e);
        }
    }
}
