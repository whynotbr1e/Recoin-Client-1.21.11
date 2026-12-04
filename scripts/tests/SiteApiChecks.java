import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import ru.kotopushka.protection.cloudconfig.auth.DeveloperAuthClient;
import ru.kotopushka.protection.cloudconfig.config.CloudConfigClient;
import ru.kotopushka.protection.cloudconfig.error.CloudConfigException;
import ru.kotopushka.protection.cloudconfig.transport.HttpCloudConfigTransport;
import ru.kotopushka.protection.friends.FriendsClient;
import ru.kotopushka.protection.irc.IrcClient;
import ru.recoin.common.site.MarketClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public final class SiteApiChecks {
    private static final String CONFIG = "{\"id\":1,\"title\":\"PvP\",\"ownerName\":\"Tester\",\"content\":\"{\\\"aura\\\":{\\\"state\\\":false}}\"}";
    private static final String PLAYER = "{\"uid\":7,\"nickname\":\"Friend\",\"online\":true,\"game\":{\"activity\":\"В игре\",\"server\":null}}";
    private static final String LISTS = "{\"friends\":[" + PLAYER + "],\"incoming\":[],\"outgoing\":[]}";
    private static final String MESSAGE = "{\"id\":10,\"uid\":7,\"nickname\":\"Friend\",\"text\":\"Привет\",\"timestamp\":1}";
    private static final List<String> requests = new ArrayList<>();
    private static final AtomicReference<Throwable> serverError = new AtomicReference<>();

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try { handle(exchange); }
            catch (Throwable error) { serverError.set(error); respond(exchange, 500, "{}"); }
        });
        server.start();
        URI origin = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        try {
            var session = new DeveloperAuthClient(origin).signIn("test-code", "launcher-hwid", false);
            check(session.token().equals("test-session"), "Auth session token");
            check(session.accessToken().equals("test-access"), "Auth access token");
            var configs = new CloudConfigClient(origin, session.token());
            check(configs.list().getFirst().title().equals("PvP"), "Cloud list");
            check(configs.get(1).content().contains("aura"), "Cloud content");
            check(configs.create("PvP", "", "{}").id() == 1, "Cloud create");
            check(configs.update(1, "PvP", "", "{}").id() == 1, "Cloud update");
            configs.delete(1);
            expect(CloudConfigException.class, () -> configs.get(401));
            expect(IOException.class, () -> configs.get(2));
            expect(IllegalArgumentException.class, () -> configs.get(0));
            var transport = new HttpCloudConfigTransport(origin, "test-session");
            expect(IllegalArgumentException.class, () -> transport.send("GET", "//example.org/steal", null));
            check(transport.send("GET", "/redirect", null).statusCode() == 302, "Redirect not followed");
            expect(IllegalArgumentException.class, () -> new HttpCloudConfigTransport(origin, "bad;token"));

            var friends = new FriendsClient(origin, session.token());
            check(friends.list().friends().getFirst().uid() == 7, "Friends list");
            check(friends.search("Друг & UID").getFirst().nickname().equals("Friend"), "Friends search encoding");
            friends.sendRequest(7);
            friends.acceptRequest(7);
            friends.declineRequest(7);
            friends.cancelRequest(7);
            friends.removeFriend(7);
            friends.updatePresence("В игре", null);
            friends.clearPresence();
            expect(IllegalArgumentException.class, () -> friends.sendRequest(0));

            var irc = new IrcClient(origin, session.token());
            check(irc.messages(5).getFirst().id() == 10, "IRC cursor");
            check(irc.send("Привет").text().equals("Привет"), "IRC send");
            expect(IllegalArgumentException.class, () -> irc.send("\n"));
            expect(IllegalArgumentException.class, () -> irc.send("a".repeat(257)));
            expect(IllegalArgumentException.class, () -> irc.messages(-1));

            var market = new MarketClient(origin, session.token(), session.accessToken());
            check(market.list().size() == 1, "Market config filter");
            check(market.download(1).contains("aura"), "Market wrapped content");
            expect(CloudConfigException.class, () -> market.download(401));
            check(serverError.get() == null, "HTTP assertions: " + serverError.get());
            check(requests.contains("DELETE /api/v1/site/configs/1"), "Delete path");
            check(requests.contains("DELETE /api/v1/site/friends/presence"), "Clear presence path");
            System.out.println("Site API checks passed: authentication, configs, friends, IRC, market, invalid responses and origin isolation");
        } finally { server.stop(0); }
    }

    private static void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();
        requests.add(method + " " + path);
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (path.equals("/api/v1/auth/signin/code")) {
            JsonObject payload = JsonParser.parseString(body).getAsJsonObject();
            check(payload.get("code").getAsString().equals("test-code"), "Auth code body");
            check(payload.get("hardwareId").getAsString().equals("launcher-hwid"), "Auth HWID body");
            respond(exchange, 200, "{\"token\":\"test-session\",\"accessToken\":\"test-access\"}");
            return;
        }
        check("token=test-session".equals(exchange.getRequestHeaders().getFirst("Cookie")), "Account cookie");
        if (path.equals("/redirect")) {
            exchange.getResponseHeaders().set("Location", "/must-not-follow");
            respond(exchange, 302, "{}");
        } else if (path.endsWith("/401") || path.contains("/401/")) respond(exchange, 401, "{\"error\":\"expired\"}");
        else if (path.equals("/api/v1/site/configs/mine")) respond(exchange, 200, "{\"items\":[" + CONFIG + "]}");
        else if (path.equals("/api/v1/site/configs/2")) respond(exchange, 200, "not-json");
        else if (path.equals("/api/v1/site/configs") || path.equals("/api/v1/site/configs/1")) {
            if (method.equals("POST") || method.equals("PUT")) {
                check(!JsonParser.parseString(body).getAsJsonObject().get("shared").getAsBoolean(), "Cloud private by default");
                respond(exchange, 200, "{\"config\":" + CONFIG + "}");
            } else respond(exchange, 200, method.equals("DELETE") ? "{}" : CONFIG);
        } else if (path.equals("/api/v1/site/friends/search")) {
            check(java.net.URLDecoder.decode(exchange.getRequestURI().getRawQuery(), StandardCharsets.UTF_8).equals("q=Друг & UID"), "Encoded search query");
            respond(exchange, 200, "{\"players\":[" + PLAYER + "]}");
        } else if (path.equals("/api/v1/site/friends/presence")) {
            if (method.equals("POST")) check(!JsonParser.parseString(body).getAsJsonObject().has("server"), "Server hidden by default");
            respond(exchange, 200, "{}");
        } else if (path.startsWith("/api/v1/site/friends")) {
            if (method.equals("POST")) check(JsonParser.parseString(body).getAsJsonObject().get("uid").getAsLong() == 7, "Friend action JSON UID");
            respond(exchange, 200, LISTS);
        } else if (path.equals("/api/v1/site/irc/messages")) {
            if (method.equals("GET")) {
                check(exchange.getRequestURI().getQuery().equals("after=5"), "IRC after query");
                respond(exchange, 200, "{\"messages\":[" + MESSAGE + "]}");
            } else {
                check(JsonParser.parseString(body).getAsJsonObject().get("text").getAsString().equals("Привет"), "IRC UTF-8 body");
                respond(exchange, 200, "{\"message\":" + MESSAGE + "}");
            }
        } else if (path.equals("/api/v1/site/market")) {
            check("Bearer test-access".equals(exchange.getRequestHeaders().getFirst("Authorization")), "Market bearer token");
            respond(exchange, 200, "{\"items\":[{\"id\":1,\"category\":\"configs\",\"title\":\"PvP\"},{\"id\":2,\"category\":\"scripts\",\"title\":\"Script\"}]}");
        } else if (path.equals("/api/v1/site/market/1/download")) respond(exchange, 200, CONFIG);
        else { check(false, "Unexpected endpoint " + path); }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] data = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, data.length);
        exchange.getResponseBody().write(data);
        exchange.close();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private interface Action { void run() throws Exception; }
    private static void expect(Class<? extends Throwable> type, Action action) throws Exception {
        try { action.run(); }
        catch (Throwable error) { if (type.isInstance(error)) return; throw new AssertionError("Unexpected failure", error); }
        throw new AssertionError("Expected " + type.getSimpleName());
    }
}
