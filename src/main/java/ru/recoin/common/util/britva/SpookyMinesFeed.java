package ru.recoin.common.util.britva;

import it.tdlight.Init;
import it.tdlight.client.APIToken;
import it.tdlight.client.AuthenticationSupplier;
import it.tdlight.client.InputParameter;
import it.tdlight.client.SimpleTelegramClient;
import it.tdlight.client.SimpleTelegramClientBuilder;
import it.tdlight.client.SimpleTelegramClientFactory;
import it.tdlight.client.TDLibSettings;
import it.tdlight.jni.TdApi;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SpookyMinesFeed {
    public static final String BOT_USERNAME = "spookytimebot";
    public static final String COMMAND = "/mines";
    private static final Pattern BLOCK = Pattern.compile("(?iu)Анархия\\s*(\\d{1,5})\\s*:?(.*?)(?=Анархия\\s*\\d{1,5}|$)", Pattern.DOTALL);
    private static final Pattern LEVEL = Pattern.compile("(?iu)Следующая\\s*:?\\s*([\\p{L}]+)");
    private static final Pattern TIME = Pattern.compile("(?iu)Обновится\\s+через\\s*:?\\s*(\\d{1,2}):(\\d{2})(?::(\\d{2}))?");
    private static final SpookyMinesFeed INSTANCE = new SpookyMinesFeed();

    public record Mine(int anarchy, String level, long resetAt) {
        public long leftMillis() {
            return resetAt - System.currentTimeMillis();
        }
    }

    public enum Status { OFF, CONNECTING, WAIT_CODE, WAIT_PASSWORD, READY, ERROR }

    private SimpleTelegramClientFactory factory;
    private SimpleTelegramClient client;
    private volatile Status status = Status.OFF;
    private volatile String error = "";
    private volatile long botChatId;
    private volatile List<Mine> mines = Collections.emptyList();
    private volatile long updatedAt;
    private volatile long requestedAt;
    private volatile CompletableFuture<String> pendingInput;
    private String loginKey = "";

    private SpookyMinesFeed() {
    }

    public static SpookyMinesFeed getInstance() {
        return INSTANCE;
    }

    public Status status() {
        return status;
    }

    public String error() {
        return error;
    }

    public List<Mine> mines() {
        return mines;
    }

    public long ageMillis() {
        return updatedAt == 0L ? Long.MAX_VALUE : System.currentTimeMillis() - updatedAt;
    }

    public synchronized void connect(String apiId, String apiHash, String phone) {
        String key = apiId + "|" + apiHash + "|" + phone;
        if (client != null && key.equals(loginKey) && status != Status.ERROR) return;
        int id;
        try {
            id = Integer.parseInt(apiId.trim());
        } catch (NumberFormatException exception) {
            fail("api_id должен быть числом с my.telegram.org");
            return;
        }
        if (apiHash.isBlank() || phone.isBlank()) {
            fail("заполни api_hash и номер телефона в настройках AutoMine");
            return;
        }
        disconnect();
        loginKey = key;
        status = Status.CONNECTING;
        Thread thread = new Thread(() -> start(id, apiHash.trim(), phone.trim()), "Recoin Telegram");
        thread.setDaemon(true);
        thread.start();
    }

    private void start(int apiId, String apiHash, String phone) {
        try {
            Init.init();
            Path directory = MinecraftClient.getInstance().runDirectory.toPath().resolve("recoin").resolve("telegram");
            TDLibSettings settings = TDLibSettings.create(new APIToken(apiId, apiHash));
            settings.setDatabaseDirectoryPath(directory.resolve("data"));
            settings.setDownloadedFilesDirectoryPath(directory.resolve("downloads"));
            settings.setFileDatabaseEnabled(false);
            settings.setDeviceModel("Recoin");
            SimpleTelegramClientFactory created = new SimpleTelegramClientFactory();
            SimpleTelegramClientBuilder builder = created.builder(settings);
            builder.setClientInteraction((parameter, info) -> onParameter(parameter));
            builder.addUpdateHandler(TdApi.UpdateAuthorizationState.class, update -> onAuthorization(update.authorizationState));
            builder.addUpdateHandler(TdApi.UpdateNewMessage.class, update -> onMessage(update.message.chatId, update.message.isOutgoing, update.message.content));
            builder.addUpdateHandler(TdApi.UpdateMessageContent.class, update -> onMessage(update.chatId, false, update.newContent));
            synchronized (this) {
                factory = created;
                client = builder.build(AuthenticationSupplier.user(phone));
            }
        } catch (Throwable throwable) {
            fail("не удалось запустить Telegram: " + throwable.getMessage());
        }
    }

    private CompletableFuture<String> onParameter(InputParameter parameter) {
        if (parameter == InputParameter.ASK_CODE) {
            status = Status.WAIT_CODE;
            notice("Telegram прислал код входа. Введи: .mines code <код>", Formatting.YELLOW);
            return pendingInput = new CompletableFuture<>();
        }
        if (parameter == InputParameter.ASK_PASSWORD) {
            status = Status.WAIT_PASSWORD;
            notice("На аккаунте облачный пароль. Введи: .mines password <пароль>", Formatting.YELLOW);
            return pendingInput = new CompletableFuture<>();
        }
        if (parameter == InputParameter.TERMS_OF_SERVICE || parameter == InputParameter.NOTIFY_LINK) {
            return CompletableFuture.completedFuture("");
        }
        fail("этот номер не зарегистрирован в Telegram — зарегистрируй его в приложении");
        return CompletableFuture.completedFuture("");
    }

    public boolean submit(String value) {
        CompletableFuture<String> input = pendingInput;
        if (input == null || input.isDone()) return false;
        status = Status.CONNECTING;
        input.complete(value.trim());
        return true;
    }

    private void onAuthorization(TdApi.AuthorizationState state) {
        if (state instanceof TdApi.AuthorizationStateReady) {
            status = Status.READY;
            error = "";
            notice("Telegram подключён, беру шахты из @" + BOT_USERNAME, Formatting.GREEN);
            resolveBot();
        } else if (state instanceof TdApi.AuthorizationStateClosed && status != Status.OFF) {
            fail("сессия Telegram закрыта");
        }
    }

    private void resolveBot() {
        SimpleTelegramClient current = client;
        if (current == null) return;
        TdApi.SearchPublicChat search = new TdApi.SearchPublicChat();
        search.username = BOT_USERNAME;
        current.send(search).whenComplete((chat, throwable) -> {
            if (throwable != null || chat == null) {
                fail("не нашёл @" + BOT_USERNAME + ": " + (throwable == null ? "" : throwable.getMessage()));
                return;
            }
            botChatId = chat.id;
            request();
        });
    }

    public void request() {
        SimpleTelegramClient current = client;
        if (current == null || status != Status.READY || botChatId == 0L) return;
        long now = System.currentTimeMillis();
        if (now - requestedAt < 5000L) return;
        requestedAt = now;
        TdApi.FormattedText text = new TdApi.FormattedText();
        text.text = COMMAND;
        text.entities = new TdApi.TextEntity[0];
        TdApi.InputMessageText content = new TdApi.InputMessageText();
        content.text = text;
        TdApi.SendMessage message = new TdApi.SendMessage();
        message.chatId = botChatId;
        message.inputMessageContent = content;
        current.send(message).whenComplete((sent, throwable) -> {
            if (throwable != null) error = "не отправилось " + COMMAND + ": " + throwable.getMessage();
        });
    }

    public void requestIfStale(long maxAgeMillis) {
        if (ageMillis() > maxAgeMillis) request();
    }

    private void onMessage(long chatId, boolean outgoing, TdApi.MessageContent content) {
        if (outgoing || chatId != botChatId || botChatId == 0L || !(content instanceof TdApi.MessageText text)) return;
        List<Mine> parsed = parse(text.text.text, System.currentTimeMillis());
        if (parsed.isEmpty()) return;
        mines = parsed;
        updatedAt = System.currentTimeMillis();
    }

    public static List<Mine> parse(String message, long now) {
        List<Mine> result = new ArrayList<>();
        if (message == null) return result;
        Matcher block = BLOCK.matcher(message);
        while (block.find()) {
            String body = block.group(2);
            Matcher time = TIME.matcher(body);
            if (!time.find()) continue;
            long seconds = time.group(3) == null
                    ? Long.parseLong(time.group(1)) * 60L + Long.parseLong(time.group(2))
                    : Long.parseLong(time.group(1)) * 3600L + Long.parseLong(time.group(2)) * 60L + Long.parseLong(time.group(3));
            Matcher level = LEVEL.matcher(body);
            result.add(new Mine(Integer.parseInt(block.group(1)), level.find() ? normalizeLevel(level.group(1)) : null, now + seconds * 1000L));
        }
        return result;
    }

    public static String normalizeLevel(String text) {
        String value = text.toLowerCase(Locale.ROOT).replace('ё', 'е');
        if (value.startsWith("легенд")) return "легендарная";
        if (value.startsWith("миф")) return "мифическая";
        if (value.startsWith("обыч")) return "обычная";
        return value;
    }

    public synchronized void logout() {
        SimpleTelegramClient current = client;
        if (current != null) current.logOutAsync();
        disconnect();
    }

    public synchronized void disconnect() {
        CompletableFuture<String> input = pendingInput;
        if (input != null && !input.isDone()) input.cancel(true);
        pendingInput = null;
        SimpleTelegramClient current = client;
        client = null;
        if (current != null) {
            try {
                current.sendClose();
            } catch (Throwable ignored) {
            }
        }
        SimpleTelegramClientFactory currentFactory = factory;
        factory = null;
        if (currentFactory != null) {
            try {
                currentFactory.close();
            } catch (Throwable ignored) {
            }
        }
        botChatId = 0L;
        loginKey = "";
        status = Status.OFF;
    }

    private void fail(String message) {
        error = message;
        status = Status.ERROR;
        notice(message, Formatting.RED);
    }

    private static void notice(String message, Formatting formatting) {
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.execute(() -> {
            if (mc.player != null) {
                mc.player.sendMessage(Text.literal("§b[AutoMine · TG] ").append(Text.literal(message).formatted(formatting)), false);
            }
        });
    }
}
