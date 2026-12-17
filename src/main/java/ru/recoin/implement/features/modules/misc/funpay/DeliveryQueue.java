package ru.recoin.implement.features.modules.misc.funpay;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Set;

import static ru.recoin.implement.features.modules.misc.funpay.DeliveryJournal.number;
import static ru.recoin.implement.features.modules.misc.funpay.DeliveryJournal.text;

final class DeliveryQueue {
    private static final long REPLY_TIMEOUT = 120_000L;
    private final Path file;
    private final JsonObject journal;
    private final JsonObject orders;
    private final JsonArray outbox;
    private DeliverySettings settings;
    private final Transport client;

    DeliveryQueue(Path file, DeliverySettings settings, Transport client, long seller) throws IOException {
        this.file = file;
        this.settings = settings;
        this.client = client;
        journal = DeliveryJournal.read(file);
        if (journal.isEmpty()) {
            journal.addProperty("seller", seller);
            journal.addProperty("initialized", false);
            journal.add("orders", new JsonObject());
            journal.add("outbox", new JsonArray());
        } else if (number(journal, "seller") != seller) {
            throw new IOException("Журнал привязан к другому продавцу FunPay.");
        }
        orders = journal.getAsJsonObject("orders");
        outbox = journal.getAsJsonArray("outbox");
    }

    DeliveryRequest poll(Path payments, boolean gameReady) throws IOException, InterruptedException {
        return poll(payments, gameReady, settings);
    }

    DeliveryRequest poll(Path payments, boolean gameReady, DeliverySettings currentSettings) throws IOException, InterruptedException {
        if (currentSettings != null) settings = currentSettings;
        long now = System.currentTimeMillis();
        List<FunPayClient.Sale> paid = client.paidSales();
        if (!journal.get("initialized").getAsBoolean()) {
            for (var sale : paid) orders.add(sale.id(), newOrder(sale, "IGNORED", 0, now));
            journal.addProperty("initialized", true);
        }
        var sales = new HashMap<String, FunPayClient.Sale>();
        for (var sale : paid) sales.put(sale.id(), sale);
        for (JsonObject order : orders()) {
            if (!Set.of("IGNORED", "DONE", "CANCELLED", "REVIEW").contains(state(order))) {
                String id = text(order, "id");
                if (!sales.containsKey(id)) sales.put(id, client.trackedSale(id));
            }
        }
        for (var sale : sales.values()) {
            if (orders.has(sale.id())) {
                updateSale(orders.getAsJsonObject(sale.id()), sale);
            } else if (sale.paid() && matchesPriceTrigger(sale)) {
                register(sale, now);
            }
        }

        JsonObject results = DeliveryJournal.read(payments);
        for (JsonObject order : orders()) {
            JsonObject result = results.getAsJsonObject(text(order, "id"));
            if (result != null) reconcile(order, result);
        }
        save();

        JsonObject active = orders().stream()
                .filter(o -> Set.of("NICK", "CONFIRM", "READY", "SUBMITTED").contains(state(o))).findFirst().orElse(null);
        if (active == null && gameReady) {
            active = orders().stream().filter(o -> "QUEUED".equals(state(o)))
                    .min(Comparator.comparingLong(o -> number(o, "queuedAt"))).orElse(null);
            if (active != null) askNickname(active, now);
        } else if (active != null && Set.of("NICK", "CONFIRM").contains(state(active))) {
            readReplies(active, now);
        }
        save();
        sendOutbox();

        if (active == null || !gameReady || !Set.of("READY", "SUBMITTED").contains(state(active))) return null;
        active.addProperty("method", settings.method().name());
        active.addProperty("account", settings.account());
        active.addProperty("anarchy", settings.anarchy());
        active.addProperty("state", "SUBMITTED");
        save();
        return new DeliveryRequest(text(active, "id"), text(active, "nickname"), number(active, "amount"),
                settings, System.currentTimeMillis() + 15_000L);
    }

    private boolean matchesPriceTrigger(FunPayClient.Sale sale) {
        if (!Set.of("₽", "руб.", "RUB").contains(sale.currency()) || sale.units() <= 0) return false;
        try {
            long expectedTotal = Math.multiplyExact(settings.priceTriggerMinor(), sale.units());
            return sale.priceMinor() == expectedTotal;
        } catch (ArithmeticException overflow) {
            return false;
        }
    }

    private void register(FunPayClient.Sale sale, long now) throws IOException, InterruptedException {
        long amount;
        try {
            amount = Math.multiplyExact(sale.units(), settings.unitAmount());
        } catch (ArithmeticException overflow) {
            amount = 0;
        }
        if (sale.units() < settings.minimumUnits()) {
            client.refund(sale.id());
            JsonObject order = newOrder(sale, "CANCELLED", amount, now);
            order.addProperty("refunded", true);
            orders.add(sale.id(), order);
            save();
            message(order, "Минимальный заказ — " + settings.minimumUnits()
                    + " шт. Оплата по заказу #" + sale.id() + " возвращена на FunPay, товар не выдан.");
            return;
        }
        boolean eligible = amount > 0 && Set.of("₽", "руб.", "RUB").contains(sale.currency());
        String next = eligible ? "QUEUED" : "CANCELLED";
        JsonObject order = newOrder(sale, next, amount, now);
        orders.add(sale.id(), order);
        if (eligible) {
            message(order, "Спасибо за покупку! ✨\n\n✅ Заказ принят: " + coins(amount) + " монет.");
        }
    }

    private static JsonObject newOrder(FunPayClient.Sale sale, String state, long amount, long now) {
        JsonObject order = new JsonObject();
        order.addProperty("id", sale.id());
        order.addProperty("buyer", sale.buyer());
        order.addProperty("units", sale.units());
        order.addProperty("price", sale.priceMinor());
        order.addProperty("amount", amount);
        order.addProperty("state", state);
        order.addProperty("queuedAt", now);
        return order;
    }

