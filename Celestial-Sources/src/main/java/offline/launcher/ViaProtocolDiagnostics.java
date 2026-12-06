package offline.launcher;

import celestial.Qw_1;
import celestial.core.MinecraftAccessor;
import celestial.core.ViaTickBridge;
import com.viaversion.viabackwards.protocol.v1_17to1_16_4.Protocol1_17To1_16_4;
import com.viaversion.viabackwards.protocol.v1_19to1_18_2.Protocol1_19To1_18_2;
import com.viaversion.viabackwards.protocol.v1_20_2to1_20.Protocol1_20_2To1_20;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.Protocol1_21_2To1_21;
import com.viaversion.viabackwards.protocol.v1_21to1_20_5.Protocol1_21To1_20_5;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.ProtocolInfo;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.exception.CancelEncoderException;
import com.viaversion.viaversion.protocols.v1_16_4to1_17.packet.ServerboundPackets1_17;
import com.viaversion.viaversion.protocols.v1_20to1_20_2.packet.ServerboundConfigurationPackets1_20_2;
import com.viaversion.viaversion.protocols.v1_21to1_21_2.packet.ServerboundPackets1_21_2;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public final class ViaProtocolDiagnostics {
   private static final Map<Integer, UserConnection> OUTGOING = new ConcurrentHashMap<>();
   private static final Map<Integer, Boolean> SEND_TICK_END_AFTER = new ConcurrentHashMap<>();
   private static final Map<Integer, Integer> PATCH_SEQUENCE_AFTER = new ConcurrentHashMap<>();
   private static final Set<Long> RECIPE_SKIP_LOGGED = ConcurrentHashMap.newKeySet();
   private static final Set<Long> WATCHDOG_SEEN = ConcurrentHashMap.newKeySet();
   private static final Map<Long, Long> LAST_CONFIG_REPLIES_AT = new ConcurrentHashMap<>();
   private static final Map<Long, Integer> LAST_PLAYER_INPUT = new ConcurrentHashMap<>();
   private static final Map<Long, MovementState> MOVEMENT_STATE = new ConcurrentHashMap<>();
   private static final Set<Long> SAW_ACCEPT_TELEPORT = ConcurrentHashMap.newKeySet();
   private static volatile UserConnection ACTIVE_PLAY_CONNECTION;
   private static volatile int LATEST_RENDER_INPUT_FLAGS = -1;
   private static final boolean VERBOSE_VIA_DEBUG = Boolean.getBoolean("celestial.viaDebug");

   private static final class MovementState {
      double lastX = Double.NaN;
      double lastY = Double.NaN;
      double lastZ = Double.NaN;
      float lastYaw = Float.NaN;
      float lastPitch = Float.NaN;
      double tickX = Double.NaN;
      double tickY = Double.NaN;
      double tickZ = Double.NaN;
      boolean tickOnGround = true;
      boolean lastOnGround = true;
      boolean sprinting = false;
      boolean sneaking = false;
      boolean hasTickMotion = false;
      boolean sentPacketThisTick = false;
      boolean pendingTickEnd = false;
      int tickInputFlags = -1;
      int ticksSincePos = 0;
      int blockSequence = 0;

      void resetForWorldSwitch() {
         lastX = Double.NaN;
         lastY = Double.NaN;
         lastZ = Double.NaN;
         lastYaw = Float.NaN;
         lastPitch = Float.NaN;
         tickX = Double.NaN;
         tickY = Double.NaN;
         tickZ = Double.NaN;
         hasTickMotion = false;
         sentPacketThisTick = false;
         pendingTickEnd = false;
         tickInputFlags = -1;
         ticksSincePos = 0;
         blockSequence = 0;
         sprinting = false;
         sneaking = false;
      }
   }

   public static void onClientMotion(double x, double y, double z, boolean onGround, boolean sprinting, boolean sneaking, int inputFlags) {
      LATEST_RENDER_INPUT_FLAGS = inputFlags;
      UserConnection conn = ACTIVE_PLAY_CONNECTION;
      if (conn == null) {
         return;
      }
      Channel channel = conn.getChannel();
      if (channel == null || !channel.isOpen()) {
         return;
      }
      channel.eventLoop().execute(() -> {
         MovementState state = MOVEMENT_STATE.computeIfAbsent(conn.getId(), k -> new MovementState());
         flushPendingTickEnd(conn, state);
         state.tickX = x;
         state.tickY = y;
         state.tickZ = z;
         state.tickOnGround = onGround;
         state.sprinting = sprinting;
         state.sneaking = sneaking;
         state.tickInputFlags = inputFlags;
         state.hasTickMotion = true;
         state.sentPacketThisTick = false;
      });
   }

   public static void onClientTickEnd() {
      UserConnection conn = ACTIVE_PLAY_CONNECTION;
      if (conn == null) {
         return;
      }
      Channel channel = conn.getChannel();
      if (channel == null || !channel.isOpen()) {
         return;
      }
      channel.eventLoop().execute(() -> {
         MovementState state = MOVEMENT_STATE.get(conn.getId());
         if (state != null) {
            flushPendingTickEnd(conn, state);
         }
         flushSkippedTickIfNeeded(conn);
      });
   }

   private static void flushPendingTickEnd(UserConnection connection, MovementState state) {
      if (state == null || !state.pendingTickEnd) {
         return;
      }
      state.pendingTickEnd = false;
      try {
         ProtocolInfo info = connection.getProtocolInfo();
         if (info != null && info.getServerState() == State.PLAY && info.getClientState() == State.PLAY
            && info.getPipeline() != null && info.getPipeline().contains(Protocol1_21_2To1_21.class)) {
            PacketWrapper tickEnd = PacketWrapper.create(ServerboundPackets1_21_2.CLIENT_TICK_END, connection);
            tickEnd.sendToServer(Protocol1_21_2To1_21.class);
         }
      } catch (Throwable ignored) {
      }
   }

   private static void ensureTickBridgeRegistered() {
      ViaTickBridge.registerIfReady();
   }

   private static void flushSkippedTickIfNeeded(UserConnection connection) {
      try {
         ProtocolInfo info = connection.getProtocolInfo();
         if (info == null || info.getServerState() != State.PLAY || info.getClientState() != State.PLAY) {
            return;
         }
         if (info.getPipeline() == null || !info.getPipeline().contains(Protocol1_17To1_16_4.class)) {
            return;
         }
         MovementState state = MOVEMENT_STATE.get(connection.getId());
         if (state == null || !state.hasTickMotion || state.sentPacketThisTick) {
            return;
         }
         if (Double.isNaN(state.lastX) || Double.isNaN(state.tickX)) {
            return;
         }
         state.sentPacketThisTick = true;
         state.hasTickMotion = false;
         state.lastOnGround = state.tickOnGround;

         double dx = state.tickX - state.lastX;
         double dy = state.tickY - state.lastY;
         double dz = state.tickZ - state.lastZ;
         boolean movedAbove118 = (dx * dx + dy * dy + dz * dz) > 4.0E-8D;
         boolean sendPos = movedAbove118 || state.ticksSincePos >= 19;

         if (sendPos) {
            state.lastX = state.tickX;
            state.lastY = state.tickY;
            state.lastZ = state.tickZ;
            state.ticksSincePos = 0;
         } else {
            state.ticksSincePos++;
         }

         if (info.getPipeline().contains(Protocol1_21_2To1_21.class)) {
            sendPlayerInputIfChanged(connection, state);
            if (sendPos) {
               PacketWrapper pos = PacketWrapper.create(ServerboundPackets1_21_2.MOVE_PLAYER_POS, connection);
               pos.write(Types.DOUBLE, state.tickX);
               pos.write(Types.DOUBLE, state.tickY);
               pos.write(Types.DOUBLE, state.tickZ);
               pos.write(Types.UNSIGNED_BYTE, state.tickOnGround ? (short) 1 : (short) 0);
               pos.sendToServer(Protocol1_21_2To1_21.class);
            } else {
               PacketWrapper status = PacketWrapper.create(ServerboundPackets1_21_2.MOVE_PLAYER_STATUS_ONLY, connection);
               status.write(Types.UNSIGNED_BYTE, state.tickOnGround ? (short) 1 : (short) 0);
               status.sendToServer(Protocol1_21_2To1_21.class);
            }
            PacketWrapper tickEnd = PacketWrapper.create(ServerboundPackets1_21_2.CLIENT_TICK_END, connection);
            tickEnd.sendToServer(Protocol1_21_2To1_21.class);
         } else {
            if (sendPos) {
               PacketWrapper pos = PacketWrapper.create(ServerboundPackets1_17.MOVE_PLAYER_POS, connection);
               pos.write(Types.DOUBLE, state.tickX);
               pos.write(Types.DOUBLE, state.tickY);
               pos.write(Types.DOUBLE, state.tickZ);
               pos.write(Types.BOOLEAN, state.tickOnGround);
               pos.sendToServer(Protocol1_17To1_16_4.class);
            } else {
               PacketWrapper status = PacketWrapper.create(ServerboundPackets1_17.MOVE_PLAYER_STATUS_ONLY, connection);
               status.write(Types.BOOLEAN, state.tickOnGround);
               status.sendToServer(Protocol1_17To1_16_4.class);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private ViaProtocolDiagnostics() {
   }

   static void start() {
      Thread monitor = new Thread(ViaProtocolDiagnostics::monitor, "Via protocol diagnostics");
      monitor.setDaemon(true);
      monitor.start();
   }

   public static UserConnection traceOutgoingBefore(UserConnection connection, ByteBuf buffer) {
      fixClientConfigurationState(connection);
      ensureConfigWatchdog(connection);
      enableDebugFor(connection);
      if (shouldSuppressRedundantPlayPacket(connection, buffer)) {
         throw CancelEncoderException.generate(null);
      }
      int bufId = System.identityHashCode(buffer);
      handlePlayOutgoingBefore(connection, buffer, bufId);
      OUTGOING.put(bufId, connection);
      traceOutgoing("before", connection, buffer);
      return connection;
   }

   private static void handlePlayOutgoingBefore(UserConnection connection, ByteBuf buffer, int bufId) {
      try {
         ProtocolInfo info = connection.getProtocolInfo();
         if (info == null || info.getServerState() != State.PLAY || info.getClientState() != State.PLAY) {
            return;
         }
         if (info.getPipeline() == null || !info.getPipeline().contains(Protocol1_17To1_16_4.class)) {
            return;
         }

         boolean is1212Plus = info.getPipeline().contains(Protocol1_21_2To1_21.class);
         boolean is119Plus = info.getPipeline().contains(Protocol1_19To1_18_2.class);
         long connId = connection.getId();
         ACTIVE_PLAY_CONNECTION = connection;
         ensureTickBridgeRegistered();
         MovementState state = MOVEMENT_STATE.computeIfAbsent(connId, k -> new MovementState());
         // Flush any pending CLIENT_TICK_END synchronously BEFORE the next packet (e.g. USE_ITEM / INTERACT / next MOVE)
         // so no packet ever slips between MOVE_PLAYER_* and CLIENT_TICK_END.
         flushPendingTickEnd(connection, state);

         ByteBuf dup = buffer.duplicate();
         int packetId = readVarInt(dup);

         if (packetId == 0x00) {
            SAW_ACCEPT_TELEPORT.add(connId);
            return;
         }

         if (packetId == 0x1C) {
            // PLAYER_COMMAND (EntityAction): sync sprinting/sneaking state for 1.21.2+ PLAYER_INPUT.
            readVarInt(dup);
            int action = readVarInt(dup);
            if (action == 0) state.sneaking = true;
            else if (action == 1) state.sneaking = false;
            else if (action == 3) state.sprinting = true;
            else if (action == 4) state.sprinting = false;
            return;
         }

         if (is119Plus) {
            if (packetId == 0x1B) {
               // PLAYER_ACTION: only START_DESTROY (0) and STOP_DESTROY (2) increment sequence;
               // ABORT_DESTROY (1) and item actions (3-6) must keep sequence=0 (Grim BadPacketsH).
               int status = readVarInt(dup);
               if (status == 0 || status == 2) {
                  int seq = ++state.blockSequence;
                  PATCH_SEQUENCE_AFTER.put(bufId, seq);
               }
               return;
            } else if (packetId == 0x2E) {
               // USE_ITEM_ON: monotonic sequence VarInt.
               int seq = ++state.blockSequence;
               PATCH_SEQUENCE_AFTER.put(bufId, seq);
               return;
            } else if (packetId == 0x2F) {
               // USE_ITEM: negative marker encodes USE_ITEM (sequence is 9 bytes before end on 1.21+).
               int seq = ++state.blockSequence;
               PATCH_SEQUENCE_AFTER.put(bufId, -seq);
               return;
            }
         }

         if (packetId == 0x13 && SAW_ACCEPT_TELEPORT.remove(connId)) {
            if (dup.readableBytes() >= 33) {
               state.lastX = dup.readDouble();
               state.lastY = dup.readDouble();
               state.lastZ = dup.readDouble();
               state.lastYaw = dup.readFloat();
               state.lastPitch = dup.readFloat();
               state.lastOnGround = dup.readBoolean();
            }
            return;
         }

         if (packetId == 0x12 || packetId == 0x13 || packetId == 0x14 || packetId == 0x15) {
            SAW_ACCEPT_TELEPORT.remove(connId);
            state.sentPacketThisTick = true;
            state.hasTickMotion = false;

            if (packetId == 0x12 && dup.readableBytes() >= 25) {
               double x = dup.readDouble();
               double y = dup.readDouble();
               double z = dup.readDouble();
               boolean onGround = dup.readBoolean();
               state.lastOnGround = onGround;

               if (!hasMovedAbove118Threshold(x, y, z, state) && state.ticksSincePos < 19) {
                  buffer.clear();
                  buffer.writeByte(0x15);
                  buffer.writeBoolean(onGround);
                  state.ticksSincePos++;
               } else {
                  state.lastX = x;
                  state.lastY = y;
                  state.lastZ = z;
                  state.ticksSincePos = 0;
               }
            } else if (packetId == 0x13 && dup.readableBytes() >= 33) {
               double x = dup.readDouble();
               double y = dup.readDouble();
               double z = dup.readDouble();
               float yaw = dup.readFloat();
               float pitch = dup.readFloat();
               boolean onGround = dup.readBoolean();
               state.lastOnGround = onGround;

               boolean moved = hasMovedAbove118Threshold(x, y, z, state);
               boolean sameLook = (yaw == state.lastYaw && pitch == state.lastPitch);
               if (!moved && state.ticksSincePos < 19) {
                  buffer.clear();
                  if (sameLook) {
                     buffer.writeByte(0x15);
                     buffer.writeBoolean(onGround);
                  } else {
                     buffer.writeByte(0x14);
                     buffer.writeFloat(yaw);
                     buffer.writeFloat(pitch);
                     buffer.writeBoolean(onGround);
                     state.lastYaw = yaw;
                     state.lastPitch = pitch;
                  }
                  state.ticksSincePos++;
               } else {
                  if (sameLook && moved) {
                     buffer.clear();
                     buffer.writeByte(0x12);
                     buffer.writeDouble(x);
                     buffer.writeDouble(y);
                     buffer.writeDouble(z);
                     buffer.writeBoolean(onGround);
                  } else {
                     state.lastYaw = yaw;
                     state.lastPitch = pitch;
                  }
                  state.lastX = x;
                  state.lastY = y;
                  state.lastZ = z;
                  state.ticksSincePos = 0;
               }
            } else if (packetId == 0x14 && dup.readableBytes() >= 9) {
               float yaw = dup.readFloat();
               float pitch = dup.readFloat();
               boolean onGround = dup.readBoolean();
               state.lastOnGround = onGround;
               boolean moved = !Double.isNaN(state.tickX) && hasMovedAbove118Threshold(state.tickX, state.tickY, state.tickZ, state);
               boolean needHeartbeat = state.ticksSincePos >= 19 && !Double.isNaN(state.lastX);
               boolean sameLook = (yaw == state.lastYaw && pitch == state.lastPitch);
               if (moved || needHeartbeat) {
                  double px = moved ? state.tickX : state.lastX;
                  double py = moved ? state.tickY : state.lastY;
                  double pz = moved ? state.tickZ : state.lastZ;
                  buffer.clear();
                  if (sameLook) {
                     buffer.writeByte(0x12);
                     buffer.writeDouble(px);
                     buffer.writeDouble(py);
                     buffer.writeDouble(pz);
                     buffer.writeBoolean(onGround);
                  } else {
                     buffer.writeByte(0x13);
                     buffer.writeDouble(px);
                     buffer.writeDouble(py);
                     buffer.writeDouble(pz);
                     buffer.writeFloat(yaw);
                     buffer.writeFloat(pitch);
                     buffer.writeBoolean(onGround);
                     state.lastYaw = yaw;
                     state.lastPitch = pitch;
                  }
                  state.lastX = px;
                  state.lastY = py;
                  state.lastZ = pz;
                  state.ticksSincePos = 0;
               } else if (sameLook) {
                  buffer.clear();
                  buffer.writeByte(0x15);
                  buffer.writeBoolean(onGround);
                  state.ticksSincePos++;
               } else {
                  state.lastYaw = yaw;
                  state.lastPitch = pitch;
                  state.ticksSincePos++;
               }
            } else if (packetId == 0x15 && dup.readableBytes() >= 1) {
               boolean onGround = dup.readBoolean();
               state.lastOnGround = onGround;
               boolean moved = !Double.isNaN(state.tickX) && hasMovedAbove118Threshold(state.tickX, state.tickY, state.tickZ, state);
               boolean needHeartbeat = state.ticksSincePos >= 19 && !Double.isNaN(state.lastX);
               if (moved || needHeartbeat) {
                  double px = moved ? state.tickX : state.lastX;
                  double py = moved ? state.tickY : state.lastY;
                  double pz = moved ? state.tickZ : state.lastZ;
                  buffer.clear();
                  buffer.writeByte(0x12);
                  buffer.writeDouble(px);
                  buffer.writeDouble(py);
                  buffer.writeDouble(pz);
                  buffer.writeBoolean(onGround);
                  state.lastX = px;
                  state.lastY = py;
                  state.lastZ = pz;
                  state.ticksSincePos = 0;
               } else {
                  state.ticksSincePos++;
               }
            }

            if (is1212Plus) {
               sendPlayerInputIfChanged(connection, state);
               SEND_TICK_END_AFTER.put(bufId, Boolean.TRUE);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private static boolean hasMovedAbove118Threshold(double px, double py, double pz, MovementState state) {
      if (Double.isNaN(state.lastX)) {
         return false;
      }
      double dx = px - state.lastX;
      double dy = py - state.lastY;
      double dz = pz - state.lastZ;
      return dx * dx + dy * dy + dz * dz > 4.0E-8D;
   }

   private static void sendPlayerInputIfChanged(UserConnection connection, MovementState state) {
      try {
         int flags;
         if (state != null && state.tickInputFlags >= 0) {
            flags = state.tickInputFlags;
         } else if (LATEST_RENDER_INPUT_FLAGS >= 0) {
            flags = LATEST_RENDER_INPUT_FLAGS;
         } else {
            Object gsObj = MinecraftAccessor.id_import.id_class[20];
            if (!(gsObj instanceof Qw_1 gs)) {
               return;
            }
            flags = 0;
            if (gs.h != null && gs.h.id_protected()) flags |= 0x01; // forward
            if (gs.J != null && gs.J.id_protected()) flags |= 0x02; // backward
            if (gs.X != null && gs.X.id_protected()) flags |= 0x04; // left
            if (gs.x != null && gs.x.id_protected()) flags |= 0x08; // right
            if (gs.d != null && gs.d.id_protected()) flags |= 0x10; // jump
            if ((gs.k != null && gs.k.id_protected()) || (state != null && state.sneaking)) flags |= 0x20; // sneak
            if ((gs.W != null && gs.W.id_protected()) || (state != null && state.sprinting)) flags |= 0x40; // sprint
         }

         Integer prev = LAST_PLAYER_INPUT.put(connection.getId(), flags);
         if (prev == null || prev.intValue() != flags) {
            PacketWrapper input = PacketWrapper.create(ServerboundPackets1_21_2.PLAYER_INPUT, connection);
            input.write(Types.BYTE, (byte) flags);
            input.sendToServer(Protocol1_21_2To1_21.class);
         }
      } catch (Throwable ignored) {
      }
   }

   // On 1.20.2+ servers, minecraft:brand and initial ClientInformation are sent during CONFIGURATION.
   // Minecraft 1.16.5 automatically sends minecraft:brand (0x0B) and ClientSettings (0x05) right after JoinGame in PLAY,
   // which causes BotFilter / LimboFilter / Velocity anti-bot to kick with "too many packets".
   private static boolean shouldSuppressRedundantPlayPacket(UserConnection connection, ByteBuf buffer) {
      try {
         ProtocolInfo info = connection.getProtocolInfo();
         if (info == null || info.getServerState() != State.PLAY || info.getClientState() != State.PLAY) {
            return false;
         }
         if (info.getPipeline() == null || !info.getPipeline().contains(Protocol1_20_2To1_20.class)) {
            return false;
         }
         ByteBuf dup = buffer.duplicate();
         int packetId = readVarInt(dup);
         if (packetId == 0x0B) {
            int len = readVarInt(dup);
            if (len > 0 && len <= 64 && dup.readableBytes() >= len) {
               byte[] channelBytes = new byte[len];
               dup.readBytes(channelBytes);
               String channel = new String(channelBytes, StandardCharsets.UTF_8);
               if ("minecraft:brand".equals(channel) || "MC|Brand".equals(channel)) {
                  System.out.println("via_suppressed_play_brand connection=" + connection.getId());
                  return true;
               }
            }
         } else if (packetId == 0x05) {
            Long sentAt = LAST_CONFIG_REPLIES_AT.get(connection.getId());
            if (sentAt != null && System.currentTimeMillis() - sentAt < 3000L) {
               System.out.println("via_suppressed_duplicate_client_info connection=" + connection.getId());
               return true;
            }
         }
      } catch (Throwable ignored) {
      }
      return false;
   }

   // ViaBackwards 5.11.0 sets clientState=CONFIGURATION in Protocol1_20_2To1_20, which causes
   // 1.16.5 -> 1.20.1 protocols to skip remapping KeepAlive / Pong / ResourcePack / ClientSettings
   // during CONFIGURATION. Keeping clientState=PLAY lets 1.16.5 -> 1.20.1 translate them first,
   // after which Protocol1_20_2To1_20 maps them to ServerboundConfigurationPackets1_20_2.
   private static void fixClientConfigurationState(UserConnection connection) {
      try {
         ProtocolInfo info = connection.getProtocolInfo();
         if (info != null && info.getServerState() == State.CONFIGURATION && info.getClientState() == State.CONFIGURATION) {
            info.setClientState(State.PLAY);
         }
      } catch (Throwable ignored) {
      }
   }

   private static void ensureConfigWatchdog(UserConnection connection) {
      if (connection != null && connection.isClientSide() && WATCHDOG_SEEN.add(connection.getId())) {
         startConfigWatchdog(connection);
      }
   }

   private static void enableDebugFor(UserConnection connection) {
      if (!VERBOSE_VIA_DEBUG) {
         return;
      }
      try {
         long now = System.currentTimeMillis();
         if (DEBUG_SEEN.add(connection.getId())) {
            debugUntil = now + 15000L;
            com.viaversion.viaversion.api.debug.DebugHandler handler = Via.getManager().debugHandler();
            handler.clearPacketTypesToLog();
            handler.setLogPrePacketTransform(true);
            handler.setLogPostPacketTransform(true);
            handler.setEnabled(true);
            System.out.println("via_debug_on connection=" + connection.getId());
         } else if (debugUntil != 0L && now > debugUntil) {
            debugUntil = 0L;
            Via.getManager().debugHandler().setEnabled(false);
            System.out.println("via_debug_off");
         }
      } catch (Throwable error) {
         System.out.println("via_debug_error=" + error);
      }
   }

   private static void startConfigWatchdog(UserConnection connection) {
      Thread thread = new Thread(() -> {
         try {
            String last = "";
            long configSince = -1L;
            boolean sentForCurrentConfig = false;
            long createdAt = System.currentTimeMillis();
            while (!Thread.currentThread().isInterrupted()) {
               Channel channel = connection.getChannel();
               if (channel != null && !channel.isOpen()) {
                  break;
               }
               if (channel == null && System.currentTimeMillis() - createdAt > 30000L) {
                  break;
               }
               ProtocolInfo info = connection.getProtocolInfo();
               if (info != null) {
                  State serverState = info.getServerState();
                  State clientState = info.getClientState();
                  if (serverState == State.CONFIGURATION && clientState == State.CONFIGURATION) {
                     info.setClientState(State.PLAY);
                     clientState = State.PLAY;
                  }
                  String state = clientState + "/" + serverState;
                  if (!state.equals(last)) {
                     System.out.println("via_state connection=" + connection.getId() + " " + state);
                     last = state;
                  }
                  if (serverState == State.CONFIGURATION) {
                     LAST_PLAYER_INPUT.remove(connection.getId());
                     MovementState ms = MOVEMENT_STATE.get(connection.getId());
                     if (ms != null) {
                        ms.resetForWorldSwitch();
                     }
                     if (configSince < 0L) {
                        configSince = System.currentTimeMillis();
                     }
                     if (!sentForCurrentConfig && System.currentTimeMillis() - configSince >= 120L && channel != null && channel.isOpen()) {
                        if (info.getPipeline() != null && info.getPipeline().contains(Protocol1_20_2To1_20.class)) {
                           sentForCurrentConfig = true;
                           channel.eventLoop().execute(() -> sendConfigReplies(connection));
                        }
                     }
                  } else {
                     configSince = -1L;
                     sentForCurrentConfig = false;
                  }
               }
               Thread.sleep(40L);
            }
         } catch (Throwable ignored) {
         } finally {
            WATCHDOG_SEEN.remove(connection.getId());
            LAST_CONFIG_REPLIES_AT.remove(connection.getId());
            LAST_PLAYER_INPUT.remove(connection.getId());
            SAW_ACCEPT_TELEPORT.remove(connection.getId());
            MOVEMENT_STATE.remove(connection.getId());
            if (ACTIVE_PLAY_CONNECTION == connection) {
               ACTIVE_PLAY_CONNECTION = null;
            }
         }
      }, "Via config watchdog " + connection.getId());
      thread.setDaemon(true);
      thread.start();
   }

   // Vanilla 1.20.2+ clients send minecraft:brand and ClientInformation immediately upon entering CONFIGURATION.
   // Minecraft 1.16.5 waits for JoinGame before sending them, causing Velocity/BotFilter/1.21 servers to wait forever
   // in CONFIGURATION before sending FinishConfiguration. Note: SELECT_KNOWN_PACKS is already answered by Protocol1_20_5To1_20_3.
   private static void sendConfigReplies(UserConnection connection) {
      try {
         ProtocolInfo info = connection.getProtocolInfo();
         if (info == null || info.getServerState() != State.CONFIGURATION) {
            return;
         }

         PacketWrapper brand = PacketWrapper.create(ServerboundConfigurationPackets1_20_2.CUSTOM_PAYLOAD, connection);
         brand.write(Types.STRING, "minecraft:brand");
         brand.write(Types.STRING, "vanilla");
         brand.sendToServer(Protocol1_20_2To1_20.class);

         PacketWrapper clientInfo = PacketWrapper.create(ServerboundConfigurationPackets1_20_2.CLIENT_INFORMATION, connection);
         clientInfo.write(Types.STRING, "en_us");
         clientInfo.write(Types.BYTE, (byte) 8);
         clientInfo.write(Types.VAR_INT, 0);
         clientInfo.write(Types.BOOLEAN, true);
         clientInfo.write(Types.UNSIGNED_BYTE, (short) 0x7F);
         clientInfo.write(Types.VAR_INT, 1);
         clientInfo.write(Types.BOOLEAN, false);
         clientInfo.write(Types.BOOLEAN, true);
         clientInfo.sendToServer(Protocol1_20_2To1_20.class);

         LAST_CONFIG_REPLIES_AT.put(connection.getId(), System.currentTimeMillis());
         System.out.println("via_config_replies_sent connection=" + connection.getId()
            + " server=" + describe(info.serverProtocolVersion()));
      } catch (Throwable error) {
         System.out.println("via_config_replies_error=" + error.getClass().getName() + ":" + error.getMessage());
      }
   }

   public static void traceOutgoingAfter(ByteBuf buffer) {
      int bufId = System.identityHashCode(buffer);
      UserConnection connection = OUTGOING.remove(bufId);
      boolean emitTickEnd = SEND_TICK_END_AFTER.remove(bufId) != null;
      Integer seqMarker = PATCH_SEQUENCE_AFTER.remove(bufId);
      if (connection != null) {
         patchLoginStartZeroUuid(connection, buffer);
         if (seqMarker != null) {
            patchBlockSequence(connection, buffer, seqMarker);
         }
         traceOutgoing("after", connection, buffer);
         if (emitTickEnd) {
            MovementState state = MOVEMENT_STATE.get(connection.getId());
            if (state != null) {
               state.pendingTickEnd = true;
               Channel channel = connection.getChannel();
               if (channel != null && channel.isOpen()) {
                  channel.eventLoop().execute(() -> flushPendingTickEnd(connection, state));
               }
            }
         }
      }
   }

   // Fix GrimAC BadPacketsH: Protocol1_19To1_18_2 hardcodes sequence=0 on PLAYER_ACTION,
   // USE_ITEM_ON, and USE_ITEM. Replace with monotonic sequence VarInt (supports >= 128).
   private static void patchBlockSequence(UserConnection connection, ByteBuf buffer, int seqMarker) {
      try {
         int seq = Math.abs(seqMarker);
         int end = buffer.writerIndex();
         int start = buffer.readerIndex();
         boolean isUseItem = seqMarker < 0;
         boolean is121Plus = false;
         if (isUseItem) {
            ProtocolInfo info = connection.getProtocolInfo();
            is121Plus = info != null && info.getPipeline() != null
               && info.getPipeline().contains(Protocol1_21To1_20_5.class);
         }
         int seqOffset = (isUseItem && is121Plus) ? end - 9 : end - 1;
         if (seqOffset < start || seqOffset >= end || buffer.getByte(seqOffset) != 0) {
            return;
         }
         if (seq < 128) {
            buffer.setByte(seqOffset, (byte) seq);
         } else if (isUseItem && is121Plus) {
            byte[] yawPitch = new byte[8];
            buffer.getBytes(end - 8, yawPitch);
            buffer.writerIndex(seqOffset);
            writeVarInt(buffer, seq);
            buffer.writeBytes(yawPitch);
         } else {
            buffer.writerIndex(seqOffset);
            writeVarInt(buffer, seq);
         }
      } catch (Throwable ignored) {
      }
   }

   private static void writeVarInt(ByteBuf buf, int value) {
      while ((value & ~0x7F) != 0) {
         buf.writeByte((value & 0x7F) | 0x80);
         value >>>= 7;
      }
      buf.writeByte(value);
   }

   private static void patchLoginStartZeroUuid(UserConnection connection, ByteBuf buffer) {
      if (!Boolean.getBoolean("celestial.patchLoginUuid")) {
         return;
      }
      try {
         ProtocolInfo info = connection.getProtocolInfo();
         if (info == null || !"LOGIN".equals(info.getServerState().name())) {
            return;
         }
         int startIdx = buffer.readerIndex();
         int endIdx = buffer.writerIndex();
         ByteBuf dup = buffer.duplicate();
         int packetId = readVarInt(dup);
         if (packetId != 0) {
            return;
         }
         int nameLen = readVarInt(dup);
         if (nameLen <= 0 || nameLen > 64 || dup.readableBytes() < nameLen + 16) {
            return;
         }
         byte[] nameBytes = new byte[nameLen];
         dup.readBytes(nameBytes);
         String username = new String(nameBytes, StandardCharsets.UTF_8);

         int uuidOffset;
         int remaining = dup.readableBytes();
         if (remaining == 16) {
            uuidOffset = dup.readerIndex();
         } else if (remaining == 17 && dup.getByte(dup.readerIndex()) == 1) {
            uuidOffset = dup.readerIndex() + 1;
         } else {
            return;
         }

         if (uuidOffset + 16 > endIdx) {
            return;
         }
         long msb = buffer.getLong(uuidOffset);
         long lsb = buffer.getLong(uuidOffset + 8);
         if (msb == 0L && lsb == 0L) {
            UUID offlineUuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8));
            buffer.setLong(uuidOffset, offlineUuid.getMostSignificantBits());
            buffer.setLong(uuidOffset + 8, offlineUuid.getLeastSignificantBits());
            System.out.println("via_login_uuid_patched user=" + username + " uuid=" + offlineUuid);
         }
      } catch (Throwable error) {
         System.out.println("via_login_uuid_patch_error=" + error.getClass().getName() + ":" + error.getMessage());
      }
   }

   public static void recipeSynthesisSkipped(UserConnection connection) {
      if (RECIPE_SKIP_LOGGED.add(connection.getId())) {
         System.out.println("via_recipe_synthesis_skipped connection=" + connection.getId() + " gameplay_crafting=server-authoritative");
      }
   }

   private static void traceOutgoing(String stage, UserConnection connection, ByteBuf buffer) {
      try {
         ProtocolInfo info = connection.getProtocolInfo();
         if (info == null || info.getClientState().name().equals("PLAY") && info.getServerState().name().equals("PLAY")) {
            return;
         }

         ByteBuf duplicate = buffer.duplicate();
         int packetId = readVarInt(duplicate);
         int payloadLength = duplicate.readableBytes();
         int shown = Math.min(payloadLength, 32);
         StringBuilder hex = new StringBuilder(shown * 2);

         for (int i = 0; i < shown; i++) {
            hex.append(String.format("%02x", duplicate.getUnsignedByte(duplicate.readerIndex() + i)));
         }

         System.out
            .println(
               "via_out stage="
                  + stage
                  + " connection="
                  + connection.getId()
                  + " client_state="
                  + info.getClientState()
                  + " server_state="
                  + info.getServerState()
                  + " packet_id="
                  + packetId
                  + " payload_bytes="
                  + payloadLength
                  + " payload_hex="
                  + hex
            );
      } catch (Throwable error) {
         System.out.println("via_out_trace_error=" + error.getClass().getName() + ":" + error.getMessage());
      }
   }

   private static int readVarInt(ByteBuf buffer) {
      int value = 0;
      int position = 0;

      byte current;
      do {
         current = buffer.readByte();
         value |= (current & 127) << position;
         position += 7;
         if (position >= 35) {
            throw new IllegalArgumentException("VarInt too large");
         }
      } while ((current & 128) != 0);

      return value;
   }

   private static volatile long debugUntil = 0L;
   private static final Set<Long> DEBUG_SEEN = ConcurrentHashMap.newKeySet();

   private static void monitor() {
      Set<String> emitted = ConcurrentHashMap.newKeySet();

      while (!Thread.currentThread().isInterrupted()) {
         try {
            if (Via.getManager() != null && Via.getManager().isInitialized()) {
               for (UserConnection connection : Via.getManager().getConnectionManager().getConnections()) {
                  ensureConfigWatchdog(connection);
                  if (VERBOSE_VIA_DEBUG && DEBUG_SEEN.add(connection.getId())) {
                     // New connection: log every packet Via translates for the next 12 seconds (login/config/join diagnosis).
                     debugUntil = System.currentTimeMillis() + 12000L;
                     Via.getManager().debugHandler().clearPacketTypesToLog();
                     Via.getManager().debugHandler().setLogPrePacketTransform(true);
                     Via.getManager().debugHandler().setLogPostPacketTransform(true);
                     Via.getManager().debugHandler().setEnabled(true);
                     System.out.println("via_debug_on connection=" + connection.getId());
                  }
               }
               if (debugUntil != 0L && System.currentTimeMillis() > debugUntil) {
                  debugUntil = 0L;
                  Via.getManager().debugHandler().setEnabled(false);
                  System.out.println("via_debug_off");
               }
               for (UserConnection connection : Via.getManager().getConnectionManager().getConnections()) {
                  ProtocolInfo info = connection.getProtocolInfo();
                  if (info != null) {
                     ProtocolVersion client = info.protocolVersion();
                     ProtocolVersion server = info.serverProtocolVersion();
                     List<Protocol> pipes = info.getPipeline() == null ? List.of() : info.getPipeline().pipes();
                     String line = "via_connection_protocol side="
                        + (connection.isClientSide() ? "client" : "server")
                        + " active="
                        + connection.isActive()
                        + " client="
                        + describe(client)
                        + " server="
                        + describe(server)
                        + " pipes="
                        + pipes.stream().map(pipe -> pipe.getClass().getSimpleName()).collect(Collectors.joining(","));
                     if (emitted.add(line)) {
                        System.out.println(line);
                     }
                  }
               }
            }

            Thread.sleep(250L);
         } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
         } catch (Throwable ignoredUntilViaIsReady) {
            try {
               Thread.sleep(250L);
            } catch (InterruptedException interrupted) {
               Thread.currentThread().interrupt();
            }
         }
      }
   }

   private static String describe(ProtocolVersion version) {
      return version == null ? "null" : version.getName() + "(" + version.getVersion() + ")";
   }
}
