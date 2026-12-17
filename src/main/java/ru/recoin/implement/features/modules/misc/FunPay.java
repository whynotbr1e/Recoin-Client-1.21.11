package ru.recoin.implement.features.modules.misc;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.text.Text;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.implement.features.modules.misc.funpay.DeliverySession;
import ru.recoin.implement.features.modules.misc.funpay.DeliverySettings;
import ru.recoin.implement.features.modules.misc.funpay.GoldenKeySetting;
import ru.recoin.implement.features.modules.misc.funpay.MinecraftDelivery;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;

public final class FunPay extends Module {
    private static final long UNIT_AMOUNT = 1_000_000L;
    private final TextSetting anarchy = input("Анархия выдачи", "Введите только номер анархии, на которой выдаёте монеты.", "", 6);
    private final TextSetting priceTrigger = input("Триггер цены (₽)", "Цена за 1 шт. вашего лота на FunPay в рублях (например: 5 или 4.5). Бот реагирует только на заказы с этой ценой.", "", 18);
    private final TextSetting minUnits = input("Минимум штук", "Минимальное количество единиц (шт.) в заказе. Если купят меньше — деньги вернутся на FunPay, а товар не выдаётся.", "10", 12);
    private final SelectSetting method = new SelectSetting("Способ выдачи", "/pay — перевод монет, /ah — покупка лотов покупателя на аукционе.")
            .value("/pay", "/ah").selected("/pay");
    private final Path folder = FabricLoader.getInstance().getConfigDir().resolve("recoin").resolve("funpay");
    private final GoldenKeySetting key = new GoldenKeySetting(folder);
    private final MinecraftDelivery game = new MinecraftDelivery(mc);
    private DeliverySession session;
    private DeliverySettings runningSettings;
    private boolean startAttempted;
    private String lastStatus = "Выдача выключена.";

    public FunPay() {
        super("FunPay", "FunPay", ModuleCategory.MISC);
        setup(key, anarchy, priceTrigger, minUnits, method,
                button("Состояние", "Проверьте подключение к FunPay и готовность к выдаче.", "Показать",
                        () -> status(session == null ? lastStatus : session.status())));
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay && isState() && session != null) {
                try {
                    session.message(message.getString().replaceAll("§.", "").strip());
                } catch (IOException | RuntimeException failure) {
                    fail("Выдача остановлена после ошибки обработки игрового сообщения.");
                }
            }
        });
    }

    @Override
    public void setState(boolean enabled) {
        super.setState(enabled);
        if (!enabled) {
            stop();
            startAttempted = false;
        }
    }

    @Override
    public void clearWorldState() {
        if (session == null) return;
        try {
            session.disconnect();
        } catch (IOException failure) {
            fail("Не удалось сохранить состояние выплаты при смене мира.");
        }
    }

    private void tick() {
        if (!isState()) return;
        if (session == null && !startAttempted && mc.player != null) start();
        if (session == null) return;
        DeliverySettings live = tryBuildSettings();
        if (live != null) {
            runningSettings = live;
            session.updateSettings(live);
        }
        try {
            session.tick(game.matches(runningSettings));
        } catch (IOException | RuntimeException failure) {
            fail("Выдача остановлена после ошибки игрового соединения или журнала.");
        }
    }

    private DeliverySettings tryBuildSettings() {
        try {
            var selected = method.isSelected("/ah") ? DeliverySettings.Method.AUCTION : DeliverySettings.Method.PAY;
            String sellerName = mc.player != null ? mc.player.getGameProfile().name()
                    : (mc.getSession() != null ? mc.getSession().getUsername() : "");
            return new DeliverySettings(sellerName, Integer.parseInt(anarchy.getText().strip()),
                    parsePriceMinor(priceTrigger.getText()), Long.parseLong(minUnits.getText().strip()),
                    UNIT_AMOUNT, selected);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private void start() {
        startAttempted = true;
        try {
            var selected = method.isSelected("/ah") ? DeliverySettings.Method.AUCTION : DeliverySettings.Method.PAY;
            String sellerName = mc.player != null ? mc.player.getGameProfile().name()
                    : (mc.getSession() != null ? mc.getSession().getUsername() : "");
            runningSettings = new DeliverySettings(sellerName, Integer.parseInt(anarchy.getText().strip()),
                    parsePriceMinor(priceTrigger.getText()), Long.parseLong(minUnits.getText().strip()),
                    UNIT_AMOUNT, selected);
            session = new DeliverySession(folder, runningSettings, key, game);
            status("Подключение к FunPay. Для выдачи войдите на настроенную анархию.");
        } catch (NumberFormatException | ArithmeticException invalid) {
            status("Укажите числом номер анархии, триггер цены (₽) и минимум штук.");
        } catch (IOException | IllegalArgumentException failure) {
            status(failure.getMessage());
        }
    }

    private void stop() {
        DeliverySession current = session;
        session = null;
        runningSettings = null;
        if (current == null) return;
        try {
            current.stop();
        } catch (IOException failure) {
            status("Не удалось записать состояние при выключении. Проверьте журнал выплат.");
        }
    }

    private void fail(String message) {
        stop();
        status(message);
    }

    private void status(String message) {
        lastStatus = message;
        if (mc.player != null) mc.player.sendMessage(Text.literal("[FunPay] " + message), false);
    }

    private static TextSetting input(String name, String description, String value, int max) {
        return new TextSetting(name, description).setText(value).setMax(max);
    }

    private static ButtonSetting button(String name, String description, String label, Runnable callback) {
        return new ButtonSetting(name, description).setButtonName(label).setRunnable(callback);
    }

    private static long parsePriceMinor(String raw) {
        String normalized = raw.replaceAll("[\\s\\u00a0\\u202f]", "")
                .replace("₽", "")
                .replace("руб.", "")
                .replace("руб", "")
                .replace("RUB", "")
                .replace(',', '.')
                .strip();
        if (normalized.isEmpty()) return 0L;
        return new BigDecimal(normalized).movePointRight(2).longValueExact();
    }
}
