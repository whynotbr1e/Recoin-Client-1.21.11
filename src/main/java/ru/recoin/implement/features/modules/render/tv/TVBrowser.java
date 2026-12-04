package ru.recoin.implement.features.modules.render.tv;

import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.dimaskama.mcef.api.MCEFApi;
import net.dimaskama.mcef.api.MCEFBrowser;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.cursor.Cursor;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;

import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public final class TVBrowser {
    private final MCEFBrowser browser;
    private int width, height;

    private TVBrowser(String url, int width, int height) {
        browser = MCEFApi.getInstance().createBrowser(url, false);
        resize(width, height);
    }

    public static void initialize() {
        MCEFApi.initialize();
    }

    public static boolean isReady() {
        CompletableFuture<MCEFApi> future = MCEFApi.initialize().getFuture();
        return future.isDone() && !future.isCompletedExceptionally();
    }

    public static boolean isFailed() {
        return MCEFApi.initialize().getFuture().isCompletedExceptionally();
    }

    public static String status() {
        MCEFApi.Initialization initialization = MCEFApi.initialize();
        float percentage = initialization.getPercentage();
        String progress = percentage >= 0.0F ? String.format(Locale.ROOT, " %.0f%%", percentage) : "";
        return switch (initialization.getStage()) {
            case NOT_STARTED -> "Поиск Chromium...";
            case DOWNLOADING -> "Скачивание Chromium (~160 МБ)" + progress;
            case EXTRACTING -> "Распаковка Chromium" + progress;
            case INSTALL -> "Установка Chromium" + progress;
            case INITIALIZING -> "Запуск Chromium...";
            case DONE -> isFailed() ? "Не удалось запустить Chromium" : "Chromium готов";
        };
    }

    public static TVBrowser create(String url, int width, int height) {
        return new TVBrowser(url, width, height);
    }

    public void resize(int width, int height) {
        if (this.width == width && this.height == height) return;
        this.width = width;
        this.height = height;
        browser.resize(width, height);
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public GpuTexture texture() {
        return browser.getTexture();
    }

    public GpuTextureView textureView() {
        return browser.getTextureView();
    }

    public Cursor cursor() {
        return browser.getCursorType();
    }

    public String url() {
        String url = browser.getCefBrowser().getURL();
        return url == null ? "" : url;
    }

    public void load(String url) {
        browser.getCefBrowser().loadURL(url);
    }

    public void back() {
        if (browser.getCefBrowser().canGoBack()) browser.getCefBrowser().goBack();
    }

    public void forward() {
        if (browser.getCefBrowser().canGoForward()) browser.getCefBrowser().goForward();
    }

    public void reload() {
        browser.getCefBrowser().reload();
    }

    public void focus(boolean focused) {
        browser.setFocus(focused);
    }

    public void volume(float volume) {
        String value = String.format(Locale.ROOT, "%.3f", Math.max(0.0F, Math.min(1.0F, volume)));
        browser.getCefBrowser().executeJavaScript("document.querySelectorAll('video,audio').forEach(function(m){m.volume=" + value + ";});", "", 0);
    }

    public void mouseMove(int x, int y) {
        browser.onMouseMoved(x, y);
    }

    public void mouseDown(int x, int y, int button, int modifiers, boolean doubled) {
        browser.onMouseClicked(new Click(x, y, new MouseInput(button, modifiers)), doubled);
    }

    public void mouseUp(int x, int y, int button, int modifiers) {
        browser.onMouseReleased(new Click(x, y, new MouseInput(button, modifiers)));
    }

    public void click(int x, int y, int button) {
        mouseMove(x, y);
        mouseDown(x, y, button, 0, false);
        mouseUp(x, y, button, 0);
    }

    public void scroll(int x, int y, double amount) {
        browser.onMouseScrolled(x, y, amount);
    }

    public void keyDown(KeyInput input) {
        if (!TVKeyEvents.send(browser.getCefBrowser(), input, true)) browser.onKeyPressed(input);
        int control = switch (input.key()) {
            case GLFW.GLFW_KEY_BACKSPACE -> '\b';
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> '\r';
            case GLFW.GLFW_KEY_TAB -> '\t';
            case GLFW.GLFW_KEY_DELETE -> 127;
            default -> -1;
        };
        if (control >= 0) browser.onCharTyped(new CharInput(control, input.modifiers()));
    }

    public void keyUp(KeyInput input) {
        if (!TVKeyEvents.send(browser.getCefBrowser(), input, false)) browser.onKeyReleased(input);
    }

    public void type(CharInput input) {
        browser.onCharTyped(input);
    }

    public void close() {
        browser.close();
    }
}
