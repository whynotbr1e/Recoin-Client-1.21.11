package ru.recoin.common.util.bot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Formatting;
import ru.recoin.common.util.logger.LoggerUtil;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class BotPreferences {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("recoin/bots.json");
    private static final Map<String, Profile> PROFILES = new LinkedHashMap<>();
    private static final Map<String, Runtime> RUNTIME = new LinkedHashMap<>();

    public static final class Profile {
        public String name = "";
        public String address = "";
        public String password = "";
        public String command = "";
        public boolean autoLogin;
        public boolean autoReconnect;
        public boolean notifications = true;
        public Map<String, JsonObject> modules = new LinkedHashMap<>();
    }

    private static final class Runtime {
        long authAt;
        long reconnectAt;
        long readyAt;
        BotSession joined;
        boolean paused;
        String disconnectReason = "";
        final Deque<Notice> notices = new ArrayDeque<>();
    }

    public record Notice(long time, String text) {}

    static {
        try {
            if (Files.isRegularFile(FILE)) {
                JsonObject object = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
                for (var entry : object.entrySet()) {
                    Profile profile = GSON.fromJson(entry.getValue(), Profile.class);
                    if (profile != null && profile.name.matches("[A-Za-z0-9_]{3,16}")) PROFILES.put(key(profile.name), profile);
                }
            }
        } catch (Exception error) {
            LoggerUtil.error("[Bots] Не удалось прочитать настройки меню", error);
        }
    }

    private BotPreferences() {}

    private static String key(String name) { return name.toLowerCase(Locale.ROOT); }
    private static Runtime runtime(String name) { return RUNTIME.computeIfAbsent(key(name), ignored -> new Runtime()); }

    public static Profile profile(String name) {
        return PROFILES.computeIfAbsent(key(name), ignored -> { Profile profile = new Profile(); profile.name = name; return profile; });
    }

    public static Map<String, String> known() {
        Map<String, String> result = new LinkedHashMap<>();
        for (Profile profile : PROFILES.values()) if (!profile.address.isBlank()) result.put(profile.name, profile.address);
        return result;
    }

    public static void remember(String name, String address) {
        Profile profile = profile(name);
        if (profile.address.equals(address)) return;
        profile.address = address;
        save();
    }

    public static void forget(String name) {
        PROFILES.remove(key(name));
        RUNTIME.remove(key(name));
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(PROFILES), StandardCharsets.UTF_8);
        } catch (Exception error) {
            LoggerUtil.error("[Bots] Не удалось сохранить настройки меню", error);
        }
    }

    public static void saveModule(String name, ru.recoin.api.feature.module.Module module) {
        JsonObject values = new JsonObject();
        for (var setting : module.settings()) {
            if (setting instanceof ru.recoin.api.feature.module.setting.implement.BooleanSetting value) values.addProperty(setting.getName(), value.isValue());
            else if (setting instanceof ru.recoin.api.feature.module.setting.implement.ValueSetting value) values.addProperty(setting.getName(), value.getValue());
            else if (setting instanceof ru.recoin.api.feature.module.setting.implement.SelectSetting value) values.addProperty(setting.getName(), value.getSelected());
            else if (setting instanceof ru.recoin.api.feature.module.setting.implement.TextSetting value) values.addProperty(setting.getName(), value.getText());
        }
        profile(name).modules.put(module.getName(), values);
        save();
    }

    public static boolean applyModule(String name, ru.recoin.api.feature.module.Module module) {
        JsonObject values = profile(name).modules.get(module.getName());
        if (values == null) return false;
        for (var setting : module.settings()) {
            if (!values.has(setting.getName())) continue;
            try {
                var stored = values.get(setting.getName());
                if (setting instanceof ru.recoin.api.feature.module.setting.implement.BooleanSetting value) value.setValue(stored.getAsBoolean());
                else if (setting instanceof ru.recoin.api.feature.module.setting.implement.ValueSetting value) value.setValue(stored.getAsFloat());
                else if (setting instanceof ru.recoin.api.feature.module.setting.implement.SelectSetting value && value.getList().contains(stored.getAsString())) value.selected(stored.getAsString());
                else if (setting instanceof ru.recoin.api.feature.module.setting.implement.TextSetting value) value.setText(stored.getAsString());
            } catch (RuntimeException error) {
                LoggerUtil.error("[Bots] Некорректное значение настройки " + setting.getName(), error);
            }
        }
        return true;
    }

    public static void pauseReconnect(String name, boolean paused) {
        runtime(name).paused = paused;
        if (paused) ru.recoin.common.util.warden.navigation.WardenSupport.WardenReconnect.cancel(name);
    }
    public static void delayReconnect(String name, long duration) { runtime(name).reconnectAt = System.currentTimeMillis() + duration; }

    public static void onChat(BotSession session, String raw) {
        Profile profile = profile(session.getName());
        Runtime state = runtime(session.getName());
        String clean = Formatting.strip(raw);
        if (clean == null) return;
        String lower = clean.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        if (profile.notifications && (lower.contains("autowarden") || lower.contains("умер") || lower.contains("погиб")
                || lower.contains("сундук") || lower.contains("лут") || lower.contains("выдан") || lower.contains("успеш"))) {
            state.notices.addLast(new Notice(now, clean));
            while (state.notices.size() > 100) state.notices.removeFirst();
        }
        if (!profile.autoLogin || profile.password.isBlank() || now - state.authAt < 3000) return;
        String password = profile.password.strip();
        if (password.chars().anyMatch(Character::isWhitespace)) return;
        if (lower.contains("/register ") || lower.contains("/reg ")) {
            state.authAt = now;
            BotSessions.sendChat(session, "/register " + password + " " + password);
        } else if (lower.contains("/login ") || lower.contains("/l ")) {
            state.authAt = now;
            BotSessions.sendChat(session, "/login " + password);
        }
    }

    public static List<Notice> notices(String name) { return new ArrayList<>(runtime(name).notices); }

    public static String disconnectReason(String name) { return runtime(name).disconnectReason; }

    public static void onDisconnect(BotSession session, String reason) {
        Runtime state = runtime(session.getName());
        state.disconnectReason = reason;
        state.joined = null;
        state.readyAt = 0;
        state.reconnectAt = Math.max(state.reconnectAt, System.currentTimeMillis() + 5000);
        if (profile(session.getName()).notifications) {
            state.notices.addLast(new Notice(System.currentTimeMillis(), "Отключение: " + reason));
            while (state.notices.size() > 100) state.notices.removeFirst();
        }
    }

    public static void tick() {
        long now = System.currentTimeMillis();
        for (Profile profile : List.copyOf(PROFILES.values())) {
            Runtime state = runtime(profile.name);
            BotSession session = BotSessions.find(profile.name);
            if (session != null && session.getState() == BotSession.State.PLAYING) {
                if (state.joined != session) { state.joined = session; state.readyAt = now + 1800; }
                if (state.readyAt > 0 && now >= state.readyAt) {
                    state.readyAt = 0;
                    if (!profile.command.isBlank()) BotSessions.sendChat(session, profile.command.startsWith("/") ? profile.command : "/" + profile.command);
                }
            } else if (profile.autoReconnect && !state.paused && state.reconnectAt > 0 && now >= state.reconnectAt
                    && !profile.address.isBlank() && (session == null || session.getState() == BotSession.State.DISCONNECTED)) {
                state.reconnectAt = now + 10000;
                BotSessions.connect(profile.name, profile.address);
            }
        }
    }
}
