package ru.recoin.implement.features.modules.misc.funpay;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class FunPayClient implements AutoCloseable, DeliveryQueue.Transport {
    private static final URI ORIGIN = URI.create("https://funpay.com/");
    private static final Pattern BUYER_ID = Pattern.compile("/users/([0-9]+)/");
    private static final Pattern QUANTITY = Pattern.compile(",\\s*([0-9]+)\\s*шт\\.\\s*$");
    private final HttpClient http;
    private long seller;
    private String csrf;

    FunPayClient(String key) {
        if (!GoldenKeySetting.FORMAT.matcher(key).matches()) {
            throw new IllegalArgumentException("Проверьте поле Golden Key.");
        }
        CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER);
        HttpCookie session = new HttpCookie("golden_key", key);
        session.setVersion(0);
        session.setPath("/");
        session.setSecure(true);
        cookies.getCookieStore().add(ORIGIN, session);
        http = HttpClient.newBuilder().cookieHandler(cookies).connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    long connect() throws IOException, InterruptedException {
        Document page = Jsoup.parse(request("/", Map.of()));
        if (page.selectFirst(".user-link-name") == null) throw new IOException("Сессия FunPay недействительна.");
        JsonObject app = json(page.body().attr("data-app-data"));
        try {
            seller = app.get("userId").getAsLong();
            csrf = app.get("csrf-token").getAsString();
            if (seller <= 0 || csrf.isBlank()) throw new IllegalArgumentException();
            return seller;
        } catch (RuntimeException malformed) {
            throw new IOException("FunPay не вернул данные сессии.");
        }
    }

    @Override
    public List<Sale> paidSales() throws IOException, InterruptedException {
        List<Sale> sales = new ArrayList<>();
        var pageTokens = new HashSet<String>();
        String token = "";
        for (int page = 0; page < 100; page++) {
            var form = token.isEmpty() ? Map.<String, String>of() : Map.of("continue", token, "state", "paid");
            Document html = Jsoup.parse(request("/orders/trade?state=paid", form));
            sales.addAll(parseSales(html, token.isEmpty()));
            Element next = html.selectFirst(".dyn-table-form input[name=continue]");
            if (next == null || next.val().isBlank()) return sales;
            token = next.val();
            if (!pageTokens.add(token)) throw new IOException("FunPay вернул повторную страницу заказов.");
        }
        throw new IOException("FunPay вернул слишком много страниц заказов.");
    }

    @Override
    public Sale trackedSale(String id) throws IOException, InterruptedException {
        if (!DeliverySettings.ORDER_ID.matcher(id).matches()) throw new IOException("Некорректный ID заказа.");
        var sales = parseSales(Jsoup.parse(request("/orders/trade?id=" + id, Map.of())), true);
        if (sales.size() != 1 || !id.equals(sales.getFirst().id())) {
            throw new IOException("Не удалось подтвердить статус отслеживаемого заказа FunPay.");
        }
        return sales.getFirst();
    }

    static List<Sale> parseSales(Document html, boolean checkSession) throws IOException {
        if (checkSession && html.selectFirst(".user-link-name") == null) {
            throw new IOException("Сессия FunPay недействительна.");
        }
        List<Sale> sales = new ArrayList<>();
        try {
            for (Element row : html.select(".tc-item")) {
                String id = required(row, ".tc-order").text().replaceFirst("^#", "").strip();
                var buyer = BUYER_ID.matcher(required(row, ".avatar-photo").attr("data-href"));
                if (!DeliverySettings.ORDER_ID.matcher(id).matches() || !buyer.find()) throw new IllegalArgumentException();
                Element description = required(row, ".order-desc");
                Element title = description.children().stream().filter(e -> e.normalName().equals("div")).findFirst()
                        .orElse(description);
                var quantity = QUANTITY.matcher(title.text());
                long units = quantity.find() ? Long.parseLong(quantity.group(1)) : 1;
                Element price = required(row, ".tc-price");
                String currency = required(price, "span").text();
                String priceText = price.text().replace(currency, "").replaceAll("[\\s\\u00a0\\u202f]", "").replace(',', '.');
                long priceMinor = new java.math.BigDecimal(priceText).movePointRight(2).longValueExact();
                String status = required(row, ".tc-status").text().strip();
                if (units <= 0 || priceMinor <= 0 || status.isEmpty()) throw new IllegalArgumentException();
                sales.add(new Sale(id, Long.parseLong(buyer.group(1)), description.text(), units, priceMinor, currency, status));
            }
        } catch (RuntimeException malformed) {
            throw new IOException("FunPay вернул неизвестный формат заказов.");
        }
        return sales;
    }

    @Override
    public List<Message> history(long buyer) throws IOException, InterruptedException {
        JsonObject response = json(request("/chat/history?node=" + chatNode(buyer) + "&last_message=999999999999", Map.of(), true));
        List<Message> messages = new ArrayList<>();
        try {
            if (!response.has("chat") || !response.get("chat").isJsonObject()) return messages;
            JsonObject chat = response.getAsJsonObject("chat");
            if (!chat.has("messages") || !chat.get("messages").isJsonArray()) return messages;
            for (JsonElement element : chat.getAsJsonArray("messages")) {
                JsonObject message = element.getAsJsonObject();
                Element text = Jsoup.parse(message.get("html").getAsString()).selectFirst(".chat-msg-text, .message-text");
                if (text != null) {
                    messages.add(new Message(message.get("id").getAsLong(), message.get("author").getAsString(),
                            text.wholeText().replaceAll("[\\u200B-\\u200D\\uFEFF]", "").strip()));
                }
            }
        } catch (RuntimeException malformed) {
            throw new IOException("FunPay вернул неизвестный формат чата.");
        }
        messages.sort(Comparator.comparingLong(Message::id));
        return messages;
    }

    @Override
    public void send(long buyer, String message) throws IOException, InterruptedException {
        JsonObject data = new JsonObject();
        data.addProperty("node", chatNode(buyer));
        data.addProperty("last_message", -1);
        data.addProperty("content", message);
        JsonObject command = new JsonObject();
        command.addProperty("action", "chat_message");
        command.add("data", data);
        JsonElement response = json(request("/runner/", Map.of("objects", "", "csrf_token", csrf,
                "request", command.toString()))).get("response");
        if (response == null || !response.isJsonObject()
                || response.getAsJsonObject().has("error") && !response.getAsJsonObject().get("error").isJsonNull()) {
            throw new IOException("FunPay не подтвердил отправку сообщения.");
        }
    }

    @Override
    public void refund(String id) throws IOException, InterruptedException {
        if (!DeliverySettings.ORDER_ID.matcher(id).matches()) throw new IOException("Некорректный ID заказа.");
        JsonObject response = json(request("/orders/refund", Map.of("id", id, "csrf_token", csrf)));
        if (response.has("error") && !response.get("error").isJsonNull()) {
            JsonElement err = response.get("error");
            boolean failed = !err.isJsonPrimitive()
                    || (err.getAsJsonPrimitive().isBoolean() ? err.getAsBoolean()
                        : err.getAsJsonPrimitive().isNumber() ? err.getAsInt() != 0
                        : !err.getAsString().isBlank());
            if (failed) {
                String msg = response.has("msg") && !response.get("msg").isJsonNull()
                        ? response.get("msg").getAsString()
                        : (err.isJsonPrimitive() && err.getAsJsonPrimitive().isString()
                            ? err.getAsString() : "FunPay отклонил возврат.");
                throw new IOException("Ошибка возврата заказа #" + id + ": " + msg);
            }
        }
    }

    private String chatNode(long buyer) {
        return "users-" + Math.min(buyer, seller) + "-" + Math.max(buyer, seller);
    }

    private String request(String path, Map<String, String> form) throws IOException, InterruptedException {
        return request(path, form, !form.isEmpty());
    }

    private String request(String path, Map<String, String> form, boolean ajax) throws IOException, InterruptedException {
        var builder = HttpRequest.newBuilder(ORIGIN.resolve(path)).timeout(Duration.ofSeconds(20))
                .header("Accept-Language", "ru-RU,ru;q=0.9");
        if (ajax) {
            builder.header("X-Requested-With", "XMLHttpRequest")
                    .header("Referer", "https://funpay.com/");
        }
        if (!form.isEmpty()) {
            String body = form.entrySet().stream()
                    .map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue())).collect(Collectors.joining("&"));
            builder.header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    .header("Origin", "https://funpay.com")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
        }
        var response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) throw new IOException("FunPay ответил HTTP " + response.statusCode() + ".");
        return response.body();
    }

    private static JsonObject json(String body) throws IOException {
        try {
            return JsonParser.parseString(body).getAsJsonObject();
        } catch (RuntimeException malformed) {
            throw new IOException("FunPay вернул неизвестный формат ответа.");
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static Element required(Element parent, String selector) {
        Element child = parent.selectFirst(selector);
        if (child == null) throw new IllegalArgumentException();
        return child;
    }

    @Override
    public void close() {
        http.shutdownNow();
    }

    record Sale(String id, long buyer, String description, long units, long priceMinor, String currency, String status) {
        boolean paid() { return "Оплачен".equals(status); }
    }

    record Message(long id, String author, String text) {}
}
