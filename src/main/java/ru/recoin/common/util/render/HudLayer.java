package ru.recoin.common.util.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import ru.recoin.api.mods.zakoopt.MixinPlugin;
import ru.recoin.api.mods.zakoopt.ZakoOptConfig;
import ru.recoin.api.mods.zakoopt.hud.HudGpu;
import ru.recoin.api.mods.zakoopt.hud.HudWorth;
import ru.recoin.api.mods.zakoopt.hud.MonitorRate;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.features.modules.render.Hud;

public final class HudLayer implements QuickImports {
    public enum Mode {
        DIRECT, REFRESH, REUSE
    }

    private static final double ENABLE_ABOVE = 1.15D;
    private static final double DISABLE_BELOW = 1.05D;
    private static final long ADDITIVE_HOLD_NS = 250_000_000L;

    private static SimpleFramebuffer target;
    private static Framebuffer main;
    private static boolean drawing;
    private static boolean valid;
    private static boolean fastEnough;
    private static long lastFrame;
    private static long lastRefresh;
    private static long additiveUntil;
    private static double frameNs;
    private static float pendingDelta;

    private HudLayer() {
    }

    public static Mode beginFrame(MinecraftClient client) {
        long now = System.nanoTime();
        long interval = MonitorRate.intervalNs(now);
        updateRate(now, interval);
        pendingDelta += client.getRenderTickCounter().getDynamicDeltaTicks();

        if (!eligible(now)) {
            valid = false;
            pendingDelta = 0.0F;
            return Mode.DIRECT;
        }

        Framebuffer framebuffer = client.getFramebuffer();
        boolean sized = target != null && target.textureWidth == framebuffer.textureWidth
                && target.textureHeight == framebuffer.textureHeight;
        if (valid && sized && now - lastRefresh < interval) {
            return Mode.REUSE;
        }

        lastRefresh = valid && now - lastRefresh < interval * 2L ? lastRefresh + interval : now;
        if (target == null) {
            target = HudGpu.createTarget(framebuffer.textureWidth, framebuffer.textureHeight);
        } else if (!sized) {
            target.resize(framebuffer.textureWidth, framebuffer.textureHeight);
        }
        return Mode.REFRESH;
    }

    public static void beginDraw(MinecraftClient client) {
        main = client.getFramebuffer();
        HudGpu.clear(target);
        blur.beginFrame();
        drawing = true;
    }

    public static void endDraw() {
        drawing = false;
        pendingDelta = 0.0F;
        valid = true;
    }

    public static void composite(MinecraftClient client) {
        if (target != null) {
            HudGpu.composite(target, client.getFramebuffer());
        }
    }

    public static Framebuffer drawTarget() {
        return drawing ? target : GuiLayer.drawTarget();
    }

    public static Framebuffer source(Framebuffer framebuffer) {
        return drawing ? main : GuiLayer.source(framebuffer);
    }

    public static float smoothDelta(float frameDelta) {
        return drawing ? pendingDelta : GuiLayer.smoothDelta(frameDelta);
    }

    public static void noteAdditive() {
        additiveUntil = System.nanoTime() + ADDITIVE_HOLD_NS;
        valid = false;
    }

    public static void noteHudAdditive() {
        if (Render2DUtil.isHudDecorationActive()) {
            noteAdditive();
        }
    }

    private static boolean eligible(long now) {
        Hud hud = Hud.getInstance();
        return fastEnough && now - additiveUntil >= 0L && hud != null && hud.isState()
                && !MixinPlugin.VULKAN && !ZakoOptConfig.FOREIGN_HUD && !HudWorth.isMainSwapped();
    }

    private static void updateRate(long now, long interval) {
        long dt = now - lastFrame;
        lastFrame = now;
        if (dt <= 0L || dt >= 1_000_000_000L) {
            return;
        }
        frameNs = frameNs == 0.0D ? dt : frameNs * 0.95D + dt * 0.05D;
        double framesPerRefresh = interval / frameNs;
        fastEnough = fastEnough ? framesPerRefresh >= DISABLE_BELOW : framesPerRefresh >= ENABLE_ABOVE;
    }
}
