package ru.recoin.implement.screens.menu.casino;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public final class CasinoWallet {
    public static final long START_BALANCE = 10_000L;
    private static final Gson GSON = new Gson();
    private static long balance;
    private static long biggestWin;
    private static int rounds;
    private static boolean loaded;
    private static final int GRANT_VERSION = 2;
    public static final int DAILY_SPINS = 5;
    private static final java.util.Set<String> unlocked = new java.util.LinkedHashSet<>();
    private static String spinDate = "";
    private static int spinsToday;
    private static final boolean DEV = net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment();
    private static final java.util.List<String> inventory = new java.util.ArrayList<>();

    private CasinoWallet() {
    }

    private static File file() {
        return new File(new File(MinecraftClient.getInstance().runDirectory, "recoin"), "casino.json");
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        File file = file();
        boolean granted = false;
        int grantVersion = 0;
        try {
            if (file.exists()) {
                JsonObject json = GSON.fromJson(Files.readString(file.toPath(), StandardCharsets.UTF_8), JsonObject.class);
                if (json != null) {
                    granted = json.has("granted") && json.get("granted").getAsBoolean();
                    balance = json.has("balance") ? Math.max(0L, json.get("balance").getAsLong()) : 0L;
                    biggestWin = json.has("biggestWin") ? json.get("biggestWin").getAsLong() : 0L;
                    rounds = json.has("rounds") ? json.get("rounds").getAsInt() : 0;
                    grantVersion = json.has("grantVersion") ? json.get("grantVersion").getAsInt() : 1;
                    spinDate = json.has("spinDate") ? json.get("spinDate").getAsString() : "";
                    spinsToday = json.has("spinsToday") ? json.get("spinsToday").getAsInt() : 0;
                    if (json.has("unlocked")) json.getAsJsonArray("unlocked").forEach(e -> unlocked.add(e.getAsString()));
                    if (json.has("inventory")) json.getAsJsonArray("inventory").forEach(e -> {
                        if (CasinoItems.byId(e.getAsString()) != null) inventory.add(e.getAsString());
                    });
                }
            }
        } catch (Exception ignored) {
            granted = true;
            grantVersion = GRANT_VERSION;
        }
        if (!granted) {
            balance = START_BALANCE;
            save();
        } else if (grantVersion < GRANT_VERSION) {
            balance = Math.max(balance, START_BALANCE);
            save();
        }
    }

    private static void save() {
        JsonObject json = new JsonObject();
        json.addProperty("granted", true);
        json.addProperty("balance", balance);
        json.addProperty("biggestWin", biggestWin);
        json.addProperty("rounds", rounds);
        json.addProperty("grantVersion", GRANT_VERSION);
        json.addProperty("spinDate", spinDate);
        json.addProperty("spinsToday", spinsToday);
        com.google.gson.JsonArray list = new com.google.gson.JsonArray();
        unlocked.forEach(list::add);
        json.add("unlocked", list);
        com.google.gson.JsonArray items = new com.google.gson.JsonArray();
        inventory.forEach(items::add);
        json.add("inventory", items);
        try {
            File file = file();
            file.getParentFile().mkdirs();
            Files.writeString(file.toPath(), GSON.toJson(json), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    public static long balance() {
        load();
        return balance;
    }

    public static long biggestWin() {
        load();
        return biggestWin;
    }

    public static int rounds() {
        load();
        return rounds;
    }

    public static boolean bet(long amount) {
        load();
        if (amount <= 0 || amount > balance) return false;
        balance -= amount;
        rounds++;
        save();
        return true;
    }

    public static boolean spend(long amount) {
        load();
        if (amount <= 0 || amount > balance) return false;
        balance -= amount;
        save();
        return true;
    }

    public static void refund(long amount) {
        load();
        if (amount <= 0) return;
        balance += amount;
        save();
    }

    public static boolean isUnlocked(String item) {
        load();
        return DEV || unlocked.contains(item);
    }

    public static void unlock(String item) {
        load();
        if (unlocked.add(item)) save();
    }

    private static String today() {
        return java.time.LocalDate.now().toString();
    }

    public static int spinsLeft() {
        load();
        if (!today().equals(spinDate)) return DAILY_SPINS;
        return Math.max(0, DAILY_SPINS - spinsToday);
    }

    public static boolean useSpin() {
        load();
        if (!today().equals(spinDate)) {
            spinDate = today();
            spinsToday = 0;
        }
        if (spinsToday >= DAILY_SPINS) return false;
        spinsToday++;
        save();
        return true;
    }

    public static java.util.List<String> inventory() {
        load();
        return java.util.Collections.unmodifiableList(inventory);
    }

    public static void addItem(String id) {
        load();
        inventory.add(id);
        save();
    }

    public static String takeItem(int index) {
        load();
        if (index < 0 || index >= inventory.size()) return null;
        String id = inventory.remove(index);
        save();
        return id;
    }

    public static void replaceItem(int index, String id) {
        load();
        if (index < 0 || index >= inventory.size()) return;
        inventory.set(index, id);
        save();
    }

    public static long sell(int index) {
        String id = takeItem(index);
        if (id == null) return 0;
        balance += CasinoItems.byId(id).value();
        save();
        return CasinoItems.byId(id).value();
    }

    public static long sellAll() {
        load();
        long total = 0;
        for (String id : inventory) total += CasinoItems.byId(id).value();
        inventory.clear();
        balance += total;
        save();
        return total;
    }

    public static void pay(long amount) {
        load();
        if (amount <= 0) return;
        balance += amount;
        biggestWin = Math.max(biggestWin, amount);
        save();
    }
}
