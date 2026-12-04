package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.features.modules.render.Hud;

public final class ArmorPiece extends AbstractDraggable {
    private static final float PADDING = 3.0F;
    private final EquipmentSlot slot;

    public ArmorPiece(String name, EquipmentSlot slot, int index) {
        super(name, 12 + index * 29, 400, 27, 24, true, 0.78F);
        this.slot = slot;
    }

    @Override
    public boolean visible() {
        if (mc.player == null) return false;
        return PlayerIntersectionUtil.isChat(mc.currentScreen) || !mc.player.getEquippedStack(slot).isEmpty();
    }

    @Override
    public boolean canDraw(Hud hud, AbstractDraggable draggable) {
        return hud.isState() && hud.interfaceSettings.isSelected("Armor")
                && hud.armorHudSeparateSlots.isValue() && visible();
    }

    @Override
    public void drawDraggable(DrawContext context) {
        if (mc.player == null) return;
        float x = getX();
        float y = getY();
        if (!Hud.getInstance().armorHudStyle.isSelected("Вид 1")) {
            setWidth(22);
            setHeight(22);
            HudKit.hotbar(context, x, y, 1, false);
            Armor.drawHotbarItem(context, slot, x + 3.0F, y + 3.0F);
            return;
        }
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        float width = Armor.BLOCK + PADDING * 2.0F;
        float height = Armor.CELL_HEIGHT + PADDING * 2.0F;
        setWidth((int) width);
        setHeight((int) height);
        HudKit.panel(matrix, x, y, width, height, 0);
        Armor.drawClientCell(context, matrix, slot, x + PADDING, y + PADDING);
    }
}
