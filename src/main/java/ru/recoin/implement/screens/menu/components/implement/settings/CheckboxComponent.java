package ru.recoin.implement.screens.menu.components.implement.settings;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.implement.screens.menu.components.implement.other.CheckComponent;

import static ru.recoin.api.system.font.Fonts.Type.INTER_SEMI;

public class CheckboxComponent extends AbstractSettingComponent {
    private final CheckComponent checkComponent = new CheckComponent();
    private final BooleanSetting setting;

    public CheckboxComponent(BooleanSetting setting) {
        super(setting);
        this.setting = setting;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        float textX = x + 20;
        float checkX = x + width - 8 - 24;
        float textWidth = Math.max(40, checkX - textX - 10);
        String description = StringUtil.ellipsize(MenuDescriptionLocalizer.localize(setting.getDescription()), textWidth, 9);
        height = 30;

        Fonts.getMenuSize(11, INTER_SEMI).drawString(matrix, ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent.settingName(setting.getName()), textX, y + 11, 0xFFE9EDF4);
        Fonts.getMenuSize(9).drawString(matrix, description, textX, y + 21, 0xFF5D6678);

        if (setting.isLockedOff()) {
            float cx = checkX + 12;
            MenuStyle.outline(matrix, cx - 2.5F, y + 11, 5, 5, 2, 0xFF8590A3);
            MenuStyle.outline(matrix, cx - 4, y + 14, 8, 5.5F, 1.5F, 0xFF8590A3);
            return;
        }
        ((CheckComponent) checkComponent.position(checkX, y + 9))
                .setRunnable(() -> setting.setValue(!setting.isValue()))
                .setState(setting.isValue())
                .render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (setting.isLockedOff()) return false;
        checkComponent.mouseClicked(mouseX, mouseY, button);
        return super.mouseClicked(mouseX, mouseY, button);
    }
}


