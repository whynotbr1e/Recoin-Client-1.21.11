package ru.recoin.common.util.render;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;

import java.util.Objects;

public class ItemStackFade {
    private static final long FADE_MS = 160L;

    private ItemStack visibleStack = ItemStack.EMPTY;
    private ItemStack fadingStack = ItemStack.EMPTY;
    private long fadeStart;
    private long appearStart;

    public boolean isActive() {
        return !visibleStack.isEmpty() || (!fadingStack.isEmpty() && System.currentTimeMillis() - fadeStart < FADE_MS);
    }

    public void reset() {
        visibleStack = ItemStack.EMPTY;
        fadingStack = ItemStack.EMPTY;
        fadeStart = 0L;
        appearStart = 0L;
    }

    public void draw(DrawContext context, ItemStack currentStack, float x, float y, boolean rect, boolean drawItemInSlot, float scale) {
        ItemStack stack = currentStack == null ? ItemStack.EMPTY : currentStack;
        if (stack.isEmpty() && visibleStack.isEmpty() && fadingStack.isEmpty()) return;
        long now = System.currentTimeMillis();

        if (!isSameVisualStack(stack, visibleStack)) {
            if (!visibleStack.isEmpty()) {
                fadingStack = visibleStack.copy();
                fadeStart = now;
            }
            visibleStack = stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
            if (!visibleStack.isEmpty()) {
                appearStart = now;
            }
        } else if (!stack.isEmpty()) {
            visibleStack.setCount(stack.getCount());
        }

        drawFadingStack(context, x, y, rect, drawItemInSlot, scale, now);

        if (!stack.isEmpty()) {
            float appearAlpha = Math.min(1.0F, Math.max(0.01F, (now - appearStart) / (float) FADE_MS));
            Render2DUtil.defaultDrawStack(context, stack, x, y, rect, drawItemInSlot, scale, appearAlpha);
        }
    }

    public void drawScaled(DrawContext context, ItemStack currentStack, float x, float y,
                           boolean rect, boolean drawItemInSlot, float scale) {
        ItemStack stack = currentStack == null ? ItemStack.EMPTY : currentStack;
        long now = System.currentTimeMillis();
        updateStacks(stack, now);

        if (!fadingStack.isEmpty()) {
            float progress = Math.min(1.0F, (now - fadeStart) / (float) FADE_MS);
            float fadeScale = 1.0F - progress;
            if (fadeScale <= 0.01F) {
                fadingStack = ItemStack.EMPTY;
            } else {
                drawWithScale(context, fadingStack, x, y, rect, drawItemInSlot, scale, fadeScale);
            }
        }

        if (!visibleStack.isEmpty()) {
            float appearScale = Math.min(1.0F, (now - appearStart) / (float) FADE_MS);
            drawWithScale(context, visibleStack, x, y, rect, drawItemInSlot, scale,
                    Math.max(0.01F, appearScale));
        }
    }

    private void updateStacks(ItemStack stack, long now) {
        if (!isSameVisualStack(stack, visibleStack)) {
            if (!visibleStack.isEmpty()) {
                fadingStack = visibleStack.copy();
                fadeStart = now;
            }
            visibleStack = stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
            if (!visibleStack.isEmpty()) {
                appearStart = now;
            }
        } else if (!stack.isEmpty()) {
            visibleStack.setCount(stack.getCount());
        }
    }

    private void drawWithScale(DrawContext context, ItemStack stack, float x, float y,
                               boolean rect, boolean drawItemInSlot, float itemScale, float animationScale) {
        float renderedSize = 16.0F * itemScale;
        float centerX = x + 1.0F + renderedSize / 2.0F;
        float centerY = y + 1.0F + renderedSize / 2.0F;
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(centerX, centerY);
        matrices.scale(animationScale, animationScale);
        matrices.translate(-centerX, -centerY);
        Render2DUtil.defaultDrawStack(context, stack, x, y, rect, drawItemInSlot, itemScale);
        matrices.popMatrix();
    }

    private void drawFadingStack(DrawContext context, float x, float y, boolean rect, boolean drawItemInSlot, float scale, long now) {
        if (fadingStack.isEmpty()) {
            return;
        }

        float alpha = 1.0F - Math.min(1.0F, (now - fadeStart) / (float) FADE_MS);
        if (alpha <= 0.0F) {
            fadingStack = ItemStack.EMPTY;
            return;
        }

        Render2DUtil.defaultDrawStack(context, fadingStack, x, y,
                rect, drawItemInSlot, scale, alpha);
    }

    private boolean isSameVisualStack(ItemStack first, ItemStack second) {
        if (first.isEmpty() || second.isEmpty()) {
            return first.isEmpty() && second.isEmpty();
        }

        return first.getItem() == second.getItem() && Objects.equals(first.getComponents(), second.getComponents());
    }
}
