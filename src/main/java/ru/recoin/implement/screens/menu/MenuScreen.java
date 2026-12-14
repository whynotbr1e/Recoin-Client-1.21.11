package ru.recoin.implement.screens.menu;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import ru.recoin.api.feature.module.ModuleCategory;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.sound.SoundManager;
import ru.recoin.common.util.render.MatrixStackCompat;
import net.minecraft.util.math.MathHelper;
import ru.recoin.common.QuickImports;
import org.lwjgl.glfw.GLFW;
import ru.recoin.common.util.render.GuiLayer;
import ru.recoin.common.util.render.ItemGuiAlpha;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.screens.menu.components.AbstractComponent;
import ru.recoin.implement.screens.menu.components.implement.other.*;
import ru.recoin.implement.screens.menu.components.implement.settings.TextComponent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Setter
@Getter
public class MenuScreen extends Screen implements QuickImports {
    private static final int BASE_WIDTH = 774;
    private static final int BASE_HEIGHT = 528;
    private static final float DESIGN_VIEWPORT_WIDTH = 1920.0F;
    private static final float DESIGN_VIEWPORT_HEIGHT = 1080.0F;
    private static final long OPEN_ANIMATION_MS = MenuStyle.OPEN_ANIMATION_MS;
    private static final long CLOSE_ANIMATION_MS = MenuStyle.CLOSE_ANIMATION_MS;
    private static final long CLOSE_3D_ANIMATION_MS = 650L;
    private static final long CLOSE_WORLD_ANIMATION_MS = 0L;
    public static MenuScreen INSTANCE = new MenuScreen();
    private final List<AbstractComponent> components = new ArrayList<>();
    private final SearchComponent searchComponent = new SearchComponent();
    private final DropdownMenuComponent dropdownMenuComponent = new DropdownMenuComponent(searchComponent);
    private final MenuPlayerPreview playerPreview = new MenuPlayerPreview();
    private final MenuCloseEffect closeEffect = new MenuCloseEffect();
    private float smoothConfiguredScale = -1.0F;
    private float viewportScale = 1.0F;
    private float renderedScale = 1.0F;
    private long pressedAt;
    private float pressX;
    private float pressY;
    private float smoothPickerOffset;
    private long openAnimStart;
    private long closeAnimStart;
    private boolean closing;
    private boolean closing3D;
    private boolean closingWorld;
    private boolean worldHandedOff;
    private float closeStartAlpha = 1.0F;
    public void closeSearchOrGui() {
        if (ScriptsPanel.typing) return;
        if (SearchComponent.typing) {
            searchComponent.reset();
        } else {
            startCloseAnimation();
        }
    }

    public void startCloseAnimation() {
        if (closing) {
            return;
        }
        closeStartAlpha = getGuiAlpha();
        Hud hud = Hud.getInstance();
        closingWorld = hud != null && hud.interfaceWorldSetting.isValue() && mc.world != null && mc.player != null;
        worldHandedOff = false;
        closing3D = !closingWorld && hud != null && hud.interface3DSetting.isValue();
        closing = true;
        closeAnimStart = System.currentTimeMillis();
    }

    public ModuleCategory category = ModuleCategory.COMBAT;
    public int x, y, width, height;

    public void initialize() {
        components.clear();
        openAnimStart = System.currentTimeMillis();
        closing = false;
        closing3D = false;
        closingWorld = false;
        worldHandedOff = false;
        closeEffect.close();
        playerPreview.reset();
        GuiLayer.invalidate();
        dropdownMenuComponent.rebuildIfNeeded();
        components.addAll(Arrays.asList(dropdownMenuComponent, searchComponent));
    }

    public MenuScreen() {
        super(Text.of("MenuScreen"));
        initialize();
    }

    public void setCategory(ModuleCategory category) {
        if (this.category != category) {
            searchComponent.reset();
        }
        this.category = category;
    }

