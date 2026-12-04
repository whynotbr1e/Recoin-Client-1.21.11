package ru.recoin.implement.features.modules.misc;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.warden.FarmStats;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.core.Main;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.features.modules.render.AuctionHelper;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public final class TelegramAPI extends Module {
    private final TextSetting token = new TextSetting("Bot Token", "Токен от BotFather")
            .setText("").setMax(256).hidden();
    private final TextSetting ownerChat = new TextSetting("Owner Chat", "Чат, которому разрешено управлять ботом")
            .setText("").setMax(64).hidden();
    private final BooleanSetting saleReports = new BooleanSetting("Отчёты AutoSell", "Присылать сумму продаж и баланс").setValue(true);
    private final SelectSetting farmReports = new SelectSetting("Отчёты фарма", "Как часто присылать статистику AutoWarden, AutoMedka и ботов")
            .value("Выкл", "15 мин", "30 мин", "1 час").selected("30 мин");
    private final BooleanSetting deathAlerts = new BooleanSetting("Сообщать о смертях", "Писать сразу, когда аккаунт или бот умер на фарме")
            .setValue(true);
    private final AtomicBoolean running = new AtomicBoolean();
    private long nextFarmReportAt;
    private long reportedRevision = -1;
    private final Set<String> chats = ConcurrentHashMap.newKeySet();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private Thread pollingThread;
    private long updateOffset;

    public TelegramAPI() {
        super("TelegramAPI", "Telegram API", ModuleCategory.MISC);
        setup(token, ownerChat, saleReports, farmReports, deathAlerts);
    }

    public void notifyDeath(String text) {
        if (deathAlerts.isValue()) sendNotification("💀 " + text);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        long interval = farmReports.isSelected("15 мин") ? 900_000L
                : farmReports.isSelected("30 мин") ? 1_800_000L
                : farmReports.isSelected("1 час") ? 3_600_000L : 0L;
        long now = System.currentTimeMillis();
        if (interval == 0L || !running.get()) {
            nextFarmReportAt = 0L;
            return;
        }
        if (nextFarmReportAt == 0L) nextFarmReportAt = now + interval;
        if (now < nextFarmReportAt) return;
        nextFarmReportAt = now + interval;
        long revision = FarmStats.revision();
        if (revision == reportedRevision) return;
        reportedRevision = revision;
        sendMessage(FarmStats.report());
    }

    public static TelegramAPI getInstance() {
        return Instance.get(TelegramAPI.class);
    }

    public void setBotToken(String value) {
        boolean restart = isState();
        if (restart) setState(false);
        token.setText(value == null ? "" : value.trim());
        ownerChat.setText("");
        chats.clear();
        updateOffset = 0L;
        if (restart) setState(true);
    }

    @Override
    public void activate() {
        if (token.getText() == null || token.getText().isBlank()) {
            showConnectionTutorial("Bot Token не указан");
            setState(false);
            return;
        }
        running.set(true);
        String owner = ownerChat.getText();
        if (owner != null && !owner.isBlank()) chats.add(owner);
        pollingThread = Thread.ofPlatform().daemon(true).name("Recoin-TelegramAPI").start(() -> {
            if (!validateBotConnection()) {
                mc.execute(() -> {
                    showConnectionTutorial("Telegram не принял токен или соединение недоступно");
                    if (isState()) setState(false);
                });
                return;
            }
            mc.execute(() -> {
                if (mc.player != null) {
                    mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal(
                            "§a[Telegram] Бот подключён. Теперь открой его в Telegram и отправь §f/start"));
                }
            });
            pollLoop();
        });
    }

    @Override
    public void deactivate() {
        running.set(false);
        if (pollingThread != null) pollingThread.interrupt();
        pollingThread = null;
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!saleReports.isValue() || event.isSend() || !(event.getPacket() instanceof GameMessageS2CPacket packet)) return;
        String message = packet.content().getString().toLowerCase(Locale.ROOT);
        if (!message.contains("купили") && !message.contains("приобрели")) return;
        mc.execute(() -> {
            AuctionHelper helper = AuctionHelper.getInstance();
            sendMessage("AutoSell: продано лотов: " + helper.getAutoSellSoldLots()
                    + ", сумма: " + helper.getAutoSellRevenue() + "\n" + readBalance());
        });
    }

    private void pollLoop() {
        while (running.get()) {
            try {
                String url = api("getUpdates") + "?timeout=25&offset=" + updateOffset;
                HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(35)).GET().build();
                JsonObject root = JsonParser.parseString(http.send(request, HttpResponse.BodyHandlers.ofString()).body()).getAsJsonObject();
                if (!root.has("ok") || !root.get("ok").getAsBoolean()) continue;
                JsonArray updates = root.getAsJsonArray("result");
                for (var element : updates) {
                    JsonObject update = element.getAsJsonObject();
                    updateOffset = Math.max(updateOffset, update.get("update_id").getAsLong() + 1L);
                    if (!update.has("message")) continue;
                    JsonObject message = update.getAsJsonObject("message");
                    if (!message.has("chat") || !message.has("text")) continue;
                    String sourceChat = message.getAsJsonObject("chat").get("id").getAsString();
                    String text = message.get("text").getAsString().trim();
                    String owner = ownerChat.getText();
                    if (owner == null || owner.isBlank()) {
                        if (!text.toLowerCase(Locale.ROOT).startsWith("/start")) continue;
                        ownerChat.setText(sourceChat);
                        sendMessage(sourceChat, "Бот привязан к этому чату. Команды из других чатов игнорируются.");
                    } else if (!owner.equals(sourceChat)) {
                        continue;
                    }
                    chats.add(sourceChat);
                    handleCommand(sourceChat, text);
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
                return;
            } catch (Throwable error) {
                if (running.get()) sleep(2_000L);
            }
        }
    }

    private void handleCommand(String chat, String raw) {
        String[] split = raw.split("\\s+", 2);
        String command = split[0].toLowerCase(Locale.ROOT);
        String argument = split.length > 1 ? split[1].trim() : "";
        switch (command) {
            case "/help", "/start" -> sendMessage(chat, "/status, /stats, /resetstats, /inventory, /on <модуль>, /off <модуль>, /say <текст>, /cmd <команда>, /screenshot, /autosell, /balance");
            case "/stats" -> sendMessage(chat, FarmStats.report());
            case "/resetstats" -> {
                FarmStats.reset();
                sendMessage(chat, "Статистика фарма сброшена");
            }
            case "/status" -> mc.execute(() -> sendMessage(chat, status()));
            case "/inventory" -> mc.execute(() -> sendMessage(chat, inventory()));
            case "/on" -> setModule(chat, argument, true);
            case "/off" -> setModule(chat, argument, false);
            case "/say" -> mc.execute(() -> { if (mc.player != null && !argument.isBlank()) mc.player.networkHandler.sendChatMessage(argument); });
            case "/cmd" -> mc.execute(() -> { if (mc.player != null && !argument.isBlank()) mc.player.networkHandler.sendChatCommand(argument.startsWith("/") ? argument.substring(1) : argument); });
            case "/autosell" -> mc.execute(() -> {
                AuctionHelper helper = AuctionHelper.getInstance();
                sendMessage(chat, "AutoSell: " + (helper.isAutoSellActive() ? "работает" : "выключен")
                        + ", лотов: " + helper.getAutoSellSoldLots() + ", сумма: " + helper.getAutoSellRevenue());
            });
            case "/balance" -> mc.execute(() -> sendMessage(chat, readBalance()));
            case "/screenshot" -> requestScreenshot(chat);
            default -> sendMessage(chat, "Неизвестная команда. /help");
        }
    }

    private void setModule(String chat, String name, boolean enabled) {
        mc.execute(() -> {
            Module module = Main.getInstance().getModuleProvider().get(name);
            if (module == null) { sendMessage(chat, "Модуль не найден: " + name); return; }
            module.setState(enabled);
            sendMessage(chat, module.getVisibleName() + ": " + (enabled ? "ON" : "OFF"));
        });
    }

    private String status() {
        if (mc.player == null || mc.world == null) return "Minecraft: нет мира";
        long enabled = Main.getInstance().getModuleRepository().modules().stream().filter(Module::isState).count();
        return "Игрок: " + mc.player.getName().getString() + "\nHP: " + Math.round(mc.player.getHealth())
                + "\nXYZ: " + mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ()
                + "\nМодулей включено: " + enabled;
    }

    private String inventory() {
        if (mc.player == null) return "Инвентарь недоступен";
        Map<String, Integer> items = new LinkedHashMap<>();
        for (int slot = 0; slot < mc.player.getInventory().size(); slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (!stack.isEmpty()) items.merge(stack.getName().getString(), stack.getCount(), Integer::sum);
        }
        if (items.isEmpty()) return "Инвентарь пуст";
        StringBuilder out = new StringBuilder("Инвентарь:\n");
        items.forEach((name, count) -> out.append("• ").append(name).append(" ×").append(count).append('\n'));
        return limit(out.toString());
    }

    private String readBalance() {
        if (mc.world == null) return "Баланс: мир не загружен";
        Scoreboard scoreboard = mc.world.getScoreboard();
        ScoreboardObjective objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (objective == null) return "Баланс: scoreboard отсутствует";

        String coinLine = null;
        String fallbackLine = null;

        for (ScoreboardEntry entry : scoreboard.getScoreboardEntries(objective)) {
            String line = Team.decorateName(scoreboard.getScoreHolderTeam(entry.owner()), entry.name()).getString();
            String lower = line.toLowerCase(Locale.ROOT);
            if (lower.contains("монет")) {
                coinLine = formatScoreboardLine(line);
                break;
            } else if (fallbackLine == null && (lower.contains("баланс") || lower.contains("coins"))) {
                fallbackLine = formatScoreboardLine(line);
            }
        }

        if (coinLine != null) return coinLine;
        if (fallbackLine != null) return fallbackLine;
        return "Баланс: строка не найдена";
    }

    private String formatScoreboardLine(String line) {
        String clean = line.replaceAll("(?i)§[0-9a-fk-or]", "").trim();
        clean = clean.replaceAll("^[|║╠═■◆★⚝$ ]+", "").trim();
        if (clean.startsWith("$")) clean = clean.substring(1).trim();
        return clean;
    }

    private void requestScreenshot(String chat) {
        mc.execute(() -> {
            if (mc.getFramebuffer() == null) {
                sendMessage(chat, "Не удалось получить изображение игры");
                return;
            }
            String fileName = "recoin-telegram-" + System.currentTimeMillis() + ".png";
            Path path = mc.runDirectory.toPath().resolve("screenshots").resolve(fileName);
            ScreenshotRecorder.saveScreenshot(mc.runDirectory, fileName, mc.getFramebuffer(), 1, result ->
                    Thread.ofPlatform().daemon(true).name("Recoin-TelegramScreenshot").start(() -> {
                        try {
                            if (!Files.isRegularFile(path)) throw new IllegalStateException(result.getString());
                            sendPhoto(chat, path);
                        } catch (Throwable error) {
                            sendMessage(chat, "Ошибка скриншота: " + error.getMessage());
                        }
                    }));
        });
    }

    private void sendMessage(String text) {
        if (text == null || text.isBlank() || !running.get()) return;
        for (String chat : chats) {
            sendMessage(chat, text);
        }
    }

    private boolean validateBotConnection() {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(api("getMe")))
                    .timeout(Duration.ofSeconds(15)).GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) return false;
            JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
            return root.has("ok") && root.get("ok").getAsBoolean();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void showConnectionTutorial(String reason) {
        if (mc.player == null) return;
        var chat = mc.inGameHud.getChatHud();
        chat.addMessage(net.minecraft.text.Text.literal("§c[Telegram] " + reason));
        chat.addMessage(net.minecraft.text.Text.literal("§fКак подключить Telegram API:"));
        chat.addMessage(net.minecraft.text.Text.literal("§71. Открой §f@BotFather §7в Telegram и отправь §f/newbot"));
        chat.addMessage(net.minecraft.text.Text.literal("§72. Создай бота и скопируй выданный Bot Token"));
        chat.addMessage(net.minecraft.text.Text.literal("§73. В чате Minecraft введи §b.token <твой_токен>"));
        chat.addMessage(net.minecraft.text.Text.literal("§74. Снова включи модуль §fTelegram API"));
        chat.addMessage(net.minecraft.text.Text.literal("§75. Открой созданного бота и отправь ему §f/start"));
        chat.addMessage(net.minecraft.text.Text.literal("§8Токен никому не отправляй: он даёт полный доступ к боту."));
    }

    public void sendNotification(String text) {
        if (isState() && text != null && !text.isBlank()) sendMessage(text);
    }

    private void sendMessage(String chat, String text) {
        if (chat == null || chat.isBlank() || text == null || text.isBlank() || !running.get()) return;
        try {
            String body = "chat_id=" + encode(chat) + "&text=" + encode(text);
            HttpRequest request = HttpRequest.newBuilder(URI.create(api("sendMessage")))
                    .timeout(Duration.ofSeconds(15)).header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            http.sendAsync(request, HttpResponse.BodyHandlers.discarding());
        } catch (Throwable ignored) { }
    }

    private void sendPhoto(Path path) throws Exception {
        for (String chat : chats) {
            sendPhoto(chat, path);
        }
    }

    private void sendPhoto(String chat, Path path) throws Exception {
        String boundary = "Recoin" + System.nanoTime();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writePart(body, boundary, "chat_id", chat);
        body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"photo\"; filename=\"screenshot.png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.write(Files.readAllBytes(path));
        body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create(api("sendPhoto"))).timeout(Duration.ofSeconds(30))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2
                || !JsonParser.parseString(response.body()).getAsJsonObject().get("ok").getAsBoolean()) {
            throw new IllegalStateException("Telegram отклонил изображение: HTTP " + response.statusCode());
        }
    }

    private void writePart(ByteArrayOutputStream body, String boundary, String name, String value) throws Exception {
        body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n").getBytes(StandardCharsets.UTF_8));
    }

    private String api(String method) { return "https://api.telegram.org/bot" + token.getText().trim() + "/" + method; }
    private String limit(String value) { return value.length() <= 3900 ? value : value.substring(0, 3890) + "\n…"; }
    private String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private void sleep(long millis) { try { Thread.sleep(millis); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); } }
}