package ru.recoin.common.util.bot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.mixins.bot.BotViewCameraAccessor;
import ru.recoin.mixins.bot.BotViewClientAccessor;
import ru.recoin.mixins.bot.BotViewWorldAccessor;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class BotViewRenderer {
    public static final int WIDTH = 320;
    public static final int HEIGHT = 180;
    private static final Map<BotSession, View> VIEWS = new IdentityHashMap<>();
    private static Framebuffer target;
    private static boolean rendering;
    private static boolean invalidated;
    private static WorldRenderer mainRenderer;
    private static final List<BotSession> visible = new ArrayList<>();
    private static int cursor;

    private BotViewRenderer() {
    }

    public static boolean isRendering() {
        return rendering;
    }

    public static Framebuffer target() {
        return target;
    }

    public static boolean owns(WorldRenderer renderer) {
        for (View view : VIEWS.values()) if (view.renderer == renderer) return true;
        return false;
    }

    public static WorldRenderer renderer(BotSession session) {
        View view = VIEWS.get(session);
        return view == null || view.failed || view.world != session.getWorld() ? null : view.renderer;
    }

    public static void invalidate() {
        if (!rendering) invalidated = true;
    }

    public static List<BotSession> sessions() {
        List<BotSession> sessions = BotSessions.sessions();
        if (sessions.isEmpty()) return List.of();
        if (sessions.size() == 1) return sessions.getFirst().isActive() ? List.of() : sessions;
        return sessions.stream().filter(session -> !session.isActive()).toList();
    }

    public static Framebuffer frame(BotSession session) {
        View view = VIEWS.get(session);
        return view == null || !view.ready || view.failed ? null : view.framebuffer;
    }

    public static boolean failed(BotSession session) {
        View view = VIEWS.get(session);
        return view != null && view.failed;
    }

    public static void update(RenderTickCounter ticks) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (rendering) return;
        mainRenderer = mc.worldRenderer;
        if (invalidated) {
            close();
            invalidated = false;
        }
        Hud hud = Hud.getInstance();
        if (mc.world == null || mc.player == null || mc.options.hudHidden
                || hud == null || !hud.isState() || !hud.interfaceSettings.isSelected("Bot Views")) {
            close();
            return;
        }
        visible.clear();
        int limit = (int) hud.botViewCount.getValue();
        for (BotSession session : BotSessions.sessions()) {
            if (visible.size() >= limit) break;
            if (!session.isActive()) visible.add(session);
        }
        for (BotSession session : new ArrayList<>(VIEWS.keySet())) {
            View view = VIEWS.get(session);
            if (!visible.contains(session) || session.getState() != BotSession.State.PLAYING
                    || session.getWorld() != view.world || session.getPlayer() == null) release(session);
        }
        if (visible.isEmpty()) return;
        long now = System.nanoTime();
        long interval = (long) (1_000_000_000L / hud.botViewFps.getValue());
        for (int i = 0; i < visible.size(); i++) {
            BotSession session = visible.get(Math.floorMod(cursor++, visible.size()));
            if (session.getState() != BotSession.State.PLAYING || session.getWorld() == null
                    || session.getPlayer() == null) continue;
            View view = VIEWS.computeIfAbsent(session, ignored -> new View(session.getWorld()));
            if (view.failed || now - view.updatedAt < interval) continue;
            view.updatedAt = now;
            render(session, view, ticks);
            break;
        }
    }

    private static void render(BotSession session, View view, RenderTickCounter ticks) {
        MinecraftClient mc = MinecraftClient.getInstance();
        WorldRenderer originalRenderer = mc.worldRenderer;
        Camera originalCamera = mc.gameRenderer.getCamera();
        rendering = true;
        try {
            BotSessions.runIn(session, () -> {
                try {
                    if (view.framebuffer == null) {
                        view.framebuffer = new SimpleFramebuffer("recoin_bot_" + session.getName(), WIDTH, HEIGHT, true);
                    }
                    target = view.framebuffer;
                    ((BotViewCameraAccessor) mc.gameRenderer).recoin$setCamera(view.camera);
                    view.camera.update(view.world, session.getPlayer(), false, false, ticks.getTickProgress(true));
                    view.camera.setPos(session.getPlayer().getEyePos());
                    if (view.renderer == null) {
                        view.renderer = new WorldRenderer(mc, mc.getEntityRenderDispatcher(),
                                mc.getBlockEntityRenderDispatcher(), originalRenderer.bufferBuilders,
                                mc.gameRenderer.getEntityRenderStates(), mc.gameRenderer.getEntityRenderDispatcher());
                        ((BotViewClientAccessor) mc).recoin$setWorldRenderer(view.renderer);
                        view.renderer.reload(mc.getResourceManager());
                        view.renderer.onResized(WIDTH, HEIGHT);
                        view.renderer.setWorld(view.world);
                        ((BotViewWorldAccessor) view.world).recoin$setWorldRenderer(view.renderer);
                    } else {
                        ((BotViewClientAccessor) mc).recoin$setWorldRenderer(view.renderer);
                    }
                    view.renderer.tick(view.camera);
                    mc.gameRenderer.renderWorld(ticks);
                    view.ready = true;
                } catch (Exception error) {
                    view.failed = true;
                    LoggerUtil.error("[Bots] Preview failed: " + session.getName(), error);
                }
            });
        } finally {
            target = null;
            ((BotViewClientAccessor) mc).recoin$setWorldRenderer(originalRenderer);
            ((BotViewCameraAccessor) mc.gameRenderer).recoin$setCamera(originalCamera);
            rendering = false;
        }
    }

    public static void release(BotSession session) {
        View view = VIEWS.get(session);
        if (view == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean previous = rendering;
        rendering = true;
        try {
            WorldRenderer restoreRenderer = owns(mc.worldRenderer) ? mainRenderer : mc.worldRenderer;
            ((BotViewWorldAccessor) view.world).recoin$setWorldRenderer(restoreRenderer);
            if (mc.worldRenderer == view.renderer) ((BotViewClientAccessor) mc).recoin$setWorldRenderer(restoreRenderer);
            try {
                if (view.renderer != null) {
                    view.renderer.setWorld(null);
                    view.renderer.close();
                }
            } finally {
                if (view.framebuffer != null) view.framebuffer.delete();
            }
        } finally {
            VIEWS.remove(session);
            rendering = previous;
        }
    }

    public static void close() {
        visible.clear();
        if (VIEWS.isEmpty()) { cursor = 0; return; }
        for (BotSession session : new ArrayList<>(VIEWS.keySet())) release(session);
        cursor = 0;
    }

    private static final class View {
        final ClientWorld world;
        final Camera camera = new Camera();
        WorldRenderer renderer;
        Framebuffer framebuffer;
        long updatedAt;
        boolean ready;
        boolean failed;

        View(ClientWorld world) {
            this.world = world;
        }
    }
}
