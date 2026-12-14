package ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color.component;

import net.minecraft.client.gui.DrawContext;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.implement.screens.menu.MenuKit;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.screens.menu.components.AbstractComponent;
import ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color.ColorPresetButton;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.ArrayList;
import java.util.List;

public class ColorPresetComponent extends AbstractComponent {
    private final List<ColorPresetButton> colorPresetButtonList = new ArrayList<>();

    public ColorPresetComponent(ColorSetting setting) {
        int[] presets = setting.getPresets();
        if (presets == null) {
            return;
        }

        for (int preset : presets) {
            colorPresetButtonList.add(new ColorPresetButton(setting, preset));
        }
        Hud hud = Hud.getInstance();
        if (hud != null && setting == hud.guiAccentColorSetting) {
            for (String theme : hud.themeSetting.getList()) {
                if (!"Custom".equals(theme)) colorPresetButtonList.add(new ColorPresetButton(setting, hud.themeColorFor(theme), theme));
            }
        }
    }


    private static final int COLUMNS = 11;

    public float getWindowHeight() {
        int rows = (colorPresetButtonList.size() + COLUMNS - 1) / COLUMNS;
        return rows == 0 ? 148 : 161 + 15 * rows;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (colorPresetButtonList.isEmpty()) return;
        MenuKit.leftCentered(MatrixStackCompat.from(context.getMatrices()), MenuStyle.medium(9.5F),
                MenuKit.tr("Готовые цвета", "Swatches"), x + 10, y + 147, MenuStyle.TEXT);
        for (int i = 0; i < colorPresetButtonList.size(); i++) {
            ColorPresetButton button = colorPresetButtonList.get(i);
            button.position(x + 10 + (i % COLUMNS) * 15, y + 155 + (i / COLUMNS) * 15);
            button.render(context, mouseX, mouseY, delta);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        colorPresetButtonList.forEach(colorPresetButton -> colorPresetButton.mouseClicked(mouseX, mouseY, button));
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
