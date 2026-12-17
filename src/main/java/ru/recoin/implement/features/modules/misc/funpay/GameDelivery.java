package ru.recoin.implement.features.modules.misc.funpay;

import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

import static ru.recoin.implement.features.modules.misc.funpay.DeliveryJournal.number;
import static ru.recoin.implement.features.modules.misc.funpay.DeliveryJournal.text;

final class GameDelivery {
    private static final String COINS = "((?:0|[1-9][0-9]*|[1-9][0-9]{0,2}(?:,[0-9]{3})+))";
    private static final Pattern BALANCE = Pattern.compile("^\\[\\$] Ваш баланс: \\$" + COINS + "[.!]?$");
    private static final Pattern AUCTION_BUY = Pattern.compile("^(?:\\[[^\\]]+\\]\\s*)?Вы (?:успешно купили|приобрели) .+ за \\$" + COINS + "[.!]?$", 66);
    private static final long WIRE_TIMEOUT = 15_000L;
    private final Path file;
    private final JsonObject journal;
    private final Game game;
    private DeliveryRequest pending;
    private long sentAt;
    private long nextAction;
    private long balance = -1;
    private long balanceAt;
    private long askedBalanceAt;
    private long confirmationPromptAt;
    private boolean payRepeated;
    private String searchOrder = "";
    private long searchedAt;

    GameDelivery(Path file, Game game) throws IOException {
        this.file = file;
        this.game = game;
        journal = DeliveryJournal.read(file);
        var iterator = journal.entrySet().iterator();
        while (iterator.hasNext()) {
            JsonObject record = iterator.next().getValue().getAsJsonObject();
            String recordState = text(record, "state");
            if ("SENDING".equals(recordState) || "REVIEW".equals(recordState)) {
                if (number(record, "spent") > 0) record.addProperty("state", "PARTIAL");
                else iterator.remove();
            }
        }
        save();
    }

    void tick(DeliveryRequest request, long now) throws IOException {
        boolean hasScoreboard = refreshBalanceFromScoreboard(now);
        if (pending != null) {
            boolean auction = pending.settings().method() == DeliverySettings.Method.AUCTION;
            if (auction && hasScoreboard) {
                JsonObject payment = journal.getAsJsonObject(pending.id());
                long delta = number(payment, "balanceBefore") - balance;
                if (delta == number(payment, "attemptAmount")) {
                    confirm(delta, now);
                    return;
                }
            }
            if (!game.matches(pending.settings()) || auction && !game.auctionAvailable()) {
                finish("PARTIAL", now);
                return;
            }
            if (now - sentAt > WIRE_TIMEOUT) {
                if (hasScoreboard) {
                    JsonObject payment = journal.getAsJsonObject(pending.id());
                    long delta = number(payment, "balanceBefore") - balance;
                    if (delta == number(payment, "attemptAmount")) {
                        confirm(delta, now);
                        return;
                    }
                }
                finish("PARTIAL", now);
            } else if (auction && !hasScoreboard && now >= nextAction && (askedBalanceAt == 0 || now - askedBalanceAt >= 5_000L)) {
                askBalance(now);
            }
            return;
        }
        if (request == null || now >= request.expiresAt() || now < nextAction || !game.matches(request.settings())) return;
        JsonObject record = journal.getAsJsonObject(request.id());
        if (record != null && !"PARTIAL".equals(text(record, "state"))) return;
        long spent = record == null ? 0 : number(record, "spent");
        long remaining = request.total() - spent;
        if (record != null && (spent <= 0 || remaining <= 0)) {
            if (remaining <= 0 && spent > 0) {
                record.addProperty("spent", request.total());
                record.addProperty("state", "DONE");
            } else {
                journal.remove(request.id());
            }
            save();
            return;
        }
        boolean auction = request.settings().method() == DeliverySettings.Method.AUCTION;
        if (auction ? !game.auctionAvailable() : !game.playerPresent(request.nickname())) return;
        if (!hasScoreboard && (balanceAt == 0 || now - balanceAt > 30_000L)) {
            if (askedBalanceAt == 0 || now - askedBalanceAt >= 5_000L) askBalance(now);
            return;
        }
        if (auction) {
            if (!request.id().equals(searchOrder) || now - searchedAt >= 10_000L) {
                game.openAuction(request.nickname());
                searchOrder = request.id();
                searchedAt = now;
                return;
            }
            if (now - searchedAt < 4_000L) return;
            AuctionListing listing = game.findListing(request.nickname(), Math.min(remaining, balance));
            if (listing == null) return;
            begin(request, record, spent, listing.price(), now);
            nextAction = now + 2_000L;
            if (!game.buy(listing)) finish("PARTIAL", now);
        } else if (balance >= remaining) {
            long part = record == null ? firstPart(remaining) : remaining;
            begin(request, record, spent, part, now);
            game.command("pay " + request.nickname() + " " + part);
        }
    }

