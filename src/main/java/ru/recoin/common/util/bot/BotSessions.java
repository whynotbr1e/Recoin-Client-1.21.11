package ru.recoin.common.util.bot;

import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.mixins.bot.BotViewClientAccessor;
import lombok.experimental.UtilityClass;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.network.Address;
import net.minecraft.client.network.AllowedAddressResolver;
import net.minecraft.client.network.ClientLoginNetworkHandler;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.resource.server.ServerResourcePackManager;
import net.minecraft.client.session.Session;
import net.minecraft.client.world.ClientChunkLoadProgress;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.NetworkingBackend;
import ru.recoin.implement.features.modules.misc.WardenFly;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.login.LoginHelloC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.state.LoginStates;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Uuids;
import ru.recoin.api.event.events.Event;
import ru.recoin.api.feature.module.Module;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.core.Main;
import ru.recoin.implement.events.player.GlobalTickEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.mixins.MinecraftClientSessionAccessor;
import ru.recoin.mixins.bot.MinecraftClientBotAccessor;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;

@UtilityClass
public class BotSessions implements QuickImports {
    private final long KEEP_DISCONNECTED_MS = 8000L;

    private final List<BotSession> sessions = new CopyOnWriteArrayList<>();
    private final Queue<Text> notices = new ConcurrentLinkedQueue<>();
    private volatile BotSession active;
    private BotSession context;
    private volatile boolean switching;
    private boolean activeKicked;
    private String activeKickReason = "";
    private String activeKickName = "";
    private RotationController clientRotation;
    private final Set<PacketListener> retiredListeners = Collections.newSetFromMap(new WeakHashMap<>());

    public List<BotSession> sessions() {
        syncActive();
        return List.copyOf(sessions);
    }

    public BotSession active() {
        return active;
    }

    public BotSession find(String name) {
        for (BotSession session : sessions) if (session.name.equalsIgnoreCase(name)) return session;
        return null;
    }

    public boolean isBackground() {
        return context != null && mc.isOnThread();
    }

    public ru.recoin.implement.features.modules.misc.AppleFarmer backgroundAppleFarmer() {
        BotSession session = contextSession();
        return session == null || session.brain == null ? null : session.brain.appleFarmer();
    }

    public WardenFly backgroundWarden() {
        BotSession session = contextSession();
        return session == null || session.brain == null ? null : session.brain.wardenFly();
    }

    public BotSession contextSession() {
        return isBackground() ? context : null;
    }

    public boolean dispatch(Event event) {
        BotSession session = contextSession();
        if (session == null) return false;
        if (session.brain != null) session.brain.bus.dispatch(event);
        return true;
    }

    public Object contextBaritone(boolean create) {
        BotSession session = contextSession();
        if (session == null) return null;
        BotBrain brain = session.brain();
        return create || brain.hasBaritone() ? brain.baritone() : null;
    }

    public BotSession backgroundSessionOf(PacketListener listener) {
        if (listener == null || sessions.isEmpty()) return null;
        ClientConnection owner = listener instanceof BotConnectionOwner owned ? owned.recoin$botConnection() : null;
        for (BotSession session : sessions) {
            ClientConnection connection = session.connection;
            if (connection != null && (connection == owner || connection.getPacketListener() == listener)
                    && (switching || session != active)) {
                return session;
            }
        }
        return null;
    }

    public boolean isBackgroundConnection(ClientConnection connection) {
        if (connection == null || sessions.isEmpty()) return false;
        for (BotSession session : sessions) {
            if (session.connection == connection && (switching || session != active)) return true;
        }
        return false;
    }

