package ru.recoin.implement.features.modules.player;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.core.Main;
import ru.recoin.implement.events.container.SetScreenEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.GlobalTickEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.CameraEvent;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.misc.FreeCam;
import ru.recoin.implement.features.modules.movement.AirStuck;
import ru.recoin.implement.features.modules.movement.Blink;
import ru.recoin.mixins.PlayerListEntryAccessor;

import java.util.UUID;

public final class GodMode extends Module {
    private static final float SPEED = 1.5F;
    private static final long WAIT_NANOS = 7_000_000_000L;

    private volatile Session session;
    private final SessionListener sessionListener = new SessionListener();
    private boolean listenerAttached;
    private boolean keepGhost;
    private Box ghostBox;
    private ClientWorld ghostWorld;

    public GodMode() {
        super("GodMode", "God Mode", ModuleCategory.PLAYER);
    }

    @Override
    public void activate() {
        clearGhost();
        if (session != null) finishSession(session, true, false);
        if (mc.player == null || mc.world == null || mc.getNetworkHandler() == null
                || mc.interactionManager == null || !mc.player.isAlive() || mc.player.hasVehicle()) {
            setState(false);
            return;
        }

        disableConflict(AirStuck.getInstance());
        disableConflict(Instance.get(Blink.class));
        disableConflict(FreeCam.getInstance());

        Session current = new Session(mc.player, mc.world, mc.getNetworkHandler(), mc.interactionManager);
        session = current;
        attachListener();
        GodModePacketBlocker.attach(current.handler.getConnection());
        if (current.entry != null) {
            ((PlayerListEntryAccessor) current.entry).recoin$setGameMode(GameMode.SPECTATOR);
        }
        current.world.addEntity(current.fakePlayer);
        current.interactionManager.setGameMode(GameMode.ADVENTURE);
        current.player.setSneaking(true);

        message(current, "Как пользоваться GodMode:");
        message(current, "1. Жди 7 секунд — идёт отсчёт.");
        message(current, "2. Зайди за стенку своей модельки.");
        message(current, "3. Хочешь выйти — съешь хорус.");
        message(current, "Отсчёт: 7 сек");
    }

    @Override
    public void deactivate() {
        Session current = session;
        if (current != null) finishSession(current, true, keepGhost);
    }

    public void onTick(TickEvent event) {
        Session current = session;
        if (current == null) return;
        if (!matches(current) || !current.player.isAlive() || current.player.isRemoved()) {
            stop(current, matches(current));
            return;
        }

        long elapsed = System.nanoTime() - current.startedAt;
        if (elapsed >= WAIT_NANOS) {
            message(current, "7 секунд прошли — GodMode выключен.");
            keepGhost = true;
            try {
                setState(false);
            } finally {
                keepGhost = false;
            }
            return;
        }

        int left = (int) ((WAIT_NANOS - elapsed + 999_999_999L) / 1_000_000_000L);
        if (left < current.lastSeconds) {
            current.lastSeconds = left;
            message(current, "Отсчёт: " + left + " сек");
        }

        double vertical = mc.options.sneakKey.isPressed() ? -SPEED * 0.75F
                : mc.options.jumpKey.isPressed() ? SPEED * 0.75F : 0.0D;
        MovingUtil.setVelocity(SPEED, vertical);
    }

    public void onPacket(PacketEvent event) {
        Session current = session;
        if (current == null) return;
        if (event.isReceive() && (event.getPacket() instanceof GameJoinS2CPacket
                || event.getPacket() instanceof PlayerRespawnS2CPacket
                || event.getPacket() instanceof DisconnectS2CPacket)) {
            mc.execute(() -> stop(current, false));
            return;
        }
        if (!matches(current)) return;
        if (event.isSend() && GodModePacketBlocker.isBlocked(current.handler.getConnection(), event.getPacket())) {
            event.cancel();
        } else if (event.isReceive() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
            event.cancel();
        }
    }

    public void onCamera(CameraEvent event) {
        Session current = session;
        if (current == null || !matches(current)) return;
        event.setCameraClip(true);
        event.cancel();
    }

    public void onDraw(DrawEvent event) {
        Session current = session;
        if (current == null || !matches(current)) return;
        long remaining = Math.max(0L, WAIT_NANOS - (System.nanoTime() - current.startedAt));
        long seconds = (remaining + 999_999_999L) / 1_000_000_000L;
        Fonts.getSize(16, Fonts.Type.INTER_SEMI).drawCenteredString(
                MatrixStackCompat.from(event.getDrawContext().getMatrices()),
                "Ждите " + seconds + " секунд",
                window.getScaledWidth() / 2.0F,
                window.getScaledHeight() / 2.0F - 30.0F,
                ColorUtil.getText()
        );
    }

    private boolean matches(Session current) {
        return mc.player == current.player && mc.world == current.world
                && mc.getNetworkHandler() == current.handler && mc.interactionManager == current.interactionManager;
    }

    private void stop(Session current, boolean restorePlayer) {
        if (session != current) return;
        finishSession(current, restorePlayer, false);
        setState(false);
    }

