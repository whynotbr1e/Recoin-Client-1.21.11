package ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color.component;

import lombok.RequiredArgsConstructor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.implement.screens.menu.MenuKit;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.implement.screens.menu.components.AbstractComponent;

@RequiredArgsConstructor
public class ColorEditorComponent extends AbstractComponent {
    private final ColorSetting setting;


    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());

        float top = y + 119;
        MenuStyle.fill(matrix, x + 10, top, width - 46, 19, 6, 0x10FFFFFF);
        MenuStyle.fill(matrix, x + width - 32, top, 42, 19, 6, 0x10FFFFFF);
        var font = MenuStyle.medium(10);
        MenuKit.leftCentered(matrix, font, "HEX", x + 17, top + 9.5F, MenuStyle.MUTED);
        String hex = String.format("#%06X", setting.getColor() & 0xFFFFFF);
        MenuKit.centered(matrix, font, hex, x + 84, top + 9.5F, MenuStyle.TEXT);
        MenuKit.centered(matrix, font, Math.round(setting.getAlpha() * 100) + "%",
                x + width - 11, top + 9.5F, MenuStyle.TEXT);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (MathUtil.isHovered(mouseX, mouseY, x + width - 32, y + 119, 42, 19)) {
            setting.setAlpha(MathHelper.clamp((float) (setting.getAlpha() - amount * 0.02), 0, 1));
            return true;
        }
        return false;
    }
}
