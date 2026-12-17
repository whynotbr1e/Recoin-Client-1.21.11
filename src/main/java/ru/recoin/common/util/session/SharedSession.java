package ru.recoin.common.util.session;

import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelException;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientConfigurationNetworkHandler;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.NetworkingBackend;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.listener.ServerConfigurationPacketListener;
import net.minecraft.network.listener.ServerHandshakePacketListener;
import net.minecraft.network.listener.ServerLoginPacketListener;
import net.minecraft.network.listener.ServerPlayPacketListener;
import net.minecraft.network.listener.ServerQueryPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.config.ReadyC2SPacket;
import net.minecraft.network.packet.c2s.handshake.ConnectionIntent;
import net.minecraft.network.packet.c2s.handshake.HandshakeC2SPacket;
import net.minecraft.network.packet.c2s.login.EnterConfigurationC2SPacket;
import net.minecraft.network.packet.c2s.login.LoginHelloC2SPacket;
import net.minecraft.network.packet.c2s.play.AcknowledgeReconfigurationC2SPacket;
import net.minecraft.network.packet.c2s.play.ChatCommandSignedC2SPacket;
import net.minecraft.network.packet.c2s.play.ChatMessageC2SPacket;
import net.minecraft.network.packet.c2s.play.CommandExecutionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.TeleportConfirmC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.c2s.query.QueryPingC2SPacket;
import net.minecraft.network.packet.c2s.query.QueryRequestC2SPacket;
import net.minecraft.network.packet.s2c.common.CommonPingS2CPacket;
import net.minecraft.network.packet.s2c.common.CustomPayloadS2CPacket;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.network.packet.s2c.common.KeepAliveS2CPacket;
import net.minecraft.network.packet.s2c.common.ResourcePackRemoveS2CPacket;
import net.minecraft.network.packet.s2c.common.ResourcePackSendS2CPacket;
import net.minecraft.network.packet.s2c.common.ServerLinksS2CPacket;
import net.minecraft.network.packet.s2c.common.ServerTransferS2CPacket;
import net.minecraft.network.packet.s2c.common.SynchronizeTagsS2CPacket;
import net.minecraft.network.packet.s2c.config.DynamicRegistriesS2CPacket;
import net.minecraft.network.packet.s2c.config.FeaturesS2CPacket;
import net.minecraft.network.packet.s2c.config.ReadyS2CPacket;
import net.minecraft.network.packet.s2c.config.SelectKnownPacksS2CPacket;
import net.minecraft.network.packet.s2c.login.LoginDisconnectS2CPacket;
import net.minecraft.network.packet.s2c.login.LoginSuccessS2CPacket;
import net.minecraft.network.packet.s2c.play.BossBarS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkLoadDistanceS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkRenderDistanceCenterS2CPacket;
import net.minecraft.network.packet.s2c.play.CommandTreeS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityEquipmentUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPassengersSetS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusEffectS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EnterReconfigurationS2CPacket;
import net.minecraft.network.packet.s2c.play.ExperienceBarUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.GameStateChangeS2CPacket;
import net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerAbilitiesS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.network.packet.s2c.query.PingResultS2CPacket;
import net.minecraft.network.packet.s2c.query.QueryResponseS2CPacket;
import net.minecraft.network.state.ConfigurationStates;
import net.minecraft.network.state.HandshakeStates;
import net.minecraft.network.state.LoginStates;
import net.minecraft.network.state.PlayStateFactories;
import net.minecraft.network.state.QueryStates;
import net.minecraft.entity.EntityPosition;
import net.minecraft.server.ServerMetadata;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;
import ru.recoin.common.util.warden.navigation.WardenBossBars;
import ru.recoin.mixins.PlayerListS2CPacketAccessor;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class SharedSession {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final ThreadLocal<Boolean> FORWARDING = ThreadLocal.withInitial(() -> false);
    private static final List<Packet<?>> CONFIG = new CopyOnWriteArrayList<>();
    private static final Set<UUID> GUEST_BOSS_BARS = new HashSet<>();
    private static final int TELEPORT_BASE = 0x6E000000;

    private static volatile Object configListener;
    private static volatile GameJoinS2CPacket gameJoin;
    private static volatile PlayerRespawnS2CPacket respawn;
    private static volatile CommandTreeS2CPacket commandTree;

    private static ChannelFuture server;
    private static volatile ClientConnection friend;
    private static volatile boolean live;
    private static volatile boolean friendControls;
    private static volatile boolean guestInputAllowed;
    private static String password = "";
    private static int port;
    private static int teleportId = TELEPORT_BASE;
    private static int lastHostSlot = -1;
    private static long keepAliveId;
    private static int ticks;
    private static Vec3d friendPos;
    private static float friendYaw, friendPitch;
    private static boolean friendOnGround;
    private static boolean hostChangingWorld;
    private static boolean hostPositionReady;
    private static long worldChangeStarted;
    private static boolean guestInConfiguration;
    private static boolean guestConfigurationSent;
    private static ClientPlayNetworkHandler guestConfiguredHost;
    private static long guestSyncStarted;
    private static int guestTeleportId = -1;
    private static long guestTeleportSentAt;
    private static ClientConnection upstreamConnection;
    private static final long WORLD_CHANGE_TIMEOUT = 30_000_000_000L;

    private SharedSession() {
    }

    public static synchronized String start(int requestedPort, String pass) {
        return start(requestedPort, pass, true);
    }

    public static synchronized String start(int requestedPort, String pass, boolean allowGuestInput) {
        if (server != null) return "Сессия уже запущена на порту " + port;
        guestInputAllowed = allowGuestInput;
        password = pass == null ? "" : pass;
        port = requestedPort;
        try {
            NetworkingBackend backend = NetworkingBackend.remote(false);
            server = new ServerBootstrap().channel(backend.getServerChannelClass()).childHandler(new ChannelInitializer<Channel>() {
                @Override
                protected void initChannel(Channel channel) {
                    try {
                        channel.config().setOption(ChannelOption.TCP_NODELAY, true);
                    } catch (ChannelException ignored) {
                    }
                    ClientConnection.addHandlers(channel.pipeline(), NetworkSide.SERVERBOUND, false, null);
                    ClientConnection connection = new ClientConnection(NetworkSide.SERVERBOUND);
                    connection.addFlowControlHandler(channel.pipeline());
                    connection.setInitialPacketListener(listener(ServerHandshakePacketListener.class, connection, packet -> onHandshake(connection, packet)));
                }
            }).group(backend.getEventLoopGroup()).localAddress(port).bind().syncUninterruptibly();
            PortMapper.open(port, text -> MC.execute(() -> MC.inGameHud.getChatHud()
                    .addMessage(Text.literal("[Сессия] " + text).formatted(Formatting.LIGHT_PURPLE))));
            return "Общая сессия запущена. " + connectionAddresses() + ". Пробрасываю порт для интернета...";
        } catch (Exception error) {
            server = null;
            return "Не удалось открыть порт " + port + ": " + error.getMessage();
        }
    }

    public static synchronized String stop() {
        kickFriend("Сессия закрыта хостом");
        PortMapper.close();
        if (server != null) {
            server.channel().close();
            server = null;
        }
        return "Общая сессия остановлена";
    }

    public static boolean running() {
        return server != null;
    }

    public static boolean connected() {
        ClientConnection connection = friend;
        return live && connection != null && connection.isOpen();
    }

    public static boolean isFriendConnection(ClientConnection connection) {
        return connection != null && connection == friend;
    }

    public static boolean isSessionListener(PacketListener listener) {
        return listener != null && Proxy.isProxyClass(listener.getClass()) && Proxy.getInvocationHandler(listener) instanceof SessionHandler;
    }

    public static String status() {
        if (server == null) return "Общая сессия выключена";
        String who = friend == null ? "никто не подключён" : live ? (friendControls ? "управляет друг" : "друг смотрит") : "друг подключается";
        return "Сессия на порту " + port + ": " + who + ". " + connectionAddresses() + ". Интернет: " + PortMapper.state();
    }

    public static String take() {
        friendControls = false;
        friendPos = null;
        return "Управление у хоста";
    }

    public static String give() {
        if (!guestInputAllowed) return "Гость может только смотреть";
        if (friend == null || !live) return "Друг не подключён";
        if (!friendControls) friendPos = null;
        friendControls = true;
        return "Управление передано другу";
    }

    public static void recordConfig(Packet<?> packet, PacketListener listener) {
        if (!(listener instanceof ClientConfigurationNetworkHandler)) return;
        if (configListener != listener) {
            configListener = listener;
            CONFIG.clear();
        }
        if (packet instanceof SelectKnownPacksS2CPacket || packet instanceof DynamicRegistriesS2CPacket
                || packet instanceof SynchronizeTagsS2CPacket || packet instanceof FeaturesS2CPacket
                || packet instanceof CustomPayloadS2CPacket || packet instanceof ServerLinksS2CPacket) {
            CONFIG.add(packet);
        }
    }

    /** Runs before vanilla can send protocol acknowledgements or replace the player. */
    public static void beforeApplied(Packet<?> packet, PacketListener listener) {
        if (!(listener instanceof ClientPlayNetworkHandler handler)) return;
        if (handler != MC.getNetworkHandler() && handler.getConnection() != upstreamConnection) return;
        if (packet instanceof EnterReconfigurationS2CPacket || packet instanceof ServerTransferS2CPacket) {
            hostChangingWorld = true;
            worldChangeStarted = System.nanoTime();
            hostPositionReady = false;
            friendPos = null;
            gameJoin = null;
            respawn = null;
            commandTree = null;
            beginGuestReconfiguration();
        } else if (packet instanceof GameJoinS2CPacket || packet instanceof PlayerRespawnS2CPacket
                || packet instanceof PlayerPositionLookS2CPacket) {
            hostPositionReady = false;
            friendPos = null;
        }
    }

    public static void onApplied(Packet<?> packet, PacketListener listener) {
        if (!(listener instanceof ClientPlayNetworkHandler handler)) return;
        if (handler != MC.getNetworkHandler() && handler.getConnection() != upstreamConnection) return;
        if (packet instanceof GameJoinS2CPacket join) {
            upstreamConnection = handler.getConnection();
            hostPositionReady = false;
            friendPos = null;
            if (live) beginGuestReconfiguration();
            gameJoin = join;
            respawn = null;
            commandTree = null;
            hostChangingWorld = false;
        } else if (packet instanceof PlayerRespawnS2CPacket spawn) {
            respawn = spawn;
            friendPos = null;
        } else if (packet instanceof PlayerPositionLookS2CPacket) {
            hostPositionReady = true;
            friendPos = null;
            trySendGuestConfiguration();
            if (friend != null && live) synchronizeGuestPosition();
            return;
        } else if (packet instanceof CommandTreeS2CPacket tree) {
            commandTree = tree;
        }
        ClientConnection target = friend;
        if (target == null || !live) return;
        if (packet instanceof EnterReconfigurationS2CPacket || packet instanceof ServerTransferS2CPacket) {
            return;
        }
        if (packet instanceof DisconnectS2CPacket || packet instanceof CommonPingS2CPacket || packet instanceof KeepAliveS2CPacket) return;
        if (packet instanceof ResourcePackSendS2CPacket || packet instanceof ResourcePackRemoveS2CPacket) return;
        if (packet instanceof BossBarS2CPacket bossBar) {
            switch (bossBar.action.getType()) {
                case ADD -> GUEST_BOSS_BARS.add(bossBar.uuid);
                case REMOVE -> GUEST_BOSS_BARS.remove(bossBar.uuid);
                default -> {
                    if (!GUEST_BOSS_BARS.contains(bossBar.uuid)) return;
                }
            }
        }
        target.send(packet, null, true);
    }

    public static boolean blockHostPacket(ClientConnection connection, Packet<?> packet) {
        if (!acceptsGuestInput() || FORWARDING.get()) return false;
        ClientPlayNetworkHandler handler = MC.getNetworkHandler();
        return handler != null && connection == handler.getConnection() && SharedSessionPackets.isPlayerInput(packet);
    }

    public static boolean changingWorld() {
        return hostChangingWorld;
    }

    private static boolean acceptsGuestInput() {
        return friendControls && live && friend != null && hostPositionReady && !hostChangingWorld && guestTeleportId == -1;
    }

    public static void tick() {
        ClientConnection target = friend;
        if (target == null) return;
        if (!target.isOpen()) {
            onFriendGone();
            return;
        }
        if (hostChangingWorld && System.nanoTime() - worldChangeStarted >= WORLD_CHANGE_TIMEOUT) {
            hostChangingWorld = false;
            kickFriend("Сервер слишком долго переключает мир. Подключись к сессии снова");
            return;
        }
        if (!hostChangingWorld && live && MC.getNetworkHandler() == null) {
            kickFriend("Хост вышел с сервера");
            return;
        }
        target.tick();
        if (!live && System.nanoTime() - guestSyncStarted > WORLD_CHANGE_TIMEOUT * 2) {
            kickFriend("Второй клиент слишком долго подключается к миру");
            return;
        }
        if (++ticks % 20 == 0 && (live || guestInConfiguration || guestConfigurationSent)) {
            target.send(new KeepAliveS2CPacket(++keepAliveId), null, true);
        }
        trySendGuestConfiguration();
        ClientPlayerEntity player = MC.player;
        if (!live || player == null || hostChangingWorld || !hostPositionReady) return;
        if (guestTeleportId != -1) {
            if (System.nanoTime() - guestTeleportSentAt > WORLD_CHANGE_TIMEOUT) kickFriend("Второй клиент не подтвердил загрузку позиции");
            return;
        }
        if (acceptsGuestInput()) {
            if (friendPos != null) {
                player.setPosition(friendPos);
                player.setVelocity(Vec3d.ZERO);
                player.setOnGround(friendOnGround);
                player.setYaw(friendYaw);
                player.setPitch(friendPitch);
            }
        } else {
            synchronizeGuestPosition();
            int slot = player.getInventory().getSelectedSlot();
            if (slot != lastHostSlot) {
                lastHostSlot = slot;
                target.send(new UpdateSelectedSlotS2CPacket(slot), null, true);
            }
        }
    }

    public static boolean friendControls() {
        return friendControls && live && friend != null;
    }

    private static void onHandshake(ClientConnection connection, Packet<?> packet) {
        if (!(packet instanceof HandshakeC2SPacket handshake)) return;
        if (handshake.intendedState() == ConnectionIntent.STATUS) {
            connection.transitionOutbound(QueryStates.S2C);
            connection.transitionInbound(QueryStates.C2S, listener(ServerQueryPacketListener.class, connection, query -> onQuery(connection, query)));
            return;
        }
        connection.transitionOutbound(LoginStates.S2C);
        if (handshake.protocolVersion() != SharedConstants.getGameVersion().protocolVersion()) {
            Text text = Text.literal("Нужна версия " + SharedConstants.getGameVersion().name());
            connection.send(new LoginDisconnectS2CPacket(text));
            connection.disconnect(text);
            return;
        }
        connection.transitionInbound(LoginStates.C2S, listener(ServerLoginPacketListener.class, connection, login -> onLogin(connection, login)));
    }

    private static void onQuery(ClientConnection connection, Packet<?> packet) {
        if (packet instanceof QueryRequestC2SPacket) {
            GameProfile host = MC.getGameProfile();
            connection.send(new QueryResponseS2CPacket(new ServerMetadata(
                    Text.literal("Общая сессия " + host.name()).formatted(Formatting.LIGHT_PURPLE),
                    Optional.empty(),
                    Optional.of(new ServerMetadata.Version(SharedConstants.getGameVersion().name(), SharedConstants.getGameVersion().protocolVersion())),
                    Optional.empty(), false)));
        } else if (packet instanceof QueryPingC2SPacket ping) {
            connection.send(new PingResultS2CPacket(ping.getStartTime()));
            connection.disconnect(Text.empty());
        }
    }

    private static void onLogin(ClientConnection connection, Packet<?> packet) {
        if (packet instanceof LoginHelloC2SPacket hello) {
            Text reason = null;
            if (friend != null && friend.isOpen()) reason = Text.literal("К сессии уже подключён другой игрок");
            else if (!password.isEmpty() && !password.equals(hello.name())) reason = Text.literal("Неверный пароль сессии");
            else if (gameJoin == null || MC.getNetworkHandler() == null) reason = Text.literal("Хост не на сервере");
            if (reason != null) {
                connection.send(new LoginDisconnectS2CPacket(reason));
                connection.disconnect(reason);
                return;
            }
            friend = connection;
            live = false;
            friendControls = false;
            guestInConfiguration = false;
            guestConfigurationSent = false;
            guestConfiguredHost = null;
            guestSyncStarted = System.nanoTime();
            guestTeleportId = -1;
            connection.send(new LoginSuccessS2CPacket(MC.getGameProfile()));
        } else if (packet instanceof EnterConfigurationC2SPacket) {
            connection.transitionOutbound(ConfigurationStates.S2C);
            connection.transitionInbound(ConfigurationStates.C2S, listener(ServerConfigurationPacketListener.class, connection, config -> onConfig(connection, config)));
            MC.execute(() -> {
                if (connection != friend) return;
                guestInConfiguration = true;
                trySendGuestConfiguration();
            });
        }
    }

    private static void beginGuestReconfiguration() {
        ClientConnection connection = friend;
        friendPos = null;
        guestTeleportId = -1;
        if (connection == null || !live) return;
        live = false;
        guestInConfiguration = false;
        guestConfigurationSent = false;
        guestConfiguredHost = null;
        guestSyncStarted = System.nanoTime();
        GUEST_BOSS_BARS.clear();
        connection.send(EnterReconfigurationS2CPacket.INSTANCE, null, true);
        connection.transitionOutbound(ConfigurationStates.S2C);
    }

    private static void trySendGuestConfiguration() {
        ClientConnection connection = friend;
        if (connection == null || !connection.isOpen() || !guestInConfiguration || guestConfigurationSent
                || hostChangingWorld || !hostPositionReady || gameJoin == null || MC.getNetworkHandler() == null) return;
        guestConfiguredHost = MC.getNetworkHandler();
        for (Packet<?> recorded : CONFIG) connection.send(recorded, null, false);
        guestConfigurationSent = true;
        connection.send(ReadyS2CPacket.INSTANCE, null, true);
    }

    private static void onConfig(ClientConnection connection, Packet<?> packet) {
        if (!(packet instanceof ReadyC2SPacket)) return;
        MC.execute(() -> finishGuestConfiguration(connection));
    }

    private static void finishGuestConfiguration(ClientConnection connection) {
        if (connection != friend || !guestConfigurationSent) return;
        ClientPlayNetworkHandler handler = guestConfiguredHost;
        if (handler == null) return;
        connection.transitionOutbound(PlayStateFactories.S2C.bind(RegistryByteBuf.makeFactory(handler.getRegistryManager())));
        connection.transitionInbound(PlayStateFactories.C2S.bind(RegistryByteBuf.makeFactory(handler.getRegistryManager()), () -> false),
                listener(ServerPlayPacketListener.class, connection, play -> onGuestPlayPacket(connection, play)));
        guestInConfiguration = false;
        guestConfigurationSent = false;
        guestConfiguredHost = null;
        if (hostChangingWorld || handler != MC.getNetworkHandler() || !hostPositionReady) {
            // Finish the acknowledged protocol round before starting the next one.
            live = true;
            beginGuestReconfiguration();
            return;
        }
        sendSnapshot(connection);
    }

    private static void onGuestPlayPacket(ClientConnection connection, Packet<?> packet) {
        if (packet instanceof AcknowledgeReconfigurationC2SPacket) {
            connection.transitionInbound(ConfigurationStates.C2S,
                    listener(ServerConfigurationPacketListener.class, connection, config -> onConfig(connection, config)));
            MC.execute(() -> {
                if (connection != friend) return;
                guestInConfiguration = true;
                trySendGuestConfiguration();
            });
            return;
        }
        MC.execute(() -> {
            if (connection == friend) onFriendPacket(packet);
        });
    }

    private static void synchronizeGuestPosition() {
        if (friend == null || MC.player == null) return;
        friendPos = null;
        guestTeleportId = nextTeleport();
        guestTeleportSentAt = System.nanoTime();
        friend.send(PlayerPositionLookS2CPacket.of(guestTeleportId,
                new EntityPosition(MC.player.getEntityPos(), Vec3d.ZERO, MC.player.getYaw(), MC.player.getPitch()),
                Collections.emptySet()), null, true);
    }

    private static void sendSnapshot(ClientConnection connection) {
        ClientPlayerEntity player = MC.player;
        ClientWorld world = MC.world;
        ClientPlayNetworkHandler handler = MC.getNetworkHandler();
        if (player == null || world == null || handler == null || gameJoin == null || !connection.isOpen()) {
            connection.disconnect(Text.literal("Хост не на сервере"));
            return;
        }
        Consumer<Packet<?>> out = p -> connection.send(p, null, false);
        out.accept(gameJoin);
        if (respawn != null) out.accept(respawn);
        GUEST_BOSS_BARS.clear();
        for (var bar : WardenBossBars.current().values()) {
            out.accept(BossBarS2CPacket.add(bar));
            GUEST_BOSS_BARS.add(bar.getUuid());
        }
        if (commandTree != null) out.accept(commandTree);
        out.accept(new PlayerAbilitiesS2CPacket(player.getAbilities()));
        out.accept(new UpdateSelectedSlotS2CPacket(player.getInventory().getSelectedSlot()));
        lastHostSlot = player.getInventory().getSelectedSlot();
        out.accept(new HealthUpdateS2CPacket(player.getHealth(), player.getHungerManager().getFoodLevel(), player.getHungerManager().getSaturationLevel()));
        out.accept(new ExperienceBarUpdateS2CPacket(player.experienceProgress, player.totalExperience, player.experienceLevel));
        if (MC.interactionManager != null && MC.interactionManager.getCurrentGameMode() != null) {
            out.accept(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.GAME_MODE_CHANGED, MC.interactionManager.getCurrentGameMode().getIndex()));
        }
        out.accept(new WorldTimeUpdateS2CPacket(world.getTime(), world.getTimeOfDay(), true));
        if (world.isRaining()) {
            out.accept(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_STARTED, 0.0F));
            out.accept(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_GRADIENT_CHANGED, world.getRainGradient(1.0F)));
            out.accept(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.THUNDER_GRADIENT_CHANGED, world.getThunderGradient(1.0F)));
        }
        out.accept(playerList(handler));
        ChunkPos center = player.getChunkPos();
        int distance = MC.options.getClampedViewDistance();
        out.accept(new ChunkRenderDistanceCenterS2CPacket(center.x, center.z));
        out.accept(new ChunkLoadDistanceS2CPacket(distance));
        for (int dx = -distance; dx <= distance; dx++) {
            for (int dz = -distance; dz <= distance; dz++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(center.x + dx, center.z + dz);
                if (chunk != null) out.accept(new ChunkDataS2CPacket(chunk, world.getLightingProvider(), null, null));
            }
        }
        for (Entity entity : world.getEntities()) {
            if (entity == player) continue;
            out.accept(new EntitySpawnS2CPacket(entity, 0, entity.getBlockPos()));
            List<DataTracker.SerializedEntry<?>> data = entity.getDataTracker().getChangedEntries();
            if (data != null && !data.isEmpty()) out.accept(new EntityTrackerUpdateS2CPacket(entity.getId(), data));
            if (entity instanceof LivingEntity living) {
                List<Pair<EquipmentSlot, ItemStack>> equipment = new ArrayList<>();
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    ItemStack stack = living.getEquippedStack(slot);
                    if (!stack.isEmpty()) equipment.add(Pair.of(slot, stack.copy()));
                }
                if (!equipment.isEmpty()) out.accept(new EntityEquipmentUpdateS2CPacket(entity.getId(), equipment));
            }
        }
        for (Entity entity : world.getEntities()) if (entity.hasPassengers()) out.accept(new EntityPassengersSetS2CPacket(entity));
        List<DataTracker.SerializedEntry<?>> self = player.getDataTracker().getChangedEntries();
        if (self != null && !self.isEmpty()) out.accept(new EntityTrackerUpdateS2CPacket(player.getId(), self));
        for (StatusEffectInstance effect : player.getStatusEffects()) out.accept(new EntityStatusEffectS2CPacket(player.getId(), effect, false));
        out.accept(new InventoryS2CPacket(0, player.playerScreenHandler.getRevision(), player.playerScreenHandler.getStacks(), player.playerScreenHandler.getCursorStack()));
        synchronizeGuestPosition();
        out.accept(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.INITIAL_CHUNKS_COMING, 0.0F));
        connection.send(new KeepAliveS2CPacket(++keepAliveId), null, true);
        live = true;
        MC.inGameHud.getChatHud().addMessage(Text.literal("[Сессия] Друг подключился и смотрит. Он может написать !take, ты — .session take").formatted(Formatting.LIGHT_PURPLE));
    }

    private static PlayerListS2CPacket playerList(ClientPlayNetworkHandler handler) {
        PlayerListS2CPacket packet = new PlayerListS2CPacket(EnumSet.of(PlayerListS2CPacket.Action.ADD_PLAYER, PlayerListS2CPacket.Action.UPDATE_GAME_MODE,
                PlayerListS2CPacket.Action.UPDATE_LISTED, PlayerListS2CPacket.Action.UPDATE_LATENCY, PlayerListS2CPacket.Action.UPDATE_DISPLAY_NAME,
                PlayerListS2CPacket.Action.UPDATE_HAT, PlayerListS2CPacket.Action.UPDATE_LIST_ORDER), List.of());
        List<PlayerListS2CPacket.Entry> entries = new ArrayList<>();
        var listed = handler.getListedPlayerListEntries();
        for (PlayerListEntry entry : handler.getPlayerList()) {
            GameProfile profile = entry.getProfile();
            entries.add(new PlayerListS2CPacket.Entry(profile.id(), profile, listed.contains(entry), entry.getLatency(),
                    entry.getGameMode(), entry.getDisplayName(), entry.shouldShowHat(), entry.getListOrder(), null));
        }
        ((PlayerListS2CPacketAccessor) packet).recoin$setEntries(entries);
        return packet;
    }

    private static void onFriendPacket(Packet<?> packet) {
        if (packet instanceof TeleportConfirmC2SPacket confirm) {
            if (confirm.getTeleportId() == guestTeleportId) guestTeleportId = -1;
            return;
        }
        if (!guestInputAllowed || !live || hostChangingWorld || !hostPositionReady || guestTeleportId != -1) return;
        ClientPlayNetworkHandler handler = MC.getNetworkHandler();
        if (handler == null || friend == null) return;
        if (packet instanceof ChatMessageC2SPacket chat) {
            String message = chat.chatMessage();
            if (message.equalsIgnoreCase("!take")) {
                notifyBoth(give());
            } else if (message.equalsIgnoreCase("!give") || message.equalsIgnoreCase("!back")) {
                notifyBoth(take());
            } else {
                handler.sendChatMessage(message);
            }
            return;
        }
        if (packet instanceof CommandExecutionC2SPacket command) {
            handler.sendChatCommand(command.command());
            return;
        }
        if (packet instanceof ChatCommandSignedC2SPacket command) {
            handler.sendChatCommand(command.command());
            return;
        }
        if (!acceptsGuestInput() || !SharedSessionPackets.isPlayerInput(packet)) return;
        if (packet instanceof PlayerMoveC2SPacket move && MC.player != null) {
            friendPos = new Vec3d(move.getX(MC.player.getX()), move.getY(MC.player.getY()), move.getZ(MC.player.getZ()));
            friendYaw = move.getYaw(MC.player.getYaw());
            friendPitch = move.getPitch(MC.player.getPitch());
            friendOnGround = move.isOnGround();
        }
        if (packet instanceof UpdateSelectedSlotC2SPacket slot && MC.player != null) MC.player.getInventory().setSelectedSlot(slot.getSelectedSlot());
        FORWARDING.set(true);
        try {
            handler.getConnection().send(packet);
        } finally {
            FORWARDING.set(false);
        }
    }

    private static void notifyBoth(String text) {
        MC.inGameHud.getChatHud().addMessage(Text.literal("[Сессия] " + text).formatted(Formatting.LIGHT_PURPLE));
        ClientConnection target = friend;
        if (target != null && live) {
            target.send(new net.minecraft.network.packet.s2c.play.GameMessageS2CPacket(Text.literal("[Сессия] " + text).formatted(Formatting.LIGHT_PURPLE), false), null, true);
        }
    }

    private static int nextTeleport() {
        if (++teleportId < TELEPORT_BASE) teleportId = TELEPORT_BASE;
        return teleportId;
    }

    private static void kickFriend(String reason) {
        ClientConnection target = friend;
        if (target != null && target.isOpen()) {
            Text message = Text.literal(reason);
            if (live) {
                target.send(new DisconnectS2CPacket(message), io.netty.channel.ChannelFutureListener.CLOSE);
            } else {
                target.disconnect(message);
            }
        }
        onFriendGone();
    }

    private static void onFriendGone() {
        if (friend != null && live && MC.inGameHud != null) {
            MC.execute(() -> MC.inGameHud.getChatHud().addMessage(Text.literal("[Сессия] Друг отключился, управление у хоста").formatted(Formatting.LIGHT_PURPLE)));
        }
        friend = null;
        live = false;
        friendControls = false;
        friendPos = null;
        guestInConfiguration = false;
        guestConfigurationSent = false;
        guestConfiguredHost = null;
        guestSyncStarted = 0;
        guestTeleportId = -1;
    }

    private static String connectionAddresses() {
        return "Из ВМ VirtualBox (режим NAT): 10.0.2.2:" + port
                + ". На этом ПК: 127.0.0.1:" + port
                + ". В локальной сети: " + addresses();
    }

    private static String addresses() {
        List<String> result = new ArrayList<>();
        try {
            for (NetworkInterface iface : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!iface.isUp() || iface.isLoopback() || iface.isVirtual()) continue;
                for (InetAddress address : Collections.list(iface.getInetAddresses())) {
                    if (address instanceof Inet4Address) result.add(address.getHostAddress() + ":" + port);
                }
            }
        } catch (Exception ignored) {
        }
        return result.isEmpty() ? "нет доступных адресов" : String.join(" / ", result);
    }

    @SuppressWarnings("unchecked")
    private static <T extends PacketListener> T listener(Class<T> type, ClientConnection connection, Consumer<Packet<?>> handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, new SessionHandler(connection, handler));
    }

    private record SessionHandler(ClientConnection connection, Consumer<Packet<?>> handler) implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, java.lang.reflect.Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if (name.equals("isConnectionOpen")) return connection.isOpen();
            if (name.equals("getSide")) return NetworkSide.SERVERBOUND;
            if (name.equals("onDisconnected")) {
                if (connection == friend) onFriendGone();
                return null;
            }
            if (name.equals("hashCode")) return System.identityHashCode(proxy);
            if (name.equals("equals")) return proxy == args[0];
            if (name.equals("toString")) return "SharedSessionListener";
            if (args != null && args.length == 1 && args[0] instanceof Packet<?> packet && name.startsWith("on")) {
                handler.accept(packet);
                return null;
            }
            if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
            Class<?> type = method.getReturnType();
            if (type == boolean.class) return false;
            if (type == int.class || type == long.class || type == float.class || type == double.class) return 0;
            return null;
        }
    }
}
