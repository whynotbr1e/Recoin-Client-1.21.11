package ru.kotopushka.protection.cloudconfig.internal.http;

import ru.kotopushka.protection.cloudconfig.transport.CloudConfigTransport;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;

/** Owns tenant-origin validation and HTTP execution for authenticated and guest requests. */
public final class TenantHttpClient {
    private final URI origin;
    private final HttpClient http;

    public TenantHttpClient(URI origin) {
        Objects.requireNonNull(origin, "origin");
        boolean localHttp = "http".equalsIgnoreCase(origin.getScheme()) &&
                ("localhost".equalsIgnoreCase(origin.getHost()) || "127.0.0.1".equals(origin.getHost()));
        if ((!"https".equalsIgnoreCase(origin.getScheme()) && !localHttp) || origin.getHost() == null ||
                origin.getUserInfo() != null || origin.getQuery() != null || origin.getFragment() != null ||
                (origin.getPath() != null && !origin.getPath().isEmpty() && !"/".equals(origin.getPath()))) {
            throw new IllegalArgumentException("Provide an HTTPS tenant origin, e.g. https://releon.fun");
        }
        this.origin = origin;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    public CloudConfigTransport.Response send(String method, String path, String jsonBody, String token)
            throws IOException, InterruptedException {
        URI relative = URI.create(Objects.requireNonNull(path, "path"));
        if (!path.startsWith("/") || path.startsWith("//") || path.contains("\\") ||
                relative.isAbsolute() || relative.getRawAuthority() != null || relative.getFragment() != null) {
            throw new IllegalArgumentException("Request path must belong to the configured tenant");
        }
        HttpRequest.BodyPublisher publisher = jsonBody == null ? HttpRequest.BodyPublishers.noBody() :
                HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8);
        HttpRequest.Builder request = HttpRequest.newBuilder(origin.resolve(relative)).timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json").method(method, publisher);
        if (jsonBody != null) request.header("Content-Type", "application/json; charset=utf-8");
        if (token != null) request.header("Cookie", "token=" + token);
        HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new CloudConfigTransport.Response(response.statusCode(), response.body());
    }
}
