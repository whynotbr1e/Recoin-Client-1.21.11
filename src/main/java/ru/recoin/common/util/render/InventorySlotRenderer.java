package ru.recoin.common.util.render;

import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;

public final class InventorySlotRenderer implements QuickImports {
    private InventorySlotRenderer() { }

    public static void background(MatrixStack matrix, float x, float y) {
        rectangle.render(ShapeProperties.create(matrix, x, y, 9.0F, 9.0F)
                .round(3.0F).color(ColorUtil.getOutline(0.25F)).build());
    }

    public static void cross(MatrixStack matrix, float x, float y, float alpha) {
        var font = Fonts.getSize(12, Fonts.Type.COMBINED_ICONS);
        String glyph = "\uE0C3";
        var bounds = font.getStringBounds(glyph);
        font.drawString(matrix, glyph, x + (9.0F - bounds.width()) * 0.5F - bounds.x(),
                y + (9.0F - bounds.height()) * 0.5F - bounds.y() - Render2DUtil.getTextYOffset(),
                ColorUtil.multAlpha(0xFF7A8190, alpha * 0.59F));
    }
}
