package ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color;

import net.minecraft.client.gui.DrawContext;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.implement.screens.menu.components.AbstractComponent;
import ru.recoin.implement.features.modules.render.Hud;

public class ColorPresetButton extends AbstractComponent {
    private final ColorSetting setting;
    private final int color;
    private final String theme;

    public ColorPresetButton(ColorSetting setting, int color) {
        this(setting, color, null);
    }

    public ColorPresetButton(ColorSetting setting, int color, String theme) {
        this.setting = setting;
        this.color = color;
        this.theme = theme;
    }
    
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        var matrix = MatrixStackCompat.from(context.getMatrices());
        MenuStyle.fill(matrix, x, y, 11, 11, 3, color);
        if (setting.getColor() == color || MathUtil.isHovered(mouseX, mouseY, x, y, 11, 11)) {
            MenuStyle.outline(matrix, x - 1, y - 1, 13, 13, 4, 1,
                    setting.getColor() == color ? MenuStyle.TEXT : 0x80FFFFFF);
        }
    }
    
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (MathUtil.isHovered(mouseX, mouseY, x, y, 11, 11) && button == 0) {
            if (theme != null) Hud.getInstance().applyThemePreset(theme);
            else setting.setColor(color);
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