    @Override
    public void tick() {
        finishCloseAnimation();
        components.forEach(AbstractComponent::tick);
        super.tick();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        float guiAlpha = getGuiAlpha();
        Render2DUtil.setRenderAlpha(1.0F);
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        Render2DUtil.setGuiDecorationActive(true);
        blur.setShadowEnabled(false);
        try {
            Render2DUtil.onRender(context);
            FontRenderer.flushQueuedText(context);
            context.drawDeferredElements();
            ru.recoin.common.util.render.GuiRenderFlusher.flush();
            if (closing && closing3D && closeEffect.isCaptured()) {
                closeEffect.draw(getCloseProgress());
                return;
            }
            if (closing && closingWorld && worldHandedOff) {
                return;
            }
            boolean allowCache = !(closing && (closing3D || closingWorld));
            GuiLayer.Mode layerMode = GuiLayer.beginFrame(mc, allowCache);
            if (layerMode == GuiLayer.Mode.REUSE) {
                GuiLayer.composite(mc);
                return;
            }
            boolean layered = layerMode == GuiLayer.Mode.REFRESH;
            if (layered) {
                GuiLayer.beginDraw(mc);
            }
            try {
                width = BASE_WIDTH;
                height = BASE_HEIGHT;
                y = window.getScaledHeight() / 2 - height / 2;
                var gameWindow = mc.getWindow();
                viewportScale = Math.min(gameWindow.getFramebufferWidth() / DESIGN_VIEWPORT_WIDTH,
                        gameWindow.getFramebufferHeight() / DESIGN_VIEWPORT_HEIGHT) / (float) gameWindow.getScaleFactor();

                if (smoothConfiguredScale < 0.0F) smoothConfiguredScale = dropdownMenuComponent.getAppliedGuiScale();
                smoothConfiguredScale += (dropdownMenuComponent.getAppliedGuiScale() - smoothConfiguredScale)
                        * Math.min(1.0F, Math.max(0.08F, delta * 0.18F));
                float configuredScale = smoothConfiguredScale * viewportScale * getScaleAnimation();
                renderedScale = configuredScale;
                float previewOffset = playerPreview.update(closing ? null : dropdownMenuComponent.getPlayerPreviewModule());
                x = Math.round((window.getScaledWidth() - width) * 0.5F - previewOffset * configuredScale);
                float centerX = x + width / 2.0F;
                float centerY = y + height / 2.0F;
                dropdownMenuComponent.position(x, y).size(width, height);
                searchComponent.position(x + MenuStyle.SIDEBAR_INSET, y + 47.0F);
                if (!layered) {
                    blur.beginFrame();
                }
                int guiMouseX = (int) Math.round(transformMouseX(mouseX));
                int guiMouseY = (int) Math.round(transformMouseY(mouseY));
                context.getMatrices().pushMatrix();
                context.getMatrices().translate(centerX, centerY);
                context.getMatrices().scale(configuredScale, configuredScale);
                context.getMatrices().translate(-centerX, -centerY);
                try {
                    FontRenderer.setMenuTextBatchActive(true);
                    Render2DUtil.setRenderAlpha(guiAlpha);
                    ItemGuiAlpha.render(guiAlpha, () -> {
                        components.forEach(component -> component.render(context, guiMouseX, guiMouseY, delta));
                        boolean overlayVisible = dropdownMenuComponent.hasProfileSettingsOverlay();
                        boolean windowsVisible = !windowManager.getWindows().isEmpty();
                        boolean pressVisible = pressedAt != 0L && (System.nanoTime() - pressedAt) < 180_000_000L;
                        if (overlayVisible || windowsVisible || pressVisible) {
                            Render2DUtil.onRender(context);
                            context.drawDeferredElements();
                            FontRenderer.flushQueuedText(context);
                            ru.recoin.common.util.render.GuiRenderFlusher.flush();
                        }

                        if (overlayVisible && dropdownMenuComponent.renderProfileSettingsOverlay(context, guiMouseX, guiMouseY)) {
                            if (windowsVisible || pressVisible) {
                                Render2DUtil.onRender(context);
                                context.drawDeferredElements();
                                FontRenderer.flushQueuedText(context);
                                ru.recoin.common.util.render.GuiRenderFlusher.flush();
                            }
                        }

                        if (windowsVisible) {
                            windowManager.render(context, guiMouseX, guiMouseY, delta);
                        }
                        if (pressVisible) {
                            drawPress(context);
                        }
                        Render2DUtil.onRender(context);
                        context.drawDeferredElements();
                        FontRenderer.flushQueuedText(context);
                        ru.recoin.common.util.render.GuiRenderFlusher.flush();
                        Render2DUtil.setRenderAlpha(1.0F);
                    });
                } finally {
                    FontRenderer.setMenuTextBatchActive(false);
                    context.getMatrices().popMatrix();
                }
                playerPreview.render(context, centerX + width * configuredScale * 0.5F, centerY,
                        configuredScale, guiAlpha, mouseX, mouseY);
                super.render(context, mouseX, mouseY, delta);
                if (layered) {
                    Render2DUtil.onRender(context);
                    context.drawDeferredElements();
                    FontRenderer.flushQueuedText(context);
                    ru.recoin.common.util.render.GuiRenderFlusher.flush();
                }
                if (closing && closing3D) {
                    Render2DUtil.onRender(context);
                    context.drawDeferredElements();
                    FontRenderer.flushQueuedText(context);
                    ru.recoin.common.util.render.GuiRenderFlusher.flush();
                    float snapshotScale = configuredScale;
                    closeEffect.capture(centerX - width * snapshotScale * 0.5F,
                            centerY - height * snapshotScale * 0.5F,
                            width * snapshotScale, height * snapshotScale, MenuStyle.FRAME_RADIUS * snapshotScale);
                }
                if (closing && closingWorld && !worldHandedOff) {
                    Render2DUtil.onRender(context);
                    context.drawDeferredElements();
                    FontRenderer.flushQueuedText(context);
                    ru.recoin.common.util.render.GuiRenderFlusher.flush();
                    MenuWorldPanel.spawn(centerX - width * configuredScale * 0.5F,
                            centerY - height * configuredScale * 0.5F,
                            width * configuredScale, height * configuredScale, MenuStyle.FRAME_RADIUS * configuredScale);
                    worldHandedOff = true;
                    TextComponent.typing = false;
                    super.close();
                }
            } finally {
                if (layered) {
                    GuiLayer.endDraw();
                }
            }
            if (layered) {
                GuiLayer.composite(mc);
            }
        } finally {
            blur.setLiveMode(false);
            blur.setShadowEnabled(true);
            Render2DUtil.setActiveContext(null);
            Render2DUtil.setGuiDecorationActive(false);
            Render2DUtil.setQueuedShapeActive(false);
            Render2DUtil.setRenderAlpha(1.0F);
        }
    }

