package ru.kotopushka.protection.cloudconfig.auth;

import java.util.Objects;

/** Account tokens returned after developer-code authentication. */
public final class DeveloperSession {
    private final String token;
    private final String accessToken;

    DeveloperSession(String token, String accessToken) {
        this.token = Objects.requireNonNull(token, "token");
        this.accessToken = Objects.requireNonNull(accessToken, "accessToken");
    }

    public String token() { return token; }
    public String accessToken() { return accessToken; }
}
