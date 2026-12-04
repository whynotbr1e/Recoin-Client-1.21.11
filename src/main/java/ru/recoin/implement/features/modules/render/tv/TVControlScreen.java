package ru.recoin.implement.features.modules.render.tv;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class TVControlScreen extends Screen {
    private static final int BAR = 24;
    private final TVScreen screen;
    private TextFieldWidget urlField;
    private String lastUrl = "";
    private int areaX, areaY, areaWidth, areaHeight;

    public TVControlScreen(TVScreen screen) {
        super(Text.literal("ТВ-экран #" + screen.getId()));
        this.screen = screen;
    }

    @Override
    protected void init() {
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), button -> withBrowser(TVBrowser::back)).dimensions(4, 2, 20, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), button -> withBrowser(TVBrowser::forward)).dimensions(26, 2, 20, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("↻"), button -> withBrowser(TVBrowser::reload)).dimensions(48, 2, 20, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Перейти"), button -> submitUrl()).dimensions(width - 64, 2, 60, 20).build());
        urlField = new TextFieldWidget(textRenderer, 72, 2, width - 140, 20, Text.literal("URL"));
        urlField.setMaxLength(4096);
        urlField.setPlaceholder(Text.literal("Адрес или поисковый запрос"));
        lastUrl = currentUrl();
        urlField.setText(lastUrl);
        addDrawableChild(urlField);
        if (screen.getBrowser() != null) screen.getBrowser().focus(true);
    }

    @Override
    public void tick() {
        String url = currentUrl();
        if (!url.equals(lastUrl) && !urlField.isFocused()) {
            lastUrl = url;
            urlField.setText(url);
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        context.fill(0, 0, width, height, 0xF0101012);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
        TVBrowser browser = screen.getBrowser();
        layout(browser);
        context.fill(areaX, areaY, areaX + areaWidth, areaY + areaHeight, 0xFF000000);
        TVTexture texture = screen.getTexture();
        if (browser != null && texture != null && texture.update(browser.texture(), browser.textureView())) {
            context.drawTexture(RenderPipelines.GUI_TEXTURED, screen.getTextureId(), areaX, areaY, 0.0F, 0.0F, areaWidth, areaHeight, areaWidth, areaHeight);
            if (inside(mouseX, mouseY)) context.setCursor(browser.cursor());
        } else {
            String status = TVRepository.isInstalled() ? TVBrowser.status() : "Установите мод MCEF Modern";
            context.drawCenteredTextWithShadow(textRenderer, status, areaX + areaWidth / 2, areaY + areaHeight / 2 - 4, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (inside(click.x(), click.y()) && screen.getBrowser() != null) {
            setFocused(null);
            urlField.setFocused(false);
            screen.getBrowser().focus(true);
            screen.getBrowser().mouseDown(toBrowserX(click.x()), toBrowserY(click.y()), click.buttonInfo().button(), click.buttonInfo().modifiers(), doubled);
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (screen.getBrowser() != null) {
            screen.getBrowser().mouseUp(toBrowserX(click.x()), toBrowserY(click.y()), click.buttonInfo().button(), click.buttonInfo().modifiers());
        }
        return super.mouseReleased(click);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        if (screen.getBrowser() != null && inside(mouseX, mouseY)) {
            screen.getBrowser().mouseMove(toBrowserX(mouseX), toBrowserY(mouseY));
        }
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (screen.getBrowser() != null && !urlField.isFocused()) {
            screen.getBrowser().mouseMove(toBrowserX(click.x()), toBrowserY(click.y()));
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (screen.getBrowser() != null && inside(mouseX, mouseY)) {
            screen.getBrowser().scroll(toBrowserX(mouseX), toBrowserY(mouseY), verticalAmount);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (urlField.isFocused()) {
            if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
                submitUrl();
                return true;
            }
            return super.keyPressed(input);
        }
        if (screen.getBrowser() != null) {
            screen.getBrowser().keyDown(input);
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean keyReleased(KeyInput input) {
        if (!urlField.isFocused() && screen.getBrowser() != null) {
            screen.getBrowser().keyUp(input);
            return true;
        }
        return super.keyReleased(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!urlField.isFocused() && screen.getBrowser() != null) {
            screen.getBrowser().type(input);
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public void removed() {
        if (screen.getBrowser() != null) {
            screen.getBrowser().focus(false);
            String url = screen.getBrowser().url();
            if (!url.isEmpty()) screen.setUrl(url);
        }
        TVRepository.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void submitUrl() {
        String url = TVRepository.normalizeUrl(urlField.getText());
        if (url == null) return;
        screen.setUrl(url);
        lastUrl = url;
        urlField.setText(url);
        urlField.setFocused(false);
        setFocused(null);
        withBrowser(browser -> {
            browser.load(url);
            browser.focus(true);
        });
        TVRepository.save();
    }

    private void withBrowser(java.util.function.Consumer<TVBrowser> action) {
        if (screen.getBrowser() != null) action.accept(screen.getBrowser());
    }

    private String currentUrl() {
        if (screen.getBrowser() != null) {
            String url = screen.getBrowser().url();
            if (!url.isEmpty()) return url;
        }
        return screen.getUrl() == null ? "" : screen.getUrl();
    }

    private void layout(TVBrowser browser) {
        int maxWidth = width - 8;
        int maxHeight = height - BAR - 4;
        double aspect = browser != null ? browser.width() / (double) browser.height() : screen.getWidth() / (double) screen.getHeight();
        areaWidth = maxWidth;
        areaHeight = (int) (maxWidth / aspect);
        if (areaHeight > maxHeight) {
            areaHeight = maxHeight;
            areaWidth = (int) (maxHeight * aspect);
        }
        areaX = (width - areaWidth) / 2;
        areaY = BAR + (maxHeight - areaHeight) / 2;
    }

    private boolean inside(double x, double y) {
        return x >= areaX && y >= areaY && x < areaX + areaWidth && y < areaY + areaHeight;
    }

    private int toBrowserX(double x) {
        TVBrowser browser = screen.getBrowser();
        return browser == null || areaWidth == 0 ? 0 : (int) ((x - areaX) / areaWidth * browser.width());
    }

    private int toBrowserY(double y) {
        TVBrowser browser = screen.getBrowser();
        return browser == null || areaHeight == 0 ? 0 : (int) ((y - areaY) / areaHeight * browser.height());
    }
}