    public void openGui() {
        closing = false;
        closing3D = false;
        closingWorld = false;
        worldHandedOff = false;
        closeEffect.close();
        playerPreview.reset();
        openAnimStart = System.currentTimeMillis();
        GuiLayer.invalidate();
        dropdownMenuComponent.rebuildIfNeeded();
        pressedAt = 0;
        mc.setScreen(this);
    }

    public float getScaleAnimation() {
        return MathHelper.lerp(getGuiAlpha(), 0.965F, 1.0F);
    }

    public float getGuiAlpha() {
        if (closing && (closing3D || closingWorld)) return closeStartAlpha;
        float t = closing ? getCloseProgress()
                : MathHelper.clamp((System.currentTimeMillis() - openAnimStart) / (float) OPEN_ANIMATION_MS, 0.0F, 1.0F);
        float eased = t * t * (3.0F - 2.0F * t);
        return closing ? closeStartAlpha * (1.0F - eased) : eased;
    }

    public float getRenderScale() {
        return getScaleAnimation();
    }

    private double transformMouseX(double mouseX) {
        return transformMouse(mouseX, x + width / 2.0);
    }

    private double transformMouseY(double mouseY) {
        return transformMouse(mouseY, y + height / 2.0);
    }

    private double transformMouse(double coordinate, double center) {
        float scale = Math.max(getMouseTransformScale(), 0.001F);
        return center + (coordinate - center) / scale;
    }

    private float getMouseTransformScale() {
        return renderedScale;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        if (closing) return true;
        GuiLayer.invalidate();
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.buttonInfo().button();

        double guiMouseX = transformMouseX(mouseX);
        double guiMouseY = transformMouseY(mouseY);

        if (dropdownMenuComponent.captureBindingMouse(button)) return press(guiMouseX, guiMouseY);

        if (windowManager.mouseClicked(guiMouseX, guiMouseY, button)) {
            return press(guiMouseX, guiMouseY);
        }
        boolean handled = dropdownMenuComponent.mouseClicked(guiMouseX, guiMouseY, button);
        if (handled) {
            searchComponent.blur();
            return press(guiMouseX, guiMouseY);
        }
        if (searchComponent.mouseClicked(guiMouseX, guiMouseY, button)) return press(guiMouseX, guiMouseY);

        return super.mouseClicked(click, doubleClick);
    }

    private boolean press(double x, double y) {
        pressX = (float) x;
        pressY = (float) y;
        pressedAt = System.nanoTime();
        return true;
    }

