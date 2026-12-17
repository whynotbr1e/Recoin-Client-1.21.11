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
    private static final float SLOT_W = 12.0F;
    private static final float SLOT_H = 11.0F;
    private static final float ITEM = 9.0F;
    private static final String[] COUNTS = new String[100];
    static {
        for (int i = 2; i < COUNTS.length; i++) COUNTS[i] = Integer.toString(i);
    }
    protected final List<ItemStack> stacks = new ArrayList<>(27);
    protected final ItemStackFade[] stackFades = new ItemStackFade[27];
    private final float[] crossAlpha = new float[27];
    private boolean hasItems;

    public Inventory() {
        super("Inventory", 390, 10, 126, 54, true, 0.64F);
        for (int i = 0; i < stackFades.length; i++) {
            stackFades[i] = new ItemStackFade();
            crossAlpha[i] = 1.0F;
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
        if (NursultanHud.active()) {
            drawSeparated(context);
            return;
        }
        setWidth(126);
        setHeight(54);
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        float x = getX();
        float y = getY();
        HudKit.panel(matrix, x, y, getWidth(), getHeight(), 0);
        HudStyle.text(matrix, HudKit.font(12), "Inventory", x + 5.0F, y + 3.5F, 8.0F, HudKit.TEXT);
        HudKit.iconRight(context, HudKit.BACKPACK, x + getWidth() - 5.0F, y + 3.5F + 8.0F * 0.5F, HudKit.HEADER_ICON, HudKit.accent());

        float left = x + 5.0F;
        float top = y + 13.0F;
        for (int i = 0; i < stacks.size(); i++) {
            HudKit.rect(matrix, slotX(left, i), slotY(top, i), SLOT_W, SLOT_H, 1.5F, HudKit.SLOT);
        }
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            stackFades[i].draw(context, stack, slotX(left, i) + 0.5F, slotY(top, i), false, false, ITEM / 16.0F);
        }
        HudKit.flush(context);
        FontRenderer font = HudKit.font(8);
        for (int i = 0; i < stacks.size(); i++) {
            int count = stacks.get(i).getCount();
            if (count <= 1) continue;
            HudKit.textRight(matrix, font, 8, count < COUNTS.length ? COUNTS[count] : Integer.toString(count), slotX(left, i) + SLOT_W - 1.0F,
                    slotY(top, i) + 6.0F, HudKit.TEXT);
        }
    }

    private void drawSeparated(DrawContext context) {
        float rowHeight = NursultanHud.HEADER;
        float rowStep = rowHeight + 0.75F;
        float itemSize = 6.5F;
        setWidth(83);
        setHeight((int) Math.ceil(rowHeight + 3.0F * rowStep));
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        float x = getX();
        float y = getY();
        NursultanHud.header(context, matrix, x, y, getWidth(), HudKit.BACKPACK, "Inventory");
        float slot = getWidth() / 9.0F;
        for (int row = 0; row < 3; row++) {
            float top = y + (row + 1) * rowStep;
            NursultanHud.panel(matrix, x, top, getWidth(), rowHeight, 2.5F);
            for (int column = 0; column < 9; column++) {
                int index = row * 9 + column;
                float left = x + slot * column;
                if (column != 0) NursultanHud.divider(matrix, left, top, rowHeight, 0x19FFFFFF);
                if (index < stacks.size()) {
                    stackFades[index].draw(context, stacks.get(index), left + (slot - itemSize) * 0.5F - 1.0F,
                            top + (rowHeight - itemSize) * 0.5F - 1.0F, false, true, itemSize / 16.0F);
                }
            }
        }
    }

    private static float slotX(float left, int index) {
        return left + (index % 9) * (SLOT_W + 1.0F);
    }

    private static float slotY(float top, int index) {
        return top + (index / 9) * (SLOT_H + 1.5F);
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
