package ru.recoin.common.util.render;

import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;

import java.util.Map;
import java.util.WeakHashMap;

public final class ItemGuiAlpha {
    private static final ThreadLocal<Float> CURRENT = ThreadLocal.withInitial(() -> 1.0F);
    private static final Map<ItemGuiElementRenderState, Float> ALPHAS = new WeakHashMap<>();
    private static boolean hasNonOpaque;

    private ItemGuiAlpha() {
    }

    public static float push(float alpha) {
        float previous = CURRENT.get();
        CURRENT.set(clamp(previous * alpha));
        return previous;
    }

    public static void pop(float previous) {
        CURRENT.set(previous);
    }

    public static void render(float alpha, Runnable draw) {
        float previous = push(alpha);
        try {
            draw.run();
        } finally {
            pop(previous);
        }
    }

    public static void capture(ItemGuiElementRenderState state) {
        float alpha = CURRENT.get();
        if (alpha < 0.999F) {
            if (ALPHAS.size() > 2048) ALPHAS.clear();
            ALPHAS.put(state, alpha);
            hasNonOpaque = true;
        }
    }

    public static float get(ItemGuiElementRenderState state) {
        if (!hasNonOpaque || state == null) {
            return 1.0F;
        }
        return ALPHAS.getOrDefault(state, 1.0F);
    }

    public static float current() {
        return CURRENT.get();
    }

    private static float clamp(float alpha) {
        return Math.max(0.0F, Math.min(1.0F, alpha));
    }
}
