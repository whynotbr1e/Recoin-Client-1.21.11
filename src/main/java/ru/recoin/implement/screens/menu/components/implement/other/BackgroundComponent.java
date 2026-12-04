package ru.recoin.implement.screens.menu.components.implement.other;

import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.implement.screens.menu.MenuScreen;
import ru.recoin.implement.screens.menu.components.AbstractComponent;

@Setter
@Accessors(chain = true)
public class BackgroundComponent extends AbstractComponent {

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        int accent = 0xFF7D6BFF;

        blur.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(9)
                .softness(1)
                .thickness(1.5F)
                .quality(50)
                .outlineColor(0xFF232631)
                .color(ColorUtil.DARK_BLACK)
                .build());

        rectangle.render(ShapeProperties.create(matrix, x + 1, y + 1, width - 2, 30)
                .round(9, 0, 9, 0)
                .color(0xFF0C0F14)
                .build());

        rectangle.render(ShapeProperties.create(matrix, x, y + 30, width, 1)
                .color(0xFF1E222C)
                .build());

        rectangle.render(ShapeProperties.create(matrix, x + 10, y + 10, 10, 10)
                .round(4)
                .thickness(1)
                .outlineColor(ColorUtil.multAlpha(accent, 0.7F))
                .color(ColorUtil.multAlpha(accent, 0.16F))
                .build());

        Fonts.getMenuSize(13, Fonts.Type.INTER_SEMI).drawString(matrix, "Recoin", x + 26, y + 16, 0xFFE7E9F3);
        Fonts.getMenuSize(10).drawString(matrix, MenuScreen.INSTANCE.getCategory().getReadableName(), x + 26, y + 24, 0xFF8B90A2);
    }
}