    void message(String message, long now) throws IOException {
        if (pending != null && !game.matches(pending.settings())) {
            finish("PARTIAL", now);
            return;
        }
        var money = BALANCE.matcher(message);
        if (money.matches() && askedBalanceAt != 0 && now >= askedBalanceAt) {
            long reported = parseCoins(money.group(1));
            if (reported < 0) return;
            balance = reported;
            balanceAt = now;
            askedBalanceAt = 0;
            if (pending != null && pending.settings().method() == DeliverySettings.Method.AUCTION) {
                JsonObject payment = journal.getAsJsonObject(pending.id());
                long delta = number(payment, "balanceBefore") - balance;
                if (delta == number(payment, "attemptAmount")) confirm(delta, now);
                else if (delta != 0) finish("PARTIAL", now);
                else nextAction = now + 2_000L;
            }
            return;
        }
        if (pending == null) return;
        if (pending.settings().method() == DeliverySettings.Method.AUCTION) {
            var buyMatch = AUCTION_BUY.matcher(message);
            if (buyMatch.matches()) {
                long paid = parseCoins(buyMatch.group(1));
                long attempt = number(journal.getAsJsonObject(pending.id()), "attemptAmount");
                if (paid == attempt) {
                    if (balance >= paid) balance -= paid;
                    balanceAt = now;
                    confirm(paid, now);
                } else if (paid > 0) {
                    finish("PARTIAL", now);
                }
            }
            return;
        }
        String nickname = Pattern.quote(pending.nickname());
        var confirmation = Pattern.compile("^\\[\\$] \\$" + COINS + " отправлено игроку " + nickname + "[.!]?$", 66).matcher(message);
        if (!confirmation.matches()) {
            confirmation = Pattern.compile("^\\[✔] Успешно! Игроку " + nickname + " отправлено \\$" + COINS + "[.!]?$", 66)
                    .matcher(message);
        }
        long part = number(journal.getAsJsonObject(pending.id()), "attemptAmount");
        if (confirmation.matches() && parseCoins(confirmation.group(1)) == part) {
            confirm(part, now);
        } else if (now - sentAt <= 5_000L && !payRepeated && repeatRequested(message, nickname, part, now)
                && game.playerPresent(pending.nickname())) {
            payRepeated = true;
            game.command("pay " + pending.nickname() + " " + part);
        }
    }

    private boolean repeatRequested(String message, String nickname, long part, long now) {
        if ("[$] Напишите команду еще раз, чтобы отправить деньги".equals(message)) return true;
        String prefix = "[⟲] Введите команду повторно,";
        if (prefix.equals(message)) {
            confirmationPromptAt = now;
            return false;
        }
        if (message.startsWith(prefix)) message = message.substring(prefix.length()).strip();
        else if (confirmationPromptAt == 0 || now - confirmationPromptAt > 2_000L) return false;
        confirmationPromptAt = 0;
        var repeat = Pattern.compile("^чтобы отправить деньги: /pay " + nickname + " " + COINS + "$", 66).matcher(message);
        return repeat.matches() && parseCoins(repeat.group(1)) == part;
    }