    private void drawPress(DrawContext context) {
        float t = (System.nanoTime() - pressedAt) / 180_000_000F;
        if (pressedAt == 0 || t >= 1) return;
        float radius = MathHelper.lerp(t * (2 - t), 2, 9);
        MenuStyle.outline(MatrixStackCompat.from(context.getMatrices()), pressX - radius, pressY - radius,
                2 * radius, 2 * radius, radius, 1, ColorUtil.multAlpha(MenuStyle.accent(), 0.45F * (1 - t)));
    }

    @Override
    public boolean mouseReleased(Click click) {
        GuiLayer.invalidate();
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.buttonInfo().button();

        double guiMouseX = transformMouseX(mouseX);
        double guiMouseY = transformMouseY(mouseY);

        components.forEach(component -> component.mouseReleased(guiMouseX, guiMouseY, button));
        windowManager.mouseReleased(guiMouseX, guiMouseY, button);

        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (closing) return true;
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.buttonInfo().button();

        double guiMouseX = transformMouseX(mouseX);
        double guiMouseY = transformMouseY(mouseY);

        double guiDeltaX = deltaX / Math.max(getMouseTransformScale(), 0.001F);
        double guiDeltaY = deltaY / Math.max(getMouseTransformScale(), 0.001F);

        if (dropdownMenuComponent.mouseDragged(guiMouseX, guiMouseY, button, guiDeltaX, guiDeltaY)) return true;

        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (closing) return true;
        GuiLayer.invalidate();
        double guiMouseX = transformMouseX(mouseX);
        double guiMouseY = transformMouseY(mouseY);

        boolean handled = windowManager.mouseScrolled(guiMouseX, guiMouseY, verticalAmount);
        if (!handled) {
            for (AbstractComponent component : components) {
                if (component.mouseScrolled(guiMouseX, guiMouseY, verticalAmount)) {
                    handled = true;
                    break;
                }
            }
        }
        return handled || super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (closing) return true;
        GuiLayer.invalidate();
        int keyCode = input.key();
        int scanCode = input.scancode();
        int modifiers = input.modifiers();

        if (dropdownMenuComponent.captureBindingKey(keyCode)) return true;

        if (keyCode == GLFW.GLFW_KEY_ESCAPE && ScriptsPanel.typing) {
            ScriptsPanel.blurAll();
            return keyFeedback(keyCode);
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && SearchComponent.typing) {
            closeSearchOrGui();
            return keyFeedback(keyCode);
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT && !ScriptsPanel.typing) return true;
        if (SearchComponent.typing || (!ScriptsPanel.typing && keyCode == GLFW.GLFW_KEY_F && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0)) {
            return searchComponent.keyPressed(keyCode, scanCode, modifiers) && keyFeedback(keyCode);
        }

        if (windowManager.keyPressed(keyCode, scanCode, modifiers)) {
            return keyFeedback(keyCode);
        }

        for (AbstractComponent component : components) {
            if (component.keyPressed(keyCode, scanCode, modifiers)) {
                return keyFeedback(keyCode);
            }
        }

        return super.keyPressed(input);
    }

    private boolean keyFeedback(int key) {
        if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) {
            SoundManager.playSearchTyping();
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (closing) return true;
        String value = input.asString();

        if (!value.isEmpty()) {
            char chr = value.charAt(0);
            int modifiers = input.modifiers();

            boolean handled = windowManager.charTyped(chr, modifiers);
            if (!handled) {
                handled = SearchComponent.typing ? searchComponent.charTyped(chr, modifiers)
                        : dropdownMenuComponent.charTyped(chr, modifiers);
            }
            if (handled) {
                SoundManager.playSearchTyping();
                return true;
            }
        }

        return super.charTyped(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        startCloseAnimation();
    }

    private void finishCloseAnimation() {
        if (closing && getCloseProgress() >= 1.0F) {
            if (closingWorld && !worldHandedOff
                    && System.currentTimeMillis() - closeAnimStart < CLOSE_WORLD_ANIMATION_MS + 500L) {
                return;
            }
            TextComponent.typing = false;
            super.close();
        }
    }

    private float getCloseProgress() {
        if (closingWorld) return 1.0F;
        long duration = closing3D ? CLOSE_3D_ANIMATION_MS : CLOSE_ANIMATION_MS;
        return MathHelper.clamp((System.currentTimeMillis() - closeAnimStart) / (float) duration, 0.0F, 1.0F);
    }

    @Override
    public void removed() {
        playerPreview.reset();
        dropdownMenuComponent.cancelBinding();
        searchComponent.blur();
        closeEffect.close();
        TextComponent.typing = false;
        ScriptsPanel.blurAll();
        super.removed();
    }
}
