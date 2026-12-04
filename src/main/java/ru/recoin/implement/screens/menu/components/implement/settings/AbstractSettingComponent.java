package ru.recoin.implement.screens.menu.components.implement.settings;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.minecraft.client.gui.DrawContext;
import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.implement.screens.menu.components.AbstractComponent;

@Getter
@RequiredArgsConstructor
public abstract class AbstractSettingComponent extends AbstractComponent {
    private final Setting setting;

    public void renderOverlay(DrawContext context, int mouseX, int mouseY, float delta) {
    }
}
