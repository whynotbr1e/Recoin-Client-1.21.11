package ru.recoin.common.script.adapter;

import hex.script.api.PacketInfo;
import hex.script.api.Packets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPosition;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.ChatMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public final class ScriptPackets {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final PlayerActionC2SPacket.Action[] ACTIONS = {
            PlayerActionC2SPacket.Action.START_DESTROY_BLOCK, PlayerActionC2SPacket.Action.ABORT_DESTROY_BLOCK,
            PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK, PlayerActionC2SPacket.Action.DROP_ALL_ITEMS,
            PlayerActionC2SPacket.Action.DROP_ITEM, PlayerActionC2SPacket.Action.RELEASE_USE_ITEM,
            PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND
    };
    private static final ClientCommandC2SPacket.Mode[] COMMANDS = {
            ClientCommandC2SPacket.Mode.START_SPRINTING, ClientCommandC2SPacket.Mode.STOP_SPRINTING,
            ClientCommandC2SPacket.Mode.START_FALL_FLYING, ClientCommandC2SPacket.Mode.STOP_SLEEPING,
            ClientCommandC2SPacket.Mode.OPEN_INVENTORY
    };
    private static final ThreadLocal<Ring> RING = ThreadLocal.withInitial(Ring::new);

    private final Packets packets = new Packets(this::send, this::move, this::entity, this::simple, this::name);

    public Packets packets() {
        return packets;
    }

    public static PacketInfo info(Object packet, boolean incoming) {
        PacketInfo info = RING.get().next();
        info.set(ScriptPacketNames.of(packet), incoming);
        if (packet instanceof Packet<?> value) fill(info, value);
        return info;
    }

    private static void fill(PacketInfo info, Packet<?> packet) {
        if (packet instanceof PlayerMoveC2SPacket move) {
            info.put("x", move.getX(0.0));
            info.put("y", move.getY(0.0));
            info.put("z", move.getZ(0.0));
            info.put("yaw", move.getYaw(0.0F));
            info.put("pitch", move.getPitch(0.0F));
            info.put("onGround", move.isOnGround());
            info.put("collision", move.horizontalCollision());
        } else if (packet instanceof EntityVelocityUpdateS2CPacket velocity) {
            Vec3d motion = velocity.getVelocity();
            info.put("id", velocity.getEntityId());
            info.put("x", motion.x);
            info.put("y", motion.y);
            info.put("z", motion.z);
        } else if (packet instanceof EntityPositionS2CPacket teleport) {
            info.put("id", teleport.entityId());
            position(info, teleport.change());
            info.put("onGround", teleport.onGround());
        } else if (packet instanceof PlayerPositionLookS2CPacket position) {
            info.put("id", position.teleportId());
            position(info, position.change());
        } else if (packet instanceof EntityStatusS2CPacket status) {
            info.put("eventId", status.getStatus());
            info.put("entityId", status.entityId);
        } else if (packet instanceof UpdateSelectedSlotS2CPacket slot) {
            info.put("slot", slot.slot());
        } else if (packet instanceof HealthUpdateS2CPacket health) {
            info.put("health", health.getHealth());
            info.put("food", health.getFood());
            info.put("saturation", health.getSaturation());
        } else if (packet instanceof GameMessageS2CPacket message) {
            info.put("text", message.content().getString());
            info.put("overlay", message.overlay());
        } else if (packet instanceof ChatMessageS2CPacket chat) {
            Text unsigned = chat.unsignedContent();
            info.put("text", unsigned == null ? chat.body().content() : unsigned.getString());
            info.put("overlay", false);
            info.put("sender", chat.sender().toString());
        } else if (packet instanceof HandSwingC2SPacket swing) {
            boolean offhand = swing.getHand() == Hand.OFF_HAND;
            info.put("hand", offhand ? 1.0 : 0.0);
            info.put("offhand", offhand);
        } else if (packet instanceof UpdateSelectedSlotC2SPacket slot) {
            info.put("slot", slot.getSelectedSlot());
        } else if (packet instanceof PlayerActionC2SPacket action) {
            BlockPos pos = action.getPos();
            info.put("action", action.getAction().ordinal());
            info.put("x", pos.getX());
            info.put("y", pos.getY());
            info.put("z", pos.getZ());
            info.put("side", action.getDirection().ordinal());
            info.put("sequence", action.getSequence());
        } else if (packet instanceof PlayerInteractEntityC2SPacket interact) {
            info.put("id", interact.entityId);
        }
    }

    private static void position(PacketInfo info, EntityPosition change) {
        Vec3d position = change.position();
        info.put("x", position.x);
        info.put("y", position.y);
        info.put("z", position.z);
        info.put("yaw", change.yaw());
        info.put("pitch", change.pitch());
    }

    private boolean send(Object packet) {
        if (mc.player == null || mc.getNetworkHandler() == null || !(packet instanceof Packet<?> value)) return false;
        mc.getNetworkHandler().sendPacket(value);
        return true;
    }

    private Object move(int kind, double x, double y, double z, float yaw, float pitch, boolean onGround, boolean collision) {
        return switch (kind) {
            case 1 -> new PlayerMoveC2SPacket.LookAndOnGround(yaw, pitch, onGround, collision);
            case 2 -> new PlayerMoveC2SPacket.Full(x, y, z, yaw, pitch, onGround, collision);
            case 3 -> new PlayerMoveC2SPacket.OnGroundOnly(onGround, collision);
            default -> new PlayerMoveC2SPacket.PositionAndOnGround(x, y, z, onGround, collision);
        };
    }

    private Object entity(int kind, Object target, double x, double y, double z, boolean offhand, boolean sneaking) {
        Entity entity = ScriptEntities.resolve(target);
        if (entity == null) return null;
        Hand hand = offhand ? Hand.OFF_HAND : Hand.MAIN_HAND;
        return switch (kind) {
            case 0 -> PlayerInteractEntityC2SPacket.attack(entity, sneaking);
            case 2 -> PlayerInteractEntityC2SPacket.interactAt(entity, sneaking, hand, new Vec3d(x, y, z));
            default -> PlayerInteractEntityC2SPacket.interact(entity, sneaking, hand);
        };
    }

    private Object simple(int kind, int a, int b, int c, int d, int e) {
        return switch (kind) {
            case 1 -> new HandSwingC2SPacket(a != 0 ? Hand.OFF_HAND : Hand.MAIN_HAND);
            case 2 -> new PlayerActionC2SPacket(ACTIONS[Math.max(0, Math.min(ACTIONS.length - 1, a))], new BlockPos(b, c, d),
                    Direction.values()[Math.max(0, Math.min(5, e))]);
            case 3 -> mc.player == null ? null : new ClientCommandC2SPacket(mc.player, COMMANDS[Math.max(0, Math.min(COMMANDS.length - 1, a))]);
            case 4 -> new CloseHandledScreenC2SPacket(a);
            case 5 -> new ClientStatusC2SPacket(ClientStatusC2SPacket.Mode.PERFORM_RESPAWN);
            case 6 -> new PlayerInteractItemC2SPacket(a != 0 ? Hand.OFF_HAND : Hand.MAIN_HAND, b, Float.intBitsToFloat(c), Float.intBitsToFloat(d));
            default -> a >= 0 && a <= 8 ? new UpdateSelectedSlotC2SPacket(a) : null;
        };
    }

    private String name(Object packet) {
        if (packet instanceof PacketInfo info) return info.type();
        return packet == null ? "" : ScriptPacketNames.of(packet);
    }

    private static final class Ring {
        private final PacketInfo[] infos = {new PacketInfo(), new PacketInfo(), new PacketInfo(), new PacketInfo()};
        private int index;

        PacketInfo next() {
            PacketInfo info = infos[index];
            index = (index + 1) & 3;
            return info;
        }
    }
}
