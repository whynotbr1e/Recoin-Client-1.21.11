package ru.recoin.implement.screens.menu.components.implement.settings;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;
import ru.recoin.implement.screens.menu.components.implement.other.ButtonComponent;

import static ru.recoin.api.system.font.Fonts.Type.INTER_SEMI;

public class SButtonComponent extends AbstractSettingComponent {
    private final ButtonComponent buttonComponent = new ButtonComponent();
    private final ButtonSetting setting;

    public SButtonComponent(ButtonSetting setting) {
        super(setting);
        this.setting = setting;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        String description = StringUtil.ellipsize(MenuDescriptionLocalizer.localize(setting.getDescription()), width - 88, 10);

        height = 34;

        Fonts.getMenuSize(11, INTER_SEMI).drawString(matrix, ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent.settingName(setting.getName()), x + 20, y + 11, 0xFFE9EDF4);
        Fonts.getMenuSize(9).drawString(matrix, description, x + 20, y + 21, 0xFF5D6678);

        String buttonName = setting.getButtonName();
        if (buttonName == null || buttonName.isBlank()) {
            buttonName = MenuDescriptionLocalizer.isRussian() ? "Запуск" : "Run";
        } else {
            buttonName = ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent.optionName(buttonName);
        }

        ((ButtonComponent) buttonComponent.setText(buttonName)
                .setRunnable(setting.getRunnable())
                .position(x + width - 44, y + 11))
                .render(context, mouseX, mouseY, delta);
    }

    
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        buttonComponent.mouseClicked(mouseX, mouseY, button);
        return super.mouseClicked(mouseX, mouseY, button);
    }
}


