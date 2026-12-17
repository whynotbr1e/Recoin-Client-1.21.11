package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.render.MatrixStackCompat;

abstract class FarmStatusHud extends AbstractDraggable {
    private static final float MIN_WIDTH = 83.5F;
    private static final float MAX_WIDTH = 165.0F;
    private static final float ROW_STEP = 11.5F;
    private static final float CHIP_HEIGHT = 8.0F;
    private static final float CHIP_RADIUS = 2.5F;


    protected FarmStatusHud(String name, int x, int y) {
        super(name, x, y, 108, 92, true);
    }

    protected final void drawList(DrawContext context, boolean russian, String title, String icon,
                                  String sectionValue, String status, Row[] rows) {
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        FontRenderer titleFont = HudKit.font(12);
        FontRenderer sectionFont = HudKit.font(7);
        FontRenderer font = HudKit.font(11);
        FontRenderer chipFont = HudKit.font(10);

        float width = Math.max(MIN_WIDTH, 6.0F + HudKit.width(titleFont, title) + 6.0F + HudKit.HEADER_ICON + 6.0F);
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
        HudStyle.text(matrix, titleFont, title, left, y + 3.5F, 8.5F, HudKit.TEXT);
        HudKit.iconRight(context, icon, right, y + 3.5F + 8.5F * 0.5F, HudKit.HEADER_ICON, HudKit.accent());

        String sectionLabel = russian ? "СТАТУС" : "STATUS";
        HudStyle.text(matrix, sectionFont, sectionLabel, left, y + 14.5F, 4.0F, HudKit.MUTED);
        HudStyle.text(matrix, sectionFont, sectionValue, right - HudKit.width(sectionFont, sectionValue), y + 14.5F, 4.0F, HudKit.MUTED);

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

    protected record Row(String label, String value, int valueColor) {
    }
}
