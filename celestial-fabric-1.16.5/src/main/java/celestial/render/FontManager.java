package celestial.render;

import java.awt.Font;

public final class FontManager {
    private static final String MONTSERRAT = "celestial/fonts/montserrat.ttf";

    private static FontRenderer bold11;
    private static FontRenderer bold9;
    private static FontRenderer bold8;
    private static FontRenderer regular8;
    private static FontRenderer regular7;
    private static boolean initialized;

    private FontManager() {}

    public static void ensureInit() {
        if (initialized) return;
        initialized = true;
        bold11 = new FontRenderer(MONTSERRAT, 11.0f, Font.BOLD);
        bold9 = new FontRenderer(MONTSERRAT, 9.0f, Font.BOLD);
        bold8 = new FontRenderer(MONTSERRAT, 8.0f, Font.BOLD);
        regular8 = new FontRenderer(MONTSERRAT, 8.0f, Font.PLAIN);
        regular7 = new FontRenderer(MONTSERRAT, 7.0f, Font.PLAIN);
    }

    public static FontRenderer bold11() { ensureInit(); return bold11; }
    public static FontRenderer bold9() { ensureInit(); return bold9; }
    public static FontRenderer bold8() { ensureInit(); return bold8; }
    public static FontRenderer regular8() { ensureInit(); return regular8; }
    public static FontRenderer regular7() { ensureInit(); return regular7; }
}
