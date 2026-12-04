package ru.recoin.implement.screens.menu.components.implement.other;

import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.implement.screens.menu.components.AbstractComponent;

import static ru.recoin.api.system.font.Fonts.Type.INTER_SEMI;

@Setter
@Accessors(chain = true)
public class ButtonComponent extends AbstractComponent {
    private String text;
    private Runnable runnable;
    private int color = 0;
    private float hover;

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());

        width = Fonts.getMenuSize(12).getStringWidth(text) + 13;
        height = 12;

        int accent = color == 0 ? Hud.getInstance().colorSetting.getColor() : color;
        hover = MathUtil.interpolateSmooth(MenuStyle.BUTTON_HOVER_SMOOTH, hover,
                MathUtil.isHovered(mouseX, mouseY, x, y, width, height) ? 1.0F : 0.0F);
        rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(4)
                .thickness(1)
                .outlineColor(ColorUtil.multAlpha(accent, 0.5F + 0.25F * hover))
                .color(ColorUtil.multAlpha(accent, 0.24F + 0.12F * hover))
                .build());

        Fonts.getMenuSize(12, INTER_SEMI).drawCenteredString(matrix, text, x + (double) width / 2, y + 5, 0xFFEAF1FF);
    }
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (MathUtil.isHovered(mouseX, mouseY, x, y, width, height) && button == 0) {
            runnable.run();
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}


