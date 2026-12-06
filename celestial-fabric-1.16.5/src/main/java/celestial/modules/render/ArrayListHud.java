package celestial.modules.render;

import celestial.CelestialClient;
import celestial.core.Category;
import celestial.core.ColorHelper;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.event.EventTarget;
import celestial.event.Events;
import celestial.render.FontManager;
import celestial.render.FontRenderer;
import celestial.render.Render2D;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ArrayListHud extends Module {
    public final Setting.Multi hideCategories = add(new Setting.Multi("Скрывать", "Combat", "Movement", "Render", "Player", "Util"));
    public final Setting.Bool showSuffix = add(new Setting.Bool("Показывать режимы", false));

    public ArrayListHud() {
        super("Array List", "Отображает список включенных модулей", Category.RENDER);
    }

    @EventTarget
    public void onRender2D(Events.Render2D event) {
        FontRenderer font = FontManager.bold8();
        List<Module> active = new ArrayList<>();
        for (Module m : CelestialClient.INSTANCE.moduleManager.getAll()) {
            if (!m.isEnabled()) continue;
            if (hideCategories.is(m.category.displayName)) continue;
            active.add(m);
        }
        if (active.isEmpty()) return;
        active.sort(Comparator.comparingDouble((Module m) -> -font.getWidth(label(m))));

        int p = CelestialClient.INSTANCE.themeManager.primary();
        int s = CelestialClient.INSTANCE.themeManager.secondary();
        float rowH = 11.5f;
        float y = 6f;

        for (int i = 0; i < active.size(); i++) {
            Module m = active.get(i);
            String txt = label(m);
            float tw = font.getWidth(txt);
            float w = tw + 11f;
            float x = event.width - w - 4f;
            float t = active.size() <= 1 ? 0f : i / (float) (active.size() - 1);
            int textCol = ColorHelper.interpolate(0xFFF3EEFF, p, t * 0.85f);
            int barCol = ColorHelper.interpolate(p, s, t);

            // Soft glow + dark backing
            Render2D.roundedRect(event.matrices, x - 1.5f, y - 0.5f, w + 3f, rowH + 1f, 2f, ColorHelper.withAlpha(barCol, 32));
            Render2D.rect(event.matrices, x, y, w, rowH, 0xB812101A);
            // Continuous right gradient bar
            Render2D.rect(event.matrices, event.width - 5.5f, y, 1.8f, rowH, barCol);
            font.drawShadow(event.matrices, txt, x + 4f, y + (rowH - font.getHeight()) * 0.5f, textCol);
            y += rowH;
        }
    }

    private String label(Module m) {
        if (showSuffix.is() && !m.getSuffix().isEmpty()) return m.name + " " + m.getSuffix();
        return m.name;
    }
}
