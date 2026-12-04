package ru.kotopushka.protection.friends.transport;

import java.io.IOException;
import java.net.URI;
import java.util.Objects;
import ru.kotopushka.protection.friends.internal.http.TenantHttpClient;

/** Sends authenticated requests using the Java HTTP client. */
public final class HttpFriendsTransport implements FriendsTransport {
    private final String token;
    private final TenantHttpClient http;

    public HttpFriendsTransport(URI origin, String token) {
        Objects.requireNonNull(token, "token");
        if (token.isBlank() || token.chars().anyMatch(ch -> ch <= 32 || ch >= 127 || ch == ';' || ch == ',')) {
            throw new IllegalArgumentException("Invalid account token");
        }
        this.token = token;
        this.http = new TenantHttpClient(origin);
    }

    @Override
    public Response send(String method, String path, String jsonBody) throws IOException, InterruptedException {
        return http.send(method, path, jsonBody, token);
    }
}
