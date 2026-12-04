package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;

record RoomRenderState(RoomView view, int x1, int y1, int x2, int y2, float scale, ScreenRect scissorArea, ScreenRect bounds)
        implements SpecialGuiElementRenderState {
    RoomRenderState(RoomView view, int x1, int y1, int x2, int y2) {
        this(view, x1, y1, x2, y2, view.zoom, null, SpecialGuiElementRenderState.createBounds(x1, y1, x2, y2, null));
    }
}
