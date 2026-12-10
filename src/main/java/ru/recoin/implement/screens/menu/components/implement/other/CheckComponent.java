package ru.recoin.implement.screens.menu.components.implement.other;

import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.screens.menu.components.AbstractComponent;

import static ru.recoin.api.system.animation.Direction.BACKWARDS;
import static ru.recoin.api.system.animation.Direction.FORWARDS;

@Setter
@Accessors(chain = true)
public class CheckComponent extends AbstractComponent {
    private boolean state;
    private Runnable runnable;

    private boolean initialized;

    private final Animation alphaAnimation = new DecelerateAnimation()
            .setMs(180)
            .setValue(1);

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        int accent = Hud.getInstance().colorSetting.getColor();

        if (!initialized) {
            initialized = true;
            alphaAnimation.setDirection(state ? FORWARDS : BACKWARDS);
            alphaAnimation.complete();
        }

        alphaAnimation.setDirection(state ? FORWARDS : BACKWARDS);

        float active = alphaAnimation.getOutput().floatValue();
        int outlineStateColor = state ? ColorUtil.multAlpha(accent, 0.35F) : 0xFF303847;

        if (active > 0.03F) {
            image.setTexture("recoin:textures/glow.png").render(ShapeProperties.create(matrix, x - 10, y - 10, 44, 32)
                    .color(ColorUtil.multAlpha(accent, 0.34F * active))
                    .build());
            image.setTexture("recoin:textures/glow.png").render(ShapeProperties.create(matrix, x - 4, y - 4, 32, 20)
                    .color(ColorUtil.multAlpha(accent, 0.22F * active))
                    .build());
        }

        rectangle.render(ShapeProperties.create(matrix, x, y, 24, 12)
                .round(6)
                .thickness(1)
                .softness(0.5F)
                .outlineColor(outlineStateColor)
                .color(ColorUtil.overCol(0xB5222936, ColorUtil.multAlpha(accent, 0.72F), active))
                .build());

        rectangle.render(ShapeProperties.create(matrix, x + 2 + 12 * active, y + 2, 8, 8)
                .round(4)
                .color(0xFFFFFFFF)
                .build());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (MathUtil.isHovered(mouseX, mouseY, x, y, 24, 12) && button == 0) {
            runnable.run();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
