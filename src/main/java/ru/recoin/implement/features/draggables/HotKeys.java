package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.core.Main;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public class HotKeys extends AbstractDraggable {
    // Dimasik uses 2x design coordinates and linear transitions lasting 2/15 s.
    private static final int MIN_WIDTH = 84;
    private static final float ROW_PADDING = 16 + 4 + 5;
    private static final float EMPTY_HEIGHT = 18, STEP = 10;
    private static final long DURATION = 133_333_333L;
    private final Map<Object, Row> entries = new IdentityHashMap<>();
    private final List<Row> active = new ArrayList<>();
    private static final Comparator<Row> CATEGORY_ORDER = Comparator.comparingInt(row -> row.category.ordinal());
    private final Motion panelWidth = new Motion(MIN_WIDTH);
    private final Motion height = new Motion(EMPTY_HEIGHT);

    public HotKeys() {
        super("Hot Keys", 300, 10, MIN_WIDTH, (int) EMPTY_HEIGHT, true);
    }

    @Override
    public boolean visible() {
        return !entries.isEmpty() || PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    @Override
    public void tick() {
        long now = System.nanoTime();
        active.clear();
        for (Module module : Main.getInstance().getModuleProvider().getModules()) {
            if (!module.isState()) continue;
            if (module.getKey() >= 0) add(module, module.getName(), module.getCategory(), module.getKey());
            for (var setting : module.settings()) {
                if (setting instanceof BooleanSetting flag && flag.getKey() >= 0 && flag.isValue()) {
                    add(flag, flag.getName(), module.getCategory(), flag.getKey());
                }
            }
        }
        // Stable order within each category, independent of the order keys were pressed.
        if (active.size() > 1) active.sort(CATEGORY_ORDER);
        for (int i = 0; i < active.size(); i++) {
            Row row = active.get(i);
            if (row.position == null) row.position = new Motion(i * STEP);
            row.position.to(i * STEP, now);
        }
        entries.values().removeIf(row -> {
            row.alpha.to(row.present ? 1 : 0, now);
            row.present = false;
            return row.alpha.target == 0 && row.alpha.at(now) <= 0;
        });
        height.to(active.isEmpty() ? EMPTY_HEIGHT : 21.5F + active.size() * STEP, now);
    }

    private void add(Object source, String name, ModuleCategory category, int key) {
        Row row = entries.computeIfAbsent(source, ignored -> new Row(name, category));
        if (row.key != key) {
            row.key = key;
            row.bind = keyLabel(key);
            row.measuredFont = null;
        }
        row.present = true;
        active.add(row);
    }

    @Override
    public void drawDraggable(DrawContext context) {
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        FontRenderer font = HudKit.font(13);
        FontRenderer icons = DimasikHud.icons(13);
        long now = System.nanoTime();
        float required = MIN_WIDTH;
        for (Row row : entries.values()) {
            if (row.measuredFont != font) {
                row.bindWidth = HudKit.width(font, row.bind);
                row.requiredWidth = ROW_PADDING + HudKit.width(font, row.name) + row.bindWidth;
                row.measuredFont = font;
            }
            if (row.alpha.target > 0) required = Math.max(required, row.requiredWidth);
        }
        panelWidth.to(required, now);
        float w = panelWidth.at(now), h = height.at(now);
        setWidth((int) Math.ceil(w));
        setHeight((int) Math.ceil(h));
        float x = getX(), y = getY();
        HudKit.panel(matrix, x, y, w, h);
        HudStyle.text(matrix, DimasikHud.icons(16), "@", x + 5, y, 16.5F, HudKit.accent());
        HudStyle.text(matrix, HudKit.font(14), "Keybinds", x + 16, y, 16.5F, HudKit.TEXT);
        int accent = HudKit.accent();
        for (Row row : entries.values()) {
            float alpha = row.alpha.at(now);
            if (alpha <= 0) continue;
            String displayName = w >= row.requiredWidth ? row.name
                    : HudKit.fit(font, row.name, w - ROW_PADDING - row.bindWidth);
            float top = y + 18 + row.position.at(now) - 5 * (1 - alpha);
            HudStyle.withAlpha(alpha, () -> {
                HudStyle.text(matrix, icons, row.icon, x + 5, top, STEP, accent);
                HudStyle.text(matrix, font, displayName, x + 16, top, STEP, HudKit.TEXT);
                HudStyle.text(matrix, font, row.bind, x + w - 5 - row.bindWidth, top, STEP, 0xFFC3C3C3);
            });
        }
    }

    private static String keyLabel(int key) {
        if (key >= 0 && key <= 7) return "Mouse " + (key + 1);
        if (key >= 320 && key <= 329) return "NUM " + (key - 320);
        return switch (key) {
            case 32 -> "Sp";
            case 39 -> "Aps";
            case 91 -> "[";
            case 92, 259 -> "Bs";
            case 93 -> "]";
            case 256 -> "Esc";
            case 257 -> "Ent";
            case 258 -> "Tab";
            case 260 -> "Ins";
            case 261 -> "Del";
            case 262 -> "Rt";
            case 263 -> "Lt";
            case 264 -> "Dw";
            case 265 -> "Up";
            case 266 -> "RaUp";
            case 267 -> "PaDw";
            case 268 -> "Home";
            case 269 -> "End";
            case 280 -> "Caps";
            case 281 -> "Scrll";
            case 282 -> "NumLk";
            case 283 -> "Prt";
            case 284 -> "Pause";
            case 330 -> "Dcm";
            case 331 -> "Div";
            case 332 -> "Mult";
            case 333 -> "Sbt";
            case 334 -> "Add";
            case 335 -> "Enter";
            case 336 -> "=";
            case 340 -> "LShift";
            case 341 -> "LCtrl";
            case 342 -> "LAlt";
            case 343 -> "LSup";
            case 344 -> "RShift";
            case 345 -> "RCtrl";
            case 346 -> "RAlt";
            case 347 -> "RgSup";
            case 348 -> "Menu";
            default -> StringUtil.getBindName(key);
        };
    }

    private static final class Row {
        final String name, icon;
        final ModuleCategory category;
        final Motion alpha = new Motion(0);
        Motion position;
        boolean present;
        float bindWidth, requiredWidth;
        int key = -1;
        String bind;
        FontRenderer measuredFont;

        Row(String name, ModuleCategory category) {
            this.name = name;
            this.category = category;
            icon = switch (category) {
                case COMBAT -> "b";
                case MOVEMENT -> "c";
                case RENDER -> "d";
                case PLAYER -> "W";
                case MISC -> "f";
                case SCRIPTS -> "p";
            };
        }
    }

    private static final class Motion {
        float start, target;
        long changed;

        Motion(float value) {
            start = target = value;
        }

        float at(long now) {
            float t = Math.clamp((now - changed) / (float) DURATION, 0F, 1F);
            return start + (target - start) * t;
        }

        void to(float value, long now) {
            if (target == value) return;
            start = at(now);
            target = value;
            changed = now;
        }
    }
}
