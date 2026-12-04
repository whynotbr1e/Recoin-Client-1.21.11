package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.gui.DrawContext;

public interface RecoinPostGuiScreen {
    void renderRecoinOverlay(DrawContext context, int mouseX, int mouseY, float delta);
}
