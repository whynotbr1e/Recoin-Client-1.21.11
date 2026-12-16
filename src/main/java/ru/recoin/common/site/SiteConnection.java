package ru.recoin.common.site;

import ru.kotopushka.protection.cloudconfig.auth.DeveloperAuthClient;
import ru.kotopushka.protection.cloudconfig.auth.DeveloperSession;
import ru.kotopushka.protection.cloudconfig.config.CloudConfigClient;
import ru.kotopushka.protection.cloudconfig.transport.CloudConfigTransport;
import ru.kotopushka.protection.cloudconfig.transport.HttpCloudConfigTransport;
import ru.kotopushka.protection.friends.FriendsClient;
import ru.kotopushka.protection.friends.transport.FriendsTransport;
import ru.kotopushka.protection.friends.transport.HttpFriendsTransport;
import ru.kotopushka.protection.irc.IrcClient;
import ru.kotopushka.protection.irc.transport.HttpIrcTransport;
import ru.kotopushka.protection.irc.transport.IrcTransport;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;

public final class SiteConnection {
    public static final class Session {
        public final CloudConfigClient configs;
        public final FriendsClient friends;
        public final IrcClient irc;
        public final MarketClient market;
        public final boolean shareServer;
        public final String tokenSource;
        private final HttpClient bearerHttp = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        private final String bearerToken;
        private volatile boolean preferBearer;

        private Session(String token, String accessToken, boolean shareServer, String tokenSource) {
            this.bearerToken = accessToken != null && !accessToken.isBlank() ? accessToken : token;
            this.tokenSource = tokenSource;
            HttpCloudConfigTransport cloudCookie = new HttpCloudConfigTransport(SiteCredentials.ORIGIN, token);
            HttpFriendsTransport friendsCookie = new HttpFriendsTransport(SiteCredentials.ORIGIN, token);
            HttpIrcTransport ircCookie = new HttpIrcTransport(SiteCredentials.ORIGIN, token);
            configs = new CloudConfigClient((method, path, body) -> sendWithFallback(
                    method, path, body,
                    (m, p, b) -> {
                        CloudConfigTransport.Response r = cloudCookie.send(m, p, b);
                        return new RawResponse(r.statusCode(), r.body());
                    },
                    r -> new CloudConfigTransport.Response(r.statusCode(), r.body())
            ));
            friends = new FriendsClient((method, path, body) -> sendWithFallback(
                    method, path, body,
                    (m, p, b) -> {
                        FriendsTransport.Response r = friendsCookie.send(m, p, b);
                        return new RawResponse(r.statusCode(), r.body());
                    },
                    r -> new FriendsTransport.Response(r.statusCode(), r.body())
            ));
            irc = new IrcClient((method, path, body) -> sendWithFallback(
                    method, path, body,
                    (m, p, b) -> {
                        IrcTransport.Response r = ircCookie.send(m, p, b);
                        return new RawResponse(r.statusCode(), r.body());
                    },
                    r -> new IrcTransport.Response(r.statusCode(), r.body())
            ));
            market = new MarketClient(SiteCredentials.ORIGIN, token, accessToken);
            this.shareServer = shareServer;
        }

        private record RawResponse(int statusCode, String body) {}

        @FunctionalInterface
        private interface RawSender { RawResponse send(String method, String path, String body) throws IOException, InterruptedException; }

        @FunctionalInterface
        private interface ResponseAdapter<T> { T adapt(RawResponse raw); }

        private <T> T sendWithFallback(String method, String path, String jsonBody,
                                       RawSender cookieSender, ResponseAdapter<T> adapter)
                throws IOException, InterruptedException {
            if (!preferBearer) {
                RawResponse cookieResponse = cookieSender.send(method, path, jsonBody);
                if (cookieResponse.statusCode() != 401 || bearerToken == null || bearerToken.isBlank()) {
                    return adapter.adapt(cookieResponse);
                }
                RawResponse bearerResponse = sendBearer(method, path, jsonBody);
                if (bearerResponse.statusCode() != 401) {
                    preferBearer = true;
                    return adapter.adapt(bearerResponse);
                }
                return adapter.adapt(cookieResponse);
            }
            RawResponse bearerResponse = sendBearer(method, path, jsonBody);
            if (bearerResponse.statusCode() != 401) return adapter.adapt(bearerResponse);
            RawResponse cookieResponse = cookieSender.send(method, path, jsonBody);
            if (cookieResponse.statusCode() != 401) preferBearer = false;
            return adapter.adapt(cookieResponse);
        }

