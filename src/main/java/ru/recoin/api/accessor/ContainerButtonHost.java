package ru.recoin.api.accessor;

import net.minecraft.client.gui.widget.ButtonWidget;

public interface ContainerButtonHost {
    ButtonWidget recoin$getInventoryThrowButton();

    ButtonWidget recoin$getSortButton();

    void recoin$updateContainerButtonStates();
}


