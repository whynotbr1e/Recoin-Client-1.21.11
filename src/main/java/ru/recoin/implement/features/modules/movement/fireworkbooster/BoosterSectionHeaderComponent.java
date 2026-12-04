package ru.recoin.implement.features.modules.movement.fireworkbooster;

import net.minecraft.client.gui.DrawContext;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.screens.menu.components.implement.settings.AbstractSettingComponent;

public final class BoosterSectionHeaderComponent extends AbstractSettingComponent {
    public BoosterSectionHeaderComponent(BoosterSectionHeaderSetting setting) {
        super(setting);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        height = 22;
        Fonts.getMenuSize(11, Fonts.Type.INTER_SEMI).drawString(
                MatrixStackCompat.from(context.getMatrices()), getSetting().getName(), x + 20, y + 7, 0xFFEBEBEB);
    }
}
