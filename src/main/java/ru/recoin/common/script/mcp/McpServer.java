package ru.recoin.common.script.mcp;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ru.recoin.common.script.ScriptLog;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public enum McpServer {
    INSTANCE;

    private static final Set<String> PROTOCOLS = Set.of("2024-11-05", "2025-03-26", "2025-06-18");
    private static final int MAX_BODY = 8 * 1024 * 1024;
    private static final Gson GSON = new Gson();

    private final McpTools tools = new McpTools();
    private McpConfig config;
    private ServerSocket socket;
    private ExecutorService workers;
    private String error;
    private volatile long requests;
    private volatile String clientName = "";

    public synchronized void init() {
        config = McpConfig.load();
        if (config.isEnabled()) start();
    }

    public synchronized McpConfig config() {
        if (config == null) config = McpConfig.load();
        return config;
    }

    public synchronized boolean running() {
        return socket != null && !socket.isClosed();
    }

    public synchronized String error() {
        return error;
    }

    public long requests() {
        return requests;
    }

    public java.util.List<McpTools.Call> recentCalls() {
        return tools.recent();
    }

    public String clientName() {
        return clientName;
    }

    public synchronized void setEnabled(boolean enabled) {
        config().setEnabled(enabled);
        config.save();
        stop();
        if (enabled) start();
    }

    public synchronized void regenerate() {
        config().regenerateToken();
        config.save();
    }

    public synchronized void restart() {
        stop();
        if (config().isEnabled()) start();
    }

    private synchronized void start() {
        error = null;
        try {
            ServerSocket server = new ServerSocket();
            server.setReuseAddress(true);
            server.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), config.getPort()), 16);
            socket = server;
            workers = Executors.newCachedThreadPool(runnable -> {
                Thread thread = new Thread(runnable, "recoin-mcp");
                thread.setDaemon(true);
                return thread;
            });
            Thread acceptor = new Thread(() -> accept(server), "recoin-mcp-accept");
            acceptor.setDaemon(true);
            acceptor.start();
            ScriptLog.INSTANCE.quiet(ScriptLog.INFO, "[mcp] сервер запущен: " + config.url());
        } catch (IOException e) {
            socket = null;
            error = "порт " + config.getPort() + " занят или недоступен: " + e.getMessage();
            ScriptLog.INSTANCE.quiet(ScriptLog.ERROR, "[mcp] " + error);
        }
    }

    public synchronized void stop() {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            socket = null;
            ScriptLog.INSTANCE.quiet(ScriptLog.INFO, "[mcp] сервер остановлен");
        }
        if (workers != null) {
            workers.shutdownNow();
            workers = null;
        }
    }

    private void accept(ServerSocket server) {
        while (!server.isClosed()) {
            try {
                Socket client = server.accept();
                ExecutorService pool = workers;
                if (pool == null) {
                    client.close();
                    continue;
                }
                pool.execute(() -> handle(client));
            } catch (SocketException e) {
                return;
            } catch (IOException ignored) {
            }
        }
    }

    private void handle(Socket client) {
        try (client) {
            client.setSoTimeout(30000);
            InputStream input = client.getInputStream();
            OutputStream output = client.getOutputStream();
            while (true) {
                Request request = read(input);
                if (request == null) return;
                boolean keepAlive = !"close".equalsIgnoreCase(request.headers.getOrDefault("connection", ""));
                respond(output, request, keepAlive);
                if (!keepAlive) return;
            }
        } catch (IOException ignored) {
        }
    }

    private Request read(InputStream input) throws IOException {
        String requestLine = line(input);
        if (requestLine == null || requestLine.isEmpty()) return null;
        String[] parts = requestLine.split(" ");
        if (parts.length < 2) return null;
        Map<String, String> headers = new LinkedHashMap<>();
        String header;
        while ((header = line(input)) != null && !header.isEmpty()) {
            int colon = header.indexOf(':');
            if (colon > 0) headers.put(header.substring(0, colon).trim().toLowerCase(Locale.ROOT), header.substring(colon + 1).trim());
        }
        int length = 0;
        try {
            length = Integer.parseInt(headers.getOrDefault("content-length", "0"));
        } catch (NumberFormatException ignored) {
        }
        if (length < 0 || length > MAX_BODY) return null;
        byte[] body = input.readNBytes(length);
        String path = parts[1];
        int query = path.indexOf('?');
        if (query >= 0) path = path.substring(0, query);
        return new Request(parts[0].toUpperCase(Locale.ROOT), path, headers, new String(body, StandardCharsets.UTF_8));
    }

    private String line(InputStream input) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int previous = -1;
        while (true) {
            int value = input.read();
            if (value < 0) return buffer.size() == 0 ? null : buffer.toString(StandardCharsets.UTF_8);
            if (value == '\n' && previous == '\r') {
                byte[] bytes = buffer.toByteArray();
                return new String(bytes, 0, Math.max(0, bytes.length - 1), StandardCharsets.UTF_8);
            }
            buffer.write(value);
            previous = value;
            if (buffer.size() > 16384) return null;
        }
    }

    private void respond(OutputStream output, Request request, boolean keepAlive) throws IOException {
        if (!request.path.equals("/mcp")) {
            send(output, 404, null, keepAlive);
            return;
        }
        if (!authorized(request.headers.get("authorization"))) {
            send(output, 401, error(null, -32600, "нужен заголовок Authorization: Bearer <токен>"), keepAlive);
            return;
        }
        requests++;
        switch (request.method) {
            case "POST" -> post(output, request.body, keepAlive);
            case "DELETE" -> send(output, 200, null, keepAlive);
            default -> send(output, 405, null, keepAlive);
        }
    }

    private boolean authorized(String header) {
        String token = config().getToken();
        if (header == null || !header.startsWith("Bearer ") || token == null) return false;
        byte[] given = header.substring(7).trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(given, token.getBytes(StandardCharsets.UTF_8));
    }

    private void post(OutputStream output, String body, boolean keepAlive) throws IOException {
        JsonElement parsed;
        try {
            parsed = JsonParser.parseString(body);
        } catch (Throwable e) {
            send(output, 400, error(null, -32700, "невалидный JSON"), keepAlive);
            return;
        }
        if (parsed.isJsonArray()) {
            JsonArray results = new JsonArray();
            for (JsonElement element : parsed.getAsJsonArray()) {
                JsonObject result = element.isJsonObject() ? dispatch(element.getAsJsonObject()) : error(null, -32600, "ожидался объект");
                if (result != null) results.add(result);
            }
            send(output, results.isEmpty() ? 202 : 200, results.isEmpty() ? null : results, keepAlive);
        } else if (parsed.isJsonObject()) {
            JsonObject result = dispatch(parsed.getAsJsonObject());
            send(output, result == null ? 202 : 200, result, keepAlive);
        } else {
            send(output, 400, error(null, -32600, "ожидался объект JSON-RPC"), keepAlive);
        }
    }

    private void send(OutputStream output, int status, JsonElement body, boolean keepAlive) throws IOException {
        byte[] bytes = body == null ? new byte[0] : GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        StringBuilder head = new StringBuilder("HTTP/1.1 ").append(status).append(' ').append(reason(status)).append("\r\n");
        if (body != null) head.append("Content-Type: application/json\r\n");
        if (status == 405) head.append("Allow: POST, DELETE\r\n");
        head.append("Content-Length: ").append(bytes.length).append("\r\n");
        head.append("Connection: ").append(keepAlive ? "keep-alive" : "close").append("\r\n\r\n");
        output.write(head.toString().getBytes(StandardCharsets.US_ASCII));
        output.write(bytes);
        output.flush();
    }

    private String reason(int status) {
        return switch (status) {
            case 200 -> "OK";
            case 202 -> "Accepted";
            case 400 -> "Bad Request";
            case 401 -> "Unauthorized";
            case 404 -> "Not Found";
            case 405 -> "Method Not Allowed";
            default -> "Error";
        };
    }

    private JsonObject dispatch(JsonObject message) {
        JsonElement method = message.get("method");
        JsonElement id = message.get("id");
        if (method == null || !method.isJsonPrimitive()) return null;
        String name = method.getAsString();
        if (name.startsWith("notifications/")) return null;
        JsonObject params = message.has("params") && message.get("params").isJsonObject() ? message.getAsJsonObject("params") : new JsonObject();
        try {
            return switch (name) {
                case "initialize" -> result(id, initialize(params));
                case "ping" -> result(id, new JsonObject());
                case "tools/list" -> result(id, tools.list());
                case "tools/call" -> result(id, tools.call(params));
                default -> error(id, -32601, "неизвестный метод " + name);
            };
        } catch (IllegalArgumentException e) {
            return error(id, -32602, e.getMessage());
        }
    }

    private JsonObject initialize(JsonObject params) {
        if (params.has("clientInfo") && params.get("clientInfo").isJsonObject() && params.getAsJsonObject("clientInfo").has("name")) {
            clientName = params.getAsJsonObject("clientInfo").get("name").getAsString();
        }
        String requested = params.has("protocolVersion") ? params.get("protocolVersion").getAsString() : "2025-03-26";
        JsonObject toolsCapability = new JsonObject();
        toolsCapability.addProperty("listChanged", false);
        JsonObject capabilities = new JsonObject();
        capabilities.add("tools", toolsCapability);
        JsonObject info = new JsonObject();
        info.addProperty("name", McpConfig.SERVER);
        info.addProperty("version", "1.0");
        JsonObject result = new JsonObject();
        result.addProperty("protocolVersion", PROTOCOLS.contains(requested) ? requested : "2025-03-26");
        result.add("capabilities", capabilities);
        result.add("serverInfo", info);
        result.addProperty("instructions", """
                Это Minecraft-клиент Recoin (MC 1.21.11). Скрипт — файл MyScript.java прямо в папке scripts
                или jar с java/ (исходники) и resources/ (файлы). Класс наследует hex.script.api.Script и имеет
                конструктор без аргументов. Доступно только API hex.script.api и базовая Java: java.lang, java.util,
                java.math, java.time, java.text, org.joml, fastutil — без классов игры, файлов, сети, рефлексии и потоков.
                Сначала api_docs без аргументов, затем api_docs с путём hex/script/api/Script.java и нужными классами.
                Порядок работы: scripts_list → script_read → script_write (сразу компилирует и перезагружает, возвращает
                ошибки и свежие строки консоли) → console_read с since для логов → script_toggle для включения.
                """);
        return result;
    }

    private static JsonObject result(JsonElement id, JsonObject result) {
        JsonObject response = base(id);
        response.add("result", result);
        return response;
    }

    private static JsonObject error(JsonElement id, int code, String message) {
        JsonObject error = new JsonObject();
        error.addProperty("code", code);
        error.addProperty("message", message == null ? "ошибка" : message);
        JsonObject response = base(id);
        response.add("error", error);
        return response;
    }

    private static JsonObject base(JsonElement id) {
        JsonObject response = new JsonObject();
        response.addProperty("jsonrpc", "2.0");
        response.add("id", id == null ? JsonNull.INSTANCE : id);
        return response;
    }

    private record Request(String method, String path, Map<String, String> headers, String body) {
    }
}
