package ru.recoin.implement.screens.menu.components.implement.category;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.ScissorManager;
import ru.recoin.core.Main;
import ru.recoin.implement.screens.menu.MenuScreen;
import ru.recoin.implement.screens.menu.components.AbstractComponent;
import ru.recoin.implement.screens.menu.components.implement.module.ModuleComponent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CategoryComponent extends AbstractComponent {
    private static final float CONTENT_SCISSOR_PADDING = 3F;

    private final List<ModuleComponent> moduleComponents = new ArrayList<>();
    private final List<ModuleComponent> renderedComponents = new ArrayList<>();
    private static final Set<ModuleComponent> globalModuleComponents = new HashSet<>();
    private final ModuleCategory category;

    private final Animation alphaAnimation = new DecelerateAnimation().setMs(300).setValue(1);
    private void initialize() {
        List<Module> modules = Main.getInstance()
                .getModuleRepository()
                .modules();

        for (Module module : modules) {
            ModuleComponent newComponent = new ModuleComponent(module);

            if (globalModuleComponents.add(newComponent)) {
                moduleComponents.add(newComponent);
            }
        }
    }

    public CategoryComponent(ModuleCategory category) {
        this.category = category;
        initialize();
    }


    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MenuScreen menuScreen = MenuScreen.INSTANCE;
        globalModuleComponents.clear();
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        Matrix4f positionMatrix = matrix.peek().getPositionMatrix();
        ScissorManager scissorManager = Main.getInstance().getScissorManager();

        drawCategoryTab(context, matrix);

        int sidePadding = 8;
        int columnGap = 8;
        int columnWidth = (menuScreen.width - sidePadding * 2 - columnGap * 2) / 3;
        int cardGap = 8;
        float offsetX = sidePadding;
        float offsetY = 38;
        float contentX = menuScreen.x + sidePadding;
        float contentY = menuScreen.y + 42;
        float viewportHeight = menuScreen.height - offsetY - 6;
        int[] columnHeights = new int[3];

        renderedComponents.clear();
        scissorManager.push(positionMatrix,
                menuScreen.x + offsetX - CONTENT_SCISSOR_PADDING,
                menuScreen.y + offsetY,
                menuScreen.width - offsetX * 2 + CONTENT_SCISSOR_PADDING * 2,
                viewportHeight);
        for (ModuleComponent component : moduleComponents) {
            if (!shouldRenderComponent(component)) {
                continue;
            }

            int column = getShortestColumn(columnHeights);
            int componentHeight = component.getComponentHeight();

            component.x = contentX + column * (columnWidth + columnGap);
            component.y = (float) (contentY + columnHeights[column] + smoothedScroll);
            component.width = columnWidth;

            if (component.y + componentHeight >= menuScreen.y + offsetY && component.y <= menuScreen.y + menuScreen.height - 4) {
                component.render(context, mouseX, mouseY, delta);
                renderedComponents.add(component);
            }

            columnHeights[column] += componentHeight + cardGap;
        }

        scissorManager.pop();
        for (ModuleComponent component : renderedComponents) {
            component.renderOverlays(context, mouseX, mouseY, delta);
        }

        int maxColumnHeight = 0;
        for (int columnHeight : columnHeights) {
            maxColumnHeight = Math.max(maxColumnHeight, columnHeight);
        }

        int clamped = MathHelper.clamp((int) (maxColumnHeight - viewportHeight), 0, maxColumnHeight);
        scroll = MathHelper.clamp(scroll, -clamped, 0);
        smoothedScroll = MathUtil.interpolateSmooth(2, smoothedScroll, scroll);
    }
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        MenuScreen menuScreen = MenuScreen.INSTANCE;
        if (MathUtil.isHovered(mouseX, mouseY, x, y, width, height) && button == 0) {
            MenuScreen.INSTANCE.setCategory(category);
        }

        boolean isAnyComponentHovered = false;
        for (ModuleComponent moduleComponent : moduleComponents) {
            if (shouldRenderComponent(moduleComponent) && moduleComponent.isHover(mouseX, mouseY)) {
                isAnyComponentHovered = true;
                break;
            }
        }

        if (isAnyComponentHovered) {
            for (ModuleComponent moduleComponent : moduleComponents) {
                if (shouldRenderComponent(moduleComponent) && moduleComponent.isHover(mouseX, mouseY)) {
                    moduleComponent.mouseClicked(mouseX, mouseY, button);
                }
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        float offsetX = 8, offsetY = 38;
        if (MathUtil.isHovered(mouseX, mouseY, menuScreen.x + offsetX, menuScreen.y + offsetY, menuScreen.width - offsetX * 2, menuScreen.height - offsetY - 6)) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }


    @Override
    public boolean isHover(double mouseX, double mouseY) {
        for (ModuleComponent moduleComponent : moduleComponents) {
            if (moduleComponent.isHover(mouseX, mouseY)) {
                return true;
            }
        }
        return super.isHover(mouseX, mouseY);
    }


    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        for (ModuleComponent moduleComponent : moduleComponents) {
            moduleComponent.mouseReleased(mouseX, mouseY, button);
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        MenuScreen menuScreen = MenuScreen.INSTANCE;
        float offsetX = 8, offsetY = 38;
        if (MathUtil.isHovered(mouseX, mouseY, menuScreen.x + offsetX, menuScreen.y + offsetY, menuScreen.width - offsetX * 2, menuScreen.height - offsetY - 6)) {
            scroll += amount * 20;
        }

        for (ModuleComponent moduleComponent : moduleComponents) {
            if (shouldRenderComponent(moduleComponent)) {
                moduleComponent.mouseScrolled(mouseX, mouseY, amount);
            }
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }


    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        for (ModuleComponent moduleComponent : moduleComponents) {
            if (shouldRenderComponent(moduleComponent)) {
                if (moduleComponent.keyPressed(keyCode, scanCode, modifiers)) {
                    return true;
                }
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }


    @Override
    public boolean charTyped(char chr, int modifiers) {
        for (ModuleComponent moduleComponent : moduleComponents) {
            if (shouldRenderComponent(moduleComponent)) {
                moduleComponent.charTyped(chr, modifiers);
            }
        }
        return super.charTyped(chr, modifiers);
    }


    private void drawCategoryTab(DrawContext context, MatrixStack matrix) {
        alphaAnimation.setDirection(MenuScreen.INSTANCE.getCategory().equals(category) ? Direction.FORWARDS : Direction.BACKWARDS);

        float anim = alphaAnimation.getOutput().floatValue();
        boolean selected = MenuScreen.INSTANCE.getCategory().equals(category);
        int accent = ru.recoin.implement.screens.menu.MenuStyle.accent();
        int selectColor = selected ? accent : ColorUtil.multAlpha(accent, 0.55F);
        FontRenderer iconFont = Fonts.getMenuSize(20, Fonts.Type.COMBINED_ICONS);
        String icon = switch (category) {
            case COMBAT -> "\uE007";
            case MOVEMENT -> "\uE044";
            case PLAYER -> "\uE08A";
            case RENDER -> "\uE07A";
            case MISC -> "";
            case SCRIPTS -> "";
        };

        rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(6)
                .thickness(1.1F)
                .outlineColor(selected ? ColorUtil.multAlpha(accent, 0.8F * anim + 0.2F) : 0xFF232632)
                .color(selected ? ColorUtil.multAlpha(accent, 0.18F * anim + 0.04F) : 0xFF171A21)
                .build());

        float iconOffsetX = category == ModuleCategory.COMBAT ? -1.0F : 0.0F;
        iconFont.drawString(matrix, icon,
                x + width / 2F - iconFont.getStringWidth(icon) / 2F + iconOffsetX,
                y + 7.7F, selectColor);
    }


    private int getShortestColumn(int[] columnHeights) {
        int shortest = 0;
        for (int i = 1; i < columnHeights.length; i++) {
            if (columnHeights[i] < columnHeights[shortest]) {
                shortest = i;
            }
        }
        return shortest;
    }

    private boolean shouldRenderComponent(ModuleComponent component) {
        MenuScreen menuScreen = MenuScreen.INSTANCE;
        ModuleCategory moduleCategory = component.getModule().getCategory();
        String text = menuScreen.getSearchComponent().getText().toLowerCase();
        String moduleName = component.getModule().getVisibleName().toLowerCase();
        return (text.equalsIgnoreCase("") ? moduleCategory.equals(menuScreen.getCategory()) : moduleName.contains(text));
    }
}
