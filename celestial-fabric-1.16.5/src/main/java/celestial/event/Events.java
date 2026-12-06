package celestial.event;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.network.Packet;

public final class Events {
    private Events() {}

    public static final class Tick extends Event {}

    public static final class Motion extends Event {
        public double x, y, z;
        public float yaw, pitch;
        public boolean onGround;
        public final boolean pre;

        public Motion(double x, double y, double z, float yaw, float pitch, boolean onGround, boolean pre) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.onGround = onGround;
            this.pre = pre;
        }
    }

    public static final class PacketEvent extends Event {
        public enum Direction { SEND, RECEIVE }

        public final Packet<?> packet;
        public final Direction direction;

        public PacketEvent(Packet<?> packet, Direction direction) {
            this.packet = packet;
            this.direction = direction;
        }
    }

    public static final class Render2D extends Event {
        public final MatrixStack matrices;
        public final float tickDelta;
        public final int width;
        public final int height;

        public Render2D(MatrixStack matrices, float tickDelta, int width, int height) {
            this.matrices = matrices;
            this.tickDelta = tickDelta;
            this.width = width;
            this.height = height;
        }
    }

    public static final class Render3D extends Event {
        public final WorldRenderContext context;
        public final MatrixStack matrices;
        public final float tickDelta;

        public Render3D(WorldRenderContext context) {
            this.context = context;
            this.matrices = context.matrixStack();
            this.tickDelta = context.tickDelta();
        }
    }

    public static final class Key extends Event {
        public final int key;
        public final int action;
        public final boolean mouse;

        public Key(int key, int action, boolean mouse) {
            this.key = key;
            this.action = action;
            this.mouse = mouse;
        }
    }

    public static final class Attack extends Event {
        public final Entity target;
        public final boolean pre;

        public Attack(Entity target, boolean pre) {
            this.target = target;
            this.pre = pre;
        }
    }

    public static final class Slowdown extends Event {}

    public static final class Push extends Event {
        public enum Type { BLOCKS, ENTITIES, WATER }

        public final Type type;

        public Push(Type type) {
            this.type = type;
        }
    }

    public static final class Jump extends Event {
        public float yaw;

        public Jump(float yaw) {
            this.yaw = yaw;
        }
    }

    public static final class Chat extends Event {
        public String message;
        public final boolean outgoing;

        public Chat(String message, boolean outgoing) {
            this.message = message;
            this.outgoing = outgoing;
        }
    }
}