    public String connect(String name, String address) {
        syncActive();
        if (name == null || !name.matches("[A-Za-z0-9_]{3,16}")) return "Ник: 3–16 латинских букв, цифр или _";
        if (address == null || address.isBlank()) return "Укажи IP сервера";
        if (!ServerAddress.isValid(address.strip())) return "Неверный адрес сервера";
        BotSession existing = find(name);
        if (existing != null) {
            if (existing.state != BotSession.State.DISCONNECTED) return "Аккаунт " + name + " уже подключён";
            sessions.remove(existing);
        }

        BotSession session = new BotSession(name, address.strip(), BotSession.State.CONNECTING);
        session.mcSession = new Session(name, Uuids.getOfflinePlayerUuid(name), "", Optional.empty(), Optional.empty());
        session.status = "Подключение…";
        session.brain();
        sessions.add(session);
        BotPreferences.remember(name, address.strip());
        BotPreferences.pauseReconnect(name, false);
        Thread thread = new Thread(() -> connectAsync(session), "Recoin Bot " + name);
        thread.setDaemon(true);
        thread.start();
        return null;
    }

    private void bindResourcePacks(ClientConnection connection) {
        if (connection == null) return;
        ServerInfo info = mc.getCurrentServerEntry();
        ServerResourcePackManager.AcceptanceStatus status = info == null ? ServerResourcePackManager.AcceptanceStatus.ALLOWED
                : switch (info.getResourcePackPolicy()) {
                    case ENABLED -> ServerResourcePackManager.AcceptanceStatus.ALLOWED;
                    case DISABLED -> ServerResourcePackManager.AcceptanceStatus.DECLINED;
                    case PROMPT -> ServerResourcePackManager.AcceptanceStatus.PENDING;
                };
        mc.getServerResourcePackProvider().init(connection, status);
    }

    public boolean isRetired(PacketListener listener) {
        if (listener == null) return false;
        synchronized (retiredListeners) {
            return retiredListeners.contains(listener);
        }
    }

    public boolean transfer(String host, int port) {
        BotSession session = contextSession();
        if (session == null) return false;
        ClientConnection old = session.connection;
        if (old != null) {
            PacketListener listener = old.getPacketListener();
            if (listener != null) {
                synchronized (retiredListeners) {
                    retiredListeners.add(listener);
                }
            }
            old.tryDisableAutoRead();
            old.disconnect(Text.literal("Переход на другой сервер"));
        }
        session.tasks.clear();
        session.connection = null;
        mc.interactionManager = null;
        mc.world = null;
        mc.player = null;
        mc.currentScreen = null;
        session.state = BotSession.State.CONNECTING;
        session.status = "Переход на " + host + (port == 25565 ? "" : ":" + port);
        ServerAddress address = new ServerAddress(host, port);
        Thread thread = new Thread(() -> connectAsync(session, address), "Recoin Bot " + session.name);
        thread.setDaemon(true);
        thread.start();
        return true;
    }

    private void connectAsync(BotSession session) {
        connectAsync(session, ServerAddress.parse(session.address));
    }