        private RawResponse sendBearer(String method, String path, String jsonBody) throws IOException, InterruptedException {
            URI relative = URI.create(Objects.requireNonNull(path, "path"));
            if (!path.startsWith("/") || path.startsWith("//") || path.contains("\\")
                    || relative.isAbsolute() || relative.getRawAuthority() != null || relative.getFragment() != null) {
                throw new IllegalArgumentException("Request path must belong to the configured tenant");
            }
            HttpRequest.BodyPublisher publisher = jsonBody == null ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8);
            HttpRequest.Builder request = HttpRequest.newBuilder(SiteCredentials.ORIGIN.resolve(relative))
                    .timeout(Duration.ofSeconds(20))
                    .header("Accept", "application/json")
                    .header("Authorization", "Bearer " + bearerToken)
                    .method(method, publisher);
            if (jsonBody != null) request.header("Content-Type", "application/json; charset=utf-8");
            HttpResponse<String> response = bearerHttp.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new RawResponse(response.statusCode(), response.body());
        }
    }

    private final Path clientDirectory;
    // Developer sessions have returned 401 after an hour. Renew on the site worker
    // before the next request, leaving launcher-managed sessions to the launcher.
    private static final long RENEW_AFTER = Duration.ofMinutes(55).toNanos();
    private long authenticatedAt;
    private volatile Session session;
    private volatile String lastTokenSource = "";

    public SiteConnection(Path clientDirectory) { this.clientDirectory = clientDirectory; }
    public boolean connected() { return session != null; }
    public String lastTokenSource() { return lastTokenSource; }
    public void reset() { session = null; }

    public Session session() throws IOException, InterruptedException {
        if (session != null) {
            if (!"developerCode".equals(session.tokenSource)
                    || System.nanoTime() - authenticatedAt < RENEW_AFTER) return session;
            reset();
        }
        SiteCredentials credentials = SiteCredentials.load(clientDirectory);
        SiteCredentials.ResolvedValue resolvedToken = credentials.tokenResolved();
        SiteCredentials.ResolvedValue resolvedAccess = credentials.accessTokenResolved();
        String token = resolvedToken.value();
        String accessToken = resolvedAccess.value();
        String source = resolvedToken.source();
        if (token.isBlank() && !accessToken.isBlank()) {
            token = accessToken;
            source = resolvedAccess.source();
        }
        if (token.isBlank()) {
            if (!credentials.developerCode().isBlank()) {
                if (credentials.hardwareId().isBlank() || credentials.hardwareId().equals("-")) {
                    throw new IllegalStateException("Для девкода нужен hardwareId лаунчера в site.properties");
                }
                DeveloperSession authenticated = new DeveloperAuthClient(SiteCredentials.ORIGIN)
                        .signIn(credentials.developerCode(), credentials.hardwareId(), false);
                token = authenticated.token();
                accessToken = authenticated.accessToken();
                source = "developerCode";
            } else {
                String launcherToken = credentials.launcherSessionToken();
                if (!launcherToken.isBlank()) {
                    token = launcherToken;
                    if (accessToken.isBlank()) accessToken = launcherToken;
                    source = "mc:--accessToken";
                }
            }
        }
        if (token.isBlank()) {
            lastTokenSource = "";
            throw new IllegalStateException("Нужен токен лаунчера или site.properties");
        }
        if (accessToken.isBlank()) {
            accessToken = credentials.launcherSessionToken();
        }
        lastTokenSource = source;
        System.out.println("[Recoin-Site] Auth source=" + source);
        authenticatedAt = System.nanoTime();
        session = new Session(token, accessToken, credentials.shareServer(), source);
        return session;
    }
}
