package ru.recoin.implement.features.draggables;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MediaLyrics {
    private static final String API = "https://lrclib.net/api/";
    private static final String NETEASE_SEARCH = "https://music.163.com/api/search/get?type=1&limit=8&s=";
    private static final String NETEASE_LYRIC = "https://music.163.com/api/song/lyric?lv=-1&id=";
    private static final String LYRICS_OVH = "https://api.lyrics.ovh/v1/";
    private static final Pattern NETEASE_CREDIT = Pattern.compile("(?m)^\\[[^]]*]\\s*[\\u4e00-\\u9fff ]+[:\\uff1a].*$");
    private static final Pattern TAG = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)]");
    private static final Pattern BRACKETS = Pattern.compile("\\s*[(\\[【][^)\\]】]*[)\\]】]");
    private static final Pattern FEAT = Pattern.compile("(?i)\\s+(feat\\.?|ft\\.?|featuring|prod\\.?)\\s+.*$");
    private static final Pattern ARTIST_SPLIT = Pattern.compile("(?i)\\s*(,|&|\\bx\\b|\\bfeat\\.?|\\bft\\.?)\\s*");
    private static final Pattern JUNK = Pattern.compile("(?iU)\\s*\\b(official\\s+(music\\s+)?(video|audio|clip)|lyric\\s+video|lyrics|visualizer|mood\\s+video|премьера\\s+клипа|клип|текст\\s+песни)\\b.*$");
    private static final Pattern DASH =Pattern.compile("\\s+[\\u2013\\u2014]\\s+");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();

    private static final long RETRY_MS = 20_000L;
    private static final double MAX_DURATION_GAP_SECONDS = 5.0D;
    private static final int FETCH_RETRIES = 6;
    private static final int URL_RETRIES = 2;
    private static final long RETRY_STEP_MS = 1_000L;
    private static final long MAX_RETRY_AFTER_MS = 8_000L;
    private static final int CACHE_SIZE = 64;
    private static final int NETEASE_MATCHES = 3;
    private static final Map<String, CompletableFuture<Result>> CACHE = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, CompletableFuture<Result>> eldest) {
            return size() > CACHE_SIZE;
        }
    };

    private volatile List<Line> lines = List.of();
    private volatile String key = "";
    private volatile boolean loading;
    private volatile boolean retryable;
    private volatile long failedAt;

    public void request(String title, String artist, long durationSeconds) {
        String next = title + '\n' + artist;
        boolean same = next.equals(key);
        if (same && (loading || !retryable || System.currentTimeMillis() - failedAt < RETRY_MS)) return;
        key = next;
        if (!same) lines = List.of();
        loading = true;
        load(next, title, artist, durationSeconds).whenComplete((result, error) -> {
            if (!next.equals(key)) return;
            boolean incomplete = error != null || result == null || result.incomplete();
            if (error == null && result != null && !result.lines().isEmpty()) lines = result.lines();
            retryable = incomplete;
            if (incomplete) failedAt = System.currentTimeMillis();
            loading = false;
        });
    }

    private static CompletableFuture<Result> load(String cacheKey, String title, String artist, long durationSeconds) {
        synchronized (CACHE) {
            CompletableFuture<Result> cached = CACHE.get(cacheKey);
            if (cached != null && (!cached.isDone() || !cached.join().incomplete())) return cached;
            CompletableFuture<Result> created = fetch(title, artist, durationSeconds);
            CACHE.put(cacheKey, created);
            return created;
        }
    }

    public List<Line> lines() {
        return lines;
    }

    boolean loading() {
        return loading;
    }

    public int index(long positionMs) {
        List<Line> current = lines;
        int found = -1;
        for (int i = 0; i < current.size(); i++) {
            if (current.get(i).time() > positionMs) break;
            found = i;
        }
        return found;
    }

    private static CompletableFuture<Result> fetch(String title, String artist, long durationSeconds) {
        String cleanTitle = DASH.matcher(cleanTitle(title)).replaceAll(" - ");
        String cleanArtist = cleanArtist(artist);
        List<Query> queries = new ArrayList<>();
        int dash = cleanTitle.indexOf(" - ");
        if (dash > 0) queries.add(new Query(cleanTitle(cleanTitle.substring(dash + 3)), cleanArtist(cleanTitle.substring(0, dash))));
        queries.add(new Query(cleanTitle, cleanArtist));
        String duration = durationSeconds > 0 ? "&duration=" + durationSeconds : "";
        Set<String> urls = new LinkedHashSet<>();
        if (!artist.isBlank()) urls.add(API + "get?" + pair(title, artist) + duration);
        for (Query query : queries) {
            if (!query.artist().isBlank()) urls.add(API + "get?" + pair(query.title(), query.artist()) + duration);
        }
        urls.add(API + "search?" + pair(cleanTitle, cleanArtist));
        if (dash > 0) {
            urls.add(API + "search?" + pair(queries.get(0).title(), queries.get(0).artist()));
            urls.add(API + "search?q=" + encode(cleanTitle.replace(" - ", " ")));
        }
        urls.add(API + "search?q=" + encode((cleanArtist + " " + cleanTitle).trim()));
        urls.add(API + "search?track_name=" + encode(cleanTitle));
        urls.add(API + "search?q=" + encode(cleanTitle));
        for (Query query : queries) {
            if (!query.artist().isBlank()) urls.add(API + "get?" + pair(query.title(), query.artist()));
        }
        Attempt attempt = new Attempt();
        return lrclib(new ArrayList<>(urls), 0, durationSeconds, List.of(), attempt)
                .thenCompose(found -> !found.isEmpty() && found.get(0).timed()
                        ? CompletableFuture.completedFuture(found)
                        : netease(queries, 0, durationSeconds, attempt).thenCompose(timed -> {
                            if (!timed.isEmpty()) return CompletableFuture.completedFuture(timed);
                            if (!found.isEmpty()) return CompletableFuture.completedFuture(found);
                            return lyricsOvh(queries, 0, durationSeconds, attempt);
                        }))
                .thenApply(found -> new Result(found, attempt.failed))
                .exceptionally(error -> new Result(List.of(), true));
    }

    private static CompletableFuture<List<Line>> lrclib(List<String> urls, int index, long durationSeconds, List<Line> plain, Attempt attempt) {
        if (index >= urls.size()) return CompletableFuture.completedFuture(plain);
        return send(urls.get(index), attempt, 0).thenCompose(body -> {
            List<Line> parsed = parseBody(body, durationSeconds);
            if (!parsed.isEmpty()) return CompletableFuture.completedFuture(parsed);
            return lrclib(urls, index + 1, durationSeconds, plain.isEmpty() ? parsePlainBody(body, durationSeconds) : plain, attempt);
        });
    }

    private static CompletableFuture<List<Line>> netease(List<Query> queries, int index, long durationSeconds, Attempt attempt) {
        if (index >= queries.size()) return CompletableFuture.completedFuture(List.of());
        Query query = queries.get(index);
        if (query.artist().isBlank()) return netease(queries, index + 1, durationSeconds, attempt);
        return send(NETEASE_SEARCH + encode(query.artist() + " " + query.title()), attempt, 0)
                .thenCompose(body -> neteaseLyric(neteaseMatches(body, query, durationSeconds), 0, attempt))
                .thenCompose(found -> found.isEmpty() ? netease(queries, index + 1, durationSeconds, attempt) : CompletableFuture.completedFuture(found));
    }

    private static CompletableFuture<List<Line>> neteaseLyric(List<Long> ids, int index, Attempt attempt) {
        if (index >= ids.size()) return CompletableFuture.completedFuture(List.of());
        return send(NETEASE_LYRIC + ids.get(index), attempt, 0).thenCompose(body -> {
            List<Line> parsed = parseNeteaseLyric(body);
            return parsed.isEmpty() ? neteaseLyric(ids, index + 1, attempt) : CompletableFuture.completedFuture(parsed);
        });
    }

    private static List<Long> neteaseMatches(String body, Query query, long durationSeconds) {
        if (body == null || body.isBlank()) return List.of();
        try {
            JsonObject result = JsonParser.parseString(body).getAsJsonObject().getAsJsonObject("result");
            if (result == null || !result.has("songs")) return List.of();
            String title = normalize(query.title());
            String artist = normalize(query.artist());
            List<Long> ids = new ArrayList<>();
            for (JsonElement element : result.getAsJsonArray("songs")) {
                JsonObject song = element.getAsJsonObject();
                if (!title.equals(normalize(cleanTitle(song.get("name").getAsString())))) continue;
                if (durationSeconds > 0 && Math.abs(song.get("duration").getAsLong() / 1000.0D - durationSeconds) > MAX_DURATION_GAP_SECONDS) continue;
                for (JsonElement performer : song.getAsJsonArray("artists")) {
                    if (artist.equals(normalize(performer.getAsJsonObject().get("name").getAsString()))) {
                        ids.add(song.get("id").getAsLong());
                        break;
                    }
                }
                if (ids.size() >= NETEASE_MATCHES) break;
            }
            return ids;
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    private static List<Line> parseNeteaseLyric(String body) {
        if (body == null || body.isBlank()) return List.of();
        try {
            JsonObject lrc = JsonParser.parseString(body).getAsJsonObject().getAsJsonObject("lrc");
            if (lrc == null || !lrc.has("lyric") || lrc.get("lyric").isJsonNull()) return List.of();
            return parseLrc(NETEASE_CREDIT.matcher(lrc.get("lyric").getAsString()).replaceAll(""));
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    private static CompletableFuture<List<Line>> lyricsOvh(List<Query> queries, int index, long durationSeconds, Attempt attempt) {
        if (index >= queries.size()) return CompletableFuture.completedFuture(List.of());
        Query query = queries.get(index);
        if (query.artist().isBlank()) return lyricsOvh(queries, index + 1, durationSeconds, attempt);
        return send(LYRICS_OVH + encode(query.artist()).replace("+", "%20") + "/" + encode(query.title()).replace("+", "%20"), attempt, 0).thenCompose(body -> {
            List<Line> parsed = parseOvh(body, durationSeconds);
            return parsed.isEmpty() ? lyricsOvh(queries, index + 1, durationSeconds, attempt) : CompletableFuture.completedFuture(parsed);
        });
    }

    private static List<Line> parseOvh(String body, long durationSeconds) {
        if (body == null || body.isBlank()) return List.of();
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            if (!root.has("lyrics") || root.get("lyrics").isJsonNull()) return List.of();
            return parsePlain(root.get("lyrics").getAsString(), durationSeconds);
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private static List<Line> parsePlainBody(String body, long durationSeconds) {
        if (body == null || body.isBlank()) return List.of();
        try {
            JsonElement root = JsonParser.parseString(body);
            JsonObject best = null;
            if (root.isJsonArray()) {
                for (JsonElement element : root.getAsJsonArray()) {
                    if (!element.isJsonObject() || !hasPlain(element.getAsJsonObject())) continue;
                    JsonObject object = element.getAsJsonObject();
                    if (best == null || durationGap(object, durationSeconds) < durationGap(best, durationSeconds)) best = object;
                }
            } else if (root.isJsonObject() && hasPlain(root.getAsJsonObject())) {
                best = root.getAsJsonObject();
            }
            return best == null ? List.of() : parsePlain(best.get("plainLyrics").getAsString(), durationSeconds);
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    private static boolean hasPlain(JsonObject object) {
        return object.has("plainLyrics") && !object.get("plainLyrics").isJsonNull()
                && !object.get("plainLyrics").getAsString().isBlank();
    }

    private static double durationGap(JsonObject object, long durationSeconds) {
        if (durationSeconds <= 0 || !object.has("duration") || object.get("duration").isJsonNull()) return Double.MAX_VALUE;
        return Math.abs(object.get("duration").getAsDouble() - durationSeconds);
    }

    private static List<Line> parsePlain(String text, long durationSeconds) {
        List<String> rows = new ArrayList<>();
        for (String raw : text.split("\\r?\\n")) {
            String row = raw.trim();
            if (!row.isEmpty()) rows.add(row);
        }
        if (rows.isEmpty()) return List.of();
        long step = durationSeconds > 0 ? durationSeconds * 1000L / rows.size() : 4000L;
        List<Line> result = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) result.add(new Line(i * step, rows.get(i).split("\\s+"), false));
        return List.copyOf(result);
    }

    private static List<Line> parseBody(String body, long durationSeconds) {
        if (body == null || body.isBlank()) return List.of();
        try {
            JsonElement root = JsonParser.parseString(body);
            if (root.isJsonArray()) return parseSearch(root.getAsJsonArray(), durationSeconds);
            if (!root.isJsonObject()) return List.of();
            double gap = durationGap(root.getAsJsonObject(), durationSeconds);
            return gap == Double.MAX_VALUE || gap <= MAX_DURATION_GAP_SECONDS ? parseObject(root) : List.of();
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    private static String pair(String title, String artist) {
        return "track_name=" + encode(title) + (artist.isBlank() ? "" : "&artist_name=" + encode(artist));
    }

    private static String cleanTitle(String title) {
        String result = title.split("\\s+[|/]{1,2}\\s+", 2)[0];
        result = BRACKETS.matcher(result).replaceAll("");
        result = FEAT.matcher(result).replaceAll("");
        result = JUNK.matcher(result).replaceAll("");
        result = result.replaceAll("[\"«»“”]", "");
        return result.replaceAll("\\s+", " ").trim();
    }

    private static String cleanArtist(String artist) {
        String result = artist.replaceAll("(?i)\\s*-\\s*topic$", "").replaceAll("(?i)vevo$", "");
        result = ARTIST_SPLIT.split(result, 2)[0];
        return result.replaceAll("\\s+", " ").trim();
    }

    private static CompletableFuture<String> send(String url, Attempt attempt, int tries) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("User-Agent", "RecoinDLC")
                .GET().build();
        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .handle((response, error) -> {
                    if (error == null && response.statusCode() == 200) return CompletableFuture.completedFuture(response.body());
                    if (error == null && !isTemporary(response.statusCode())) return CompletableFuture.<String>completedFuture(null);
                    if (tries >= URL_RETRIES || attempt.retries.getAndDecrement() <= 0) {
                        attempt.failed = true;
                        return CompletableFuture.<String>completedFuture(null);
                    }
                    long delay = Math.max(RETRY_STEP_MS * (tries + 1), error == null ? retryAfter(response) : 0L);
                    return CompletableFuture.runAsync(() -> {}, CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS))
                            .thenCompose(ignored -> send(url, attempt, tries + 1));
                })
                .thenCompose(Function.identity());
    }

    private static boolean isTemporary(int status) {
        return status == 429 || status >= 500;
    }

    private static long retryAfter(HttpResponse<String> response) {
        try {
            return response.headers().firstValue("Retry-After")
                    .map(value -> Math.min(Long.parseLong(value.trim()) * 1000L, MAX_RETRY_AFTER_MS)).orElse(0L);
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private static List<Line> parseSearch(JsonArray array, long durationSeconds) {
        List<JsonObject> candidates = new ArrayList<>();
        for (JsonElement element : array) {
            if (!element.isJsonObject() || !hasSynced(element.getAsJsonObject())) continue;
            JsonObject candidate = element.getAsJsonObject();
            double gap = durationGap(candidate, durationSeconds);
            if (gap == Double.MAX_VALUE || gap <= MAX_DURATION_GAP_SECONDS) candidates.add(candidate);
        }
        if (candidates.isEmpty()) return List.of();
        if (durationSeconds > 0) {
            candidates.sort(Comparator.comparingDouble(object -> object.has("duration") && !object.get("duration").isJsonNull()
                    ? Math.abs(object.get("duration").getAsDouble() - durationSeconds) : Double.MAX_VALUE));
        }
        return parseObject(candidates.get(0));
    }

    private static boolean hasSynced(JsonObject object) {
        return object.has("syncedLyrics") && !object.get("syncedLyrics").isJsonNull()
                && !object.get("syncedLyrics").getAsString().isBlank();
    }

    private static List<Line> parseObject(JsonElement element) {
        if (!element.isJsonObject() || !hasSynced(element.getAsJsonObject())) return List.of();
        return parseLrc(element.getAsJsonObject().get("syncedLyrics").getAsString());
    }

    private static List<Line> parseLrc(String lrc) {
        List<Line> result = new ArrayList<>();
        for (String raw : lrc.split("\\r?\\n")) {
            Matcher matcher = TAG.matcher(raw);
            List<Long> times = new ArrayList<>();
            int textStart = 0;
            while (matcher.find() && matcher.start() == textStart) {
                long minutes = Long.parseLong(matcher.group(1));
                double seconds = Double.parseDouble(matcher.group(2));
                times.add(minutes * 60_000L + Math.round(seconds * 1000.0D));
                textStart = matcher.end();
            }
            String text = raw.substring(textStart).trim();
            if (times.isEmpty() || text.isEmpty()) continue;
            String[] words = text.split("\\s+");
            for (long time : times) result.add(new Line(time, words, true));
        }
        result.sort(Comparator.comparingLong(Line::time));
        return List.copyOf(result);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    public record Line(long time, String[] words, boolean timed) {
    }

    private record Query(String title, String artist) {
    }

    private record Result(List<Line> lines, boolean incomplete) {
    }

    private static final class Attempt {
        private final AtomicInteger retries = new AtomicInteger(FETCH_RETRIES);
        private volatile boolean failed;
    }
}
