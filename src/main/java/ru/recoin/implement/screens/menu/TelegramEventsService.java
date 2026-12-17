package ru.recoin.implement.screens.menu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import ru.recoin.core.Main;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class TelegramEventsService {
    public static final String DEFAULT_URL = "http://127.0.0.1:8765/events";
    private static final TelegramEventsService INSTANCE = new TelegramEventsService();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "TelegramEventsPoller");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicBoolean fetching = new AtomicBoolean(false);
    private final AtomicBoolean started = new AtomicBoolean(false);

    private volatile String endpointUrl = DEFAULT_URL;
    private volatile String botName = "@SpookyTimeBot";
    private volatile List<ServerEvent> events = List.of();
    private volatile MineSnapshot mines = new MineSnapshot(List.of(), 0, "");
    private volatile boolean firstPollComplete;
    private volatile long updatedAtMs;
    private volatile boolean connected;
    private volatile String lastError = "";
    private volatile boolean configLoaded;

    private TelegramEventsService() {
    }

    public static TelegramEventsService getInstance() {
        return INSTANCE;
    }

    public void ensureStarted() {
        loadConfigIfNeeded();
        if (started.compareAndSet(false, true)) {
            scheduler.scheduleWithFixedDelay(() -> poll(false), 0, 10, TimeUnit.SECONDS);
        }
    }

    public void refreshNow(boolean triggerRemotePoll) {
        loadConfigIfNeeded();
        scheduler.execute(() -> poll(triggerRemotePoll));
    }

    public String getEndpointUrl() {
        loadConfigIfNeeded();
        return endpointUrl;
    }

    public void setEndpointUrl(String rawUrl) {
        String normalized = normalizeUrl(rawUrl);
        this.endpointUrl = normalized;
        saveConfig();
        refreshNow(false);
    }

    public String getBotName() {
        return botName;
    }

    public List<ServerEvent> getEvents() {
        return events;
    }

    public record Mine(int anarchy, String level, long resetAt) {
        public long leftMillis() { return resetAt - System.currentTimeMillis(); }
    }

    public record MineSnapshot(List<Mine> mines, long updatedAtMs, String error) {
        public boolean fresh() {
            long age = System.currentTimeMillis() - updatedAtMs;
            return !mines.isEmpty() && age >= -5000 && age <= 90000;
        }
    }

    public MineSnapshot getMines() { return mines; }
    public boolean firstPollComplete() { return firstPollComplete; }

    public long getUpdatedAtMs() {
        return updatedAtMs;
    }

    public boolean isConnected() {
        return connected;
    }

    public boolean isFetching() {
        return fetching.get();
    }

    public String getLastError() {
        return lastError == null ? "" : lastError;
    }

    private void poll(boolean triggerRemotePoll) {
        if (!fetching.compareAndSet(false, true)) return;
        try {
            String target = endpointUrl;
            if (triggerRemotePoll) {
                target = toRefreshUrl(target);
            }
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(target))
                    .timeout(Duration.ofSeconds(triggerRemotePoll ? 16 : 4))
                    .header("Accept", "application/json");
            HttpRequest request = triggerRemotePoll
                    ? builder.POST(HttpRequest.BodyPublishers.noBody()).build()
                    : builder.GET().build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                connected = false;
                lastError = "HTTP " + response.statusCode();
                return;
            }
            BridgePayload payload = GSON.fromJson(response.body(), BridgePayload.class);
            if (payload == null) {
                connected = false;
                lastError = "Empty JSON";
                return;
            }
            long nowMs = System.currentTimeMillis();
            List<ServerEvent> parsed = new ArrayList<>();
            if (payload.events != null) {
                for (RawEvent raw : payload.events) {
                    if (raw == null) continue;
                    long endsAt = raw.endsAtMs > 0L
                            ? raw.endsAtMs
                            : nowMs + Math.max(0, raw.secondsLeft) * 1000L;
                    parsed.add(new ServerEvent(
                            raw.anarchy,
                            raw.slot,
                            raw.active,
                            safe(raw.name),
                            safe(raw.lootLevel),
                            safe(raw.status),
                            safe(raw.location),
                            raw.isWarp,
                            endsAt
                    ));
                }
            }
            parsed.sort(Comparator.comparing((ServerEvent e) -> !e.active())
                    .thenComparingLong(ServerEvent::remainingSeconds)
                    .thenComparingInt(ServerEvent::anarchy)
                    .thenComparingInt(ServerEvent::slot));
            this.events = List.copyOf(parsed);
            List<Mine> valid = payload.mines == null ? List.of() : payload.mines.stream()
                    .filter(m -> m != null && m.anarchy() > 0 && m.anarchy() <= 99999 && m.resetAt() > 0)
                    .sorted(Comparator.comparingLong(Mine::resetAt).thenComparingInt(Mine::anarchy))
                    .toList();
            mines = new MineSnapshot(valid, payload.minesUpdatedAtMs, safe(payload.minesError));
            if (payload.bot != null && !payload.bot.isBlank()) {
                this.botName = payload.bot;
            }
            this.updatedAtMs = payload.updatedAtMs > 0L ? payload.updatedAtMs : nowMs;
            this.connected = true;
            this.lastError = payload.error == null ? "" : payload.error;
        } catch (Exception ex) {
            this.connected = false;
            String msg = ex.getMessage();
            this.lastError = (msg == null || msg.isBlank()) ? ex.getClass().getSimpleName() : msg;
        } finally {
            firstPollComplete = true;
            fetching.set(false);
        }
    }

    private static String toRefreshUrl(String eventsUrl) {
        int queryIdx = eventsUrl.indexOf('?');
        String base = queryIdx >= 0 ? eventsUrl.substring(0, queryIdx) : eventsUrl;
        String query = queryIdx >= 0 ? eventsUrl.substring(queryIdx) : "";
        if (base.endsWith("/events")) {
            return base.substring(0, base.length() - "/events".length()) + "/refresh" + query;
        }
        return eventsUrl;
    }

    private static String normalizeUrl(String raw) {
        if (raw == null || raw.isBlank()) return DEFAULT_URL;
        String trimmed = raw.trim();
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            trimmed = "http://" + trimmed;
        }
        return trimmed;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private Path configPath() {
        return Main.getInstance().getClientInfoProvider().configsDir().toPath()
                .toAbsolutePath().normalize().resolve("telegram_events.json");
    }

    private void loadConfigIfNeeded() {
        if (configLoaded) return;
        configLoaded = true;
        try {
            Path path = configPath();
            if (!Files.exists(path)) return;
            String json = Files.readString(path, StandardCharsets.UTF_8);
            SavedConfig saved = GSON.fromJson(json, SavedConfig.class);
            if (saved != null && saved.endpointUrl != null && !saved.endpointUrl.isBlank()) {
                this.endpointUrl = normalizeUrl(saved.endpointUrl);
            }
        } catch (Exception ignored) {
        }
    }

    private void saveConfig() {
        try {
            Path path = configPath();
            Files.createDirectories(path.getParent());
            SavedConfig saved = new SavedConfig();
            saved.endpointUrl = endpointUrl;
            Files.writeString(path, GSON.toJson(saved), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    public record ServerEvent(
            int anarchy,
            int slot,
            boolean active,
            String name,
            String lootLevel,
            String status,
            String location,
            boolean isWarp,
            long endsAtMs
    ) {
        public long remainingSeconds() {
            return Math.max(0L, (endsAtMs - System.currentTimeMillis() + 500L) / 1000L);
        }

        public String formattedRemaining(boolean ru) {
            long total = remainingSeconds();
            long hours = total / 3600;
            long mins = (total % 3600) / 60;
            long secs = total % 60;
            if (hours > 0) {
                return ru
                        ? hours + " ч " + mins + " мин"
                        : hours + "h " + mins + "m";
            }
            if (mins > 0) {
                return ru
                        ? mins + " мин " + secs + " сек"
                        : mins + "m " + secs + "s";
            }
            return ru ? secs + " сек" : secs + "s";
        }
    }

    private static final class BridgePayload {
        boolean ok;
        String bot;
        long updatedAtMs;
        String error;
        List<RawEvent> events;
        List<Mine> mines;
        long minesUpdatedAtMs;
        String minesError;
    }

    private static final class RawEvent {
        int anarchy;
        int slot;
        boolean active;
        String name;
        String lootLevel;
        String status;
        String location;
        boolean isWarp;
        int secondsLeft;
        long endsAtMs;
    }

    private static final class SavedConfig {
        String endpointUrl;
    }
}
