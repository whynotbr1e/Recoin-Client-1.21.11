package ru.recoin.implement.screens.menu.components.implement.module;

import lombok.Getter;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.ColorHelper;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.setting.SettingComponentAdder;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.common.util.render.ScissorManager;
import ru.recoin.core.Main;
import ru.recoin.implement.screens.menu.components.AbstractComponent;
import ru.recoin.implement.screens.menu.components.implement.other.CheckComponent;
import ru.recoin.implement.screens.menu.components.implement.settings.AbstractSettingComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import static ru.recoin.api.system.font.Fonts.Type.INTER_SEMI;

@Getter
public class ModuleComponent extends AbstractComponent {
    private static final float BIND_PILL_Y_OFFSET = 5F;
    private static final float BIND_TEXT_Y_OFFSET = 4.2F;

    private final List<AbstractSettingComponent> components = new ArrayList<>();

    private final CheckComponent checkComponent = new CheckComponent();

    private final Module module;
    private boolean binding;

    private void initialize() {
        new SettingComponentAdder().addSettingComponent(
                module.settings(),
                components
        );
    }

    public ModuleComponent(Module module) {
        this.module = module;
        initialize();
    }

    
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        height = getComponentHeight();

        rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(9)
                .softness(1)
                .thickness(1.25F)
                .outlineColor(0xFF232731)
                .color(0xFF14181F)
                .build());

        rectangle.render(ShapeProperties.create(matrix, x + 1, y + 1, width - 2, 20)
                .round(9, 0, 9, 0)
                .color(0xFF101319)
                .build());

        Fonts.getMenuSize(11, INTER_SEMI).drawString(matrix, module.getVisibleName(), x + 10, y + 11, 0xFFE7E9F3);
        Fonts.getMenuSize(11, INTER_SEMI).drawString(matrix, "Status", x + 10, y + 25, 0xFFDADDEA);
        Fonts.getMenuSize(9).drawString(matrix, module.isState() ? "Enabled" : "Disabled", x + 10, y + 35, module.isState() ? 0xFF9A8EFF : 0xFF7C8192);

        ((CheckComponent) checkComponent.position(x + width - 24, y + 22))
                .setRunnable(module::switchState)
                .setState(module.isState())
                .render(context, mouseX, mouseY, delta);

        drawBind(matrix);

        ScissorManager scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), x + 1, y + 1, width - 2, height - 2);

        float offset = y + 43;
        for (int i = components.size() - 1; i >= 0; i--) {
            AbstractSettingComponent component = components.get(i);
            Supplier<Boolean> visible = component.getSetting().getVisible();

            if (visible != null && !visible.get()) {
                continue;
            }

            component.x = x;
            component.y = offset + (getComponentHeight() - 46 - component.height);
            component.width = width;

            component.render(context, mouseX, mouseY, delta);

            offset -= component.height;
        }
        scissor.pop();
    }

    public void renderOverlays(DrawContext context, int mouseX, int mouseY, float delta) {
        for (int i = components.size() - 1; i >= 0; i--) {
            AbstractSettingComponent component = components.get(i);
            Supplier<Boolean> visible = component.getSetting().getVisible();

            if (visible != null && !visible.get()) {
                continue;
            }

            component.renderOverlay(context, mouseX, mouseY, delta);
        }
    }
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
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
        } else {
            String bindName = StringUtil.getBindName(module.getKey());
            String name = binding ? "(" + bindName + ") ..." : bindName;
            float stringWidth = Fonts.getMenuSize(11, INTER_SEMI).getStringWidth(name);
            float pillX = x + width - stringWidth - 14;
            if (MathUtil.isHovered(mouseX, mouseY, pillX, y + BIND_PILL_Y_OFFSET, stringWidth + 8, 10) && button == 0) {
                binding = !binding;
            } else if (binding) {
                module.setKey(button);
                binding = false;
            }
        }

        checkComponent.mouseClicked(mouseX, mouseY, button);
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
        return MathUtil.isHovered(mouseX, mouseY, x, y, width, height);
    }

    
    @Override
    public void tick() {
        for (AbstractSettingComponent component : components) {
            component.tick();
        }
        super.tick();
    }

    
    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        for (AbstractSettingComponent component : components) {
            component.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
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
        for (AbstractSettingComponent component : components) {
            component.mouseScrolled(mouseX, mouseY, amount);
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (binding) {
            binding = false;
            if (keyCode != GLFW.GLFW_KEY_ESCAPE && keyCode != GLFW.GLFW_KEY_UNKNOWN) {
                module.setKey(keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE ? -1 : keyCode);
            }
            return true;
        }
        for (AbstractSettingComponent component : components) {
            if (component.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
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
        float offsetY = 0;
        for (AbstractSettingComponent component : components) {
            Supplier<Boolean> visible = component.getSetting().getVisible();

            if (visible != null && !visible.get()) {
                continue;
            }

            offsetY += component.height;
        }
        return (int) (offsetY + 46);
    }

    
    private void drawBind(MatrixStack matrix) {
        String bindName = StringUtil.getBindName(module.getKey());
        String name = binding ? "(" + bindName + ") ..." : bindName;
        float stringWidth = Fonts.getMenuSize(11, INTER_SEMI).getStringWidth(name);

        float pillX = x + width - stringWidth - 14;
        float pillY = y + BIND_PILL_Y_OFFSET;
        float pillWidth = stringWidth + 8;
        float pillHeight = 10;

        rectangle.render(ShapeProperties.create(matrix, pillX, pillY, pillWidth, pillHeight)
                .round(4)
                .thickness(1)
                .outlineColor(0xFF2A2F3A)
                .color(0xFF1A1E27)
                .build());

        int bindingColor = ColorHelper.getArgb(255, 130, 136, 152);
        Fonts.getMenuSize(10, INTER_SEMI).drawString(matrix, name, pillX + 4, pillY + BIND_TEXT_Y_OFFSET, bindingColor);
    }

    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ModuleComponent that = (ModuleComponent) o;
        return module.equals(that.module);
    }

    
    @Override
    public int hashCode() {
        return Objects.hash(module);
    }
}


