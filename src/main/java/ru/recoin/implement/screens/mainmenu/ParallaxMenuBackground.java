package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import ru.recoin.common.util.render.MenuDraw;
import ru.recoin.common.util.render.pipeline.MainMenuBackgroundPipeline;

final class ParallaxMenuBackground {
    private static final Identifier FIGMA_BACKGROUND = Identifier.ofVanilla("textures/gui/menu/background.png");
    private static Boolean figmaBackground;
    private final MainMenuBackgroundPipeline pipeline = new MainMenuBackgroundPipeline();
    private float mouseX;
    private float mouseY;
    private float lastMouseX;
    private float lastMouseY;
    private float energy;
    private long lastFrameNanos;
    private boolean initialized;

    void reset() {
        initialized = false;
        energy = 0.0F;
        lastFrameNanos = System.nanoTime();
    }

    void render(DrawContext context, int width, int height, int rawMouseX, int rawMouseY) {
        long now = System.nanoTime();
        float seconds = Math.min(0.05F,
                Math.max(0.0F, (now - lastFrameNanos) / 1_000_000_000.0F));
        lastFrameNanos = now;

        if (!initialized) {
            mouseX = lastMouseX = rawMouseX;
            mouseY = lastMouseY = rawMouseY;
            initialized = true;
        }

        float movement = (float) Math.hypot(rawMouseX - lastMouseX, rawMouseY - lastMouseY);
        float normalizedSpeed = movement / Math.max(1.0F, Math.max(width, height))
                / Math.max(seconds, 1.0F / 240.0F);
        float targetEnergy = Math.min(1.0F, normalizedSpeed * 1.65F);
        float energyResponse = 1.0F - (float) Math.exp(-seconds * (targetEnergy > energy ? 14.0F : 3.8F));
        energy += (targetEnergy - energy) * energyResponse;

        float pointerResponse = 1.0F - (float) Math.exp(-seconds * 6.5F);
        mouseX += (rawMouseX - mouseX) * pointerResponse;
        mouseY += (rawMouseY - mouseY) * pointerResponse;

        lastMouseX = rawMouseX;
        lastMouseY = rawMouseY;

        if (hasFigmaBackground()) {
            renderFigmaBackground(context, width, height);
            return;
        }

        pipeline.draw(context, width, height, mouseX, mouseY, energy);
    }

    static void renderFigmaBackground(DrawContext context, int width, int height) {
        float screenAspect = (float) width / height;
        float imageAspect = 1920.0F / 1080.0F;
        float u0 = 0.0F, v0 = 0.0F, u1 = 1.0F, v1 = 1.0F;
        if (screenAspect > imageAspect) {
            float visible = imageAspect / screenAspect;
            v0 = (1.0F - visible) / 2.0F;
            v1 = v0 + visible;
        } else {
            float visible = screenAspect / imageAspect;
            u0 = (1.0F - visible) / 2.0F;
            u1 = u0 + visible;
        }
        MenuDraw.texture(context, FIGMA_BACKGROUND, 0.0F, 0.0F, width, height, u0, v0, u1, v1, 0xFFFFFFFF);
        context.fill(0, 0, width, height, MenuKit.OVERLAY);
    }

    private static boolean hasFigmaBackground() {
        if (figmaBackground == null) {
            figmaBackground = MinecraftClient.getInstance().getResourceManager().getResource(FIGMA_BACKGROUND).isPresent();
        }
        return figmaBackground;
    }
}
