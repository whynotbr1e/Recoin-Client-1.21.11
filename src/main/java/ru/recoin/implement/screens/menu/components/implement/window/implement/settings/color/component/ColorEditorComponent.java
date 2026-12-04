package ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color.component;

import lombok.RequiredArgsConstructor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.implement.screens.menu.components.AbstractComponent;

@RequiredArgsConstructor
public class ColorEditorComponent extends AbstractComponent {
    private final ColorSetting setting;


    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());

        int chipFill = 0x60383B40;
        int chipOutline = 0xFF252B36;
        int labelColor = 0xFF9297A2;
        int valueColor = 0xFFF1F3FF;

        float Y = y + 90.5F;

        rectangle.render(ShapeProperties.create(matrix, x + 6, Y, 31, 14)
                .round(4.0F).thickness(1.0F).outlineColor(chipOutline).color(chipFill).build());
        Fonts.getMenuSize(11).drawCenteredString(matrix, "HEX", x + 21.5F, Y + 3.0F, labelColor);

        rectangle.render(ShapeProperties.create(matrix, x + 40, Y, 80, 14)
                .round(4.0F).thickness(1.0F).outlineColor(chipOutline).color(chipFill).build());
        String hexString = "#" + String.format("%06X", (0xFFFFFF & setting.getColor()));
        Fonts.getMenuSize(11).drawCenteredString(matrix, hexString, x + 80.0F, Y + 3.0F, valueColor);

        rectangle.render(ShapeProperties.create(matrix, x + 122, Y, 22, 14)
                .round(4.0F).thickness(1.0F).outlineColor(chipOutline).color(chipFill).build());
        int displayValue = (int) (setting.getAlpha() * 100);
        Fonts.getMenuSize(11).drawCenteredString(matrix, displayValue + "%", x + 133.0F, Y + 3.0F, valueColor);
    }
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (MathUtil.isHovered(mouseX, mouseY, x + 122, y + 90.5F, 22, 14)) {
            setting.setAlpha(MathHelper.clamp((float) (setting.getAlpha() - (amount * 2) / 100), 0, 1));
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }


    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return super.mouseReleased(mouseX, mouseY, button);
    }
}


