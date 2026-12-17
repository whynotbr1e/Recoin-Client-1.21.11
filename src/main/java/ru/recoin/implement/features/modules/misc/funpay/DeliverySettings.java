package ru.recoin.implement.features.modules.misc.funpay;

import java.util.regex.Pattern;

public record DeliverySettings(String account, int anarchy, long priceTriggerMinor,
                               long minimumUnits, long unitAmount, Method method) {
    static final Pattern NICKNAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
    public static final Pattern ORDER_ID = Pattern.compile("[A-Za-z0-9]{6,16}");

    public DeliverySettings {
        account = account.strip();
        if (!NICKNAME.matcher(account).matches() || anarchy <= 0
                || priceTriggerMinor <= 0 || minimumUnits <= 0 || unitAmount <= 0) {
            throw new IllegalArgumentException("Укажите корректный номер анархии, триггер цены и минимум штук.");
        }
    }

    public enum Method { PAY, AUCTION }
}
