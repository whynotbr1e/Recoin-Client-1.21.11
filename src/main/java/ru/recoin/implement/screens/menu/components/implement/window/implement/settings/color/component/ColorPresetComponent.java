package ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color.component;

import lombok.Getter;
import net.minecraft.client.gui.DrawContext;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.implement.screens.menu.components.AbstractComponent;
import ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color.ColorPresetButton;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.ArrayList;
import java.util.List;

@Getter
public class ColorPresetComponent extends AbstractComponent {
    private final List<ColorPresetButton> colorPresetButtonList = new ArrayList<>();
    private final ColorSetting setting;
    private float windowHeight;
    private float windowWidth;

    public ColorPresetComponent(ColorSetting setting) {
        this.setting = setting;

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


    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (!colorPresetButtonList.isEmpty()) {
            String presetsTitle = ru.recoin.implement.screens.menu.MenuDescriptionLocalizer.isRussian()
                    ? "Готовые цвета" : "Prepared swatches";
            Fonts.getMenuSize(11).drawString(ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices()),
                    presetsTitle, x + 6, y + 112, 0xFF8F97AB);
        }

        int xOffset = 0,
                yOffset = 0;

        int colorIndex = 0;
        int size = 13;

        for (ColorPresetButton button : colorPresetButtonList) {
            button.x = x + 6 + xOffset;
            button.y = y + 120 + yOffset;
            button.render(context, mouseX, mouseY, delta);

            xOffset += size;
            colorIndex++;

            if (colorIndex >= 11) {
                colorIndex = 0;
                xOffset = 0;
                yOffset += size - 1;
            }
        }

        windowHeight = colorPresetButtonList.isEmpty() ? 112 : 136 + yOffset;
    }
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        colorPresetButtonList.forEach(colorPresetButton -> colorPresetButton.mouseClicked(mouseX, mouseY, button));
        return super.mouseClicked(mouseX, mouseY, button);
    }
}