    private void finishSession(Session current, boolean restorePlayer, boolean leaveGhost) {
        if (session != current) return;
        session = null;
        GodModePacketBlocker.detach(current.handler.getConnection());
        if (leaveGhost && matches(current)) {
            ghostBox = current.fakePlayer.getBoundingBox();
            ghostWorld = current.world;
        }
        if (current.world.getEntityById(current.fakePlayer.getId()) == current.fakePlayer) {
            current.world.removeEntity(current.fakePlayer.getId(), Entity.RemovalReason.DISCARDED);
        } else {
            current.fakePlayer.discard();
        }
        if (current.entry != null && current.previousEntryMode != null) {
            ((PlayerListEntryAccessor) current.entry).recoin$setGameMode(current.previousEntryMode);
        }
        if (mc.interactionManager == current.interactionManager && mc.getNetworkHandler() == current.handler
                && current.previousGameMode != null) {
            current.interactionManager.setGameMode(current.previousGameMode);
        }
        if (restorePlayer && matches(current)) {
            current.player.setVelocity(Vec3d.ZERO);
            if (current.player.isAlive()) current.player.setPosition(current.origin.x, current.origin.y, current.origin.z);
            current.player.setSneaking(current.previousSneaking);
        }
        detachListenerIfIdle();
    }

    private void clearGhost() {
        ghostBox = null;
        ghostWorld = null;
        detachListenerIfIdle();
    }

    private void attachListener() {
        if (listenerAttached) return;
        Main.getInstance().getEventManager().register(sessionListener);
        listenerAttached = true;
    }

    private void detachListenerIfIdle() {
        if (!listenerAttached || session != null || ghostBox != null) return;
        Main.getInstance().getEventManager().unregister(sessionListener);
        listenerAttached = false;
    }

    private void disableConflict(Module module) {
        if (module != null && module.isState()) module.setState(false);
    }

    private void message(Session current, String text) {
        current.player.sendMessage(Text.literal(text), false);
    }

    private static final class Session {
        private final ClientPlayerEntity player;
        private final ClientWorld world;
        private final ClientPlayNetworkHandler handler;
        private final ClientPlayerInteractionManager interactionManager;
        private final Vec3d origin;
        private final GameMode previousGameMode;
        private final PlayerListEntry entry;
        private final GameMode previousEntryMode;
        private final boolean previousSneaking;
        private final OtherClientPlayerEntity fakePlayer;
        private final long startedAt = System.nanoTime();
        private int lastSeconds = 7;

        private Session(ClientPlayerEntity player, ClientWorld world, ClientPlayNetworkHandler handler,
                        ClientPlayerInteractionManager interactionManager) {
            this.player = player;
            this.world = world;
            this.handler = handler;
            this.interactionManager = interactionManager;
            origin = player.getEntityPos();
            previousGameMode = interactionManager.getCurrentGameMode();
            entry = handler.getPlayerListEntry(player.getUuid());
            previousEntryMode = entry == null ? null : entry.getGameMode();
            previousSneaking = player.isSneaking();
            fakePlayer = new OtherClientPlayerEntity(world, new GameProfile(UUID.randomUUID(), player.getGameProfile().name()));
            int entityId = -7340;
            while (world.getEntityById(entityId) != null) entityId--;
            fakePlayer.setId(entityId);
            fakePlayer.getInventory().clone(player.getInventory());
            fakePlayer.setHealth(player.getHealth());
            fakePlayer.setAbsorptionAmount(player.getAbsorptionAmount());
            fakePlayer.refreshPositionAndAngles(origin.x, origin.y, origin.z, player.getYaw(), player.getPitch());
            fakePlayer.setHeadYaw(player.getHeadYaw());
            fakePlayer.setBodyYaw(player.getBodyYaw());
        }
    }

    private final class SessionListener {
        @EventHandler(Priority.LOWEST)
        public void onTick(TickEvent event) {
            GodMode.this.onTick(event);
        }

        @EventHandler
        public void onGlobalTick(GlobalTickEvent event) {
            Session current = session;
            if (current != null && (!isState() || !matches(current))) stop(current, matches(current));
            if (ghostBox != null && (mc.world != ghostWorld || mc.player == null)) clearGhost();
        }

        @EventHandler(Priority.LOWEST)
        public void onPacket(PacketEvent event) {
            GodMode.this.onPacket(event);
        }

        @EventHandler(Priority.LOWEST)
        public void onCamera(CameraEvent event) {
            GodMode.this.onCamera(event);
        }

        @EventHandler
        public void onWorldLoad(WorldLoadEvent event) {
            Session current = session;
            if (current != null) stop(current, false);
            clearGhost();
        }

        @EventHandler
        public void onSetScreen(SetScreenEvent event) {
            if (event.getScreen() instanceof DisconnectedScreen) {
                Session current = session;
                if (current != null) stop(current, false);
                clearGhost();
            }
        }

        @EventHandler
        public void onWorldRender(WorldRenderEvent event) {
            if (ghostBox != null && mc.world == ghostWorld && mc.player != null) {
                Render3DUtil.drawBox(ghostBox, ColorUtil.getClientColor(), 1.5F, true, true, false);
            }
        }

        @EventHandler
        public void onDraw(DrawEvent event) {
            GodMode.this.onDraw(event);
        }
    }
}
