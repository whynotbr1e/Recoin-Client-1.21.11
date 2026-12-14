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
public class AlphaComponent extends AbstractComponent {
    private final ColorSetting setting;
    private boolean alphaDragging;

    private float X, Y, W, H;

    
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());

        X = x + 10;
        Y = y + 107;
        W = width;
        H = 5;

        float clampedX = X + (W - 4.5F) * setting.getAlpha();
        float min = clamp((mouseX - X) / W, 0, 1);

        image.setTexture("recoin:textures/alpha.png").render(ShapeProperties.create(matrix, X, Y, W, H).build());

        rectangle.render(ShapeProperties.create(matrix, X, Y - 0.2, W + 0.5, H)
                .round(1.5F).color(0x00000000, 0x00000000, setting.getColorWithAlpha(), setting.getColorWithAlpha()).build());

        rectangle.render(ShapeProperties.create(matrix, clampedX, Y + 0.25F, 4.5F, 4.5F)
                .round(2.25F).thickness(1.0F).outlineColor(0xFF000000).color(0xFFFFFFFF).build());

        if (alphaDragging) {
            setting.setAlpha(min);
        }
    }
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        alphaDragging = button == 0 && MathUtil.isHovered(mouseX, mouseY, X, Y, W, H);
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        alphaDragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }
}

