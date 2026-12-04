package ru.recoin.implement.screens.menu.components.implement.window.implement.settings.group;

import lombok.Getter;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.feature.module.setting.SettingComponentAdder;
import ru.recoin.api.feature.module.setting.implement.GroupSetting;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.ScissorManager;
import ru.recoin.core.Main;
import ru.recoin.implement.screens.menu.components.AbstractComponent;
import ru.recoin.implement.screens.menu.components.implement.settings.AbstractSettingComponent;
import ru.recoin.implement.screens.menu.components.implement.window.AbstractWindow;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@Getter
public class GroupWindow extends AbstractWindow {
    private final List<AbstractSettingComponent> components = new ArrayList<>();
    private final GroupSetting setting;

    public GroupWindow(GroupSetting setting) {
        this.setting = setting;

        new SettingComponentAdder().addSettingComponent(
                setting.getSubSettings(),
                components
        );
    }

    
    @Override
    public void drawWindow(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());

        ScissorManager scissorManager = Main.getInstance()
                .getScissorManager();

        height = MathHelper.clamp(getComponentHeight(), 44, 220);

        rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(6)
                .thickness(1)
                .outlineColor(0xFF2A3446)
                .color(0xFF101722)
                .build());

        Fonts.getMenuSize(12, Fonts.Type.INTER_SEMI).drawString(matrix, ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent.settingName(setting.getName()), x + 10, y + 15, 0xFFEAF0FA);
        rectangle.render(ShapeProperties.create(matrix, x + 8, y + 27, width - 16, 1)
                .color(0x14FFFFFF)
                .build());

        boolean isLimitedHeight = getComponentHeight() > height;
        if (isLimitedHeight) scissorManager.push(matrix.peek().getPositionMatrix(), x, y + 31, width, height - 35);

        float offset = y + 32 + (float) smoothedScroll;
        int totalHeight = 8;
        for (AbstractSettingComponent component : components) {
            Supplier<Boolean> visible = component.getSetting().getVisible();

            if (visible != null && !visible.get()) {
                continue;
            }

            float componentHeight = Math.max(component.height, 30);
            component.x = x + 4;
            component.y = offset;
            component.width = width - 8;
            component.render(context, mouseX, mouseY, delta);

            offset += componentHeight + 2;
            totalHeight += (int) componentHeight + 2;
        }
        if (isLimitedHeight) scissorManager.pop();

        for (int i = components.size() - 1; i >= 0; i--) {
            AbstractSettingComponent component = components.get(i);
            Supplier<Boolean> visible = component.getSetting().getVisible();

            if (visible != null && !visible.get()) {
                continue;
            }

            component.renderOverlay(context, mouseX, mouseY, delta);
        }

        int maxScroll = (int) Math.max(0, totalHeight - (height - 31));
        scroll = MathHelper.clamp(scroll, -maxScroll, 0);
        smoothedScroll = MathHelper.lerp(0.1F, smoothedScroll, scroll);
    }

    
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        draggable(MathUtil.isHovered(mouseX, mouseY, x, y, width, 19) && button == 0);

        boolean isAnyComponentHovered = false;
        for (AbstractSettingComponent component : components) {
            if (component.isHover(mouseX, mouseY)) {
                isAnyComponentHovered = true;
                break;
            }
        }

        if (isAnyComponentHovered) {
            for (AbstractSettingComponent component : components) {
                if (component.isHover(mouseX, mouseY)) {
                    component.mouseClicked(mouseX, mouseY, button);
                }
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        for (AbstractSettingComponent component : components) {
            component.mouseClicked(mouseX, mouseY, button);
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    
    @Override
    public boolean isHover(double mouseX, double mouseY) {
        for (AbstractComponent abstractComponent : components) {
            if (abstractComponent.isHover(mouseX, mouseY)) {
                return true;
            }
        }
        return super.isHover(mouseX, mouseY);
    }

    
    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        for (AbstractSettingComponent component : components) {
            component.mouseReleased(mouseX, mouseY, button);
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        boolean scrolled = getComponentHeight() > height && MathUtil.isHovered(mouseX, mouseY, x, y, width, height);
        if (scrolled) {
            scroll += amount * 20;
        }
        for (AbstractSettingComponent component : components) {
            component.mouseScrolled(mouseX, mouseY, amount);
        }
        return scrolled;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        for (AbstractSettingComponent component : components) {
            component.keyPressed(keyCode, scanCode, modifiers);
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        for (AbstractSettingComponent component : components) {
            component.charTyped(chr, modifiers);
        }
        return super.charTyped(chr, modifiers);
    }
    
    public int getComponentHeight() {
        float offsetY = 38;
        for (AbstractSettingComponent component : components) {
            Supplier<Boolean> visible = component.getSetting().getVisible();

            if (visible != null && !visible.get()) {
                continue;
            }

            offsetY += Math.max(component.height, 30) + 2;
        }
        return (int) (offsetY + 8);
    }
}

