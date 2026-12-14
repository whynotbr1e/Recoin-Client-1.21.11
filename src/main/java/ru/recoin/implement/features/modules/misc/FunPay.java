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
import java.nio.file.Path;

public final class FunPay extends Module {
    private final TextSetting host = input("Адрес SpookyTime", "Скопируйте адрес из списка серверов вместе с портом, если он указан.", "", 128);
    private final TextSetting account = input("Ник продавца", "Укажите ник персонажа, который выдаёт монеты.", "", 16);
    private final TextSetting anarchy = input("Анархия выдачи", "Введите только номер анархии, на которой выдаёте монеты.", "", 6);
    private final TextSetting lot = input("Название лота", "Скопируйте уникальную часть описания заказа с FunPay. Регистр важен.", "", 200);
    private final TextSetting unit = input("Монет за единицу", "Укажите, сколько монет получает покупатель за одну единицу лота.", "1000000", 18);
    private final SelectSetting method = new SelectSetting("Способ выдачи", "/pay — перевод монет, /ah — покупка лотов покупателя на аукционе.")
            .value("/pay", "/ah").selected("/pay");
    private final TextSetting reviewId = input("ID заказа", "Для ручной обработки введите ID заказа без знака #.", "", 16);
    private final Path folder = FabricLoader.getInstance().getConfigDir().resolve("recoin").resolve("funpay");
    private final GoldenKeySetting key = new GoldenKeySetting(folder);
    private final MinecraftDelivery game = new MinecraftDelivery(mc);
    private DeliverySession session;
    private DeliverySettings runningSettings;
    private boolean startAttempted;
    private String lastStatus = "Выдача выключена.";

    public FunPay() {
        super("FunPay", "FunPay", ModuleCategory.MISC);
        setup(key, host, account, anarchy, lot, unit, method,
                button("Состояние", "Проверьте подключение к FunPay и готовность к выдаче.", "Показать",
                        () -> status(session == null ? lastStatus : session.status())),
                reviewId,
                button("Отметить выданным", "Подтвердите, что покупатель уже получил все монеты по этому заказу.", "Выдано",
                        () -> resolve(true)),
                button("Прекратить выдачу", "Остановите дальнейшие выплаты по этому заказу. Деньги на FunPay не возвращаются автоматически.", "Остановить",
                        () -> resolve(false)));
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
        try {
            session.tick(game.matches(runningSettings));
        } catch (IOException | RuntimeException failure) {
            fail("Выдача остановлена после ошибки игрового соединения или журнала.");
        }
    }

    private void start() {
        startAttempted = true;
        try {
            var selected = method.isSelected("/ah") ? DeliverySettings.Method.AUCTION : DeliverySettings.Method.PAY;
            runningSettings = new DeliverySettings(host.getText(), account.getText(), Integer.parseInt(anarchy.getText().strip()),
                    lot.getText(), Long.parseLong(unit.getText().strip()), 5_000_000L, selected);
            session = new DeliverySession(folder, runningSettings, key, game);
            status("Подключение к FunPay. Для выдачи войдите на настроенную анархию.");
        } catch (NumberFormatException invalid) {
            status("Укажите числом номер анархии и количество монет за единицу.");
        } catch (IOException | IllegalArgumentException failure) {
            status(failure.getMessage());
        }
    }

    private void resolve(boolean delivered) {
        if (session == null) {
            status("Сначала запустите FunPay.");
            return;
        }
        try {
            String id = reviewId.getText().strip();
            status(session.resolve(id, delivered) ? "Решение сохранено для заказа " + id + "."
                    : "Проверьте ID заказа и дождитесь завершения текущего перевода.");
        } catch (IOException failure) {
            fail("Не удалось сохранить решение по заказу.");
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
}
