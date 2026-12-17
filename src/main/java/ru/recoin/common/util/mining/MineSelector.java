package ru.recoin.common.util.mining;

import ru.recoin.implement.screens.menu.TelegramEventsService.Mine;
import java.util.List;

public final class MineSelector {
    private MineSelector() {}

    public static Mine choose(List<Mine> mines, long now, long maxWait, boolean rareOnly, String storage) {
        Mine rare = null;
        Mine ordinary = null;
        for (Mine mine : mines) {
            long wait = mine.resetAt() - now;
            if (wait < 0 || wait > maxWait || Integer.toString(mine.anarchy()).equals(storage)) continue;
            if ("мифическая".equals(mine.level()) || "легендарная".equals(mine.level())) {
                if (rare == null || mine.resetAt() < rare.resetAt()) rare = mine;
            } else if (!rareOnly && (ordinary == null || mine.resetAt() < ordinary.resetAt())) {
                ordinary = mine;
            }
        }
        return rare != null ? rare : ordinary;
    }
}
