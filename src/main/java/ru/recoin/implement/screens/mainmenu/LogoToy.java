package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import org.joml.Matrix3x2fStack;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.pipeline.MenuLogoPipeline;
import ru.recoin.implement.features.modules.misc.SelfDestruct;

public final class LogoToy {
    public static final LogoToy INVENTORY = new LogoToy();
    private static final MenuLogoPipeline PIPELINE = new MenuLogoPipeline();
    private static final float SPRING = 170.0F;
    private static final float DAMPING = 11.0F;
    private static final float MAX_PULL = 2.2F;
    private static final float VELOCITY_SMOOTHING = 0.35F;
    private static final float MAX_STRETCH = 0.45F;
    private static final float MAX_TILT = 0.5F;
    private static final float INVENTORY_WIDTH = 36.0F;
    private static final float INVENTORY_HEIGHT = 18.2F;
    private static final float INVENTORY_GAP = 7.0F;

    private float offsetX;
    private float offsetY;
    private float velocityX;
    private float velocityY;
    private double grabX;
    private double grabY;
    private boolean grabbed;
    private long lastFrame;

    public static boolean pressInventory(HandledScreen<?> screen, Click click) {
        if (!(screen instanceof InventoryScreen) || click.buttonInfo().button() != 0 || SelfDestruct.isLocked()) return false;
        if (!screen.getScreenHandler().getCursorStack().isEmpty()) return false;
        return INVENTORY.press(click.x(), click.y(), inventoryX(screen), inventoryY(screen), INVENTORY_WIDTH, INVENTORY_HEIGHT);
    }

    public static void drawInventory(DrawContext context, HandledScreen<?> screen, int mouseX, int mouseY) {
        INVENTORY.draw(context, inventoryX(screen), inventoryY(screen), INVENTORY_WIDTH, INVENTORY_HEIGHT,
                ColorUtil.getClientColor(), mouseX, mouseY);
    }

    private static float inventoryX(HandledScreen<?> screen) {
        return screen.x + (screen.backgroundWidth - INVENTORY_WIDTH) * 0.5F;
    }

    private static float inventoryY(HandledScreen<?> screen) {
        return screen.y - INVENTORY_HEIGHT - INVENTORY_GAP;
    }

    public boolean press(double mouseX, double mouseY, float x, float y, float width, float height) {
        if (!MenuKit.inside(mouseX, mouseY, x + offsetX, y + offsetY, width, height)) return false;
        grabbed = true;
        grabX = mouseX - offsetX;
        grabY = mouseY - offsetY;
        return true;
    }

    public boolean release() {
        boolean released = grabbed;
        grabbed = false;
        return released;
    }

    public void draw(DrawContext context, float x, float y, float width, float height, int color, int mouseX, int mouseY) {
        step(mouseX, mouseY, width);
        float distance = (float) Math.hypot(offsetX, offsetY);
        float speed = (float) Math.hypot(velocityX, velocityY);
        float stretch = Math.min(MAX_STRETCH, distance / (width * MAX_PULL) * 0.35F + speed / (width * 30.0F));
        float angle = grabbed
                ? (float) Math.atan2(offsetY, offsetX)
                : (float) Math.atan2(velocityY, velocityX);
        float tilt = offsetX / (width * 2.0F) * 0.4F + velocityX / (width * 40.0F);
        tilt = Math.max(-MAX_TILT, Math.min(MAX_TILT, tilt));
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(x + width * 0.5F + offsetX, y + height * 0.5F + offsetY);
            matrices.rotate(tilt);
            matrices.rotate(angle);
            matrices.scale(1.0F + stretch, 1.0F - stretch * 0.6F);
            matrices.rotate(-angle);
            PIPELINE.draw(context, -width * 0.5F, -height * 0.5F, width, height, color);
        } finally {
            matrices.popMatrix();
        }
    }

    private void step(int mouseX, int mouseY, float width) {
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 0.0F : Math.min(0.05F, (now - lastFrame) / 1.0E9F);
        lastFrame = now;
        if (dt <= 0.0F) return;
        if (grabbed && !MinecraftClient.getInstance().mouse.wasLeftButtonClicked()) grabbed = false;
        if (grabbed) {
            float rawX = (float) (mouseX - grabX);
            float rawY = (float) (mouseY - grabY);
            float length = (float) Math.hypot(rawX, rawY);
            float limit = width * MAX_PULL;
            float factor = length > 0.0F ? limit * (1.0F - (float) Math.exp(-length / limit)) / length : 0.0F;
            float nextX = rawX * factor;
            float nextY = rawY * factor;
            velocityX += ((nextX - offsetX) / dt - velocityX) * VELOCITY_SMOOTHING;
            velocityY += ((nextY - offsetY) / dt - velocityY) * VELOCITY_SMOOTHING;
            offsetX = nextX;
            offsetY = nextY;
            return;
        }
        velocityX += (-SPRING * offsetX - DAMPING * velocityX) * dt;
        velocityY += (-SPRING * offsetY - DAMPING * velocityY) * dt;
        offsetX += velocityX * dt;
        offsetY += velocityY * dt;
    }
}
