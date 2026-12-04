package ru.recoin.common.util.stats;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.file.SafeFile;
import ru.recoin.common.util.logger.LoggerUtil;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ClientStats {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final long SAVE_INTERVAL_MS = 60_000L;
    private static final long MAX_GAP_MS = 5_000L;
    private static final double MAX_STEP_BLOCKS = 4.0D;
    public static final String SINGLEPLAYER = "Одиночная игра";

    private static Data data;
    private static long lastTouch;
    private static long lastSave;
    private static Vec3d lastPosition;
    private static boolean wasDead;

    private ClientStats() {
    }

    public static synchronized Data data() {
        if (data == null) load();
        return data;
    }

    private static void load() {
        Path file = file();
        Data loaded = null;
        if (Files.isRegularFile(file)) {
            try {
                loaded = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Data.class);
            } catch (Exception exception) {
                LoggerUtil.error("Unable to read client stats", exception);
            }
        }
        data = loaded == null ? new Data() : loaded;
        if (data.servers == null) data.servers = new HashMap<>();
        if (data.firstLaunch == 0L) data.firstLaunch = System.currentTimeMillis();
        data.launches++;
        lastSave = System.currentTimeMillis();
        Runtime.getRuntime().addShutdownHook(new Thread(ClientStats::save, "Recoin-Stats-Save"));
    }

    public static synchronized void touch() {
        data();
        advance();
    }

    public static synchronized void tick(MinecraftClient client) {
        Data stats = data();
        long elapsed = advance();
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            lastPosition = null;
            return;
        }
        stats.playMs += elapsed;
        ServerInfo server = client.getCurrentServerEntry();
        String key = server == null ? SINGLEPLAYER : server.address.toLowerCase(Locale.ROOT);
        stats.servers.merge(key, elapsed, Long::sum);

        boolean dead = player.isDead();
        if (dead && !wasDead) stats.deaths++;
        wasDead = dead;

        Vec3d position = player.getEntityPos();
        if (lastPosition != null) {
            double dx = position.x - lastPosition.x;
            double dz = position.z - lastPosition.z;
            double step = Math.sqrt(dx * dx + dz * dz);
            if (step <= MAX_STEP_BLOCKS) stats.distance += step;
        }
        lastPosition = position;
    }

    public static synchronized void countHit() {
        data().hits++;
    }

    public static synchronized void countTotem() {
        data().totems++;
    }

    public static synchronized void countEmote() {
        data().emotes++;
    }

    public static List<Map.Entry<String, Long>> topServers(int limit) {
        List<Map.Entry<String, Long>> entries;
        synchronized (ClientStats.class) {
            entries = new ArrayList<>(data().servers.entrySet());
        }
        entries.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        return entries.subList(0, Math.min(limit, entries.size()));
    }

    private static long advance() {
        long now = System.currentTimeMillis();
        long elapsed = lastTouch == 0L ? 0L : now - lastTouch;
        lastTouch = now;
        if (elapsed < 0L || elapsed > MAX_GAP_MS) elapsed = 0L;
        data.clientMs += elapsed;
        if (now - lastSave >= SAVE_INTERVAL_MS) {
            lastSave = now;
            save();
        }
        return elapsed;
    }

    public static synchronized void save() {
        if (data == null) return;
        try {
            SafeFile.writeString(file(), GSON.toJson(data));
        } catch (Exception exception) {
            LoggerUtil.error("Unable to save client stats", exception);
        }
    }

    private static Path file() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("recoin").resolve("stats.json");
    }

    public static final class Data {
        public long clientMs;
        public long playMs;
        public long launches;
        public long firstLaunch;
        public long hits;
        public long deaths;
        public long totems;
        public long emotes;
        public double distance;
        public Map<String, Long> servers = new HashMap<>();
    }
}
