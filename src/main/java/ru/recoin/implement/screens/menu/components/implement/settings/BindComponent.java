package ru.recoin.implement.screens.menu.components.implement.settings;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.ColorHelper;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;

import static ru.recoin.api.system.font.Fonts.Type.INTER_SEMI;

public class BindComponent extends AbstractSettingComponent {
    private final BindSetting setting;
    private boolean binding;
    private double hoverAnimation;

    public BindComponent(BindSetting setting) {
        super(setting);
        this.setting = setting;
    }

    
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());

        String bindName = StringUtil.getBindName(setting.getKey());
        String name = StringUtil.ellipsize(binding ? "Press..." : bindName, 58, 11);
        float fieldWidth = 92;
        float clearWidth = 18;
        float controlsWidth = fieldWidth + clearWidth;
        String description = StringUtil.ellipsize(MenuDescriptionLocalizer.localize(setting.getDescription()), width - controlsWidth - 44, 10);
        boolean hovered = MathUtil.isHovered(mouseX, mouseY, x, y, width, height);
        hoverAnimation = MathUtil.interpolateSmooth(4.0D, hoverAnimation, hovered ? 1.0D : 0.0D);
        float hover = (float) hoverAnimation;

        height = 34;

        rectangle.render(ShapeProperties.create(matrix, x + width - controlsWidth - 10, y + 9, controlsWidth, 16)
                .round(4)
                .thickness(1)
                .outlineColor(ColorUtil.overCol(0xFF2B3444, 0xFF3A465A, hover))
                .color(ColorUtil.overCol(0xFF151B25, 0xFF182130, hover))
                .build());

        float fieldX = x + width - controlsWidth - 10;
        float clearX = fieldX + fieldWidth;
        rectangle.render(ShapeProperties.create(matrix, clearX, y + 9, 1, 16)
                .color(0xFF232C3B)
                .build());

        int bindingColor = binding ? 0xFF8187FF : ColorHelper.getArgb(255, 135, 136, 148);

        Fonts.getMenuSize(11, INTER_SEMI).drawCenteredString(matrix, name, fieldX + fieldWidth / 2F, y + 16.8F, bindingColor);
        Fonts.getMenuSize(12, INTER_SEMI).drawCenteredString(matrix, "x", clearX + clearWidth / 2F, y + 15.6F, 0xFF9AA3B3);
        Fonts.getMenuSize(11, INTER_SEMI).drawString(matrix, ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent.settingName(setting.getName()), x + 20, y + 11, 0xFFE9EDF4);
        Fonts.getMenuSize(9).drawString(matrix, description, x + 20, y + 21, 0xFF5D6678);
    }
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            float fieldWidth = 92;
            float clearWidth = 18;
            float controlsWidth = fieldWidth + clearWidth;
            float fieldX = x + width - controlsWidth - 10;
            float clearX = fieldX + fieldWidth;
            if (MathUtil.isHovered(mouseX, mouseY, clearX, y + 9, clearWidth, 16)) {
                setting.setKey(-1);
                binding = false;
            } else if (MathUtil.isHovered(mouseX, mouseY, fieldX, y + 9, fieldWidth, 16)) {
                binding = !binding;
            } else {
                binding = false;
            }
        }

        if (binding && button > 1) {
            setting.setKey(button);
            binding = false;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (binding) {
            binding = false;
            if (keyCode != GLFW.GLFW_KEY_ESCAPE && keyCode != GLFW.GLFW_KEY_UNKNOWN) {
                setting.setKey(keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE ? -1 : keyCode);
            }
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
