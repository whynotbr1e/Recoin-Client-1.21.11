package ru.recoin.common.util.wardentest;

import ru.recoin.implement.features.modules.render.Hud;

/**
 * Bilingual RU/EN text helper for WardenFly status, errors, and HUD labels.
 */
public final class WardenFlyText {
    private WardenFlyText() {
    }

    public static boolean isRussian() {
        try {
            Hud hud = Hud.getInstance();
            return hud == null || hud.isRussianLanguage();
        } catch (RuntimeException ignored) {
            return true;
        }
    }

    public static String tr(String ru, String en) {
        return isRussian() ? ru : en;
    }
}
