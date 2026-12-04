package ru.recoin.implement.features.modules.misc;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.player.TickEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ChatHelper extends Module {
    BooleanSetting antiSpam = new BooleanSetting(
            "Анти спам",
            "Объединяет одинаковые сообщения и показывает их количество"
    ).setValue(true);

    BooleanSetting infiniteChat = new BooleanSetting(
            "Бесконечный чат",
            "Позволяет прокручивать чат до первого сообщения текущей сессии"
    ).setValue(true);

    BooleanSetting autoEventDelay = new BooleanSetting(
            "Авто /event delay",
            "При смене анархии и каждые 5 минут отправляет /event delay"
    ).setValue(false);

    StopWatch eventDelayWatch = new StopWatch();

    @NonFinal
    int lastAnarchy = -1;

    public ChatHelper() {
        super("ChatHelper", "Chat Helper", ModuleCategory.MISC);
        setup(antiSpam, infiniteChat, autoEventDelay);
    }

    public static ChatHelper getInstance() {
        return Instance.get(ChatHelper.class);
    }

    @Override
    public void activate() {
        lastAnarchy = ServerUtil.getAnarchy();
        eventDelayWatch.reset();
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.player.networkHandler == null) return;

        int current = ServerUtil.getAnarchy();
        boolean changed = current != lastAnarchy;
        if (changed) lastAnarchy = current;

        if (!autoEventDelay.isValue() || current <= 0) return;

        if (changed) {
            sendEventDelay();
            return;
        }

        if (eventDelayWatch.every(300_000)) {
            sendEventDelay();
        }
    }

    private void sendEventDelay() {
        mc.player.networkHandler.sendChatCommand("event delay");
        eventDelayWatch.reset();
    }

    public boolean isAntiSpamEnabled() {
        return isState() && antiSpam.isValue();
    }

    public boolean isInfiniteChatEnabled() {
        return isState() && infiniteChat.isValue();
    }
}
