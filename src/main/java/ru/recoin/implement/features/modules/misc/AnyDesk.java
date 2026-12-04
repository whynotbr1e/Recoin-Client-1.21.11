package ru.recoin.implement.features.modules.misc;

import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.QuickLogger;
import ru.recoin.implement.features.modules.misc.anydesk.AnyDeskError;
import ru.recoin.implement.features.modules.misc.anydesk.AnyDeskRelayClient;

import java.util.Arrays;

public final class AnyDesk extends Module implements QuickLogger {
    private static final Logger LOGGER = LoggerFactory.getLogger("recoin-anydesk");
    private transient volatile long clientId;
    private transient volatile String connectionState = "Выключен";
    private transient long generation;
    private transient AnyDeskRelayClient relay;

    private final SelectSetting connectionError = new SelectSetting("Ошибка подключения", "Ошибка подключения") {
        @Override
        public void setSelected(String selected) {
            super.setSelected(selected);
            synchronizeError();
        }

        @Override
        public SelectSetting selected(String selected) {
            super.selected(selected);
            synchronizeError();
            return this;
        }
    }.value(Arrays.stream(AnyDeskError.values()).map(AnyDeskError::getDisplayName).toArray(String[]::new));

    private final Setting idHeader = new Setting("AnyDesk ID", "AnyDesk ID") {
        @Override
        public String getName() {
            return "ID: " + (clientId == 0L ? "—" : clientId);
        }
    };

    private final Setting stateHeader = new Setting("Состояние", "Состояние") {
        @Override
        public String getName() {
            return connectionState;
        }
    };

    private final ButtonSetting copyId = new ButtonSetting("Скопировать ID", "Скопировать ID")
            .setButtonName("Скопировать ID").setRunnable(this::copyId);

    public AnyDesk() {
        super("AnyDesk", "AnyDesk", ModuleCategory.MISC);
        setup(idHeader, stateHeader, copyId, connectionError);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> stopRelay());
    }

    @Override
    public void setState(boolean enabled) {
        if (enabled == isState()) {
            return;
        }
        super.setState(enabled);
        if (enabled) {
            if (relay == null) {
                activate();
            }
        } else if (relay != null || clientId != 0L || !"Выключен".equals(connectionState)) {
            deactivate();
        }
    }

    @Override
    public void activate() {
        stopRelay();
        long activeGeneration = generation;
        connectionState = "Регистрация…";
        relay = new AnyDeskRelayClient(status -> mc.execute(() -> {
            if (activeGeneration == generation && isState()) {
                updateStatus(status);
            }
        }));
        synchronizeError();
        relay.start();
    }

    @Override
    public void deactivate() {
        stopRelay();
    }

    public long getClientId() {
        return clientId;
    }

    public String getConnectionState() {
        return connectionState;
    }

    public void loadConfig(JsonObject config) {
        if (config == null) {
            return;
        }
        JsonObject settings = config.has("Settings") && config.get("Settings").isJsonObject()
                ? config.getAsJsonObject("Settings") : config;
        if (settings.has(connectionError.getName()) && settings.get(connectionError.getName()).isJsonPrimitive()) {
            connectionError.setSelected(AnyDeskError.fromDisplayName(settings.get(connectionError.getName()).getAsString()).getDisplayName());
        } else if (settings.has("Ошибка Wayland") && settings.get("Ошибка Wayland").isJsonPrimitive()
                && settings.getAsJsonPrimitive("Ошибка Wayland").isBoolean()) {
            connectionError.setSelected((settings.get("Ошибка Wayland").getAsBoolean()
                    ? AnyDeskError.WAYLAND : AnyDeskError.NONE).getDisplayName());
        }
        synchronizeError();
    }

    private void copyId() {
        if (clientId != 0L) {
            mc.keyboard.setClipboard(Long.toString(clientId));
            logDirect("AnyDesk ID скопирован: " + clientId);
        } else {
            logDirect("AnyDesk: дождись регистрации");
        }
    }

    private AnyDeskError selectedError() {
        String selected = connectionError.getSelected();
        return selected == null ? AnyDeskError.NONE : AnyDeskError.fromDisplayName(selected);
    }

    private void synchronizeError() {
        if (relay != null) {
            relay.setSessionError(selectedError());
        }
    }

    private void stopRelay() {
        generation++;
        if (relay != null) {
            relay.close();
            relay = null;
        }
        clientId = 0L;
        connectionState = "Выключен";
    }

    private void updateStatus(AnyDeskRelayClient.Status status) {
        boolean idChanged = clientId != status.clientId();
        clientId = status.clientId();
        String peer = "ID " + status.peerId() + (status.peerIp() != null && !status.peerIp().isBlank()
                ? " (IP из запроса: " + status.peerIp() + ")" : " (публичный IP не передан)");
        switch (status.state()) {
            case STARTING -> connectionState = "Регистрация…";
            case ONLINE -> {
                connectionState = "Ожидание подключения";
                if (idChanged) {
                    AnyDeskError error = selectedError();
                    logDirect("AnyDesk ID: " + clientId + (error == AnyDeskError.NONE
                            ? " · Автопринятие включено" : error == AnyDeskError.FREEZE
                            ? " · Freeze: ожидание соединения" : " · Ошибка: " + error.getDisplayName()));
                    LOGGER.info("AnyDesk registered with ID {}", clientId);
                }
            }
            case APPROVED -> {
                connectionState = "Принятие отправлено";
                logDirect("AnyDesk: запрос от " + peer + " принят.");
            }
            case CONNECTING -> connectionState = "Идёт соединение…";
            case SESSION_ERROR -> {
                connectionState = "Ошибка отправлена";
                logDirect("AnyDesk: на запрос от " + peer + " отправлена ошибка: " + AnyDeskError.fromProtocolKey(status.detail()).getDisplayName());
            }
            case DISCONNECTED -> {
                connectionState = "Переподключение…";
                LOGGER.info("AnyDesk reconnecting: {}", status.detail());
            }
            case ERROR -> {
                connectionState = "Ошибка запуска";
                logDirect("AnyDesk: ошибка запуска, подробности в журнале");
                LOGGER.warn("AnyDesk failed: {}", status.detail());
                setState(false);
            }
            case STOPPED -> {
                connectionState = "Остановлен";
                setState(false);
            }
        }
    }
}