    private void updateSale(JsonObject order, FunPayClient.Sale sale) {
        String phase = state(order);
        if (Set.of("IGNORED", "CANCELLED", "DONE", "REVIEW").contains(phase)) return;
        if (number(order, "buyer") != sale.buyer() || number(order, "units") != sale.units()
                || number(order, "price") != sale.priceMinor() || !matchesPriceTrigger(sale) || !sale.paid()) {
            order.addProperty("state", "CANCELLED");
        }
    }

    private void reconcile(JsonObject order, JsonObject payment) {
        if (!"SUBMITTED".equals(state(order))) return;
        switch (state(payment)) {
            case "DONE" -> {
                order.addProperty("state", "DONE");
                String notice = "AUCTION".equals(text(order, "method"))
                        ? "Ваши товары куплены на " + coins(number(order, "amount")) + " монет."
                        : "Отправлено " + coins(number(order, "amount")) + " монет на ник " + text(order, "nickname") + ".";
                message(order, "Готово! ✨\n\n✅ " + notice + "\n\nПроверьте получение и подтвердите заказ на FunPay.");
            }
            case "CANCELLED" -> order.addProperty("state", "CANCELLED");
            default -> { }
        }
    }

    private void askNickname(JsonObject order, long now) throws IOException, InterruptedException {
        long last = client.history(number(order, "buyer")).stream().mapToLong(FunPayClient.Message::id).max().orElse(0);
        order.addProperty("lastMessage", last);
        order.addProperty("state", "NICK");
        order.addProperty("deadline", now + REPLY_TIMEOUT);
        message(order, "✍️ Отправьте игровой ник одной строкой. На ответ есть 2 минуты.");
    }

    private void readReplies(JsonObject order, long now) throws IOException, InterruptedException {
        long buyer = number(order, "buyer");
        var history = client.history(buyer);
        for (var entry : history) {
            if (entry.id() <= number(order, "lastMessage") || !Long.toString(buyer).equals(entry.author())) continue;
            order.addProperty("lastMessage", entry.id());
            String reply = entry.text();
            if ("NICK".equals(state(order))) {
                if (!DeliverySettings.NICKNAME.matcher(reply).matches() || settings.account().equalsIgnoreCase(reply)) {
                    message(order, "Нужен игровой ник из 3–16 символов: латиница, цифры или _.");
                    continue;
                }
                order.addProperty("nickname", reply);
                order.addProperty("state", "CONFIRM");
                order.addProperty("deadline", now + REPLY_TIMEOUT);
                order.addProperty("lastMessage", history.getLast().id());
                message(order, "❓ Выдать " + coins(number(order, "amount")) + " монет на ник «" + reply
                        + "»?\n✅ Да / + — подтвердить.\n✍️ Нет / - — изменить ник.");
                return;
            }
            if ("да".equalsIgnoreCase(reply) || "da".equalsIgnoreCase(reply) || "+".equals(reply)) {
                order.addProperty("state", "READY");
                order.addProperty("method", settings.method().name());
                order.addProperty("account", settings.account());
                order.addProperty("anarchy", settings.anarchy());
                message(order, settings.method() == DeliverySettings.Method.AUCTION
                        ? "✅ Принято! Выставьте на аукцион предмет или несколько предметов на общую сумму "
                            + coins(number(order, "amount")) + " монет. Команда: /ah sell " + number(order, "amount") + "."
                        : "✅ Принято! Ник: " + text(order, "nickname") + "\nЗайдите на SpookyTime, анархия "
                            + settings.anarchy() + ". Ожидайте перевод через /pay.");
                return;
            }
            if ("нет".equalsIgnoreCase(reply) || "net".equalsIgnoreCase(reply) || "-".equals(reply)) {
                order.addProperty("state", "NICK");
                order.addProperty("deadline", now + REPLY_TIMEOUT);
                message(order, "✍️ Отправьте правильный игровой ник одной строкой.");
                return;
            }
            message(order, "Ответьте Да или + для подтверждения, Нет или - для смены ника.");
        }
        if (now > number(order, "deadline")) {
            order.addProperty("state", "QUEUED");
            order.addProperty("queuedAt", now);
            message(order, "Время ожидания истекло. Заказ возвращён в очередь.");
        }
    }

    private List<JsonObject> orders() {
        return orders.entrySet().stream().map(entry -> entry.getValue().getAsJsonObject()).toList();
    }

    private void message(JsonObject order, String body) {
        JsonObject message = new JsonObject();
        message.addProperty("buyer", number(order, "buyer"));
        message.addProperty("text", body);
        outbox.add(message);
    }

    private void sendOutbox() throws IOException, InterruptedException {
        while (!outbox.isEmpty()) {
            JsonElement first = outbox.get(0);
            JsonObject message = first.getAsJsonObject();
            client.send(number(message, "buyer"), text(message, "text"));
            outbox.remove(0);
            save();
        }
    }

    private void save() throws IOException {
        DeliveryJournal.write(file, journal);
    }

    private static String coins(long amount) {
        return String.format(java.util.Locale.US, "%,d", amount).replace(',', ' ');
    }

    private static String state(JsonObject json) {
        return text(json, "state");
    }

    interface Transport {
        List<FunPayClient.Sale> paidSales() throws IOException, InterruptedException;
        FunPayClient.Sale trackedSale(String id) throws IOException, InterruptedException;
        List<FunPayClient.Message> history(long buyer) throws IOException, InterruptedException;
        void send(long buyer, String message) throws IOException, InterruptedException;
        void refund(String id) throws IOException, InterruptedException;
    }
}
