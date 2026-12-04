package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Items;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.common.util.render.MatrixStackCompat;

public final class TotemCounter extends AbstractDraggable {
    private int count;

    public TotemCounter() {
        super("Totem Counter", 0, 0, 16, 8, false);
    }

    @Override
    public boolean visible() {
        return NursultanHud.active() && mc.player != null && count > 0;
    }

    @Override
    public void tick() {
        count = mc.player == null ? 0 : mc.player.getInventory().count(Items.TOTEM_OF_UNDYING);
    }

    @Override
    public void drawDraggable(DrawContext context) {
        float x = context.getScaledWindowWidth() * 0.5F + 9.0F;
        float y = context.getScaledWindowHeight() * 0.5F + 19.0F;
        context.getMatrices().pushMatrix();
        try {
            context.getMatrices().identity();
            context.getMatrices().translate(x, y);
            context.getMatrices().scale(getRenderedScale(), getRenderedScale());
            HudKit.item(context, HudKit.defaultStack(Items.TOTEM_OF_UNDYING), 0.0F, 0.0F, 7.0F);
            HudStyle.text(MatrixStackCompat.from(context.getMatrices()), HudKit.font(8), Integer.toString(count),
                    8.5F, 0.0F, 7.0F, NursultanHud.TEXT);
        } finally {
            context.getMatrices().popMatrix();
        }
    }
}
