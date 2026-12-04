package ru.recoin.common.util.render;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.render.fog.FogRenderer;

public final class GuiRenderFlusher {
    private static GuiRenderer guiRenderer;
    private static GuiRenderState guiState;
    private static FogRenderer fogRenderer;
    private static boolean stateDirty = true;

    private GuiRenderFlusher() {
    }

    public static void bind(GuiRenderer renderer, GuiRenderState state, FogRenderer fog) {
        if (guiState != state) stateDirty = true;
        guiRenderer = renderer;
        guiState = state;
        fogRenderer = fog;
    }

    public static boolean unbind(GuiRenderer renderer) {
        if (guiRenderer != renderer) return false;
        guiRenderer = null;
        guiState = null;
        fogRenderer = null;
        stateDirty = true;
        return true;
    }

    public static void markStateDirty(GuiRenderState state) {
        if (state == guiState) stateDirty = true;
    }

    public static void markStateClean(GuiRenderState state) {
        if (state == guiState) stateDirty = false;
    }

    public static void flush() {
        if (guiRenderer != null && guiState != null && fogRenderer != null) {
            if (!stateDirty) {
                guiState.clear();
                return;
            }
            guiRenderer.render(fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
        }
    }
}
