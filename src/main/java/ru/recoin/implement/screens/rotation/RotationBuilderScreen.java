package ru.recoin.implement.screens.rotation;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.screens.menu.MenuKit;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.implement.screens.wheel.WheelKit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class RotationBuilderScreen extends Screen implements QuickImports {
    private static final float K = 0.46F;
    private static final float PANEL_W = 1840.0F * K;
    private static final float PANEL_H = 876.0F * K;
    private static final long OPEN_TIME = 180L;
    private static final int TEXT = 0xFFF0F3FA;
    private static final int MUTED = 0xFF9096A2;
    private static final int SOFT = 0xFFC4C8D4;
    private static final int AMBER = 0xFFE8C46A;
    private static final String[] STYLE_NAMES_RU = {"FunTime", "ReallyWorld", "Spooky", "Holy", "Smooth", "Snap", "Свой"};
    private static final String[] STYLE_NAMES_EN = {"FunTime", "ReallyWorld", "Spooky", "Holy", "Smooth", "Snap", "Custom"};
    private static final String[] STYLE_HINTS_RU = {"Готовый", "Готовый", "Готовый", "Готовый", "Плавный", "Резкий", "Настрой сам"};
    private static final String[] STYLE_HINTS_EN = {"Preset", "Preset", "Preset", "Preset", "Smooth", "Snappy", "Customize"};
    private static final String[] POINTS = {"Multipoint", "Center", "Eyes", "Closest"};
    private static final String[] POINT_NAMES_RU = {"Мульти", "Центр", "Глаза", "Ближняя"};
    private static final String[] POINT_NAMES_EN = {"Multi", "Center", "Eyes", "Closest"};
    private static final float[][][] POINT_MARKS = {
            {{0, 6}, {-6, 16}, {6, 16}, {0, 30}}, {{0, 16}}, {{0, 5}}, {{6, 10}}
    };
    private static final float[] COLUMNS = {20.0F, 472.0F, 924.0F, 1376.0F};
    private static final float COLUMN_W = 442.0F;
    private static final float ROW_W = 406.0F;
    private static final float GROUP_Y = 96.0F;
    private static final Map<String, String> SELECT_DEFAULTS = Map.of("Point Mode", "Multipoint",
            "Multipoint Mode", "Cycle", "Pitch Follow", "Smooth");

    private final Screen parent;
    private final List<Setting> settings;
    private String cachedCaption = "";
    private float cachedCaptionWidth = -1.0F;
    private String cachedCaptionFirst = "";
    private String cachedCaptionSecond = "";
    private final List<Hit> hits = new ArrayList<>();
    private final long openedAt = System.currentTimeMillis();
    private float scale = 1.0F;
    private float left;
    private float top;
    private Consumer<Float> dragSlider;
    private float dragX;
    private float dragW;
    private long closedAt;

    public RotationBuilderScreen() {
        super(Text.literal("Rotation Builder"));
        this.parent = MinecraftClient.getInstance().currentScreen;
        this.settings = Aura.getInstance().settings();
    }

    private record Hit(float x, float y, float w, float h, Runnable action, Consumer<Float> slider) {
        boolean contains(float px, float py) {
            return px >= x && py >= y && px <= x + w && py <= y + h;
        }
    }

    private Setting setting(String name) {
        for (Setting setting : settings) {
            if (setting.getName().equals(name)) return setting;
        }
        throw new IllegalStateException(name);
    }

    private ValueSetting value(String name) {
        return (ValueSetting) setting(name);
    }

    private SelectSetting select(String name) {
        return (SelectSetting) setting(name);
    }

    private BooleanSetting bool(String name) {
        return (BooleanSetting) setting(name);
    }

    private boolean live() {
        return true;
    }

    private float px(float x) {
        return left + x * K;
    }

    private float py(float y) {
        return top + y * K;
    }

    private float alpha() {
        return closedAt != 0L ? WheelKit.fadeOut(closedAt) : WheelKit.fadeIn(openedAt);
    }

    private float virtualX(double x) {
        return (float) (x / scale);
    }

    private float virtualY(double y) {
        return (float) (y / scale);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        try {
            scale = Math.min(1.0F, Math.min((width - 12.0F) / PANEL_W, (height - 12.0F) / PANEL_H)) * 0.75F;
            float vw = width / scale;
            float vh = height / scale;
            left = (vw - PANEL_W) / 2.0F;
            top = (vh - PANEL_H) / 2.0F;
            if (closedAt != 0L && System.currentTimeMillis() - closedAt > 165L) {
                MinecraftClient.getInstance().setScreen(parent);
                return;
            }
            float alpha = alpha();
            Render2DUtil.setRenderAlpha(alpha);
            context.getMatrices().pushMatrix();
            context.getMatrices().scale(scale, scale);
            try {
                draw(context, MatrixStackCompat.from(context.getMatrices()), virtualX(mouseX), virtualY(mouseY));
            } finally {
                context.getMatrices().popMatrix();
            }
            context.drawDeferredElements();
            FontRenderer.flushQueuedText(context);
        } finally {
            Render2DUtil.setRenderAlpha(1.0F);
            Render2DUtil.setActiveContext(null);
            Render2DUtil.setQueuedShapeActive(false);
        }
    }

    private void draw(DrawContext context, MatrixStack matrix, float mx, float my) {
        hits.clear();
        boolean live = live();
        boolean oldHud = Render2DUtil.isHudDecorationActive();
        boolean oldGui = Render2DUtil.isGuiDecorationActive();
        Render2DUtil.setHudDecorationActive(true);
        Render2DUtil.setGuiDecorationActive(true);
        blur.setLiveMode(true);
        blur.setColorlessMode(true);
        blur.setStyledBlurRadius(48.0F);
        try {
            blur.render(ShapeProperties.create(matrix, left, top, PANEL_W, PANEL_H).round(24.0F * K * scale).softness(5.0F).thickness(0.0F).quality(50)
                    .outlineColor(0x00000000).color(0xF0000000).build());
        } finally {
            blur.resetStyledBlurRadius();
            blur.setColorlessMode(false);
            blur.setLiveMode(false);
            Render2DUtil.setHudDecorationActive(oldHud);
            Render2DUtil.setGuiDecorationActive(oldGui);
        }
        float round = 24.0F * K;
        MenuStyle.fill(matrix, left, top, PANEL_W, PANEL_H, round, MenuStyle.surface());
        MenuStyle.outline(matrix, left, top, PANEL_W, PANEL_H, round, 0.6F, MenuStyle.border());
        MenuKit.icon(matrix, "\uE108", px(38.0F), py(38.0F), 28.0F * K, MenuStyle.accent());
        label(matrix, MenuKit.tr("Конструктор ротаций", "Rotation Builder"), 62.0F, 27.0F, 19, true, TEXT);
        topButton(matrix, MenuKit.tr("Сбросить", "Reset"), "", 1612.0F, 136.0F, 14, mx, my, this::reset);
        topButton(matrix, "Esc", "", 1760.0F, 60.0F, 12, mx, my, this::close);

        drawTarget(matrix, mx, my, live);

        group(matrix, MenuKit.tr("Скорость", "Speed"), COLUMNS[1], GROUP_Y, 346.0F, !live);
        float y = GROUP_Y + 66.0F;
        float x = COLUMNS[1] + 18.0F;
        y = range(matrix, "Yaw", "Yaw Speed Min", "Yaw Speed Max", x, y, 0.0F, live);
        y = range(matrix, "Pitch", "Pitch Speed Min", "Pitch Speed Max", x, y, 0.0F, live);
        y = slider(matrix, MenuKit.tr("Yaw при ударе", "Attack Yaw"), value("Attack Yaw Speed"), "", x, y, 0.0F, live, false);
        y = slider(matrix, MenuKit.tr("Pitch при ударе", "Attack Pitch"), value("Attack Pitch Speed"), "", x, y, 0.0F, live, false);
        slider(matrix, MenuKit.tr("Возврат", "Return"), value("Return Speed"), "", x, y, 0.0F, live, false);

        group(matrix, MenuKit.tr("Дрожание", "Jitter"), COLUMNS[2], GROUP_Y, 346.0F, !live);
        y = GROUP_Y + 66.0F;
        x = COLUMNS[2] + 18.0F;
        y = slider(matrix, MenuKit.tr("Шум Yaw", "Yaw Noise"), value("Yaw Random"), "°", x, y, 0.0F, live, false);
        y = slider(matrix, MenuKit.tr("Шум Pitch", "Pitch Noise"), value("Pitch Random"), "°", x, y, 0.0F, live, false);
        y = slider(matrix, MenuKit.tr("Колебание X", "Oscillate X"), value("Oscillate X"), "", x, y, 0.0F, live, false);
        y = slider(matrix, MenuKit.tr("Колебание Y", "Oscillate Y"), value("Oscillate Y"), "", x, y, 0.0F, live, false);
        slider(matrix, MenuKit.tr("Скорость колебания", "Oscillate Speed"), value("Oscillate Speed"), "x", x, y, 0.0F, live, false);

        drawPreview(context, matrix, live);

        group(matrix, MenuKit.tr("Углы и взгляд", "Angles & Look"), COLUMNS[3], GROUP_Y, 760.0F, false);
        y = GROUP_Y + 66.0F;
        x = COLUMNS[3] + 18.0F;
        float extra = 16.0F;
        y = segment(matrix, "Pitch", select("Pitch Follow"), new String[]{"Smooth", "Static", "Locked"}, new String[]{MenuKit.tr("Плавно", "Smooth"), MenuKit.tr("Статично", "Static"), MenuKit.tr("Блок", "Locked")}, x, y, extra, mx, my, live);
        y = slider(matrix, MenuKit.tr("Смещение Yaw", "Yaw Offset"), value("Yaw Offset"), "°", x, y, extra, live, true);
        y = slider(matrix, MenuKit.tr("Смещение Pitch", "Pitch Offset"), value("Pitch Offset"), "°", x, y, extra, live, true);
        y = range(matrix, MenuKit.tr("Пределы Pitch", "Pitch Limits"), "Pitch Min", "Pitch Max", x, y, extra, live);
        y = toggle(matrix, MenuKit.tr("Взгляд в сторону", "Look Away"), bool("Look Away"), x, y, extra, live);
        y = slider(matrix, MenuKit.tr("Угол взгляда", "Look Angle"), value("Look Away Angle"), "°", x, y, extra, live, false);
        y = slider(matrix, MenuKit.tr("Интервал взгляда", "Look Interval"), value("Look Away Interval"), MenuKit.tr(" с", " s"), x, y, extra, live, false);
        y = slider(matrix, MenuKit.tr("Сглаживание наложения", "Overlay Smooth"), value("Overlay Lerp"), "", x, y, extra, true, false);
        slider(matrix, MenuKit.tr("Скорость наложения", "Overlay Speed"), value("Overlay Aim Speed"), "x", x, y, extra, true, false);
    }

    private void drawTarget(MatrixStack matrix, float mx, float my, boolean live) {
        float gx = COLUMNS[0];
        group(matrix, MenuKit.tr("Куда целиться", "Aim Target"), gx, GROUP_Y, 760.0F, false);
        float x = gx + 18.0F;
        float y = GROUP_Y + 66.0F;
        float extra = 16.0F;
        float bw = (ROW_W - 18.0F) / 4.0F;
        SelectSetting mode = select("Point Mode");
        for (int i = 0; i < POINTS.length; i++) {
            String point = POINTS[i];
            float cx = x + i * (bw + 6.0F);
            boolean active = mode.isSelected(point);
            chip(matrix, cx, y, bw, 112.0F, 12.0F, active, inside(mx, my, px(cx), py(y), bw * K, 112.0F * K));
            float mid = px(cx + bw / 2.0F);
            float figureTop = py(y + 8.0F);
            figure(matrix, mid, figureTop, 2.2F * K);
            for (float[] mark : POINT_MARKS[i]) {
                float dx = mid + mark[0] * 2.2F * K;
                float dy = figureTop + mark[1] * 2.2F * K;
                float r = 3.5F * K;
                MenuStyle.fill(matrix, dx - r - 0.5F, dy - r - 0.5F, r * 2.0F + 1.0F, r * 2.0F + 1.0F, r + 0.5F, 0xFFFFFFFF);
                MenuStyle.fill(matrix, dx - r, dy - r, r * 2.0F, r * 2.0F, r, MenuStyle.accent());
            }
            WheelKit.topCentered(Fonts.getSize(14, Fonts.Type.INTER_SEMI), 14, matrix, MenuKit.tr(POINT_NAMES_RU[i], POINT_NAMES_EN[i]), mid, py(y + 86.0F), TEXT);
            hits.add(new Hit(px(cx), py(y), bw * K, 112.0F * K, () -> mode.setSelected(point), null));
        }
        y += 124.0F + extra;
        y = segment(matrix, MenuKit.tr("Порядок точек", "Point Order"), select("Multipoint Mode"), new String[]{"Cycle", "Closest", "Random"}, new String[]{MenuKit.tr("Цикл", "Cycle"), MenuKit.tr("Ближняя", "Closest"), MenuKit.tr("Случайно", "Random")}, x, y, extra, mx, my, true);
        y = slider(matrix, MenuKit.tr("Задержка на точке", "Point Dwell"), value("Point Dwell"), MenuKit.tr(" с", " s"), x, y, extra, true, false);
        y = slider(matrix, MenuKit.tr("Смена точки", "Point Switch"), value("Point Switch Speed"), "x", x, y, extra, true, false);
        y = slider(matrix, MenuKit.tr("Упреждение", "Head Lead"), value("Head Lead"), "", x, y, extra, true, false);
        y = slider(matrix, MenuKit.tr("Смещение вбок", "Side Offset"), value("Side Point Offset"), "", x, y, extra, live, false);
        toggle(matrix, MenuKit.tr("Двигать голову", "Move Head"), bool("Move Head"), x, y, extra, true);
    }

    private void drawPreview(DrawContext context, MatrixStack matrix, boolean live) {
        float gx = COLUMNS[1];
        float gy = GROUP_Y + 358.0F;
        island(matrix, gx, gy, 894.0F, 402.0F);
        label(matrix, MenuKit.tr("Как прицел идёт к цели", "How Aim Tracks Target"), gx + 18.0F, gy + 16.0F, 19, true, TEXT);
        label(matrix, MenuKit.tr("Схема для примера", "Example preview"), gx + 18.0F, gy + 44.0F, 14, false, MUTED);
        float cx = gx + 650.0F;
        float figureTop = gy + 46.0F;
        figure(matrix, px(cx), py(figureTop), 10.4F * K);
        float ax = gx + 60.0F;
        float ay = gy + 130.0F;
        float bx = cx + 30.0F;
        float by = figureTop + 56.0F;
        float lastX = 0.0F;
        float lastY = 0.0F;
        for (int i = 0; i <= 10; i++) {
            float t = 1.0F - (float) Math.pow(1.0F - i / 10.0F, live ? 2.2D : 1.5D);
            float dotX = px(ax + (bx - ax) * t);
            float dotY = py(ay + (by - ay) * t + (live ? (float) Math.sin(i * 1.5F) * 7.0F * (1.0F - t) : 0.0F));
            if (i > 0) WheelKit.line(context, lastX, lastY, dotX, dotY, 2.0F * K, ColorUtil.multAlpha(MenuStyle.accent(), 0.6F));
            lastX = dotX;
            lastY = dotY;
        }
        for (int i = 0; i <= 10; i++) {
            float t = 1.0F - (float) Math.pow(1.0F - i / 10.0F, live ? 2.2D : 1.5D);
            float dotX = px(ax + (bx - ax) * t);
            float dotY = py(ay + (by - ay) * t + (live ? (float) Math.sin(i * 1.5F) * 7.0F * (1.0F - t) : 0.0F));
            float r = 4.5F * K;
            MenuStyle.fill(matrix, dotX - r, dotY - r, r * 2.0F, r * 2.0F, r, i == 10 ? MenuStyle.accent() : ColorUtil.multAlpha(TEXT, 0.3F + 0.05F * i));
        }
        float ring = 14.0F * K;
        MenuStyle.outline(matrix, px(bx) - ring, py(by) - ring, ring * 2.0F, ring * 2.0F, ring, 2.0F * K, MenuStyle.accent());
        String caption = live ? MenuKit.tr("Быстро доводит прицел, немного дрожит и перебирает точки на цели.", "Quickly snaps to target, adds slight jitter and cycles aim points.")
                : "";
        float maxWidth = 480.0F * K;
        if (!caption.equals(cachedCaption) || cachedCaptionWidth != maxWidth) {
            FontRenderer font = Fonts.getSize(14, Fonts.Type.INTER_SEMI);
            String first = "";
            String second = "";
            for (String word : caption.split(" ")) {
                String candidate = first.isEmpty() ? word : first + " " + word;
                if (second.isEmpty() && font.getStringWidth(candidate) <= maxWidth) first = candidate;
                else second = second.isEmpty() ? word : second + " " + word;
            }
            cachedCaption = caption;
            cachedCaptionWidth = maxWidth;
            cachedCaptionFirst = first;
            cachedCaptionSecond = second;
        }
        label(matrix, cachedCaptionFirst, gx + 18.0F, gy + 340.0F, 14, false, SOFT);
        if (!cachedCaptionSecond.isEmpty()) label(matrix, cachedCaptionSecond, gx + 18.0F, gy + 359.0F, 14, false, SOFT);
    }

    private void figure(MatrixStack matrix, float cx, float y, float k) {
        MenuStyle.fill(matrix, cx - 4 * k, y, 8 * k, 8 * k, 0.0F, 0xFF3B4356);
        MenuStyle.fill(matrix, cx - 4 * k, y + 8 * k, 8 * k, 12 * k, 0.0F, 0xFF2C3344);
        MenuStyle.fill(matrix, cx - 8 * k, y + 8 * k, 4 * k, 12 * k, 0.0F, 0xFF262C3B);
        MenuStyle.fill(matrix, cx + 4 * k, y + 8 * k, 4 * k, 12 * k, 0.0F, 0xFF262C3B);
        MenuStyle.fill(matrix, cx - 4 * k, y + 20 * k, 4 * k, 12 * k, 0.0F, 0xFF21273A);
        MenuStyle.fill(matrix, cx, y + 20 * k, 4 * k, 12 * k, 0.0F, 0xFF1C2233);
    }

    private void label(MatrixStack matrix, String text, float x, float y, int size, boolean bold, int color) {
        WheelKit.top(Fonts.getSize(size, bold ? Fonts.Type.INTER_BOLD : Fonts.Type.INTER_SEMI), size, matrix, text, px(x), py(y), color);
    }

    private void island(MatrixStack matrix, float x, float y, float w, float h) {
        float round = 20.0F * K;
        MenuStyle.fill(matrix, px(x), py(y), w * K, h * K, round, MenuStyle.moduleBackground());
        MenuStyle.outline(matrix, px(x), py(y), w * K, h * K, round, 0.5F, 0x0FFFFFFF);
    }

    private void chip(MatrixStack matrix, float x, float y, float w, float h, float round, boolean active, boolean hovered) {
        float r = round * K;
        float selected = WheelKit.anim("rotationChip" + x + y, active ? 1.0F : 0.0F);
        MenuStyle.fill(matrix, px(x), py(y), w * K, h * K, r, ColorUtil.overCol(MenuStyle.moduleBackground(), ColorUtil.multAlpha(MenuStyle.accent(), 0.16F), selected));
        WheelKit.hoverFill(matrix, px(x), py(y), w * K, h * K, r, WheelKit.hover("rotation" + x + y, hovered));
        MenuStyle.outline(matrix, px(x), py(y), w * K, h * K, r, 0.55F + 0.28F * selected, ColorUtil.overCol(0x0FFFFFFF, ColorUtil.multAlpha(MenuStyle.accent(), 0.9F), selected));
    }

    private void group(MatrixStack matrix, String title, float x, float y, float h, boolean locked) {
        island(matrix, x, y, COLUMN_W, h);
        label(matrix, title, x + 18.0F, y + 16.0F, 19, true, TEXT);
        if (locked) MenuKit.icon(matrix, "", px(x + COLUMN_W - 29.0F), py(y + 27.0F), 18.0F * K, AMBER);
        MenuStyle.fill(matrix, px(x + 18.0F), py(y + 50.0F), ROW_W * K, 0.55F, 0.0F, 0x14FFFFFF);
    }

    private float slider(MatrixStack matrix, String title, ValueSetting value, String suffix, float x, float y, float extra, boolean enabled, boolean centered) {
        float alpha = enabled ? 1.0F : 0.38F;
        FontRenderer font = Fonts.getSize(14, Fonts.Type.INTER_SEMI);
        float mid = py(y) + 14.0F * 0.3025F;
        MenuKit.leftCentered(matrix, font, title, px(x), mid, ColorUtil.multAlpha(SOFT, alpha));
        MenuKit.rightCentered(matrix, font, format(value) + suffix, px(x + ROW_W), mid, ColorUtil.multAlpha(TEXT, alpha));
        float p = percent(value);
        float w = ROW_W * K;
        float track = py(y + 24.0F);
        float h = 6.0F * K;
        MenuStyle.fill(matrix, px(x), track, w, h, h / 2.0F, ColorUtil.multAlpha(0x14FFFFFF, alpha));
        if (centered) {
            float from = Math.min(p, 0.5F);
            float to = Math.max(p, 0.5F);
            MenuStyle.fill(matrix, px(x) + w * from, track, Math.max(1.0F, w * (to - from)), h, h / 2.0F, ColorUtil.multAlpha(MenuStyle.accent(), alpha));
        } else {
            MenuStyle.fill(matrix, px(x), track, Math.max(h, w * p), h, h / 2.0F, ColorUtil.multAlpha(MenuStyle.accent(), alpha));
        }
        float knob = 14.0F * K;
        MenuStyle.fill(matrix, px(x) + w * p - knob / 2.0F, py(y + 20.0F), knob, knob, knob / 2.0F, ColorUtil.multAlpha(0xFFFFFFFF, enabled ? 1.0F : 0.5F));
        if (enabled) hits.add(new Hit(px(x) - 3.0F, track - 5.0F, w + 6.0F, 13.0F, null, t -> apply(value, t)));
        return y + 56.0F + extra;
    }

    private float range(MatrixStack matrix, String title, String minName, String maxName, float x, float y, float extra, boolean enabled) {
        float alpha = enabled ? 1.0F : 0.38F;
        ValueSetting min = value(minName);
        ValueSetting max = value(maxName);
        FontRenderer font = Fonts.getSize(14, Fonts.Type.INTER_SEMI);
        float mid = py(y) + 14.0F * 0.3025F;
        MenuKit.leftCentered(matrix, font, title, px(x), mid, ColorUtil.multAlpha(SOFT, alpha));
        MenuKit.rightCentered(matrix, font, format(min) + "–" + format(max), px(x + ROW_W), mid, ColorUtil.multAlpha(TEXT, alpha));
        float low = min.getMin();
        float high = max.getMax();
        float from = high <= low ? 0.0F : MathHelper.clamp((min.getValue() - low) / (high - low), 0.0F, 1.0F);
        float to = high <= low ? 0.0F : MathHelper.clamp((max.getValue() - low) / (high - low), 0.0F, 1.0F);
        float w = ROW_W * K;
        float track = py(y + 24.0F);
        float h = 6.0F * K;
        float knob = 14.0F * K;
        MenuStyle.fill(matrix, px(x), track, w, h, h / 2.0F, ColorUtil.multAlpha(0x14FFFFFF, alpha));
        MenuStyle.fill(matrix, px(x) + w * from, track, Math.max(h, w * (to - from)), h, h / 2.0F, ColorUtil.multAlpha(MenuStyle.accent(), alpha));
        int knobColor = ColorUtil.multAlpha(0xFFFFFFFF, enabled ? 1.0F : 0.5F);
        MenuStyle.fill(matrix, px(x) + w * from - knob / 2.0F, py(y + 20.0F), knob, knob, knob / 2.0F, knobColor);
        MenuStyle.fill(matrix, px(x) + w * to - knob / 2.0F, py(y + 20.0F), knob, knob, knob / 2.0F, knobColor);
        if (enabled) {
            float split = (from + to) / 2.0F;
            float baseX = px(x);
            hits.add(new Hit(baseX - 3.0F, track - 5.0F, w * split + 6.0F, 13.0F, null, t -> {
                float raw = low + (high - low) * MathHelper.clamp(t * split, 0.0F, 1.0F);
                min.setValue(MathHelper.clamp(Math.min(raw, max.getValue()), min.getMin(), min.getMax()));
            }));
            hits.add(new Hit(baseX + w * split - 3.0F, track - 5.0F, w * (1.0F - split) + 6.0F, 13.0F, null, t -> {
                float raw = low + (high - low) * MathHelper.clamp(split + t * (1.0F - split), 0.0F, 1.0F);
                max.setValue(MathHelper.clamp(Math.max(raw, min.getValue()), max.getMin(), max.getMax()));
            }));
        }
        return y + 56.0F + extra;
    }

    private float toggle(MatrixStack matrix, String title, BooleanSetting setting, float x, float y, float extra, boolean enabled) {
        float alpha = enabled ? 1.0F : 0.38F;
        boolean on = setting.isValue();
        MenuKit.leftCentered(matrix, Fonts.getSize(14, Fonts.Type.INTER_SEMI), title, px(x), py(y + 11.0F), ColorUtil.multAlpha(on ? TEXT : SOFT, alpha));
        float tx = x + ROW_W - 44.0F;
        MenuStyle.fill(matrix, px(tx), py(y), 44.0F * K, 22.0F * K, 11.0F * K, ColorUtil.multAlpha(on ? MenuStyle.accent() : 0xBF08090C, alpha));
        MenuStyle.fill(matrix, px(on ? tx + 26.0F : tx + 4.0F), py(y + 4.0F), 14.0F * K, 14.0F * K, 7.0F * K, ColorUtil.multAlpha(on ? 0xFFFFFFFF : 0xFFB6BAC5, alpha));
        if (enabled) hits.add(new Hit(px(x), py(y) - 2.0F, ROW_W * K, 22.0F * K + 4.0F, () -> setting.setValue(!setting.isValue()), null));
        return y + 38.0F + extra;
    }

    private float segment(MatrixStack matrix, String title, SelectSetting setting, String[] values, String[] names, float x, float y, float extra, float mx, float my, boolean enabled) {
        float alpha = enabled ? 1.0F : 0.38F;
        FontRenderer font = Fonts.getSize(14, Fonts.Type.INTER_SEMI);
        MenuKit.leftCentered(matrix, font, title, px(x), py(y) + 14.0F * 0.3025F, ColorUtil.multAlpha(SOFT, alpha));
        float sy = y + 22.0F;
        MenuStyle.fill(matrix, px(x), py(sy), ROW_W * K, 38.0F * K, 11.0F * K, ColorUtil.multAlpha(0x6503050A, alpha));
        float each = (ROW_W - 8.0F) / values.length;
        int selectedIndex = 0;
        for (int i = 0; i < values.length; i++) {
            if (setting.isSelected(values[i])) selectedIndex = i;
        }
        float slide = WheelKit.anim(setting, selectedIndex);
        MenuStyle.fill(matrix, px(x + 4.0F + slide * each), py(sy + 4.0F), each * K, 30.0F * K, 8.0F * K, ColorUtil.multAlpha(MenuStyle.accent(), 0.82F * alpha));
        for (int i = 0; i < values.length; i++) {
            String option = values[i];
            float cx = x + 4.0F + i * each;
            float closeness = MathHelper.clamp(1.0F - Math.abs(slide - i), 0.0F, 1.0F);
            MenuKit.centered(matrix, font, names[i], px(cx + each / 2.0F), py(sy + 19.0F), ColorUtil.multAlpha(ColorUtil.overCol(SOFT, 0xFFFFFFFF, closeness), alpha));
            if (enabled) hits.add(new Hit(px(cx), py(sy), each * K, 38.0F * K, () -> setting.setSelected(option), null));
        }
        return y + 74.0F + extra;
    }

    private void topButton(MatrixStack matrix, String title, String glyph, float x, float w, int size, float mx, float my, Runnable action) {
        float y = 16.0F;
        float h = 44.0F;
        float r = 12.0F * K;
        boolean hovered = inside(mx, my, px(x), py(y), w * K, h * K);
        MenuStyle.fill(matrix, px(x), py(y), w * K, h * K, r, 0x6503050A);
        WheelKit.hoverFill(matrix, px(x), py(y), w * K, h * K, r, WheelKit.hover("rotation" + title, hovered));
        MenuStyle.outline(matrix, px(x), py(y), w * K, h * K, r, 0.55F, 0x12FFFFFF);
        FontRenderer font = Fonts.getSize(size, Fonts.Type.INTER_SEMI);
        float tw = font.getStringWidth(title);
        float box = 15.0F * K;
        float start = px(x) + (w * K - tw - box - 3.7F) / 2.0F;
        MenuKit.icon(matrix, glyph, start + box / 2.0F, py(y + 22.0F), box, TEXT);
        MenuKit.leftCentered(matrix, font, title, start + box + 3.7F, py(y + 22.0F), size == 12 ? MUTED : TEXT);
        hits.add(new Hit(px(x), py(y), w * K, h * K, action, null));
    }

    private void reset() {
        for (Setting setting : settings) {
            if (!"Custom rotation setting".equals(setting.getDescription())) continue;
            if (setting instanceof ValueSetting number) number.setValue(number.getDefaultValue());
            else if (setting instanceof BooleanSetting flag) flag.setValue(false);
            else if (setting instanceof SelectSetting choice && SELECT_DEFAULTS.containsKey(choice.getName())) choice.setSelected(SELECT_DEFAULTS.get(choice.getName()));
        }
    }

    private void apply(ValueSetting value, float t) {
        value.setValue(value.getMin() + (value.getMax() - value.getMin()) * MathHelper.clamp(t, 0.0F, 1.0F));
    }

    private static float percent(ValueSetting value) {
        return value.getMax() <= value.getMin() ? 0.0F : MathHelper.clamp((value.getValue() - value.getMin()) / (value.getMax() - value.getMin()), 0.0F, 1.0F);
    }

    private static String format(ValueSetting value) {
        return value.isInteger() ? String.valueOf((int) value.getValue())
                : BigDecimal.valueOf(value.getValue()).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static boolean inside(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx <= x + w && my <= y + h;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.buttonInfo().button() != 0 || closedAt != 0L) return true;
        float mx = virtualX(click.x());
        float my = virtualY(click.y());
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (!hit.contains(mx, my)) continue;
            if (hit.action() != null) {
                hit.action().run();
            } else if (hit.slider() != null) {
                dragSlider = hit.slider();
                dragX = hit.x() + 3.0F;
                dragW = hit.w() - 6.0F;
                dragSlider.accept((mx - dragX) / dragW);
            }
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (dragSlider != null) dragSlider.accept((virtualX(click.x()) - dragX) / dragW);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragSlider = null;
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        if (closedAt == 0L) closedAt = System.currentTimeMillis();
    }
}
