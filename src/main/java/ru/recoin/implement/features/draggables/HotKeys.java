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
    private static final float V1_MIN_WIDTH = 83.5F;
    private static final float V1_ROW_STEP = 9.25F;
    private static final float V1_MIN_CHIP = 7.5F;
    private static final float ROW_PADDING = 16 + 4 + 5;
    private static final float EMPTY_HEIGHT = 18, STEP = 10;
    private static final long DURATION = 133_333_333L;
    private final Map<Object, Row> entries = new IdentityHashMap<>();
    private final List<Row> active = new ArrayList<>();
    protected final List<Module> keysList = new ArrayList<>();
    private final List<ClassicRow> classicPool = new ArrayList<>();
    private final List<ClassicRow> classicRows = new ArrayList<>();
    private static final Comparator<Row> CATEGORY_ORDER = Comparator.comparingInt(row -> row.category.ordinal());
    private final Motion panelWidth = new Motion(MIN_WIDTH);
    private final Motion height = new Motion(EMPTY_HEIGHT);

    public HotKeys() {
        super("Hot Keys", 300, 10, MIN_WIDTH, (int) EMPTY_HEIGHT, true);
    }

    @Override
    public boolean visible() {
        return (HudKit.isHud2() ? !entries.isEmpty() : !keysList.isEmpty()) || PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    @Override
    public void tick() {
        long now = System.nanoTime();
        active.clear();
        keysList.clear();
        for (Module module : Main.getInstance().getModuleProvider().getModules()) {
            if (module.getKey() != -1 && (float) module.getAnimation().getOutputValue() != 0) {
                keysList.add(module);
            }
            if (!module.isState()) continue;
            if (module.getKey() >= 0) add(module, module.getName(), module.getCategory(), module.getKey());
            for (var setting : module.settings()) {
                if (setting instanceof BooleanSetting flag && flag.getKey() >= 0 && flag.isValue()) {
                    add(flag, flag.getName(), module.getCategory(), flag.getKey());
                }
            }
        }
        // Stable order within each category, independent of the order keys were pressed.
        for (int i = 1; i < active.size(); i++) {
            if (CATEGORY_ORDER.compare(active.get(i - 1), active.get(i)) <= 0) continue;
            active.sort(CATEGORY_ORDER);
            break;
        }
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
        if (!HudKit.isHud2()) {
            classicRows.clear();
            if (keysList.isEmpty()) {
                if (!PlayerIntersectionUtil.isChat(mc.currentScreen)) return;
                classicRows.addAll(CLASSIC_PREVIEW);
            } else {
                for (Module module : keysList) {
                    int i = classicRows.size();
                    ClassicRow row = i < classicPool.size() ? classicPool.get(i) : null;
                    String name = module.getName(), bind = StringUtil.getBindName(module.getKey());
                    float alpha = HudStyle.clamp01((float) module.getAnimation().getOutputValue());
                    if (row == null || row.alpha != alpha || row.category != module.getCategory()
                            || !row.name.equals(name) || !row.bind.equals(bind)) {
                        row = new ClassicRow(name, bind, module.getCategory(), alpha);
                        if (i == classicPool.size()) classicPool.add(row);
                        else classicPool.set(i, row);
                    }
                    classicRows.add(row);
                }
            }
            drawList(context, matrix);
            return;
        }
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

    private void drawList(DrawContext context, MatrixStack matrix) {
        FontRenderer font = HudKit.font(11);
        float width = V1_MIN_WIDTH;
        float count = 0.0F;
        for (ClassicRow row : classicRows) {
            width = Math.max(width, 14.0F + HudKit.width(font, row.name) + 4.0F + chipWidth(font, row.bind) + 6.0F);
            count += row.alpha;
        }
        float heightVal = 26.25F + Math.max(0.0F, Math.max(1.0F, count) - 1.0F) * V1_ROW_STEP;
        setWidth((int) Math.ceil(width));
        setHeight((int) Math.ceil(heightVal));

        float x = getX();
        float y = getY();
        HudKit.panel(matrix, x, y, getWidth(), getHeight());
        HudKit.text(matrix, HudKit.font(12), 12, "Hotkeys", x + 6.0F, y + 3.5F, HudKit.TEXT);
        HudKit.iconCenter(context, HudKit.KEYBOARD, x + getWidth() - 6.0F - V1_MIN_CHIP * 0.5F, HudKit.headerCenter(y), HudKit.HEADER_ICON, HudKit.accent());

        float top = y + 15.5F;
        float right = x + getWidth() - 6.0F;
        for (ClassicRow row : classicRows) {
            float rowTop = top;
            HudStyle.withAlpha(row.alpha, () -> {
                HudKit.iconCenter(context, HudKit.AXE, x + 8.25F, rowTop + HudKit.lineHeight(11) * 0.5F, 4.5F, HudKit.accent());
                HudKit.text(matrix, font, 11, row.name, x + 14.0F, rowTop, HudKit.TEXT);
                float chip = chipWidth(font, row.bind);
                HudKit.chip(matrix, right - chip, rowTop - 0.5F, chip, 7.5F, 2.5F, HudKit.CHIP, HudKit.CHIP, 0.25F);
                HudKit.textCenter(matrix, font, 11, row.bind, right - chip * 0.5F, rowTop, HudKit.accent());
            });
            top += row.alpha * V1_ROW_STEP;
        }
    }

    private static float chipWidth(FontRenderer font, String bind) {
        return Math.max(V1_MIN_CHIP, HudKit.width(font, bind) + 4.0F);
    }

    private record ClassicRow(String name, String bind, ModuleCategory category, float alpha) {
    }

    private static final List<ClassicRow> CLASSIC_PREVIEW = List.of(
            new ClassicRow("AttackAura", "R", ModuleCategory.COMBAT, 1.0F),
            new ClassicRow("AutoTotem", "R", ModuleCategory.PLAYER, 1.0F),
            new ClassicRow("ElytraHelper", "G", ModuleCategory.MOVEMENT, 1.0F),
            new ClassicRow("QuickPearl", "M4", ModuleCategory.MISC, 1.0F));
}
