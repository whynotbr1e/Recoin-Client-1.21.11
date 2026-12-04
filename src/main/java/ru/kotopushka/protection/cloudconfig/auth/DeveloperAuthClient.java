package ru.kotopushka.protection.cloudconfig.auth;

import ru.kotopushka.protection.cloudconfig.internal.http.TenantHttpClient;
import ru.kotopushka.protection.cloudconfig.internal.json.JsonCodec;
import ru.kotopushka.protection.cloudconfig.internal.protocol.auth.AuthResponse;
import ru.kotopushka.protection.cloudconfig.internal.protocol.auth.SignInRequest;
import ru.kotopushka.protection.cloudconfig.transport.CloudConfigTransport;

import java.io.IOException;
import java.net.URI;
import java.util.Objects;

/** Exchanges a tenant's developer code for a normal, time-limited account session. */
public final class DeveloperAuthClient {
    private final TenantHttpClient http;
    private final JsonCodec json = new JsonCodec();

    public DeveloperAuthClient(URI tenantOrigin) {
        this.http = new TenantHttpClient(tenantOrigin);
    }

    public DeveloperSession signIn(String code, String hardwareId, boolean remember) throws IOException, InterruptedException {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(hardwareId, "hardwareId");
        if (code.isBlank() || hardwareId.isBlank() || hardwareId.equals("-")) throw new IllegalArgumentException("Code and hardware ID are required");
        String body = json.encode(new SignInRequest(code, hardwareId, remember));
        CloudConfigTransport.Response response = http.send("POST", "/api/v1/auth/signin/code", body, null);
        AuthResponse parsed = json.decode(response, AuthResponse.class);
        if (parsed.token() == null || parsed.token().isBlank() || parsed.accessToken() == null || parsed.accessToken().isBlank()) {
            throw new IOException("Developer sign-in returned an invalid session");
        }
        return new DeveloperSession(parsed.token(), parsed.accessToken());
    }
}
