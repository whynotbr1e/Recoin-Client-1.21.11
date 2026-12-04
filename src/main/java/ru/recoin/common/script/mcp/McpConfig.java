package ru.recoin.common.script.mcp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import lombok.Getter;
import lombok.Setter;
import ru.recoin.common.script.ScriptPaths;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.HexFormat;

@Getter
@Setter
public final class McpConfig {
    public static final String SERVER = "recoin";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final SecureRandom RANDOM = new SecureRandom();

    private boolean enabled;
    private int port;
    private String token;
    private String client = McpClient.CLAUDE.name();

    private static File file() {
        return new File(ScriptPaths.root().getParentFile(), "mcp.json");
    }

    public static McpConfig load() {
        McpConfig config = null;
        try {
            File file = file();
            if (file.isFile()) config = GSON.fromJson(Files.readString(file.toPath(), StandardCharsets.UTF_8), McpConfig.class);
        } catch (Throwable ignored) {
        }
        if (config == null) config = new McpConfig();
        boolean changed = false;
        if (config.port <= 0 || config.port > 65535) {
            config.port = 20000 + RANDOM.nextInt(20000);
            changed = true;
        }
        if (config.token == null || config.token.length() < 16) {
            config.regenerateToken();
            changed = true;
        }
        if (changed) config.save();
        return config;
    }

    public void regenerateToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        token = HexFormat.of().formatHex(bytes);
    }

    public void save() {
        try {
            File file = file();
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) parent.mkdirs();
            Files.writeString(file.toPath(), GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    public String url() {
        return "http://127.0.0.1:" + port + "/mcp";
    }

    public McpClient clientType() {
        return McpClient.of(client);
    }

    public String snippet() {
        return clientType().snippet(url(), token);
    }

    public enum McpClient {
        CLAUDE("Claude Code", null, null),
        CODEX("Codex", "~/.codex/config.toml", null),
        CURSOR("Cursor", "~/.cursor/mcp.json", "mcpServers"),
        WINDSURF("Windsurf", "~/.codeium/windsurf/mcp_config.json", "mcpServers"),
        GEMINI("Gemini CLI", "~/.gemini/settings.json", "mcpServers"),
        OPENCODE("OpenCode", "~/.config/opencode/opencode.json", "mcp"),
        VSCODE("VS Code", "mcp.json", "servers");

        @Getter
        private final String title;
        @Getter
        private final String path;
        private final String root;

        McpClient(String title, String path, String root) {
            this.title = title;
            this.path = path;
            this.root = root;
        }

        public static McpClient of(String name) {
            for (McpClient value : values()) {
                if (value.name().equalsIgnoreCase(name)) return value;
            }
            return CLAUDE;
        }

        public McpClient next() {
            return values()[(ordinal() + 1) % values().length];
        }

        public String snippet(String url, String token) {
            if (this == CLAUDE) {
                return "claude mcp add --scope user --transport http " + SERVER + " " + url + " --header \"Authorization: Bearer " + token + "\"";
            }
            if (this == CODEX) {
                return "[mcp_servers." + SERVER + "]\nurl = \"" + url + "\"\nhttp_headers = { Authorization = \"Bearer " + token + "\" }";
            }
            JsonObject server = new JsonObject();
            switch (this) {
                case OPENCODE -> {
                    server.addProperty("type", "remote");
                    server.addProperty("url", url);
                    server.addProperty("enabled", true);
                }
                case WINDSURF -> server.addProperty("serverUrl", url);
                case GEMINI -> server.addProperty("httpUrl", url);
                case VSCODE -> {
                    server.addProperty("type", "http");
                    server.addProperty("url", url);
                }
                default -> server.addProperty("url", url);
            }
            JsonObject headers = new JsonObject();
            headers.addProperty("Authorization", "Bearer " + token);
            server.add("headers", headers);
            JsonObject servers = new JsonObject();
            servers.add(SERVER, server);
            JsonObject result = new JsonObject();
            result.add(root, servers);
            return GSON.toJson(result);
        }
    }
}
