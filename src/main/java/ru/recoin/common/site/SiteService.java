package ru.recoin.common.site;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import ru.kotopushka.protection.cloudconfig.config.CloudConfig;
import ru.kotopushka.protection.cloudconfig.error.CloudConfigException;
import ru.kotopushka.protection.friends.FriendLists;
import ru.kotopushka.protection.friends.Player;
import ru.kotopushka.protection.friends.error.FriendsException;
import ru.kotopushka.protection.irc.ChatMessage;
import ru.kotopushka.protection.irc.error.IrcException;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.file.impl.ModuleFile;
import ru.recoin.api.file.SafeFile;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.core.Main;
import ru.recoin.core.client.UserProfile;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.movement.pitbike.GarageFrame;
import ru.recoin.implement.features.modules.movement.pitbike.VehicleShare;

import java.util.Comparator;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class SiteService {
    public static final SiteService INSTANCE = new SiteService();
    @FunctionalInterface
    public interface Request<T> { T run(SiteConnection.Session session) throws Exception; }
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "Recoin-Site");
        thread.setDaemon(true);
        return thread;
    });
    private record IrcEntry(ChatMessage message, String server) {}
    private record IrcGameSession(ClientPlayNetworkHandler handler, long joinedAt) {}
    private volatile IrcGameSession ircGameSession;
    private volatile IrcTags.Tag ircTag = IrcTags.OWNER;
    private Path ircTagFile;
    private SiteConnection connection;
    private Main main;
    private volatile FriendLists friends = new FriendLists(List.of(), List.of(), List.of());
    private volatile String status = "Не подключено";
    private volatile boolean ircEnabled = true;
    private volatile String activity = "В меню";
    private volatile String server;
    private volatile boolean stopped;
    private long cursor;
    private long nextFriends;
    private long nextPresence;
    private long retryAt;
    private int failures;

    private SiteService() {}

    public void start(Main main) {
        if (connection != null) return;
        this.main = main;
        SiteCredentials.captureLauncherSessionToken();
        ircTagFile = main.getClientInfoProvider().clientDir().toPath().resolve("irc-tag.json");
        connection = new SiteConnection(main.getClientInfoProvider().clientDir().toPath());
        main.getEventManager().register(this);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                ircGameSession = new IrcGameSession(handler, System.currentTimeMillis()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            VehicleShare.withdraw();
            VehicleShare.reset();
            IrcGameSession active = ircGameSession;
            if (active != null && active.handler() == handler) ircGameSession = null;
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> close());
        worker.scheduleWithFixedDelay(this::poll, 1, 3, TimeUnit.SECONDS);
        worker.execute(() -> {
            try {
                if (Files.isRegularFile(ircTagFile)) ircTag = IrcTags.find(new com.google.gson.Gson()
                        .fromJson(Files.readString(ircTagFile), String.class));
            } catch (Exception ignored) {}
        });
    }

    public String status() { return status; }
    public boolean connected() { return connection != null && connection.connected(); }
    public FriendLists friends() { return friends; }
    public boolean ircEnabled() { return ircEnabled; }
    public void setIrcEnabled(boolean value) { ircEnabled = value; }
    public boolean canChooseIrcTag(IrcTags.Tag tag) { return IrcTags.canChoose(tag, UserProfile.getUsername()); }
    public IrcTags.Tag ircTag() {
        IrcTags.Tag selected = ircTag;
        return canChooseIrcTag(selected) ? selected : IrcTags.NONE;
    }

    public CompletableFuture<IrcTags.Tag> selectIrcTag(String value) {
        IrcTags.Tag tag = IrcTags.find(value);
        if (!canChooseIrcTag(tag)) return CompletableFuture.failedFuture(
                new IllegalArgumentException("Этот тег IRC доступен только владельцам"));
        return CompletableFuture.supplyAsync(() -> {
            try { SafeFile.writeString(ircTagFile, new com.google.gson.Gson().toJson(tag.id())); }
            catch (java.io.IOException error) { throw new java.util.concurrent.CompletionException(error); }
            ircTag = tag;
            return tag;
        }, worker);
    }

    public void reconnect() {
        worker.execute(() -> {
            connection.reset();
            nextFriends = nextPresence = retryAt = 0;
            failures = 0;
            status = "Подключение…";
            MinecraftClient.getInstance().execute(() -> FriendUtils.setCloudFriends(List.of()));
            friends = new FriendLists(List.of(), List.of(), List.of());
            poll();
        });
    }

    public <T> CompletableFuture<T> request(Request<T> request) {
        return CompletableFuture.supplyAsync(() -> {
            if (stopped) throw new IllegalStateException("Клиент остановлен");
            try {
                SiteConnection.Session session = connection.session();
                T result = request.run(session);
                failures = 0;
                retryAt = 0;
                status = "Подключено к recoindlc.fun";
                return result;
            } catch (Exception error) {
                handleFailure(error);
                throw new java.util.concurrent.CompletionException(error);
            }
        }, worker);
    }

    public CompletableFuture<List<CloudConfig>> configs() { return request(s -> s.configs.list()); }
    public CompletableFuture<List<MarketClient.Item>> market() { return request(s -> s.market.list()); }
    public CompletableFuture<CloudConfig> saveConfig(String title) {
        String content = modules().exportJson();
        return request(s -> s.configs.create(title, "Recoin DLC 1.21.11", content));
    }
    public CompletableFuture<CloudConfig> updateConfig(CloudConfig config) {
        String content = modules().exportJson();
        return request(s -> s.configs.update(config.id(), config.title(), config.description(), content));
    }
    public CompletableFuture<CloudConfig> updateConfig(long id) {
        String content = modules().exportJson();
        return request(s -> {
            CloudConfig config = s.configs.get(id);
            return s.configs.update(id, config.title(), config.description(), content);
        });
    }
    public CompletableFuture<Void> deleteConfig(long id) {
        return request(s -> { s.configs.delete(id); return null; });
    }
    public CompletableFuture<String> configContent(long id) { return request(s -> s.configs.get(id).content()); }
    public CompletableFuture<String> marketContent(long id) { return request(s -> s.market.download(id)); }
    public CompletableFuture<FriendLists> refreshFriends() { return request(s -> updateFriends(s.friends.list())); }
    public CompletableFuture<List<Player>> searchFriends(String query) { return request(s -> s.friends.search(query)); }
    public CompletableFuture<FriendLists> friendAction(String action, long uid) {
        return request(s -> updateFriends(switch (action) {
            case "request" -> s.friends.sendRequest(uid);
            case "accept" -> s.friends.acceptRequest(uid);
            case "decline" -> s.friends.declineRequest(uid);
            case "cancel" -> s.friends.cancelRequest(uid);
            case "remove" -> s.friends.removeFriend(uid);
            default -> throw new IllegalArgumentException("Неизвестное действие");
        }));
    }
    public CompletableFuture<ChatMessage> sendMessage(String text) {
        if (!ircEnabled) return CompletableFuture.failedFuture(new IllegalStateException("IRC выключен: .irc on"));
        String encoded = IrcTags.encode(ircTag(), text, UserProfile.getUsername());
        return request(s -> s.irc.send(encoded));
    }

    public void applyConfig(String content) throws Exception {
        main.getFileController().saveFile("before-cloud-" + System.currentTimeMillis() + ".json");
        modules().importJson(content);
    }

    private ModuleFile modules() {
        return main.getFileRepository().getClientFiles().stream().filter(ModuleFile.class::isInstance)
                .map(ModuleFile.class::cast).findFirst().orElseThrow();
    }

    private FriendLists updateFriends(FriendLists lists) {
        friends = lists;
        MinecraftClient.getInstance().execute(() -> {
            if (!stopped) FriendUtils.setCloudFriends(lists.friends().stream().map(Player::nickname).toList());
        });
        return lists;
    }

    private void poll() {
        if (stopped || System.currentTimeMillis() < retryAt) return;
        SiteConnection.Session session;
        try {
            session = connection.session();
        } catch (Exception error) {
            handleFailure(error);
            return;
        }
        boolean failed = false;
        IrcGameSession gameSession = ircGameSession;
        if (ircEnabled && gameSession != null) {
            try {
                List<ChatMessage> messages = session.irc.messages(cursor).stream()
                        .sorted(Comparator.comparingLong(ChatMessage::id)).filter(m -> m.id() > cursor).toList();
                if (!messages.isEmpty() && ircGameSession == gameSession) {
                    cursor = messages.getLast().id();
                    List<ChatMessage> live = messages.stream()
                            .filter(message -> message.timestamp() >= gameSession.joinedAt())
                            .toList();
                    var groups = live.stream().collect(java.util.stream.Collectors.partitioningBy(
                            message -> GarageFrame.parse(message.text()) != null));
                    List<ChatMessage> frames = groups.get(true);
                    List<ChatMessage> chat = groups.get(false);
                    List<ChatMessage> recent = chat.subList(Math.max(0, chat.size() - 30), chat.size());
                    List<Player> knownPlayers = friends.friends();
                    int localUid = UserProfile.getUid();
                    List<IrcEntry> entries = recent.stream()
                            .map(message -> new IrcEntry(message, senderServer(message.uid(), localUid, session.shareServer, knownPlayers)))
                            .toList();
                    if (!entries.isEmpty() || !frames.isEmpty()) {
                        MinecraftClient client = MinecraftClient.getInstance();
                        client.execute(() -> {
                            if (stopped || !ircEnabled || ircGameSession != gameSession
                                    || client.getNetworkHandler() != gameSession.handler()) return;
                            frames.forEach(VehicleShare::accept);
                            for (IrcEntry entry : entries) {
                                client.inGameHud.getChatHud().addMessage(IrcChatStyle.message(entry.message(), entry.server()));
                            }
                        });
                    }
                }
            } catch (Exception error) {
                handleFailure(error);
                if (!connection.connected()) return;
                failed = true;
            }
        }
        long now = System.currentTimeMillis();
        if (now >= nextFriends) {
            nextFriends = now + 20_000;
            try { updateFriends(session.friends.list()); }
            catch (Exception error) {
                handleFailure(error);
                if (!connection.connected()) return;
                failed = true;
            }
        }
        if (now >= nextPresence) {
            nextPresence = now + 30_000;
            try { session.friends.updatePresence(activity, session.shareServer ? server : null); }
            catch (Exception error) { handleFailure(error); failed = true; }
        }
        if (!failed) {
            failures = 0;
            retryAt = 0;
            status = "Подключено к recoindlc.fun";
        }
    }

    private void handleFailure(Throwable error) {
        if (error instanceof InterruptedException) Thread.currentThread().interrupt();
        int code = statusCode(error);
        String source = connection == null ? "" : connection.lastTokenSource();
        status = describe(error, source);
        System.out.println("[Recoin-Site] Request failed status=" + code + " source=" + source + " error=" + error.getClass().getSimpleName());
        if (code == 401) {
            connection.reset();
            nextFriends = nextPresence = 0;
            friends = new FriendLists(List.of(), List.of(), List.of());
            MinecraftClient.getInstance().execute(() -> FriendUtils.setCloudFriends(List.of()));
        }
        retryAt = System.currentTimeMillis() + Math.min(60_000L, 3000L << Math.min(failures++, 4));
    }

    private static int statusCode(Throwable error) {
        if (error instanceof CloudConfigException e) return e.statusCode();
        if (error instanceof FriendsException e) return e.statusCode();
        if (error instanceof IrcException e) return e.statusCode();
        return 0;
    }

    public static String describe(Throwable error) {
        return describe(error, INSTANCE.connection == null ? "" : INSTANCE.connection.lastTokenSource());
    }

    private static String describe(Throwable error, String source) {
        while ((error instanceof java.util.concurrent.CompletionException || error instanceof java.util.concurrent.ExecutionException)
                && error.getCause() != null) error = error.getCause();
        int code = statusCode(error);
        if (code == 401) {
            if ("User.getAccessToken".equals(source) || "User.getToken".equals(source)) {
                return "Сайт отклонил сессию лаунчера. Закрой игру, заново войди в лаунчер и запусти игру.";
            }
            if ("developerCode".equals(source)) {
                return "Сайт отклонил сессию. Клиент повторит вход автоматически.";
            }
            return source == null || source.isBlank()
                    ? "Сессия сайта истекла. Обнови токен и нажми «Подключить»"
                    : "Сессия сайта истекла (" + clean(source) + "). Обнови токен и нажми «Подключить»";
        }
        if (code == 403) return "Нет доступа. Проверь подписку или приобрети конфиг на сайте";
        if (code == 404) return "Объект не найден на сайте";
        if (code == 429) return "Слишком много запросов. Попробуй позже";
        if (code > 0) return "Сайт вернул ошибку HTTP " + code;
        if (error instanceof IllegalStateException || error instanceof IllegalArgumentException) return clean(error.getMessage());
        if (error instanceof java.io.IOException) return "Не удалось связаться с сайтом или прочитать ответ";
        return "Операция не выполнена";
    }

    public static String clean(String value) {
        if (value == null) return "";
        String cleaned = value.replaceAll("[\\p{Cntrl}§]", "");
        return cleaned.substring(0, Math.min(256, cleaned.length()));
    }

    private String senderServer(long uid, int localUid, boolean shareServer, List<Player> knownPlayers) {
        if (uid == localUid) return shareServer ? server : null;
        for (Player player : knownPlayers) {
            if (player.uid() == uid && player.online() && player.game() != null) return player.game().server();
        }
        return null;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        MinecraftClient client = MinecraftClient.getInstance();
        VehicleShare.tick(client);
        activity = client.world == null ? "В меню" : client.isInSingleplayer() ? "Одиночная игра" : "В игре";
        server = client.world == null || client.getCurrentServerEntry() == null ? null : client.getCurrentServerEntry().address;
    }

    private void close() {
        stopped = true;
        FriendUtils.setCloudFriends(List.of());
        main.getEventManager().unregister(this);
        worker.execute(() -> {
            if (connection.connected()) {
                try { connection.session().friends.clearPresence(); }
                catch (Exception ignored) {}
            }
        });
        worker.shutdown();
    }
}
