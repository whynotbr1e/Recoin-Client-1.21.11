package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.screens.menu.MenuIcon;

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
    private static final float PADDING = 5.5F;
    private static final float ICON_SIZE = 6.5F;
    private static final float ICON_SCALE = ICON_SIZE / 10.0F;
    private static final float ICON_GAP = 3.5F;
    private static final float RADIUS = 3.5F;
    private static final Comparator<Row> ROW_ORDER = Comparator.comparingDouble(Row::boxWidth).reversed()
            .thenComparing(Row::label);
    private static final List<PreviewEntry> PREVIEW = List.of(
            new PreviewEntry("AttackAura", ModuleCategory.COMBAT),
            new PreviewEntry("AutoSprint", ModuleCategory.MOVEMENT),
            new PreviewEntry("AutoSwap", ModuleCategory.COMBAT)
    );

    private final List<Module> modules = new ArrayList<>();
    private int rowCursor;
    private final List<Row> rowPool = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private final List<PreviewEntry> preview = new ArrayList<>(3);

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
            if (module.getCategory() == ModuleCategory.RENDER) continue;
            if (!allCategories && !hud.arrayListCategory.isSelected(module.getCategory().getReadableName())) continue;
            if (preview.size() < 3) preview.add(new PreviewEntry(module.getVisibleName(), module.getCategory()));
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
        float maxLabelWidth = Math.max(0.0F, (window.getScaledWidth() - MARGIN * 2.0F) / scale - PADDING * 2.0F - ICON_SIZE - ICON_GAP);
        rows.clear();
        rowCursor = 0;
        for (Module module : modules) {
            float progress = HudStyle.clamp01((float) module.getAnimation().getOutputValue());
            if (progress > 0.0F) {
                rows.add(createRow(font, module.getVisibleName(), categoryIcon(module.getCategory()), maxLabelWidth, progress));
            }
        }
        if (rows.isEmpty() && PlayerIntersectionUtil.isChat(mc.currentScreen)) {
            List<PreviewEntry> entries = Hud.getInstance().arrayListCategory.isSelected("Все") ? PREVIEW : preview;
            for (PreviewEntry entry : entries) {
                rows.add(createRow(font, entry.label, categoryIcon(entry.category), maxLabelWidth, 1.0F));
            }
        }
        for (int i = 1; i < rows.size(); i++) {
            if (ROW_ORDER.compare(rows.get(i - 1), rows.get(i)) <= 0) continue;
            rows.sort(ROW_ORDER);
            break;
        }

        int capacity = Math.max(1, (int) ((window.getScaledHeight() - MARGIN * 2.0F) / scale / ROW_STEP));
        if (rows.size() > capacity) {
            int kept = capacity - 1;
            int hidden = rows.size() - kept;
            rows.subList(kept, rows.size()).clear();
            rows.add(createRow(font, "+" + hidden, null, maxLabelWidth, 1.0F));
        }

        float width = PADDING * 2.0F;
        float height = 0.0F;
        for (Row row : rows) {
            width = Math.max(width, row.boxWidth());
            height += ROW_STEP * row.progress;
        }
        if (!rows.isEmpty()) height -= ROW_GAP * rows.getLast().progress;
        setWidth((int) Math.ceil(width));
        setHeight((int) Math.ceil(Math.max(ROW_HEIGHT, height)));
    }

    private Row createRow(FontRenderer font, String label, MenuIcon icon, float maxWidth, float progress) {
        String fitted = HudKit.fit(font, label, maxWidth);
        float width = HudKit.width(font, fitted);
        Row row = rowCursor < rowPool.size() ? rowPool.get(rowCursor) : null;
        if (row == null || row.textWidth != width || row.icon != icon || row.progress != progress || !row.label.equals(fitted)) {
            row = new Row(fitted, width, icon, progress);
            if (rowCursor == rowPool.size()) rowPool.add(row);
            else rowPool.set(rowCursor, row);
        }
        rowCursor++;
        return row;
    }

    private boolean isRightAligned() {
        if (getPreferredX() == AUTO_RIGHT) return true;
        if (!window.isAvailable()) return true;
        float centerX = getX() + getWidth() * 0.5F;
        return centerX >= window.getScaledWidth() * 0.5F;
    }

    @Override
    public void drawDraggable(DrawContext context) {
        if (rows.isEmpty()) return;

        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        FontRenderer font = HudKit.font(FONT_SIZE);
        boolean rightAligned = isRightAligned();
        float anchorX = rightAligned ? getX() + getWidth() : getX();
        float top = getY();

        for (Row row : rows) {
            drawRow(matrix, font, row, anchorX, top, rightAligned);
            top += ROW_STEP * row.progress;
        }
    }

    private static void drawRow(MatrixStack matrix, FontRenderer font, Row row, float anchorX, float top, boolean rightAligned) {
        float width = row.boxWidth();
        float height = ROW_HEIGHT * row.progress;
        float left = rightAligned ? (anchorX - width) : anchorX;
        HudStyle.withAlpha(row.progress, () -> HudKit.panel(matrix, left, top, width, height, RADIUS, 0, 0.0F));

        if (height < 4.0F) return;

        float labelAlpha = HudStyle.clamp01((height - 4.0F) / 5.0F);
        int textColor = ColorUtil.multAlpha(HudKit.TEXT, labelAlpha);
        int iconColor = ColorUtil.multAlpha(HudKit.accent(), labelAlpha);
        float centerY = top + height * 0.5F;

        if (row.icon == null) {
            HudStyle.text(matrix, font, row.label, left + PADDING, top, height, textColor);
            return;
        }

        if (rightAligned) {
            float textX = left + PADDING;
            float iconCenterX = textX + row.textWidth + ICON_GAP + ICON_SIZE * 0.5F;
            HudStyle.text(matrix, font, row.label, textX, top, height, textColor);
            row.icon.draw(matrix, iconCenterX, centerY, ICON_SCALE, iconColor);
        } else {
            float iconCenterX = left + PADDING + ICON_SIZE * 0.5F;
            float textX = left + PADDING + ICON_SIZE + ICON_GAP;
            row.icon.draw(matrix, iconCenterX, centerY, ICON_SCALE, iconColor);
            HudStyle.text(matrix, font, row.label, textX, top, height, textColor);
        }
    }

    private static MenuIcon categoryIcon(ModuleCategory category) {
        if (category == null) return null;
        return switch (category) {
            case COMBAT -> MenuIcon.COMBAT;
            case MOVEMENT -> MenuIcon.MOVEMENT;
            case PLAYER -> MenuIcon.PLAYER;
            case MISC -> MenuIcon.MISC;
            case SCRIPTS -> MenuIcon.SCRIPTS;
            case RENDER -> MenuIcon.VISUALS;
            default -> MenuIcon.MISC;
        };
    }

    private record PreviewEntry(String label, ModuleCategory category) {
    }

    private record Row(String label, float textWidth, MenuIcon icon, float progress) {
        float boxWidth() {
            float iconExtra = icon != null ? (ICON_SIZE + ICON_GAP) : 0.0F;
            return PADDING * 2.0F + textWidth + iconExtra;
        }
    }
}
