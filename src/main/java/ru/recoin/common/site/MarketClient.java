package ru.recoin.common.site;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ru.kotopushka.protection.cloudconfig.error.CloudConfigException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

public final class MarketClient {
    public record Item(long id, String category, String title, String description, String author, double price) {}
    private record Items(List<Item> items) {}
    private final URI origin;
    private final String token;
    private final String accessToken;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public MarketClient(URI origin, String token, String accessToken) {
        if (!("https".equals(origin.getScheme()) || "http".equals(origin.getScheme())
                && List.of("localhost", "127.0.0.1").contains(origin.getHost()))
                || origin.getUserInfo() != null || origin.getRawQuery() != null || origin.getFragment() != null
                || origin.getPath() != null && !origin.getPath().isEmpty() && !origin.getPath().equals("/")) {
            throw new IllegalArgumentException("Invalid site origin");
        }
        this.origin = origin;
        this.token = validateToken(token);
        this.accessToken = validateToken(accessToken);
    }

    private static String validateToken(String value) {
        if (value == null) return "";
        if (value.chars().anyMatch(c -> c <= 32 || c >= 127 || c == ';' || c == ',')) {
            throw new IllegalArgumentException("Invalid site token");
        }
        return value;
    }

    public List<Item> list() throws IOException, InterruptedException {
        Items result;
        try {
            result = new Gson().fromJson(get("/api/v1/site/market"), Items.class);
        } catch (RuntimeException error) {
            throw new IOException("Invalid market response");
        }
        if (result == null || result.items() == null || result.items().stream().anyMatch(i -> i == null || i.id() <= 0 || i.title() == null)) {
            throw new IOException("Invalid market response");
        }
        return result.items().stream().filter(i -> "configs".equals(i.category())).toList();
    }

    public String download(long id) throws IOException, InterruptedException {
        if (id <= 0) throw new IllegalArgumentException("Invalid market id");
        String content = get("/api/v1/site/market/" + id + "/download");
        try {
            JsonObject json = JsonParser.parseString(content).getAsJsonObject();
            if (json.has("content") && json.get("content").isJsonPrimitive()) return json.get("content").getAsString();
            return content;
        } catch (RuntimeException error) {
            throw new IOException("Market item is not a JSON config");
        }
    }

    private String get(String path) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(origin.resolve(path)).timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json").GET();
        if (!token.isBlank()) request.header("Cookie", "token=" + token);
        if (!accessToken.isBlank()) request.header("Authorization", "Bearer " + accessToken);
        HttpResponse<java.io.InputStream> response = http.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
        try (var body = response.body()) {
            byte[] data = body.readNBytes(4 * 1024 * 1024 + 1);
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new CloudConfigException(response.statusCode(), "Market request failed");
            }
            if (data.length > 4 * 1024 * 1024) throw new IOException("Config exceeds 4 MB");
            return new String(data, StandardCharsets.UTF_8);
        }
    }
}
