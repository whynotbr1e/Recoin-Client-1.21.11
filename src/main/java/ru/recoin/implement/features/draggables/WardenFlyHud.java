package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.wardentest.WardenFlyText;
import ru.recoin.implement.features.modules.misc.WardenFly;

public final class WardenFlyHud extends FarmStatusHud {
    public static final String NAME = "Warden Fly";

    public WardenFlyHud() {
        super(NAME, 130, 95);
    }

    @Override
    public boolean visible() {
        WardenFly mod = WardenFly.getInstance();
        boolean active = mod != null && mod.isReadyForHud();
        return active || PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    @Override
    public void drawDraggable(DrawContext context) {
        boolean russian = WardenFlyText.isRussian();
        WardenFly mod = WardenFly.getInstance();
        boolean live = mod != null && mod.isReadyForHud();

        String status = live ? mod.getStatusText() : (russian ? "Лечу над сундуком" : "Flying over chest");
        int target = live ? mod.getTargetAnarchy() : 215;
        String collected = String.valueOf(live ? mod.getCollectedCount() : 12);
        String found = String.valueOf(live ? mod.getFoundCount() : 8);
        String timers = String.valueOf(live ? mod.getTimersCount() : 5);
        String nearest = live ? mod.getNearestTimerText() : (russian ? "Готов" : "Ready");
        boolean ready = !live || mod.getLastTimerSec() == 0;
        int nearestColor = ready ? HudKit.SUCCESS : ("—".equals(nearest) ? HudKit.MUTED_SOFT : HudKit.accent());

        Row[] rows = {
                new Row(russian ? "Собрано" : "Collected", collected, HudKit.accent()),
                new Row(russian ? "Найдено" : "Found", found, HudKit.accent()),
                new Row(russian ? "Таймеры" : "Timers", timers, HudKit.accent()),
                new Row(russian ? "Ближайший" : "Nearest", nearest, nearestColor)
        };

        drawList(context, russian, "WardenFly", HudKit.FEATHER, target > 0 ? "AN " + target : "—", status, rows);
    }
}