    private void begin(DeliveryRequest request, JsonObject record, long spent, long part, long now) throws IOException {
        if (record == null) record = new JsonObject();
        record.addProperty("nickname", request.nickname());
        record.addProperty("total", request.total());
        record.addProperty("method", request.settings().method().name());
        record.addProperty("account", request.settings().account());
        record.addProperty("anarchy", request.settings().anarchy());
        record.addProperty("spent", spent);
        record.addProperty("attemptAmount", part);
        record.addProperty("balanceBefore", balance);
        record.addProperty("state", "SENDING");
        journal.add(request.id(), record);
        save();
        pending = request;
        sentAt = now;
        confirmationPromptAt = 0;
        payRepeated = false;
        askedBalanceAt = 0;
    }

    private void confirm(long part, long now) throws IOException {
        var record = journal.getAsJsonObject(pending.id());
        long spent = Math.addExact(number(record, "spent"), part);
        record.addProperty("spent", spent);
        finish(spent == pending.total() ? "DONE" : "PARTIAL", now);
    }

    private void finish(String outcome, long now) throws IOException {
        boolean auction = pending != null && pending.settings().method() == DeliverySettings.Method.AUCTION;
        var record = journal.getAsJsonObject(pending.id());
        if ("PARTIAL".equals(outcome) && number(record, "spent") == 0) {
            journal.remove(pending.id());
        } else {
            record.addProperty("state", outcome);
        }
        save();
        if (auction) game.closeAuction();
        pending = null;
        nextAction = now + 5_000L;
        resetContext("DONE".equals(outcome) || "PARTIAL".equals(outcome));
    }

    void disconnect(long now) throws IOException {
        if (pending != null) finish("PARTIAL", now);
        resetContext(false);
    }

    String progress() {
        return pending != null ? "Ожидаю подтверждение по заказу " + pending.id() + "." : "";
    }

    private boolean refreshBalanceFromScoreboard(long now) {
        long scoreboardCoins = game.scoreboardBalance();
        if (scoreboardCoins < 0) return false;
        balance = scoreboardCoins;
        balanceAt = now;
        askedBalanceAt = 0;
        return true;
    }

    private void resetContext(boolean keepBalance) {
        if (!keepBalance) balanceAt = 0;
        askedBalanceAt = 0;
        searchOrder = "";
    }

    private void askBalance(long now) {
        askedBalanceAt = now;
        game.command("money");
    }

    private void save() throws IOException {
        DeliveryJournal.write(file, journal);
    }

    private static boolean matches(JsonObject record, DeliveryRequest request) {
        return request.total() == number(record, "total") && request.nickname().equals(text(record, "nickname"))
                && request.settings().method().name().equals(text(record, "method"))
                && request.settings().account().equalsIgnoreCase(text(record, "account"))
                && request.settings().anarchy() == number(record, "anarchy");
    }

    static long firstPart(long total) {
        if (total < 3) return total;
        boolean even = total % 2 == 0;
        long part = ThreadLocalRandom.current().nextLong(1, even ? total - 1 : total);
        return even && part >= total / 2 ? part + 1 : part;
    }

    static long parseCoins(String amount) {
        try {
            return Long.parseLong(amount.replace(",", ""));
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }

    interface Game {
        boolean matches(DeliverySettings settings);
        boolean playerPresent(String nickname);
        boolean auctionAvailable();
        void command(String command);
        void openAuction(String nickname);
        AuctionListing findListing(String nickname, long budget);
        boolean buy(AuctionListing listing);
        void closeAuction();
        long scoreboardBalance();
    }

    record AuctionListing(int window, int revision, int slot, String seller, long price) {}
}
