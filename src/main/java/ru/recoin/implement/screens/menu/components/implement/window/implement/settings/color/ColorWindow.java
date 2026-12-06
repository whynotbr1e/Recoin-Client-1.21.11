package ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color;

import net.minecraft.client.gui.DrawContext;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.implement.screens.menu.components.AbstractComponent;
import ru.recoin.implement.screens.menu.components.implement.window.AbstractWindow;
import ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color.component.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ColorWindow extends AbstractWindow {
    private final List<AbstractComponent> components = new ArrayList<>();
    private final ColorSetting setting;

    private final HueComponent hueComponent;
    private final SaturationComponent saturationComponent;
    private final AlphaComponent alphaComponent;
    private final ColorEditorComponent colorEditorComponent;
    private final ColorPresetComponent colorPresetComponent;

    public ColorWindow(ColorSetting setting) {
        this.setting = setting;
        this.width = 150.0F;
        components.addAll(
                Arrays.asList(
                        hueComponent = new HueComponent(setting),
                        saturationComponent = new SaturationComponent(setting),
                        alphaComponent = new AlphaComponent(setting),
                        colorEditorComponent = new ColorEditorComponent(setting),
                        colorPresetComponent = new ColorPresetComponent(setting)
                )
        );
    }
    
    @Override
    public void drawWindow(DrawContext context, int mouseX, int mouseY, float delta) {
        net.minecraft.client.util.math.MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        boolean wasHud = ru.recoin.common.util.render.Render2DUtil.isHudDecorationActive();
        boolean wasGui = ru.recoin.common.util.render.Render2DUtil.isGuiDecorationActive();
        ru.recoin.common.util.render.Render2DUtil.setHudDecorationActive(true);
        ru.recoin.common.util.render.Render2DUtil.setGuiDecorationActive(true);
        try {
            blur.setLiveMode(true);
            blur.render(ShapeProperties.create(matrix, x, y, width, height)
                    .round(8.0F).softness(5.0F).thickness(0.0F).quality(50).outlineColor(0x00000000).color(0xF0000000).build());
        } finally {
            blur.setLiveMode(false);
            ru.recoin.common.util.render.Render2DUtil.setHudDecorationActive(wasHud);
            ru.recoin.common.util.render.Render2DUtil.setGuiDecorationActive(wasGui);
        }
        rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(8.0F)
                .quality(16)
                .color(0x86010208)
                .build());

        ru.recoin.api.system.font.Fonts.getMenuSize(18, ru.recoin.api.system.font.Fonts.Type.COMBINED_ICONS)
                .drawString(matrix, "\uE057", x + 7.0F, y + 4.5F, 0xFF8F97AB);
        ru.recoin.api.system.font.Fonts.getMenuSize(11, ru.recoin.api.system.font.Fonts.Type.INTER_SEMI)
                .drawString(matrix, ru.recoin.implement.screens.menu.MenuDescriptionLocalizer.isRussian() ? "Палитра" : "Palette",
                        x + 20.0F, y + 6.0F, 0xFFE1E4EB);

        alphaComponent.position(x, y);
        hueComponent.position(x, y);
        saturationComponent.position(x, y);
        colorEditorComponent.position(x, y);

        height = ((ColorPresetComponent) colorPresetComponent.position(x, y))
                .getWindowHeight() + 10;

        components.forEach(component -> component.render(context, mouseX, mouseY, delta));
    }
    
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        draggable(MathUtil.isHovered(mouseX, mouseY, x, y, width, 17));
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

