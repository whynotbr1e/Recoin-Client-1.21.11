package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ModuleArrayList extends AbstractDraggable {
    public static final String NAME = "Array List";
    private static final int AUTO_RIGHT = -1;
    private static final int MARGIN = 6;
    private static final int FONT_SIZE = 11;
    private static final float ROW_HEIGHT = 11.0F;
    private static final float ROW_GAP = 1.25F;
    private static final float ROW_STEP = ROW_HEIGHT + ROW_GAP;
    private static final float PADDING = 6.0F;
    private static final float RADIUS = 3.5F;
    private static final long WAVE_PERIOD_NS = 4_200_000_000L;
    private static final Comparator<Row> ROW_ORDER = Comparator.comparingDouble(Row::width).reversed()
            .thenComparing(Row::label);
    private static final List<String> PREVIEW = List.of("FullBright", "AutoSprint", "HUD");

    private final List<Module> modules = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();

    public ModuleArrayList() {
        super(NAME, AUTO_RIGHT, 18, 70, (int) ROW_HEIGHT, true);
    }

    @Override
    public boolean visible() {
        return !modules.isEmpty() || PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    @Override
    public void tick() {
        Hud hud = Hud.getInstance();
        if (!hud.isState() || !hud.interfaceSettings.isSelected(NAME)) return;

        modules.clear();
        for (Module module : Main.getInstance().getModuleProvider().getModules()) {
            if (module.isState() || !module.getAnimation().isFinished(Direction.BACKWARDS)) {
                modules.add(module);
            }
        }
    }

    @Override
    public void validPosition() {
        if (!window.isAvailable()) {
            super.validPosition();
            return;
        }

        float scale = getRenderedScale();
        updateLayout(scale);
        boolean anchored = getPreferredX() == AUTO_RIGHT;
        if (anchored) {
            setX(window.getScaledWidth() - MARGIN - Math.round(getWidth() * (1.0F + scale) * 0.5F));
        }
        super.validPosition();
        if (anchored) setPreferredX(AUTO_RIGHT);
    }

    private void updateLayout(float scale) {
        FontRenderer font = HudKit.font(FONT_SIZE);
        float maxLabelWidth = Math.max(0.0F, (window.getScaledWidth() - MARGIN * 2.0F) / scale - PADDING * 2.0F);
        rows.clear();
        for (Module module : modules) {
            float progress = HudStyle.clamp01((float) module.getAnimation().getOutputValue());
            if (progress > 0.0F) {
                rows.add(createRow(font, module.getVisibleName(), maxLabelWidth, progress));
            }
        }
        if (rows.isEmpty() && PlayerIntersectionUtil.isChat(mc.currentScreen)) {
            for (String label : PREVIEW) rows.add(createRow(font, label, maxLabelWidth, 1.0F));
        }
        rows.sort(ROW_ORDER);

        int capacity = Math.max(1, (int) ((window.getScaledHeight() - MARGIN * 2.0F) / scale / ROW_STEP));
        if (rows.size() > capacity) {
            int kept = capacity - 1;
            int hidden = rows.size() - kept;
            rows.subList(kept, rows.size()).clear();
            rows.add(createRow(font, "+" + hidden, maxLabelWidth, 1.0F));
        }

        float width = PADDING * 2.0F;
        float height = 0.0F;
        for (Row row : rows) {
            width = Math.max(width, row.width + PADDING * 2.0F);
            height += ROW_STEP * row.progress;
        }
        if (!rows.isEmpty()) height -= ROW_GAP * rows.getLast().progress;
        setWidth((int) Math.ceil(width));
        setHeight((int) Math.ceil(Math.max(ROW_HEIGHT, height)));
    }

    private static Row createRow(FontRenderer font, String label, float maxWidth, float progress) {
        String fitted = HudKit.fit(font, label, maxWidth);
        return new Row(fitted, HudKit.width(font, fitted), progress);
    }

    @Override
    public void drawDraggable(DrawContext context) {
        if (rows.isEmpty()) return;

        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        FontRenderer font = HudKit.font(FONT_SIZE);
        Hud hud = Hud.getInstance();
        int start = hud.themeGradientStart();
        int end = hud.themeGradientEnd();
        double phase = Math.floorMod(System.nanoTime(), WAVE_PERIOD_NS) * (Math.TAU / WAVE_PERIOD_NS);
        float right = getX() + getWidth();
        float top = getY();

        for (Row row : rows) {
            float wave = (float) (0.5D + 0.5D * Math.cos(phase - (top - getY()) * 0.10D));
            int accent = ColorUtil.overCol(start, end, wave);
            int highlight = ColorUtil.overCol(accent, HudKit.TEXT, 0.10F + 0.25F * wave);
            drawRow(matrix, font, row, right, top, accent, highlight, wave);
            top += ROW_STEP * row.progress;
        }
    }

    private static void drawRow(MatrixStack matrix, FontRenderer font, Row row, float right, float top,
                                int accent, int highlight, float wave) {
        float width = row.width + PADDING * 2.0F;
        float height = ROW_HEIGHT * row.progress;
        float left = right - width;
        float radius = Math.min(RADIUS, height * 0.5F);
        int base = HudStyle.background(ColorUtil.multAlpha(HudKit.PANEL_FILL, row.progress));
        int tint = ColorUtil.replAlpha(ColorUtil.overCol(base, accent, 0.14F + 0.12F * wave), ColorUtil.alpha(base));
        rectangle.render(ShapeProperties.create(matrix, left, top, width, height)
                .round(radius).color(base, base, tint, tint).build());

        if (height < 4.0F) return;

        float gleam = ColorUtil.alpha(highlight) / 255.0F * row.progress;
        int halo = ColorUtil.replAlpha(accent, 0.23F * gleam);
        int edge = ColorUtil.replAlpha(highlight, 0.90F * gleam);
        HudKit.rect(matrix, right - 4.0F, top + 1.0F, 3.0F, height - 2.0F, 1.5F, halo);
        HudKit.rect(matrix, right - 3.0F, top + 1.5F, 1.0F, height - 3.0F, 0.5F, edge);

        float labelAlpha = HudStyle.clamp01((height - 4.0F) / 5.0F);
        int text = ColorUtil.multAlpha(ColorUtil.overCol(HudKit.TEXT_SOFT, highlight, 0.25F), labelAlpha);
        HudStyle.text(matrix, font, row.label, left + PADDING - 1.0F, top, height, text);
    }

    private record Row(String label, float width, float progress) {
    }
}
