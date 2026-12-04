package ru.recoin.api.repository.rct;

import net.minecraft.util.Formatting;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.misc.PvPSafe;

public class RCTRepository implements QuickImports {
    private final StopWatch stopWatch = new StopWatch();
    private int anarchy;
    private boolean pendingJoin;

    public RCTRepository(EventManager eventManager) {
        eventManager.register(this);
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (!pendingJoin) return;

        if (mc.player == null || mc.player.networkHandler == null) {
            reset();
            return;
        }

        if (stopWatch.finished(800)) {
            mc.player.networkHandler.sendChatCommand("an" + anarchy);
            reset();
        }
    }

    public void reconnect(int anarchy) {
        if (PvPSafe.getInstance().isState() && ServerUtil.isPvp()) {
            PvPSafe.getInstance().warnBlocked();
            return;
        }
        if (anarchy <= 0) {
            Notifications.getInstance().addList("[RCT] " + Formatting.RED + "Не удалось определить анархию", 3000);
            return;
        }

        if (mc.player == null || mc.player.networkHandler == null) {
            return;
        }

        this.anarchy = anarchy;
        this.pendingJoin = true;
        stopWatch.reset();
        mc.player.networkHandler.sendChatCommand("hub");
        Notifications.getInstance().addList("[RCT] Перезаход на анархию " + Formatting.GREEN + anarchy, 2000);
    }

    private void reset() {
        pendingJoin = false;
        anarchy = 0;
    }
}
