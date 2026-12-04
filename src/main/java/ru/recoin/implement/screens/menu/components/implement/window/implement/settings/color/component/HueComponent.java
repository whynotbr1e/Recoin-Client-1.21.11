package ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color.component;

import lombok.RequiredArgsConstructor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.implement.screens.menu.components.AbstractComponent;

import java.awt.*;

import static net.minecraft.util.math.MathHelper.clamp;

@RequiredArgsConstructor
public class HueComponent extends AbstractComponent {
    private final ColorSetting setting;
    private boolean hueDragging;

    private float X, Y, W, H;

    
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());

        X = x + 6;
        Y = y + 18.5F;
        W = 138;
        H = 50;

        int[] color = {
                0xFFFFFFFF,
                0xFF000000,
                Color.HSBtoRGB(setting.getHue(), 1, 1),
                0xFF000000
        };

        rectangle.render(ShapeProperties.create(matrix, X, Y, W, H)
                .round(4.0F)
                .color(color)
                .build()
        );

        float dotX = X + W * setting.getSaturation();
        float dotY = Y + H * (1.0F - setting.getBrightness());

        rectangle.render(ShapeProperties.create(matrix, dotX - 1.75F, dotY - 1.75F, 3.5F, 3.5F)
                .round(1.75F)
                .thickness(1.0F)
                .outlineColor(0xFF000000)
                .color(0xFFFFFFFF)
                .build()
        );

        float min = clamp((mouseX - X) / W, 0, 1);

        if (hueDragging) {
            setting.setBrightness(clamp(1.0F - ((mouseY - Y) / H), 0, 1));
            setting.setSaturation(min);
        }
    }

    
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        hueDragging = button == 0 && MathUtil.isHovered(mouseX, mouseY, X, Y, W, H);
        return super.mouseClicked(mouseX, mouseY, button);
    }


    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        hueDragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }
}

