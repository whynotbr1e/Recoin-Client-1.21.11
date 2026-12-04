package ru.kotopushka.protection.cloudconfig.internal.protocol.auth;

/** Does not include session tokens in diagnostic output. */
public record AuthResponse(String token, String accessToken) {
    @Override public String toString() { return "AuthResponse[token=[redacted], accessToken=[redacted]]"; }
}
