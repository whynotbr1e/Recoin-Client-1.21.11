package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.ItemStackFade;
import ru.recoin.common.util.render.MatrixStackCompat;

import java.util.ArrayList;
import java.util.List;

public class Inventory extends AbstractDraggable {
    private static final float SLOT_W_V1 = 12.0F;
    private static final float SLOT_H_V1 = 11.0F;
    private static final float ITEM_V1 = 9.0F;
    private static final float SLOT_W_V2 = 14.0F;
    private static final float SLOT_H_V2 = 14.0F;
    private static final float ITEM_V2 = 13.0F;
    private static final String[] COUNTS = new String[100];
    static {
        for (int i = 2; i < COUNTS.length; i++) COUNTS[i] = Integer.toString(i);
    }
    protected final List<ItemStack> stacks = new ArrayList<>(27);
    protected final ItemStackFade[] stackFades = new ItemStackFade[27];
    private boolean hasItems;

    public Inventory() {
        super("Inventory", 390, 10, 126, 54, true, 0.64F);
        for (int i = 0; i < stackFades.length; i++) {
            stackFades[i] = new ItemStackFade();
        }
    }

    @Override
    public boolean visible() {
        return hasItems || PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    @Override
    public void tick() {
        stacks.clear();
        hasItems = false;
        for (int i = 9; i < 36; i++) {
            ItemStack stack = mc.player.inventory.getStack(i);
            stacks.add(stack);
            if (!stack.isEmpty()) {
                hasItems = true;
            }
        }
    }

    @Override
    public void drawDraggable(DrawContext context) {
        boolean hud2 = HudKit.isHud2();
        float slotW = hud2 ? SLOT_W_V2 : SLOT_W_V1;
        float slotH = hud2 ? SLOT_H_V2 : SLOT_H_V1;
        float itemSize = hud2 ? ITEM_V2 : ITEM_V1;
        float gap = hud2 ? 1.5F : 1.0F;
        setWidth(hud2 ? 145 : 126);
        setHeight(hud2 ? 52 : 54);
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        float x = getX();
        float y = getY();
        float left;
        float top;
        if (hud2) {
            HudKit.panel(matrix, x, y, getWidth(), getHeight(), 7, 0, 0);
            left = x + 3.5F;
            top = y + 3.5F;
        } else {
            HudKit.panel(matrix, x, y, getWidth(), getHeight(), 0);
            HudStyle.text(matrix, HudKit.font(12), "Inventory", x + 5.0F, y + 3.5F, 8.0F, HudKit.TEXT);
            HudKit.iconRight(context, HudKit.BACKPACK, x + getWidth() - 5.0F, y + 3.5F + 8.0F * 0.5F, HudKit.HEADER_ICON, HudKit.accent());
            left = x + 5.0F;
            top = y + 13.0F;
            for (int i = 0; i < stacks.size(); i++) {
                HudKit.rect(matrix, slotX(left, i, slotW, gap), slotY(top, i, slotH, gap), slotW, slotH, 1.5F, HudKit.SLOT);
            }
        }
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            if (stack.isEmpty() && !stackFades[i].isActive()) continue;
            stackFades[i].draw(context, stack, slotX(left, i, slotW, gap) + 0.5F, slotY(top, i, slotH, gap), false, false, itemSize / 16.0F);
        }
        HudKit.flush(context);
        FontRenderer font = HudKit.font(8);
        for (int i = 0; i < stacks.size(); i++) {
            int count = stacks.get(i).getCount();
            if (count <= 1) continue;
            HudKit.textRight(matrix, font, 8, count < COUNTS.length ? COUNTS[count] : Integer.toString(count),
                    slotX(left, i, slotW, gap) + slotW - 1.0F,
                    slotY(top, i, slotH, gap) + (hud2 ? 7.5F : 6.0F), HudKit.TEXT);
        }
    }

    private static float slotX(float left, int index, float slotW, float gap) {
        return left + (index % 9) * (slotW + gap);
    }

    private static float slotY(float top, int index, float slotH, float gap) {
        return top + (index / 9) * (slotH + gap);
    }

    private boolean hasFadingItems() {
        for (ItemStackFade fade : stackFades) {
            if (fade.isActive()) {
                return true;
            }
        }
        return false;
    }
}
