package ru.recoin.implement.features.modules.movement.pitbike;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;

import java.util.ArrayDeque;
import java.util.UUID;

public final class PitBikeEffects {
    private static final int TRACK_LIFETIME = 120, MAX_TRACKS = 240;
    private final ArrayDeque<Track> tracks = new ArrayDeque<>();
    private ClientWorld world;
    private UUID bikeId;
    private Vec3d lastRear, lastFront;
    private int age;
    private double displayedSpeed;
    private final MatrixStack hudMatrices = new MatrixStack();

    public void clear() {
        tracks.clear();
        world = null;
        bikeId = null;
        lastRear = lastFront = null;
        displayedSpeed = 0;
        age = 0;
    }

    public void tick(PitBikeEntity bike, boolean particles, boolean marks) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world != world) { clear(); world = client.world; }
        if (world == null) return;
        age++;
        while (!tracks.isEmpty() && age - tracks.peekFirst().born >= TRACK_LIFETIME) tracks.removeFirst();
        if (!marks) tracks.clear();
        if (bike == null) {
            bikeId = null;
            lastRear = lastFront = null;
            displayedSpeed = 0;
            return;
        }
        if (!bike.getUuid().equals(bikeId)) {
            bikeId = bike.getUuid();
            lastRear = lastFront = null;
            displayedSpeed = 0;
        }
        double speed = bike.getVelocity().horizontalLength();
        displayedSpeed += (speed * 72.0 - displayedSpeed) * 0.3;
        Vec3d forward = new Vec3d(-Math.sin(Math.toRadians(bike.getYaw())), 0,
                Math.cos(Math.toRadians(bike.getYaw())));
        Vec3d rear = bike.getEntityPos().add(forward.multiply(-0.70));
        Vec3d front = bike.getEntityPos().add(forward.multiply(0.73));
        if (particles && speed > 0.035 && age % 2 == 0) {
            if (bike.isTouchingWater()) {
                for (int i = 0; i < 4; i++) {
                    double side = (world.random.nextDouble() - 0.5) * 0.45;
                    world.addParticleClient(ParticleTypes.SPLASH,
                            rear.x + forward.z * side, rear.y + 0.12, rear.z - forward.x * side,
                            -bike.getVelocity().x * 0.3 + forward.z * side,
                            0.10 + Math.min(0.15, speed * 0.2),
                            -bike.getVelocity().z * 0.3 - forward.x * side);
                }
            } else if (bike.isOnGround()) {
                BlockState surface = world.getBlockState(BlockPos.ofFloored(rear.add(0, -0.1, 0)));
                if (!surface.isAir() && surface.getFluidState().isEmpty()) {
                    for (int i = 0; i < (speed > 0.3 ? 3 : 1); i++)
                        world.addParticleClient(new BlockStateParticleEffect(ParticleTypes.BLOCK, surface),
                                rear.x + (world.random.nextDouble() - 0.5) * 0.15, rear.y + 0.08,
                                rear.z + (world.random.nextDouble() - 0.5) * 0.15,
                                -bike.getVelocity().x * 0.18, 0.035 + speed * 0.08,
                                -bike.getVelocity().z * 0.18);
                }
            }
        }
        if (!marks || !bike.isOnGround() || bike.isTouchingWater() || speed < 0.025) {
            lastRear = lastFront = null;
            return;
        }
        rear = contact(rear);
        front = bike.getWheelieAngle(1) < 8 ? contact(front) : null;
        addTrack(lastRear, rear);
        addTrack(lastFront, front);
        lastRear = rear;
        lastFront = front;
    }

    private Vec3d contact(Vec3d wheel) {
        BlockPos pos = BlockPos.ofFloored(wheel.add(0, -0.08, 0));
        BlockState state = world.getBlockState(pos);
        if (!state.getFluidState().isEmpty()) return null;
        VoxelShape shape = state.getCollisionShape(world, pos);
        if (shape.isEmpty()) return null;
        double y = pos.getY() + shape.getMax(Direction.Axis.Y);
        if (Math.abs(y - wheel.y) > 0.18) return null;
        return new Vec3d(wheel.x, y + 0.008, wheel.z);
    }

    private void addTrack(Vec3d from, Vec3d to) {
        if (from == null || to == null || Math.abs(from.y - to.y) > 0.10) return;
        double distance = from.squaredDistanceTo(to);
        if (distance < 0.0004 || distance > 1.5) return;
        Vec3d direction = to.subtract(from).multiply(1.0 / Math.sqrt(distance));
        Vec3d width = new Vec3d(-direction.z * 0.045, 0, direction.x * 0.045);
        tracks.addLast(new Track(from.add(width), to.add(width), to.subtract(width), from.subtract(width), age));
        while (tracks.size() > MAX_TRACKS) tracks.removeFirst();
    }

    public void renderTracks(WorldRenderEvent event) {
        if (MinecraftClient.getInstance().world != world) return;
        for (Track mark : tracks) {
            float life = 1 - (age - mark.born + event.getPartialTicks()) / TRACK_LIFETIME;
            int alpha = (int) (MathHelper.clamp(life, 0, 1) * 100);
            Render3DUtil.drawQuad(mark.a, mark.b, mark.c, mark.d, (alpha << 24) | 0x171B20, true);
        }
    }

    public void drawDashboard(DrawEvent event, PitBikeEntity bike, boolean manual, String downBind, String upBind) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.options.hudHidden || client.currentScreen != null) return;
        DrawContext draw = event.getDrawContext();
        int x = client.getWindow().getScaledWidth() / 2 - 110;
        int y = client.getWindow().getScaledHeight() - 130;
        draw.fill(x, y, x + 220, y + 75, 0xD9161B22);
        draw.fill(x, y, x + 220, y + 2, 0xFFF04B26);
        String speed = Integer.toString((int) Math.round(displayedSpeed));
        boolean russian = MenuDescriptionLocalizer.isRussian();
        Fonts.getSize(10, Fonts.Type.INTER_SEMI).drawString(hudMatrices, "PITBIKE", x + 10, y + 10, 0xFFB9C2CF);
        Fonts.getSize(32, Fonts.Type.INTER_SEMI).drawString(hudMatrices, speed, x + 10, y + 30, 0xFFFFFFFF);
        Fonts.getSize(11, Fonts.Type.INTER_SEMI).drawString(hudMatrices,
                russian ? "км/ч" : "km/h", x + 64, y + 37, 0xFF8F9BAB);
        int rpm = Math.round(bike.getEngineRpm() / 100) * 100;
        Fonts.getSize(12, Fonts.Type.INTER_SEMI).drawString(hudMatrices, rpm + " RPM", x + 100, y + 32, 0xFFB9C2CF);
        String gear = manual ? bike.getGear() == 0 ? "N" : Integer.toString(bike.getGear()) : "AUTO";
        Fonts.getSize(9, Fonts.Type.INTER_SEMI).drawString(hudMatrices,
                russian ? "ПЕРЕДАЧА" : "GEAR", x + 170, y + 10, 0xFF8F9BAB);
        Fonts.getSize(manual ? 28 : 14, Fonts.Type.INTER_SEMI).drawString(hudMatrices,
                gear, x + 175, y + 31, bike.getGear() == 0 && manual ? 0xFF70CF9D : 0xFFFFFFFF);
        int filled = MathHelper.clamp(Math.round(bike.getEngineRpm() / 9500 * 20), 0, 20);
        for (int i = 0; i < 20; i++) {
            int color = i >= filled ? 0xFF303844 : i < 13 ? 0xFF70CF9D : i < 17 ? 0xFFF1C75B : 0xFFEF6653;
            draw.fill(x + 10 + i * 10, y + 49, x + 18 + i * 10, y + 55, color);
        }
        String hint = manual ? downBind + " - / " + upBind + " +     N  1  2  3  4"
                : russian ? "АВТОМАТИЧЕСКИЙ ПРИВОД" : "AUTOMATIC DRIVE";
        Fonts.getSize(10, Fonts.Type.INTER_SEMI).drawString(hudMatrices,
                StringUtil.ellipsize(hint, 200, 10), x + 10, y + 66, 0xFF8F9BAB);
    }

    private record Track(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int born) {}
}
