package ru.recoin.implement.screens.menu.components.implement.settings.select;

import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector4f;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.screens.menu.components.AbstractComponent;

import java.util.List;

import static ru.recoin.api.system.font.Fonts.Type.INTER_SEMI;
import static ru.recoin.common.util.math.MathUtil.*;

public class SelectedButton extends AbstractComponent {
    private final SelectSetting setting;
    private final String text;
    private final Vector4f round;

    @Setter
    @Accessors(chain = true)
    private float alpha;

    private final Animation alphaAnimation = new DecelerateAnimation()
            .setMs(160).setValue(0.5F);

    public SelectedButton(SelectSetting setting, String text) {
        this.setting = setting;
        this.text = text;
        this.round = getRound(setting.getList(), text);

        alphaAnimation.setDirection(Direction.BACKWARDS);
    }

    
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrices = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());

        alphaAnimation.setDirection(setting.getSelected().contains(text) ? Direction.FORWARDS : Direction.BACKWARDS);

        float opacity = alphaAnimation.getOutput().floatValue();
        boolean hovered = isHovered(mouseX, mouseY, x, y, width, height);
        int selectedOpacity = ColorUtil.multAlpha(Hud.getInstance().colorSetting.getColor(), opacity * alpha * 0.62F);

        if (hovered) {
            rectangle.render(ShapeProperties.create(matrices, x + 2, y + 2, width - 4, height - 4)
                    .round(4)
                    .color(ColorUtil.multAlpha(0xFFFFFFFF, alpha * 0.055F))
                    .build());
        }

        if (!alphaAnimation.isFinished(Direction.BACKWARDS)) {
            rectangle.render(ShapeProperties.create(matrices, x + 2, y + 2, width - 4, height - 4)
                    .round(4)
                    .color(selectedOpacity)
                    .build());
        }
        String shown = ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent.optionName(setting != null ? setting.getName() : null, text);
        Fonts.getMenuSize(10, INTER_SEMI).drawString(matrices, StringUtil.ellipsize(shown, width - 14, 10), x + 8, y + 7.5F, ColorUtil.multAlpha(0xFFE2E7F2, alpha));
    }

    
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isHovered(mouseX, mouseY, x, y, width, height) && button == 0) {
            setting.setSelected(text);
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    
    public static Vector4f getRound(List<String> list, String text) {
        if (list.size() == 1) return new Vector4f(4);
        if (list.getLast().contains(text)) return new Vector4f(0, 4, 0, 4);
        if (list.getFirst().contains(text)) return new Vector4f(4, 0, 4, 0);
        return new Vector4f(0);
    }
}


