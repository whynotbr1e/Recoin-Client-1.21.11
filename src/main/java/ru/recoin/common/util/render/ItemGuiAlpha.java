package ru.recoin.common.util.render;

import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public final class ItemGuiAlpha {
    private static final ThreadLocal<Float> CURRENT = ThreadLocal.withInitial(() -> 1.0F);
    private static final Map<ItemGuiElementRenderState, Float> ALPHAS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private ItemGuiAlpha() {
    }

    public static void render(float alpha, Runnable draw) {
        float previous = CURRENT.get();
        CURRENT.set(clamp(previous * alpha));
        try {
            draw.run();
        } finally {
            CURRENT.set(previous);
        }
    }

    public static void capture(ItemGuiElementRenderState state) {
        float alpha = CURRENT.get();
        if (alpha < 0.999F) {
            ALPHAS.put(state, alpha);
        }
    }

    public static float get(ItemGuiElementRenderState state) {
        if (state == null) {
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
