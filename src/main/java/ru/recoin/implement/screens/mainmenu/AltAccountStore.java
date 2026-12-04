package ru.recoin.implement.screens.mainmenu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;
import ru.recoin.api.file.SafeFile;
import ru.recoin.mixins.MinecraftClientSessionAccessor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;

final class AltAccountStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private AltAccountStore() {
    }

    static Snapshot load() {
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        LinkedHashSet<String> favorites = new LinkedHashSet<>();
        LinkedHashSet<String> generated = new LinkedHashSet<>();
        Map<String, String> dates = new LinkedHashMap<>();
        Map<String, String> microsoft = new LinkedHashMap<>();
        Path file = file();
        boolean readable = true;
        if (Files.isRegularFile(file)) {
            try {
                AccountData data = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), AccountData.class);
                if (data != null && data.accounts != null) {
                    for (String account : data.accounts) {
                        if (isValid(account) && !isDefaultLaunchUsername(account)) {
                            addIgnoreCase(unique, account);
                        }
                    }
                }
                if (data != null && data.favorites != null) {
                    for (String favorite : data.favorites) {
                        if (isValid(favorite)) addIgnoreCase(favorites, favorite);
                    }
                }
                if (data != null && data.generated != null) {
                    for (String nickname : data.generated) {
                        if (isValid(nickname)) addIgnoreCase(generated, nickname);
                    }
                }
                if (data != null && data.dates != null) dates.putAll(data.dates);
                if (data != null && data.microsoft != null) microsoft.putAll(data.microsoft);
            } catch (IOException | JsonSyntaxException error) {
                readable = false;
                backupBroken(file, error);
            }
        }
        List<String> result = new ArrayList<>(unique);
        favorites.removeIf(name -> !containsIgnoreCase(result, name));
        dates.keySet().removeIf(name -> !containsIgnoreCase(result, name));
        microsoft.keySet().removeIf(name -> !containsIgnoreCase(result, name));
        String lastAccount = null;
        if (Files.isRegularFile(file)) {
            try {
                AccountData data = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), AccountData.class);
                if (data != null && isValid(data.lastAccount)) lastAccount = data.lastAccount;
            } catch (IOException | JsonSyntaxException ignored) { }
        }
        Snapshot snapshot = new Snapshot(result, favorites, dates, generated, lastAccount, microsoft);
        if (readable) save(snapshot);
        return snapshot;
    }

    static void save(Snapshot snapshot) {
        try {
            SafeFile.writeString(file(), GSON.toJson(new AccountData(
                    new ArrayList<>(snapshot.accounts()),
                    new ArrayList<>(snapshot.favorites()),
                    new LinkedHashMap<>(snapshot.dates()),
                    new ArrayList<>(snapshot.generated()), snapshot.lastAccount(),
                    new LinkedHashMap<>(snapshot.microsoft())
            )));
        } catch (IOException error) {
            System.err.println("[Recoin] Cannot save alt accounts: " + error.getMessage());
        }
    }

    private static void backupBroken(Path file, Exception error) {
        System.err.println("[Recoin] Cannot read alt accounts: " + error.getMessage());
        try {
            Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException copyError) {
            System.err.println("[Recoin] Cannot back up alt accounts: " + copyError.getMessage());
        }
    }

    static void restoreLastAccount() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!isDefaultLaunchUsername(client.getSession().getUsername())) return;
        Snapshot snapshot = load();
        String name = snapshot.lastAccount();
        if (!isValid(name)) return;
        ((MinecraftClientSessionAccessor) client).recoin$setSession(new Session(name,
                UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)),
                "", Optional.empty(), Optional.empty()));
        String refreshToken = microsoftToken(snapshot, name);
        if (refreshToken != null) MicrosoftLogin.shared().refresh(refreshToken);
    }

    static String microsoftToken(Snapshot snapshot, String name) {
        for (Map.Entry<String, String> entry : snapshot.microsoft().entrySet()) {
            if (entry.getKey().equalsIgnoreCase(name)) return entry.getValue();
        }
        return null;
    }

    static void rememberMicrosoft(String name, String refreshToken, String date) {
        Snapshot snapshot = load();
        List<String> accounts = new ArrayList<>(snapshot.accounts());
        if (!containsIgnoreCase(accounts, name)) accounts.add(name);
        Map<String, String> microsoft = new LinkedHashMap<>(snapshot.microsoft());
        microsoft.keySet().removeIf(key -> key.equalsIgnoreCase(name));
        microsoft.put(name, refreshToken);
        Map<String, String> dates = new LinkedHashMap<>(snapshot.dates());
        if (dates.keySet().stream().noneMatch(key -> key.equalsIgnoreCase(name))) dates.put(name, date);
        save(new Snapshot(accounts, snapshot.favorites(), dates, snapshot.generated(), name, microsoft));
    }

    static boolean containsIgnoreCase(List<String> accounts, String name) {
        return accounts.stream().anyMatch(account -> account.equalsIgnoreCase(name));
    }

    private static void addIgnoreCase(LinkedHashSet<String> accounts, String name) {
        if (accounts.stream().noneMatch(account -> account.equalsIgnoreCase(name))) accounts.add(name);
    }

    private static boolean isValid(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{3,16}");
    }

    private static boolean isDefaultLaunchUsername(String name) {
        return name.matches("(?i)Player\\d+");
    }

    private static Path file() {
        return MinecraftClient.getInstance().runDirectory.toPath()
                .resolve("recoin").resolve("accounts.json");
    }

    record Snapshot(List<String> accounts, Set<String> favorites, Map<String, String> dates,
                    Set<String> generated, String lastAccount, Map<String, String> microsoft) {
    }

    private static final class AccountData {
        private List<String> accounts;
        private List<String> favorites;
        private Map<String, String> dates;
        private List<String> generated;
        private String lastAccount;
        private Map<String, String> microsoft;

        private AccountData(List<String> accounts, List<String> favorites, Map<String, String> dates,
                            List<String> generated, String lastAccount, Map<String, String> microsoft) {
            this.accounts = accounts;
            this.favorites = favorites;
            this.dates = dates;
            this.generated = generated;
            this.lastAccount = lastAccount;
            this.microsoft = microsoft;
        }
    }
}
