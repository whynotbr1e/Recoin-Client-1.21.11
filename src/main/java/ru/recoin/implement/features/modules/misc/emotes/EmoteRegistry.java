package ru.recoin.implement.features.modules.misc.emotes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.loading.UniversalAnimLoader;
import net.minecraft.util.Identifier;
import ru.recoin.common.util.logger.LoggerUtil;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class EmoteRegistry {
    private static final String ROOT = "/assets/minecraft/emotes/";
    private static final List<String> BUILT_IN = List.of(
            "backflip", "clap", "club_penguin_dance", "crying", "here", "kazotsky_kick",
            "palm", "point", "roblox_potion_dance", "twerk", "waving"
    );
    private static CompletableFuture<Map<String, Emote>> loading;

    private EmoteRegistry() {
    }

    public static void ensureLoading() {
        if (loading == null) loading = CompletableFuture.supplyAsync(EmoteRegistry::load);
    }

    public static Map<String, Emote> all() {
        ensureLoading();
        return loading.getNow(Map.of());
    }

    public static Emote find(String id) {
        return id == null ? null : all().get(id);
    }

    private static Map<String, Emote> load() {
        Map<String, Emote> emotes = new LinkedHashMap<>();
        List<String> ids = new ArrayList<>(BUILT_IN);
        ids.addAll(readIndex());
        for (String id : ids) {
            Emote emote = loadEmote(id);
            if (emote != null) emotes.put(id, emote);
        }
        return Collections.unmodifiableMap(emotes);
    }

    private static List<String> readIndex() {
        try (InputStream stream = EmoteRegistry.class.getResourceAsStream(ROOT + "spemotes/index.txt")) {
            if (stream == null) return List.of();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                return reader.lines().map(String::trim).filter(line -> !line.isEmpty() && !line.startsWith("#")).toList();
            }
        } catch (IOException exception) {
            LoggerUtil.error("Unable to read emote index", exception);
            return List.of();
        }
    }

    private static Emote loadEmote(String id) {
        try (InputStream stream = EmoteRegistry.class.getResourceAsStream(ROOT + id + ".json")) {
            if (stream == null) return null;
            Collection<Animation> animations = UniversalAnimLoader.loadAnimations(stream).values();
            if (animations.isEmpty()) return null;
            Animation animation = animations.iterator().next();
            return new Emote(id, name(animation, id), Identifier.of("minecraft", "emotes/" + id + ".png"), animation);
        } catch (Exception exception) {
            LoggerUtil.error("Unable to load emote " + id, exception);
            return null;
        }
    }

    private static String name(Animation animation, String id) {
        Object value = animation.data().getRaw("name");
        if (value instanceof String text && !text.isBlank()) {
            try {
                JsonElement json = JsonParser.parseString(text);
                if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) return json.getAsString();
                if (json.isJsonObject()) {
                    JsonObject object = json.getAsJsonObject();
                    if (object.has("fallback") && object.get("fallback").isJsonPrimitive()) return object.get("fallback").getAsString();
                }
            } catch (RuntimeException ignored) {
            }
            return text;
        }
        String plain = id.substring(id.lastIndexOf('/') + 1).replace('_', ' ');
        return Character.toUpperCase(plain.charAt(0)) + plain.substring(1);
    }

    public record Emote(String id, String name, Identifier icon, Animation animation) {
    }
}
