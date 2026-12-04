package ru.recoin.implement.screens.mainmenu;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;
import net.minecraft.util.Util;
import ru.recoin.mixins.MinecraftClientSessionAccessor;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class MicrosoftLogin {
    private static final String CLIENT_ID = "00000000441cc96b";
    private static final String SCOPE = "service::user.auth.xboxlive.com::MBI_SSL";
    private static final String DEVICE_CODE_URL = "https://login.live.com/oauth20_connect.srf";
    private static final String TOKEN_URL = "https://login.live.com/oauth20_token.srf";
    private static final String XBL_URL = "https://user.auth.xboxlive.com/user/authenticate";
    private static final String XSTS_URL = "https://xsts.auth.xboxlive.com/xsts/authorize";
    private static final String MINECRAFT_LOGIN_URL = "https://api.minecraftservices.com/authentication/login_with_xbox";
    private static final String PROFILE_URL = "https://api.minecraftservices.com/minecraft/profile";

    private static final MicrosoftLogin SHARED = new MicrosoftLogin();

    enum Stage { IDLE, CODE, SIGNING_IN, DONE, FAILED }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private volatile Stage stage = Stage.IDLE;
    private volatile String userCode = "";
    private volatile String message = "";
    private volatile boolean cancelled;
    private volatile long finishedAt;

    Stage stage() {
        return stage;
    }

    String userCode() {
        return userCode;
    }

    String message() {
        return message;
    }

    boolean busy() {
        return stage == Stage.CODE || stage == Stage.SIGNING_IN;
    }

    long finishedAt() {
        return finishedAt;
    }

    void cancel() {
        cancelled = true;
        stage = Stage.IDLE;
    }

    static MicrosoftLogin shared() {
        return SHARED;
    }

    void refresh(String refreshToken) {
        if (busy()) return;
        cancelled = false;
        userCode = "";
        message = "";
        stage = Stage.SIGNING_IN;
        CompletableFuture.runAsync(() -> runRefresh(refreshToken));
    }

    void start() {
        if (busy()) return;
        cancelled = false;
        userCode = "";
        message = "";
        stage = Stage.SIGNING_IN;
        CompletableFuture.runAsync(this::run).exceptionally(error -> {
            fail(error.getCause() != null ? error.getCause() : error);
            return null;
        });
    }

    private void run() {
        try {
            JsonObject device = postForm(DEVICE_CODE_URL, "client_id=" + encode(CLIENT_ID) + "&scope=" + encode(SCOPE)
                    + "&response_type=device_code");
            String deviceCode = device.get("device_code").getAsString();
            userCode = device.get("user_code").getAsString();
            long interval = Math.max(1L, device.has("interval") ? device.get("interval").getAsLong() : 5L);
            long expiresAt = System.currentTimeMillis() + (device.has("expires_in") ? device.get("expires_in").getAsLong() : 900L) * 1000L;
            String verification = device.has("verification_uri") ? device.get("verification_uri").getAsString()
                    : "https://www.microsoft.com/link";
            stage = Stage.CODE;
            MinecraftClient client = MinecraftClient.getInstance();
            client.execute(() -> client.keyboard.setClipboard(userCode));
            Util.getOperatingSystem().open(URI.create(verification + "?otc=" + encode(userCode)));

            String msaToken = null;
            String refreshToken = null;
            while (msaToken == null) {
                if (cancelled) return;
                if (System.currentTimeMillis() > expiresAt) throw new LoginException("Code expired, try again");
                Thread.sleep(interval * 1000L);
                if (cancelled) return;
                HttpResponse<String> response = send(HttpRequest.newBuilder(URI.create(TOKEN_URL))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString("client_id=" + encode(CLIENT_ID)
                                + "&device_code=" + encode(deviceCode)
                                + "&grant_type=" + encode("urn:ietf:params:oauth:grant-type:device_code")))
                        .build());
                JsonObject body = parse(response.body());
                if (body.has("access_token")) {
                    msaToken = body.get("access_token").getAsString();
                    refreshToken = body.has("refresh_token") ? body.get("refresh_token").getAsString() : null;
                } else {
                    String error = body.has("error") ? body.get("error").getAsString() : "";
                    if (error.equals("slow_down")) interval++;
                    else if (!error.equals("authorization_pending")) throw new LoginException("Sign-in was declined");
                }
            }
            authenticate(msaToken, refreshToken);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Throwable error) {
            fail(error);
        }
    }

    private void runRefresh(String storedRefreshToken) {
        try {
            JsonObject body = postForm(TOKEN_URL, "client_id=" + encode(CLIENT_ID)
                    + "&refresh_token=" + encode(storedRefreshToken)
                    + "&grant_type=refresh_token&scope=" + encode(SCOPE));
            if (!body.has("access_token")) throw new LoginException("Microsoft session expired, sign in again");
            String refreshToken = body.has("refresh_token") ? body.get("refresh_token").getAsString() : storedRefreshToken;
            authenticate(body.get("access_token").getAsString(), refreshToken);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Throwable error) {
            fail(error);
        }
    }

    private void authenticate(String msaToken, String refreshToken) throws IOException, InterruptedException, LoginException {
        MinecraftClient client = MinecraftClient.getInstance();
        stage = Stage.SIGNING_IN;

        JsonObject xblProperties = new JsonObject();
        xblProperties.addProperty("AuthMethod", "RPS");
        xblProperties.addProperty("SiteName", "user.auth.xboxlive.com");
        xblProperties.addProperty("RpsTicket", msaToken);
        JsonObject xblRequest = new JsonObject();
        xblRequest.add("Properties", xblProperties);
        xblRequest.addProperty("RelyingParty", "http://auth.xboxlive.com");
        xblRequest.addProperty("TokenType", "JWT");
        JsonObject xbl = postJson(XBL_URL, xblRequest, null);
        String xblToken = xbl.get("Token").getAsString();
        String userHash = xbl.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0)
                .getAsJsonObject().get("uhs").getAsString();

        JsonObject xstsProperties = new JsonObject();
        xstsProperties.addProperty("SandboxId", "RETAIL");
        JsonArray userTokens = new JsonArray();
        userTokens.add(xblToken);
        xstsProperties.add("UserTokens", userTokens);
        JsonObject xstsRequest = new JsonObject();
        xstsRequest.add("Properties", xstsProperties);
        xstsRequest.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
        xstsRequest.addProperty("TokenType", "JWT");
        HttpResponse<String> xstsResponse = send(jsonRequest(XSTS_URL, xstsRequest, null));
        JsonObject xsts = parse(xstsResponse.body());
        if (xstsResponse.statusCode() != 200) throw new LoginException(xstsError(xsts));

        JsonObject minecraftRequest = new JsonObject();
        minecraftRequest.addProperty("identityToken", "XBL3.0 x=" + userHash + ";" + xsts.get("Token").getAsString());
        JsonObject minecraft = postJson(MINECRAFT_LOGIN_URL, minecraftRequest, null);
        String accessToken = minecraft.get("access_token").getAsString();

        HttpResponse<String> profileResponse = send(HttpRequest.newBuilder(URI.create(PROFILE_URL))
                .header("Authorization", "Bearer " + accessToken).GET().build());
        if (profileResponse.statusCode() == 404) throw new LoginException("This account does not own Minecraft");
        if (profileResponse.statusCode() != 200) throw new LoginException("Could not load the profile");
        JsonObject profile = parse(profileResponse.body());
        String name = profile.get("name").getAsString();
        UUID uuid = parseUuid(profile.get("id").getAsString());
        if (cancelled) return;

        client.execute(() -> {
            ((MinecraftClientSessionAccessor) client).recoin$setSession(
                    new Session(name, uuid, accessToken, Optional.empty(), Optional.of(CLIENT_ID)));
            if (refreshToken != null) {
                AltAccountStore.rememberMicrosoft(name, refreshToken,
                        java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")));
            }
        });
        message = name;
        finishedAt = System.currentTimeMillis();
        stage = Stage.DONE;
    }

    private void fail(Throwable error) {
        if (cancelled) return;
        message = error instanceof LoginException ? error.getMessage() : "Sign-in failed, try again";
        finishedAt = System.currentTimeMillis();
        stage = Stage.FAILED;
    }

    private static String xstsError(JsonObject body) {
        long code = body.has("XErr") ? body.get("XErr").getAsLong() : 0L;
        if (code == 2148916233L) return "This account has no Xbox profile";
        if (code == 2148916235L) return "Xbox Live is not available in your country";
        if (code == 2148916236L || code == 2148916237L) return "Verify your age on xbox.com first";
        if (code == 2148916238L) return "Child account: add it to a Microsoft family";
        return "Xbox rejected the sign-in";
    }

    private JsonObject postForm(String url, String form) throws IOException, InterruptedException, LoginException {
        HttpResponse<String> response = send(HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build());
        if (response.statusCode() != 200) throw new LoginException("Microsoft did not respond");
        return parse(response.body());
    }

    private JsonObject postJson(String url, JsonObject body, String authorization)
            throws IOException, InterruptedException, LoginException {
        HttpResponse<String> response = send(jsonRequest(url, body, authorization));
        if (response.statusCode() != 200) throw new LoginException("Sign-in server error " + response.statusCode());
        return parse(response.body());
    }

    private static HttpRequest jsonRequest(String url, JsonObject body, String authorization) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
        if (authorization != null) builder.header("Authorization", authorization);
        return builder.build();
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static JsonObject parse(String body) {
        if (body == null || body.isBlank()) return new JsonObject();
        return JsonParser.parseString(body).getAsJsonObject();
    }

    private static UUID parseUuid(String id) {
        if (id.length() == 32) {
            id = id.substring(0, 8) + "-" + id.substring(8, 12) + "-" + id.substring(12, 16) + "-"
                    + id.substring(16, 20) + "-" + id.substring(20);
        }
        return UUID.fromString(id);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static final class LoginException extends Exception {
        LoginException(String message) {
            super(message);
        }
    }
}