    private void connectAsync(BotSession session, ServerAddress address) {
        try {
            Optional<InetSocketAddress> resolved = AllowedAddressResolver.DEFAULT.resolve(address).map(Address::getInetSocketAddress);
            if (resolved.isEmpty()) {
                markDisconnected(session, "Сервер не найден");
                return;
            }
            InetSocketAddress inet = resolved.get();
            ClientConnection connection = new ClientConnection(NetworkSide.CLIENTBOUND);
            session.connection = connection;
            ClientConnection.connect(inet, NetworkingBackend.remote(mc.options.shouldUseNativeTransport()), connection)
                    .syncUninterruptibly();
            if (session.state == BotSession.State.DISCONNECTED) {
                connection.disconnect(Text.literal("Отменено"));
                return;
            }
            ServerInfo info = new ServerInfo(session.name, session.address, ServerInfo.ServerType.OTHER);
            session.state = BotSession.State.LOGIN;
            session.status = "Вход…";
            ClientLoginNetworkHandler login = new ClientLoginNetworkHandler(connection, mc, info, null, false, null,
                    status -> session.status = status.getString(), new ClientChunkLoadProgress(), null);
            connection.connect(inet.getHostName(), inet.getPort(), LoginStates.C2S, LoginStates.S2C, login, false);
            connection.send(new LoginHelloC2SPacket(session.name, session.mcSession.getUuidOrNull()));
        } catch (Throwable error) {
            Throwable cause = error.getCause() != null ? error.getCause() : error;
            LoggerUtil.error("[Bots] " + session.name + " could not connect", error);
            markDisconnected(session, "Не удалось подключиться: " + cause.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    public void queuePacket(BotSession session, PacketListener listener, Packet<?> packet) {
        session.tasks.add(() -> {
            ClientConnection connection = session.connection;
            if (session.state == BotSession.State.DISCONNECTED || connection == null
                    || connection.getPacketListener() != listener) return;
            if (!listener.accepts(packet)) return;
            try {
                if (packet instanceof net.minecraft.network.packet.s2c.play.InventoryS2CPacket contents) {
                    var farmer = backgroundAppleFarmer();
                    if (farmer != null && farmer.isState()) farmer.receiveContents(contents);
                }
                WardenFly warden = backgroundWarden();
                if (warden != null && warden.isState() && listener instanceof ClientPlayNetworkHandler handler) {
                    if (packet instanceof net.minecraft.network.packet.s2c.play.GameMessageS2CPacket chat && !chat.overlay()) {
                        WardenFly.onChat(chat.content().getString());
                    }
                    if (warden.incoming(mc, packet) || warden.packets.方忸(handler, packet)) return;
                }
                ((Packet<PacketListener>) packet).apply(listener);
            } catch (Exception error) {
                listener.onPacketException(packet, error);
            }
        });
    }

    private void drainTasks(BotSession session) {
        Runnable task;
        int budget = 5000;
        while (budget-- > 0 && (task = session.tasks.poll()) != null) {
            try {
                task.run();
            } catch (Throwable error) {
                LoggerUtil.error("[Bots] " + session.name + " packet failed", error);
            }
        }
    }

    public void runIn(BotSession session, Runnable action) {
        if (session == null) return;
        if (context == session || session == active && context == null && !switching) {
            action.run();
            return;
        }
        if (clientRotation == null && context == null) clientRotation = RotationController.INSTANCE;
        Snapshot saved = Snapshot.capture();
        BotSession previous = context;
        load(session);
        context = session;
        NavigationManager navigation = NavigationManager.getInstance();
        NavigationManager.Session outerNav = navigation.exchangeSession(session.brain().navSession());
        navigation.setProcessingSession(true);
        try {
            action.run();
        } catch (Throwable error) {
            LoggerUtil.error("[Bots] " + session.name + " failed", error);
        } finally {
            session.brain().setNavSession(navigation.exchangeSession(outerNav));
            navigation.setProcessingSession(previous != null);
            store(session);
            context = previous;
            saved.restore();
        }
    }

    private void load(BotSession session) {
        net.minecraft.client.render.WorldRenderer renderer = BotViewRenderer.renderer(session);
        if (renderer != null) ((BotViewClientAccessor) mc).recoin$setWorldRenderer(renderer);
        mc.world = session.world;
        mc.player = session.player;
        mc.interactionManager = session.interactionManager;
        ((MinecraftClientBotAccessor) mc).recoin$setCameraEntityField(session.camera);
        mc.targetedEntity = session.targetedEntity;
        mc.crosshairTarget = session.crosshairTarget;
        mc.currentScreen = session.screen;
        if (session.mcSession != null) ((MinecraftClientSessionAccessor) mc).recoin$setSession(session.mcSession);
        ((MinecraftClientSessionAccessor) mc).recoin$setItemUseCooldown(session.itemUseCooldown);
        RotationController.INSTANCE = session.brain().rotation;
        setKeys(session.keys);
    }

    private KeyBinding[] heldKeys() {
        var options = mc.options;
        return new KeyBinding[]{options.useKey, options.attackKey, options.forwardKey, options.backKey,
                options.leftKey, options.rightKey, options.jumpKey, options.sneakKey, options.sprintKey};
    }

    private boolean[] readKeys() {
        KeyBinding[] keys = heldKeys();
        boolean[] pressed = new boolean[keys.length];
        for (int i = 0; i < keys.length; i++) pressed[i] = keys[i].isPressed();
        return pressed;
    }

    private void setKeys(boolean[] pressed) {
        KeyBinding[] keys = heldKeys();
        for (int i = 0; i < keys.length; i++) keys[i].setPressed(pressed != null && i < pressed.length && pressed[i]);
    }

    private void store(BotSession session) {
        session.world = mc.world;
        session.player = mc.player;
        session.interactionManager = mc.interactionManager;
        session.camera = mc.getCameraEntity();
        session.targetedEntity = mc.targetedEntity;
        session.crosshairTarget = mc.crosshairTarget;
        session.screen = mc.currentScreen;
        session.mcSession = mc.getSession();
        session.itemUseCooldown = ((MinecraftClientBotAccessor) mc).recoin$getItemUseCooldown();
        session.keys = readKeys();
    }

    private record Snapshot(ClientWorld world, net.minecraft.client.network.ClientPlayerEntity player,
                            net.minecraft.client.network.ClientPlayerInteractionManager interactionManager,
                            net.minecraft.entity.Entity camera, net.minecraft.entity.Entity targetedEntity,
                            net.minecraft.util.hit.HitResult crosshairTarget, Screen screen, Session session,
                            int itemUseCooldown, RotationController rotation, boolean[] keys,
                            net.minecraft.client.render.WorldRenderer worldRenderer) {
        static Snapshot capture() {
            return new Snapshot(mc.world, mc.player, mc.interactionManager, mc.getCameraEntity(), mc.targetedEntity,
                    mc.crosshairTarget, mc.currentScreen, mc.getSession(),
                    ((MinecraftClientBotAccessor) mc).recoin$getItemUseCooldown(), RotationController.INSTANCE,
                    readKeys(), mc.worldRenderer);
        }

        void restore() {
            ((BotViewClientAccessor) mc).recoin$setWorldRenderer(worldRenderer);
            mc.world = world;
            mc.player = player;
            mc.interactionManager = interactionManager;
            ((MinecraftClientBotAccessor) mc).recoin$setCameraEntityField(camera);
            mc.targetedEntity = targetedEntity;
            mc.crosshairTarget = crosshairTarget;
            mc.currentScreen = screen;
            ((MinecraftClientSessionAccessor) mc).recoin$setSession(session);
            ((MinecraftClientSessionAccessor) mc).recoin$setItemUseCooldown(itemUseCooldown);
            RotationController.INSTANCE = rotation;
            setKeys(keys);
        }
    }

    public void tick() {
        if (context != null) return;
        syncActive();
        for (BotSession session : sessions) {
            if (session != active && session.state != BotSession.State.DISCONNECTED) tickBackground(session);
        }
        long now = System.currentTimeMillis();
        for (BotSession session : sessions) {
            if (session.state == BotSession.State.DISCONNECTED && session != active) {
                releaseWorld(session);
                if (now - session.disconnectedAt > KEEP_DISCONNECTED_MS) sessions.remove(session);
            }
        }
        if (activeKicked && mc.world == null) {
            activeKicked = false;
            BotSession next = sessions.stream()
                    .filter(session -> session != active && session.state == BotSession.State.PLAYING && session.player != null)
                    .findFirst().orElse(null);
            if (next != null) {
                if (active != null) sessions.remove(active);
                active = null;
                switchTo(next);
                notice(activeKickName + " отключён: " + activeKickReason, Formatting.RED);
            }
        }
        Text notice;
        while (mc.inGameHud != null && (notice = notices.poll()) != null) mc.inGameHud.getChatHud().addMessage(notice);
        BotPreferences.tick();
    }

    private void tickBackground(BotSession session) {
        long started = System.nanoTime();
        runIn(session, () -> {
            drainTasks(session);
            ClientConnection connection = session.connection;
            if (connection == null || session.state == BotSession.State.DISCONNECTED) return;
            if (!connection.isOpen()) {
                connection.handleDisconnection();
                return;
            }
            connection.tick();
            if (session.connection == connection && connection.isOpen()
                    && session.state != BotSession.State.DISCONNECTED
                    && mc.player != null && mc.world != null && mc.interactionManager != null) {
                tickPlayer(session);
            }
        });
        float millis = (System.nanoTime() - started) / 1_000_000.0F;
        session.tickMillis = session.tickMillis == 0 ? millis : session.tickMillis * 0.9F + millis * 0.1F;
    }

    private void tickPlayer(BotSession session) {
        if (session.state != BotSession.State.PLAYING) {
            session.state = BotSession.State.PLAYING;
            session.status = "В игре";
        }
        if (mc.player.input instanceof KeyboardInput) mc.player.input = new Input();
        BotBrain brain = session.brain();
        brain.bus.dispatch(new GlobalTickEvent());
        mc.interactionManager.tick();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        boolean baritone = brain.hasBaritone();
        if (baritone) brain.preTick(true);
        ru.recoin.common.util.warden.navigation.WardenBaritone.tickBackground(false);
        WardenFly warden = brain.wardenFly();
        if (warden != null && warden.isState()) {
            warden.packets.方怀(mc);
            warden.frame(mc);
            warden.beforeTick(mc);
            warden.packets.方怂(mc);
        }
        mc.world.tickEntities();
        if (warden != null && warden.isState()) warden.afterTick(mc);
        ru.recoin.common.util.warden.navigation.WardenBaritone.tickBackground(true);
        mc.world.tick(() -> true);
        ClientPlayNetworkHandler handler = mc.getNetworkHandler();
        if (handler != null) handler.sendPacket(ClientTickEndC2SPacket.INSTANCE);
        if (mc.player.input instanceof KeyboardInput) mc.player.input = new Input();
        if (mc.player.isDead() && session.backgroundTicks % 20 == 0) mc.player.requestRespawn();
        session.backgroundTicks++;
    }

    private void syncActive() {
        if (context != null || switching) return;
        ClientPlayNetworkHandler handler = mc.getNetworkHandler();
        if (handler == null) {
            BotSession current = active;
            if (current != null && (current.connection == null || !current.connection.isOpen())) {
                sessions.remove(current);
                active = null;
            }
            return;
        }
        ClientConnection connection = handler.getConnection();
        if (active != null && active.connection == connection) {
            active.state = BotSession.State.PLAYING;
            return;
        }
        for (BotSession session : sessions) {
            if (session.connection == connection) {
                active = session;
                return;
            }
        }
        if (active != null) sessions.remove(active);
        ServerInfo info = handler.getServerInfo();
        BotSession session = new BotSession(mc.getSession().getUsername(), info == null ? "" : info.address,
                BotSession.State.PLAYING);
        session.connection = connection;
        session.mcSession = mc.getSession();
        session.status = "В игре";
        sessions.addFirst(session);
        active = session;
    }

    public boolean switchTo(BotSession target) {
        if (context != null) return false;
        syncActive();
        if (target == null || target == active || target.state != BotSession.State.PLAYING
                || target.player == null || target.world == null) {
            return false;
        }
        BotViewRenderer.release(target);
        if (clientRotation == null) clientRotation = RotationController.INSTANCE;
        BotSession previous = active;
        List<String> followTarget = new ArrayList<>();
        List<String> followPrevious = new ArrayList<>();

        if (target.brain != null) {
            followTarget.addAll(target.brain.enabledModules());
            runIn(target, () -> followTarget.forEach(name -> target.brain.setModule(name, false)));
        }
        if (previous != null) {
            for (String name : BotBrain.MODULES.keySet()) {
                Module module = clientModule(name);
                if (module != null && module.isState()) {
                    followPrevious.add(name);
                    module.setState(false);
                }
            }
        }

        Object[] previousGoal = {previous == null ? null : BotBrain.takeGoal(BotBrain.clientBaritone())};
        Object[] targetGoal = {null};
        if (target.brain != null && target.brain.hasBaritone()) {
            runIn(target, () -> targetGoal[0] = BotBrain.takeGoal(BotBrain.clientBaritone()));
        }

        switching = true;
        try {
            mc.getPacketApplyBatcher().apply();
            if (previous != null && mc.player != null) {
                if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) mc.player.closeHandledScreen();
                KeyBinding.unpressAll();
                mc.player.input = new Input();
                mc.currentScreen = null;
                store(previous);
                previous.screen = null;
                previous.brain();
            }
            runIn(target, () -> drainTasks(target));

            mc.world = target.world;
            mc.player = target.player;
            mc.interactionManager = target.interactionManager;
            mc.targetedEntity = null;
            mc.crosshairTarget = null;
            ((MinecraftClientSessionAccessor) mc).recoin$setSession(target.mcSession);
            ((MinecraftClientSessionAccessor) mc).recoin$setItemUseCooldown(0);
            RotationController.INSTANCE = clientRotation;
            ((MinecraftClientBotAccessor) mc).recoin$setWorld(target.world, true);
            mc.setCameraEntity(target.player);
            target.player.input = new KeyboardInput(mc.options);
            target.screen = null;
            mc.inGameHud.getBossBarHud().clear();
            mc.inGameHud.clearTitle();
            bindResourcePacks(target.connection);
            active = target;
        } finally {
            switching = false;
        }
        drainTasks(target);
        mc.setScreen(null);

        for (String name : followTarget) {
            Module module = clientModule(name);
            if (module != null) module.setState(true);
        }
        if (previous != null) {
            runIn(previous, () -> followPrevious.forEach(name -> previous.brain().setModule(name, true)));
            if (previousGoal[0] != null) runIn(previous, () -> BotBrain.resumeGoal(BotBrain.clientBaritone(), previousGoal[0]));
        }
        if (targetGoal[0] != null) BotBrain.resumeGoal(BotBrain.clientBaritone(), targetGoal[0]);
        notice("Управление: " + target.name, Formatting.GREEN);
        return true;
    }

    private Module clientModule(String name) {
        return Main.getInstance().getModuleRepository().modules().stream()
                .filter(module -> module.getName().equals(name)).findFirst().orElse(null);
    }

    public boolean isModuleEnabled(BotSession session, String name) {
        if (session == active) {
            Module module = clientModule(name);
            return module != null && module.isState();
        }
        return session.brain != null && session.brain.isEnabled(name);
    }

    public void setModule(BotSession session, String name, boolean enabled) {
        if (!enabled && name.equals("AutoWarden")) ru.recoin.common.util.warden.navigation.WardenSupport.WardenReconnect.cancel(session.getName());
        if (session == active) {
            Module module = clientModule(name);
            if (module != null) module.setState(enabled);
            return;
        }
        if (session.state != BotSession.State.PLAYING) return;
        runIn(session, () -> session.brain().setModule(name, enabled));
    }

    public List<String> botModules() {
        return List.copyOf(BotBrain.MODULES.keySet());
    }

    public Module module(BotSession session, String name, boolean editing) {
        if (session == null) return null;
        if (session == active) return clientModule(name);
        Module[] result = new Module[1];
        runIn(session, () -> result[0] = session.brain().module(name, editing));
        return result[0];
    }

    public void sendChat(BotSession session, String message) {
        if (session == null || message == null || message.isBlank()) return;
        runIn(session, () -> {
            ClientPlayNetworkHandler handler = mc.getNetworkHandler();
            if (handler == null) return;
            if (message.startsWith("/")) handler.sendChatCommand(message.substring(1));
            else handler.sendChatMessage(message);
        });
    }

    public void onBackgroundChat(Text text) {
        BotSession session = context != null ? context : active;
        if (session == null) return;
        String line = text.getString();
        session.addChat(line);
        BotPreferences.onChat(session, line);
        if (context != null && line.startsWith("[AutoWarden]")) notice(session.name + " " + line, Formatting.GRAY);
    }

    public void setBackgroundScreen(Screen screen) {
        if (screen != null && !(screen instanceof HandledScreen<?>)) return;
        Screen previous = mc.currentScreen;
        if (previous != null && previous != screen) {
            try {
                previous.removed();
            } catch (Throwable ignored) {
            }
        }
        mc.currentScreen = screen;
        if (screen != null) {
            try {
                screen.init(mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight());
            } catch (Throwable ignored) {
            }
        }
    }

    public void onBackgroundWorld(ClientWorld world) {
        mc.world = world;
    }

    public void beginBackgroundReconfiguration() {
        BotSession session = contextSession();
        if (session == null) return;
        ClientPlayNetworkHandler handler = mc.getNetworkHandler();
        if (handler != null) handler.clearWorld();
        session.state = BotSession.State.LOGIN;
        session.status = "Смена анархии…";
        mc.currentScreen = null;
        mc.interactionManager = null;
        mc.world = null;
        mc.player = null;
        mc.targetedEntity = null;
        mc.crosshairTarget = null;
        ((MinecraftClientBotAccessor) mc).recoin$setCameraEntityField(null);
    }

    public void disconnect(BotSession session) {
        if (session == null) return;
        if (session == active) {
            BotSession next = sessions.stream()
                    .filter(other -> other != session && other.state == BotSession.State.PLAYING && other.player != null)
                    .findFirst().orElse(null);
            if (next == null || !switchTo(next)) return;
        }
        runIn(session, () -> {
            if (session.brain != null) session.brain.shutdown();
        });
        ClientConnection connection = session.connection;
        if (connection != null && connection.isOpen()) connection.disconnect(Text.literal("Отключён"));
        markDisconnected(session, "Отключён");
    }

    public void onBackgroundDisconnected(BotSession session, DisconnectionInfo info) {
        if (session == null || session.state == BotSession.State.DISCONNECTED) return;
        if (session.brain != null) runIn(session, session.brain::shutdown);
        String reason = info == null ? "" : info.reason().getString();
        markDisconnected(session, reason.isBlank() ? "Отключён" : reason);
        notice(session.name + " отключён: " + session.status, Formatting.RED);
    }

    public void onActiveDisconnected(DisconnectionInfo info) {
        if (info != null && info.reason().getContent() instanceof net.minecraft.text.TranslatableTextContent content
                && content.getKey().equals("multiplayer.status.quitting")) {
            return;
        }
        activeKicked = sessions.stream().anyMatch(session -> session != active && session.state == BotSession.State.PLAYING);
        activeKickReason = info == null ? "" : info.reason().getString();
        activeKickName = active == null ? mc.getSession().getUsername() : active.name;
    }

    public void onClientDisconnect() {
        if (switching || context != null || activeKicked) return;
        for (BotSession session : sessions) {
            if (session == active) continue;
            runIn(session, () -> {
                if (session.brain != null) session.brain.shutdown();
            });
            ClientConnection connection = session.connection;
            if (connection != null && connection.isOpen()) connection.disconnect(Text.literal("Отключён"));
        }
        sessions.clear();
        active = null;
    }

    private void markDisconnected(BotSession session, String reason) {
        if (session.player != null) ru.recoin.common.util.warden.navigation.WardenBaritone.release(session.player.networkHandler);
        session.state = BotSession.State.DISCONNECTED;
        session.status = reason;
        session.disconnectedAt = System.currentTimeMillis();
        BotPreferences.onDisconnect(session, reason);
    }

    private void releaseWorld(BotSession session) {
        BotViewRenderer.release(session);
        session.tasks.clear();
        session.world = null;
        session.player = null;
        session.interactionManager = null;
        session.camera = null;
        session.targetedEntity = null;
        session.screen = null;
    }

    private void notice(String message, Formatting color) {
        notices.add(Text.literal("[Bots] ").formatted(Formatting.DARK_AQUA).append(Text.literal(message).formatted(color)));
    }
}
