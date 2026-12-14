package ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color;

import net.minecraft.client.gui.DrawContext;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.implement.screens.menu.MenuKit;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.implement.screens.menu.components.AbstractComponent;
import ru.recoin.implement.screens.menu.components.implement.window.AbstractWindow;
import ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color.component.*;

import java.util.List;

public class ColorWindow extends AbstractWindow {
    private final List<AbstractComponent> components;
    private final ColorSetting setting;

    public ColorWindow(ColorSetting setting) {
        this.setting = setting;
        width = 184;
        ColorPresetComponent presets = new ColorPresetComponent(setting);
        components = List.of(new HueComponent(setting), new SaturationComponent(setting),
                new AlphaComponent(setting), new ColorEditorComponent(setting), presets);
        height = presets.getWindowHeight();
    }

    public ColorWindow placeNear(float left, float right, float top) {
        float maxX = mc.getWindow().getScaledWidth() - width - 6;
        float maxY = mc.getWindow().getScaledHeight() - height - 6;
        float preferredX = right + 6 <= maxX ? right + 6 : left - width - 6;
        position(Math.max(6, Math.min(preferredX, maxX)), Math.max(6, Math.min(top, maxY)));
        return this;
    }

    @Override
    public void drawWindow(DrawContext context, int mouseX, int mouseY, float delta) {
        var matrix = MatrixStackCompat.from(context.getMatrices());
        MenuStyle.frame(matrix, x, y, width, height, 12);
        MenuStyle.outline(matrix, x, y, width, height, 12, 0.6F, MenuStyle.border());
        MenuKit.icon(matrix, "\uE057", x + 15, y + 13, 11, MenuStyle.accent());
        MenuKit.leftCentered(matrix, MenuStyle.medium(11), MenuKit.tr("Палитра", "Palette"),
                x + 26, y + 13, MenuStyle.TEXT);
        MenuStyle.fill(matrix, x + width - 25, y + 7, 15, 12, 4, setting.getColor());
        MenuStyle.outline(matrix, x + width - 25, y + 7, 15, 12, 4, 0.7F, 0x40FFFFFF);

        for (AbstractComponent component : components) {
            component.position(x, y).size(width - 20, height);
            component.render(context, mouseX, mouseY, delta);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        draggable(MathUtil.isHovered(mouseX, mouseY, x, y, width, 25));
        components.forEach(component -> component.mouseClicked(mouseX, mouseY, button));
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        components.forEach(component -> component.mouseScrolled(mouseX, mouseY, amount));
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        components.forEach(component -> component.mouseReleased(mouseX, mouseY, button));
        return super.mouseReleased(mouseX, mouseY, button);
    }

    public ColorSetting getSetting() {
        return setting;
    }
}
