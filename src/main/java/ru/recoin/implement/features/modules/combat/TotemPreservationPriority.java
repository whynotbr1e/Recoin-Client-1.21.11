package ru.recoin.implement.features.modules.combat;

import java.util.Locale;

/** Lower values are consumed first; higher values are preserved. */
public final class TotemPreservationPriority {
    private TotemPreservationPriority() {}

    public static int rank(String displayName, boolean enchanted) {
        String name = displayName == null ? "" : displayName.replaceAll("§.", "").toLowerCase(Locale.ROOT);
        if (name.contains("крушител")) return 5;
        if (name.contains("карател")) return 4;
        if (name.contains("ярости")) return 3;
        if (name.contains("вихря")) return 2;
        boolean talisman = name.contains("талисман") || name.contains("talisman");
        return !enchanted && !talisman ? 0 : 1;
    }
}
