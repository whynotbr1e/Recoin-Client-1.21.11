package ru.recoin.implement.screens.mainmenu;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class RoomStore {
    private static final Gson GSON = new Gson();

    List<Room> rooms = new ArrayList<>();
    Set<String> themes = new LinkedHashSet<>();
    Set<String> pets = new LinkedHashSet<>();
    Map<String, PetInfo> petInfo = new HashMap<>();
    Set<String> seenTalks = new LinkedHashSet<>();
    int floors = 1;
    int timeMode;
    int bond;
    boolean couple;
    String held = "";
    int outfit;

    private static File file() {
        return new File(new File(MinecraftClient.getInstance().runDirectory, "recoin"), "room.json");
    }

    static RoomStore load() {
        RoomStore store = new RoomStore();
        File file = file();
        if (file.exists()) {
            try {
                JsonObject json = GSON.fromJson(Files.readString(file.toPath(), StandardCharsets.UTF_8), JsonObject.class);
                if (json != null && json.has("rooms")) store = GSON.fromJson(json, RoomStore.class);
                else if (json != null) store.loadLegacy(json);
            } catch (Exception ignored) {
            }
        }
        if (store.petInfo == null) store.petInfo = new HashMap<>();
        if (store.held == null) store.held = "";
        if (store.seenTalks == null) store.seenTalks = new LinkedHashSet<>();
        if (store.rooms.isEmpty()) store.rooms.add(new Room());
        return store;
    }

    private void loadLegacy(JsonObject json) {
        Room room = new Room();
        if (json.has("floor")) room.floorTexture = json.get("floor").getAsString();
        if (json.has("wall")) room.wallTexture = json.get("wall").getAsString();
        if (json.has("themes")) json.getAsJsonArray("themes").forEach(e -> themes.add(e.getAsString()));
        if (json.has("placed")) {
            JsonArray list = json.getAsJsonArray("placed");
            list.forEach(e -> {
                JsonObject entry = e.getAsJsonObject();
                if (entry.get("id").getAsString().startsWith("item:")) {
                    room.placed.add(new Placed(entry.get("id").getAsString(), entry.get("x").getAsInt(), entry.get("y").getAsInt(), entry.get("z").getAsInt()));
                }
            });
        }
        rooms.add(room);
    }

    void save() {
        try {
            File file = file();
            file.getParentFile().mkdirs();
            Files.writeString(file.toPath(), GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    static final class Room {
        int floor;
        int size = 8;
        String floorTexture = "oak_planks";
        String wallTexture = "stone_bricks";
        List<Placed> placed = new ArrayList<>();
        List<Framed> frames = new ArrayList<>();
        List<String> pets = new ArrayList<>();
    }

    static final class Placed {
        String id;
        int x;
        int y;
        int z;
        int rot;
        int fill;
        boolean off;
        transient long placedAt;

        Placed(String id, int x, int y, int z) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    static final class Framed {
        String id;
        int side;
        int along;
        int row;
        boolean closed;

        Framed(String id, int side, int along, int row) {
            this.id = id;
            this.side = side;
            this.along = along;
            this.row = row;
        }
    }

    static final class PetInfo {
        String name = "";
        int love;
        float food = 70.0F;
        long fedAt = System.currentTimeMillis();

        float foodNow() {
            float lost = (System.currentTimeMillis() - fedAt) / 180_000.0F;
            return Math.max(0.0F, food - lost);
        }

        void feed(float amount) {
            food = Math.min(100.0F, foodNow() + amount);
            fedAt = System.currentTimeMillis();
        }
    }
}
