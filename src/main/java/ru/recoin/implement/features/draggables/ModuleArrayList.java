package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.font.FontRenderer;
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
    private static final Comparator<Row> ROW_ORDER = Comparator.comparingDouble(Row::width).reversed()
            .thenComparing(Row::label);
    private static final List<String> PREVIEW = List.of("FullBright", "AutoSprint", "HUD");

    private final List<Module> modules = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private final List<String> preview = new ArrayList<>(3);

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
        preview.clear();
        boolean allCategories = hud.arrayListCategory.isSelected("Все");
        for (Module module : Main.getInstance().getModuleProvider().getModules()) {
            if (!allCategories && !hud.arrayListCategory.isSelected(module.getCategory().getReadableName())) continue;
            if (preview.size() < 3) preview.add(module.getVisibleName());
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
            List<String> labels = Hud.getInstance().arrayListCategory.isSelected("Все") ? PREVIEW : preview;
            for (String label : labels) rows.add(createRow(font, label, maxLabelWidth, 1.0F));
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
        float right = getX() + getWidth();
        float top = getY();

        for (Row row : rows) {
            drawRow(matrix, font, row, right, top);
            top += ROW_STEP * row.progress;
        }
    }

    private static void drawRow(MatrixStack matrix, FontRenderer font, Row row, float right, float top) {
        float width = row.width + PADDING * 2.0F;
        float height = ROW_HEIGHT * row.progress;
        float left = right - width;
        float radius = Math.min(RADIUS, height * 0.5F);
        HudStyle.withAlpha(row.progress, () -> HudKit.panel(matrix, left, top, width, height, radius, 0, 0.0F));

        if (height < 4.0F) return;

        float labelAlpha = HudStyle.clamp01((height - 4.0F) / 5.0F);
        int text = ColorUtil.multAlpha(HudKit.TEXT, labelAlpha);
        HudStyle.text(matrix, font, row.label, left + PADDING, top, height, text);
    }

    private record Row(String label, float width, float progress) {
    }
}
