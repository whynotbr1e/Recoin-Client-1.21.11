package ru.recoin.common.script;

import hex.script.api.Chat;
import hex.script.api.Log;
import hex.script.api.Script;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.script.adapter.ScriptTexts;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public enum ScriptLog {
    INSTANCE;

    public static final int INFO = 0;
    public static final int WARN = 1;
    public static final int ERROR = 2;
    private static final Logger LOGGER = LoggerFactory.getLogger("Recoin Scripts");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final ArrayDeque<Line> lines = new ArrayDeque<>();
    private final Map<Object, Chat> chats = new ConcurrentHashMap<>();
    private final Map<Object, Log> logs = new ConcurrentHashMap<>();
    private long sequence;

    Chat chat(Object owner) {
        return chats.computeIfAbsent(owner, key -> new Chat(key, this::print, this::send));
    }

    Log log(Object owner) {
        return logs.computeIfAbsent(owner, key -> new Log(key, this::line));
    }

    void forget(Object owner) {
        chats.remove(owner);
        logs.remove(owner);
    }

    public List<Line> lines() {
        synchronized (lines) {
            return new ArrayList<>(lines);
        }
    }

    public void clear() {
        synchronized (lines) {
            lines.clear();
        }
    }

    public void client(int level, String text) {
        add("client", level, text);
        chatClient(Text.literal(text));
    }

    public void quiet(int level, String text) {
        add("client", level, text);
    }

    void warn(Object owner, String text) {
        line(owner, WARN, text, null);
    }

    private void line(Object owner, int level, String text, Throwable cause) {
        String source = source(owner);
        String full = cause == null ? text : text + " — " + describe(cause);
        add(source, level, full);
        String message = "[script] " + source + ": " + full;
        switch (level) {
            case WARN -> LOGGER.warn(message);
            case ERROR -> LOGGER.error(message, cause);
            default -> LOGGER.info(message);
        }
    }

    private void add(String source, int level, String text) {
        if (text == null) return;
        int clamped = Math.max(INFO, Math.min(ERROR, level));
        synchronized (lines) {
            while (lines.size() >= 1000) lines.pollFirst();
            lines.addLast(new Line(++sequence, TIME.format(LocalTime.now()), clamped, source, text));
        }
    }

    private void print(Object owner, String prefix, Object message) {
        chatClient(Text.literal("[" + (prefix == null ? source(owner) : prefix) + "] ").append(ScriptTexts.toMinecraft(message)));
    }

    private void send(String message) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.getNetworkHandler() == null) return;
        if (message.startsWith("/")) client.getNetworkHandler().sendChatCommand(message.substring(1));
        else client.getNetworkHandler().sendChatMessage(message);
    }

    private void chatClient(Text text) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        client.execute(() -> client.inGameHud.getChatHud().addMessage(QuickLogger.clientMessage(text)));
    }

    private String describe(Throwable error) {
        String message = error.getMessage();
        return error.getClass().getSimpleName() + (message == null ? "" : ": " + message);
    }

    private String source(Object owner) {
        if (owner instanceof Script script) {
            try {
                String name = script.name();
                if (name != null && !name.isEmpty()) return name;
            } catch (Throwable ignored) {
            }
        }
        return owner == null ? "client" : owner.getClass().getSimpleName();
    }

    public static String level(int level) {
        return switch (level) {
            case WARN -> "WARN";
            case ERROR -> "ERROR";
            default -> "INFO";
        };
    }

    public record Line(long seq, String stamp, int level, String source, String text) {
    }
}
