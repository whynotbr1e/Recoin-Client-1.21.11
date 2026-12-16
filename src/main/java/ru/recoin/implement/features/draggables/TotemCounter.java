package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Items;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.features.modules.render.Hud;

public final class TotemCounter extends AbstractDraggable {
    private int count;

    public TotemCounter() {
        super("Totem Counter", 0, 0, 16, 8, false);
    }

    @Override
    public boolean visible() {
        return mc.player != null && count > 0;
    }

    @Override
    public void tick() {
        count = mc.player == null ? 0 : mc.player.getInventory().count(Items.TOTEM_OF_UNDYING);
    }

    @Override
    public void drawDraggable(DrawContext context) {
        float x = context.getScaledWindowWidth() * 0.5F - 8.0F;
        float y = context.getScaledWindowHeight() - 58.0F;
        context.getMatrices().pushMatrix();
        try {
            context.getMatrices().identity();
            context.getMatrices().translate(x + 8, y + 8);
            context.getMatrices().scale(Hud.BASE_HUD_SCALE, Hud.BASE_HUD_SCALE);
            context.getMatrices().translate(-8, -8);
            HudKit.item(context, HudKit.defaultStack(Items.TOTEM_OF_UNDYING), 0.0F, 0.0F, 16.0F);
            HudKit.textRight(MatrixStackCompat.from(context.getMatrices()), HudKit.font(18), 18, Integer.toString(count),
                    17, 8, HudKit.TEXT);
        } finally {
            context.getMatrices().popMatrix();
        }
    }
}
