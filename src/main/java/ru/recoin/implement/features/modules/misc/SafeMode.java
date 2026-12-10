package ru.recoin.implement.features.modules.misc;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.session.SharedSession;
import ru.recoin.implement.events.player.GlobalTickEvent;

public final class SafeMode extends Module {
    private final ValueSetting port = new ValueSetting("Порт", "Порт подключения второго Minecraft")
            .range(1024, 65535).setValue(25570).step(1);
    private final TextSetting guestName = new TextSetting("Ник второго клиента", "Укажи этот ник в лаунчере второго Minecraft")
            .setText("SafeGuest").setMin(3).setMax(16);
    private final BooleanSetting guestControl = new BooleanSetting("Управление вторым клиентом", "Передать управление персонажем после подключения")
            .setValue(true);
    private final BooleanSetting automaticControl = new BooleanSetting("Переключать по окну", "Возвращать управление при фокусе окна Recoin, передавать второму клиенту при потере фокуса")
            .setValue(true).visible(guestControl::isValue);
    private final ButtonSetting status = new ButtonSetting("Адрес подключения", "Показать адрес и состояние сессии")
            .setButtonName("Показать").setRunnable(() -> message(SharedSession.status()));
    private transient boolean ownsSession;
    private transient boolean controlAssigned;

    public SafeMode() {
        super("SafeMode", "Safe Mode", ModuleCategory.MISC);
        setup(port, guestName, guestControl, automaticControl, status);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> deactivate());
    }

    @Override
    public void activate() {
        if (mc.player == null || mc.world == null || mc.getNetworkHandler() == null) {
            fail("Сначала подключись к игровому серверу");
            return;
        }
        if (SharedSession.running()) {
            fail("Сессия уже открыта. Закрой её командой .session stop перед запуском SafeMode");
            return;
        }
        String name = guestName.getText() == null ? "" : guestName.getText().trim();
        if (!name.matches("[A-Za-z0-9_]{3,16}")) {
            fail("Ник второго клиента должен содержать от 3 до 16 латинских букв, цифр или знаков подчёркивания");
            return;
        }
        String result = SharedSession.start(port.getInt(), name, guestControl.isValue());
        ownsSession = SharedSession.running();
        if (!ownsSession) {
            fail(result);
            return;
        }
        controlAssigned = false;
        message(result);
        message("Второй Minecraft должен быть версии 1.21.11 и использовать ник " + name);
    }

    @Override
    public void deactivate() {
        if (ownsSession) SharedSession.stop();
        ownsSession = false;
        controlAssigned = false;
    }

    @EventHandler
    public void onTick(GlobalTickEvent event) {
        if (!ownsSession) {
            if (mc.player != null && mc.getNetworkHandler() != null) activate();
            return;
        }
        if (!SharedSession.running()) {
            setState(false);
            return;
        }
        if (SharedSession.changingWorld()) return;
        if (mc.player == null || mc.getNetworkHandler() == null) {
            setState(false);
            return;
        }
        boolean connected = SharedSession.connected();
        if (!connected) {
            controlAssigned = false;
            return;
        }
        boolean requested = guestControl.isValue() && (!automaticControl.isValue() || !mc.isWindowFocused());
        if (requested && (!controlAssigned || !SharedSession.friendControls())) SharedSession.give();
        else if (!requested && SharedSession.friendControls()) SharedSession.take();
        controlAssigned = requested;
    }

    private void fail(String text) {
        message(text);
        mc.execute(() -> setState(false));
    }

    private void message(String text) {
        if (mc.inGameHud != null) {
            mc.inGameHud.getChatHud().addMessage(Text.literal("[SafeMode] " + text).formatted(Formatting.LIGHT_PURPLE));
        }
    }
}
