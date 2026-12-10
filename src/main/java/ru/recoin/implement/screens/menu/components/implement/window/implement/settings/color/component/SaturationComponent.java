package ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color.component;

import lombok.RequiredArgsConstructor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.implement.screens.menu.components.AbstractComponent;

import static net.minecraft.util.math.MathHelper.clamp;

@RequiredArgsConstructor
public class SaturationComponent extends AbstractComponent {
    private final ColorSetting setting;
    private boolean saturationDragging;

    private float X, Y, W, H;

    
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());

        X = x + 6;
        Y = y + 73.5F;
        W = 138;
        H = 4;

        float clampedX = X + (W - 3.5F) * setting.getHue();
        float min = clamp((mouseX - X) / W, 0, 1);

        image.setTexture("recoin:textures/hue.png").render(ShapeProperties.create(matrix, X, Y + 0.5, W, H - 1).build());

        rectangle.render(ShapeProperties.create(matrix, clampedX, Y + 0.25F, 3.5F, 3.5F)
                .round(1.75F).thickness(1.0F).outlineColor(0xFF000000).color(0xFFFFFFFF).build());

        if (saturationDragging) {
            setting.setHue(min);
        }
    }

    
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        saturationDragging = button == 0 && MathUtil.isHovered(mouseX, mouseY, X, Y, W, H);
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        saturationDragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }
}

