package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.wardentest.WardenFlyText;
import ru.recoin.implement.features.modules.misc.WardenFly;

public final class WardenFlyHud extends AbstractDraggable {
    public static final String NAME = "Warden Fly";
    private static final float MIN_WIDTH = 83.5F;
    private static final float MAX_WIDTH = 165.0F;
    private static final float ROW_STEP = 11.5F;
    private static final float CHIP_HEIGHT = 8.0F;
    private static final float CHIP_RADIUS = 2.5F;

    private final NursultanHud.Rows compactLayout = new NursultanHud.Rows();

    public WardenFlyHud() {
        super(NAME, 130, 95, 108, 92, true);
    }

    @Override
    public boolean visible() {
        WardenFly mod = WardenFly.getInstance();
        boolean active = mod != null && mod.isReadyForHud();
        return active || PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    @Override
    public void drawDraggable(DrawContext context) {
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        boolean russian = WardenFlyText.isRussian();
        WardenFly mod = WardenFly.getInstance();
        boolean live = mod != null && mod.isReadyForHud();

        String status = live ? mod.getStatusText() : (russian ? "Лечу над сундуком" : "Flying over chest");
        int target = live ? mod.getTargetAnarchy() : 215;
        String collected = String.valueOf(live ? mod.getCollectedCount() : 12);
        String found = String.valueOf(live ? mod.getFoundCount() : 8);
        String timers = String.valueOf(live ? mod.getTimersCount() : 5);
        String nearest = live ? mod.getNearestTimerText() : (russian ? "Готов" : "Ready");
        boolean ready = !live || mod.getLastTimerSec() == 0;
        int nearestColor = ready ? HudKit.SUCCESS : ("—".equals(nearest) ? HudKit.MUTED_SOFT : HudKit.accent());

        Row[] rows = {
                new Row(russian ? "Собрано" : "Collected", collected, HudKit.accent()),
                new Row(russian ? "Найдено" : "Found", found, HudKit.accent()),
                new Row(russian ? "Таймеры" : "Timers", timers, HudKit.accent()),
                new Row(russian ? "Ближайший" : "Nearest", nearest, nearestColor)
        };

        if (NursultanHud.active()) {
            drawCompactRows(context, matrix, russian, status, rows);
        } else {
            drawList(context, matrix, russian, target, status, rows);
        }
    }

    private void drawCompactRows(DrawContext context, MatrixStack matrix, boolean russian, String status, Row[] rows) {
        FontRenderer font = HudKit.font(8);
        String statusLabel = russian ? "Статус" : "Status";
        String fittedStatus = HudKit.fit(font, status, 90.0F);
        float width = Math.max(44.0F, NursultanHud.rowWidth(font, statusLabel, fittedStatus, false));
        for (Row row : rows) {
            width = Math.max(width, NursultanHud.rowWidth(font, row.label, row.value, false));
        }
        int totalRows = rows.length + 1;
        setWidth((int) Math.ceil(width));
        compactLayout.update(totalRows, index -> 1.0);
        setHeight((int) Math.ceil(compactLayout.height()));

        float x = getX();
        float y = getY();
        NursultanHud.rowsHeader(context, matrix, x, y, getWidth(), HudKit.FEATHER, "WardenFly",
                totalRows, compactLayout::alpha);
        NursultanHud.row(matrix, font, x, y + compactLayout.top(0), getWidth(), statusLabel, fittedStatus, false);
        for (int i = 0; i < rows.length; i++) {
            Row row = rows[i];
            NursultanHud.row(matrix, font, x, y + compactLayout.top(i + 1), getWidth(), row.label, row.value, false);
        }
    }

    private void drawList(DrawContext context, MatrixStack matrix, boolean russian, int target, String status, Row[] rows) {
        FontRenderer titleFont = HudKit.font(12);
        FontRenderer sectionFont = HudKit.font(7);
        FontRenderer font = HudKit.font(11);
        FontRenderer chipFont = HudKit.font(10);

        float width = Math.max(MIN_WIDTH, 6.0F + HudKit.width(titleFont, "WardenFly") + 6.0F + HudKit.HEADER_ICON + 6.0F);
        width = Math.max(width, 6.0F + 6.0F + HudKit.width(font, status) + 6.0F);
        for (Row row : rows) {
            width = Math.max(width, 6.0F + HudKit.width(font, row.label) + 4.0F + chipWidth(chipFont, row.value) + 6.0F);
        }
        width = Math.min(MAX_WIDTH, width);
        int totalRows = rows.length + 1;
        setWidth((int) Math.ceil(width));
        setHeight((int) Math.ceil(22.5F + totalRows * ROW_STEP));

        float x = getX();
        float y = getY();
        float left = x + 6.0F;
        float right = x + getWidth() - 6.0F;
        HudKit.panel(matrix, x, y, getWidth(), getHeight(), 0);
        HudStyle.text(matrix, titleFont, "WardenFly", left, y + 3.5F, 8.5F, HudKit.TEXT);
        HudKit.iconRight(context, HudKit.FEATHER, right, y + 3.5F + 8.5F * 0.5F, HudKit.HEADER_ICON, HudKit.accent());

        String sectionLabel = russian ? "СТАТУС" : "STATUS";
        String anarchyLabel = target > 0 ? "AN " + target : "—";
        HudStyle.text(matrix, sectionFont, sectionLabel, left, y + 14.5F, 4.0F, HudKit.MUTED);
        HudStyle.text(matrix, sectionFont, anarchyLabel, right - HudKit.width(sectionFont, anarchyLabel), y + 14.5F, 4.0F, HudKit.MUTED);

        float top = y + 21.0F;
        HudKit.rect(matrix, left, top + 3.0F, 3.0F, 3.0F, 1.5F, HudKit.accent());
        HudStyle.text(matrix, font, HudKit.fit(font, status, Math.max(20.0F, right - (left + 6.0F))),
                left + 6.0F, top, 9.0F, HudKit.TEXT_SOFT);

        top += ROW_STEP;
        for (Row row : rows) {
            float chip = chipWidth(chipFont, row.value);
            float maxLabelWidth = Math.max(20.0F, right - chip - 4.0F - left);
            HudStyle.text(matrix, font, HudKit.fit(font, row.label, maxLabelWidth), left, top, 9.0F, HudKit.TEXT);
            HudKit.chip(matrix, right - chip, top + 0.5F, chip, CHIP_HEIGHT, CHIP_RADIUS,
                    HudKit.CHIP, HudKit.CHIP_OUTLINE, 0.35F);
            HudStyle.text(matrix, chipFont, row.value, right - chip * 0.5F - HudKit.width(chipFont, row.value) * 0.5F,
                    top + 0.5F, CHIP_HEIGHT, row.valueColor);
            top += ROW_STEP;
        }
    }

    private static float chipWidth(FontRenderer font, String value) {
        return Math.max(21.5F, HudKit.width(font, value) + 6.0F);
    }

    private record Row(String label, String value, int valueColor) {
    }
}
