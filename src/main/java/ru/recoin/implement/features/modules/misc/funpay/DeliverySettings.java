package ru.recoin.implement.features.modules.misc.funpay;

import java.util.regex.Pattern;

public record DeliverySettings(String host, String account, int anarchy, String lotName,
                               long unitAmount, long minimum, Method method) {
    static final Pattern NICKNAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
    public static final Pattern ORDER_ID = Pattern.compile("[A-Za-z0-9]{6,16}");

    public DeliverySettings {
        host = host.strip();
        account = account.strip();
        lotName = lotName.strip();
        if (host.isEmpty() || !NICKNAME.matcher(account).matches() || anarchy <= 0
                || lotName.isEmpty() || unitAmount <= 0 || minimum < 5_000_000L) {
            throw new IllegalArgumentException("Укажите адрес, ник, анархию, название лота и количество монет за единицу.");
        }
    }

    public enum Method { PAY, AUCTION }
}
