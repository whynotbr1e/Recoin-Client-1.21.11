package ru.recoin.implement.screens.menu.components.implement.settings;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;
import ru.recoin.implement.screens.menu.components.implement.window.AbstractWindow;
import ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color.ColorWindow;

import static ru.recoin.api.system.font.Fonts.Type.*;

public class ColorComponent extends AbstractSettingComponent {
    private final ColorSetting setting;

    public ColorComponent(ColorSetting setting) {
        super(setting);
        this.setting = setting;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());

        String description = StringUtil.ellipsize(MenuDescriptionLocalizer.localize(setting.getDescription()), width - 90, 10);
        height = 34;

        Fonts.getMenuSize(11, INTER_SEMI).drawString(matrix, ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent.settingName(setting.getName()), x + 20, y + 11, 0xFFE9EDF4);
        Fonts.getMenuSize(9).drawString(matrix, description, x + 20, y + 21, 0xFF5D6678);

        rectangle.render(ShapeProperties.create(matrix, x + width - 54, y + 9, 44, 16)
                .round(4).color(setting.getColor()).build());

        rectangle.render(ShapeProperties.create(matrix, x + width - 54, y + 9, 44, 16)
                .round(4).thickness(1).softness(0.5F).outlineColor(0xFF2B3444).color(0x01000000).build());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (MathUtil.isHovered(mouseX, mouseY, x + width - 54, y + 9, 44, 16) && button == 0) {
            ColorWindow existingWindow = null;

            for (AbstractWindow window : windowManager.getWindows()) {
                if (window instanceof ColorWindow cw) {
                    existingWindow = cw;
                    break;
                }
            }

            if (existingWindow != null) {
                windowManager.delete(existingWindow);
                if (existingWindow.getSetting() == setting) {
                    return true;
                }
            }

            int posX = (int) (x + width + 6);
            int posY = (int) (y - 20);
            if (posX + 150 > mc.getWindow().getScaledWidth()) {
                posX = (int) (x - 156);
            }
            if (posY + 165 > mc.getWindow().getScaledHeight()) {
                posY = mc.getWindow().getScaledHeight() - 170;
            }
            if (posY < 10) {
                posY = 10;
            }

            AbstractWindow colorWindow = new ColorWindow(setting)
                    .position(posX, posY)
                    .size(150, 165)
                    .draggable(true);

            windowManager.add(colorWindow);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
