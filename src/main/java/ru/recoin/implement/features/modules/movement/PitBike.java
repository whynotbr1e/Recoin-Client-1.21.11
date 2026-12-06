package ru.recoin.implement.features.modules.movement;

import net.minecraft.entity.Entity;
import net.minecraft.network.packet.c2s.play.BoatPaddleStateC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.VehicleMoveC2SPacket;
import net.minecraft.server.MinecraftServer;
import ru.recoin.implement.events.packet.PacketEvent;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.implement.features.modules.movement.pitbike.PitBikeEffects;
import ru.recoin.implement.features.modules.movement.pitbike.PitBikeEntity;
import ru.recoin.implement.features.modules.movement.pitbike.PitBikeRegistry;

import java.util.UUID;

public final class PitBike extends Module {
    private final BindSetting wheelieBind = new BindSetting("Wheelie Bind", "Hold to ride on the rear wheel").setKey(GLFW.GLFW_KEY_R);
    private final ValueSetting topSpeed = new ValueSetting("Bike Top Speed", "Maximum forward speed in blocks per tick").setValue(0.75F).range(0.2F, 1.2F).step(0.05F);
    private final ValueSetting acceleration = new ValueSetting("Bike Acceleration", "Throttle acceleration per tick").setValue(0.018F).range(0.005F, 0.04F).step(0.001F);
    private final BooleanSetting manualGears = new BooleanSetting("Bike Manual Gears", "Neutral and four forward gears. Brake, then hold back to reverse").setValue(true);
    private final BindSetting gearUp = new BindSetting("Bike Gear Up", "Shift up one gear").setKey(GLFW.GLFW_KEY_X);
    private final BindSetting gearDown = new BindSetting("Bike Gear Down", "Shift down one gear").setKey(GLFW.GLFW_KEY_Z);
    private final BooleanSetting dashboard = new BooleanSetting("Bike Dashboard", "Speed, engine RPM and selected gear").setValue(true);
    private final BooleanSetting particles = new BooleanSetting("Bike Particles", "Dust on land and splashes in water").setValue(true);
    private final BooleanSetting tireTracks = new BooleanSetting("Bike Tire Tracks", "Short-lived tire marks on solid ground").setValue(true);
    private final BooleanSetting handlebarView = new BooleanSetting("Bike Handlebar View", "First-person camera behind the handlebars with hands on the grips").setValue(true);
    private final ValueSetting cameraShake = new ValueSetting("Bike Camera Shake", "Subtle first-person vibration; zero disables vibration").setValue(0.35F).range(0, 1).step(0.05F);
    private final transient PitBikeEffects effects = new PitBikeEffects();
    private transient volatile UUID bikeId;
    private transient MinecraftServer bikeServer;
    private transient UUID controlledBike;
    private transient boolean lastWheelie;
    private transient boolean lastManual;
    private transient float lastTopSpeed = -1.0F;
    private transient float lastAcceleration = -1.0F;
    private transient volatile int generation;
    private static final int CLIENT_BIKE_ID = -1_759_000;
    private transient PitBikeEntity clientBike;

    public PitBike() {
        super("PITBIKE", "Pitbike", ModuleCategory.MOVEMENT);
        setup(wheelieBind, topSpeed, acceleration, manualGears, gearUp, gearDown,
                dashboard, particles, tireTracks, handlebarView, cameraShake);
    }

    public static PitBike getInstance() { return Instance.get(PitBike.class); }

    public boolean isHandlebarViewActive() {
        return isState() && handlebarView.isValue() && mc.options.getPerspective().isFirstPerson()
                && mc.player != null && mc.getCameraEntity() == mc.player
                && mc.player.getVehicle() instanceof PitBikeEntity;
    }

    public float getCameraShake() { return cameraShake.getValue(); }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (!manualGears.isValue() || mc.player == null
                || !(mc.player.getVehicle() instanceof PitBikeEntity bike) || !bike.canShift()) return;
        boolean clientSide = bike == clientBike;
        if (!clientSide && (bikeServer == null || mc.getServer() != bikeServer)) return;
        int change = event.isKeyDown(gearUp.getKey()) ? 1 : event.isKeyDown(gearDown.getKey()) ? -1 : 0;
        if (change == 0) return;
        int selected = net.minecraft.util.math.MathHelper.clamp(bike.getGear() + change, 0, 4);
        bike.setGear(selected);
        if (clientSide) return;
        UUID playerId = mc.player.getUuid(), vehicleId = bike.getUuid();
        int controlGeneration = generation;
        MinecraftServer server = bikeServer;
        server.execute(() -> {
            if (!isState() || generation != controlGeneration) return;
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerId);
            if (player != null && player.getVehicle() instanceof PitBikeEntity vehicle
                    && vehicle.getUuid().equals(vehicleId) && vehicle.canShift()) vehicle.setGear(selected);
        });
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (dashboard.isValue() && mc.player != null && mc.player.getVehicle() instanceof PitBikeEntity bike)
            effects.drawDashboard(event, bike, manualGears.isValue(),
                    StringUtil.getBindName(gearDown.getKey()), StringUtil.getBindName(gearUp.getKey()));
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (tireTracks.isValue()) effects.renderTracks(event);
    }

    @Override
    public void activate() {
        MinecraftServer server = mc.getServer();
        if (mc.player != null && mc.world != null && (!mc.isInSingleplayer() || server == null)) {
            spawnClientBike();
            return;
        }
        if (mc.player == null) {
            Notifications.getInstance().addIconList(Text.literal("PITBIKE: игрок не найден"),
                    3000L, "\uE07E", 0xFFFF4D57);
            mc.execute(() -> setState(false));
            return;
        }
        if (bikeServer != server) bikeId = null;
        bikeServer = server;
        int activation = ++generation;
        UUID parkedBike = bikeId;
        UUID playerId = mc.player.getUuid();
        server.execute(() -> {
            if (!isState() || generation != activation) return;
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerId);
            if (player == null || player.hasVehicle()) {
                mc.execute(() -> setState(false));
                return;
            }
            ServerWorld world = (ServerWorld) player.getEntityWorld();
            if (parkedBike != null && world.getEntity(parkedBike) instanceof PitBikeEntity parked
                    && !parked.isRemoved() && !parked.hasPassengers()) {
                player.startRiding(parked);
                return;
            }
            PitBikeEntity bike = new PitBikeEntity(PitBikeRegistry.TYPE, world);
            bike.setPosition(player.getX(), player.getY(), player.getZ());
            bike.setYaw(player.getYaw());
            if (world.spawnEntity(bike)) {
                bikeId = bike.getUuid();
                player.startRiding(bike);
            } else {
                mc.execute(() -> setState(false));
            }
        });
    }

    @EventHandler
    public void onTick(TickEvent event) {
        PitBikeEntity ridden = mc.player != null && mc.player.getVehicle() instanceof PitBikeEntity bike ? bike : null;
        effects.tick(ridden, particles.isValue(), tireTracks.isValue());
        if (clientBike != null) {
            tickClientBike();
            return;
        }
        if (mc.player == null || bikeServer == null || mc.getServer() != bikeServer) {
            controlledBike = null;
            lastWheelie = false;
            return;
        }
        if (!(mc.player.getVehicle() instanceof PitBikeEntity bike)) {
            controlledBike = null;
            lastWheelie = false;
            lastTopSpeed = lastAcceleration = -1.0F;
            return;
        }
        boolean wheelie = PlayerIntersectionUtil.isKey(wheelieBind);
        float speed = topSpeed.getValue();
        float throttle = acceleration.getValue();
        boolean manual = manualGears.isValue();
        bike.setManualTransmission(manual);
        bike.setDriveSettings(speed, throttle);
        bike.setWheelieRequested(wheelie);
        if (bike.getUuid().equals(controlledBike) && lastWheelie == wheelie
                && lastTopSpeed == speed && lastAcceleration == throttle && lastManual == manual) return;
        controlledBike = bike.getUuid();
        bikeId = controlledBike;
        lastWheelie = wheelie;
        lastTopSpeed = speed;
        lastAcceleration = throttle;
        lastManual = manual;
        UUID vehicleId = controlledBike;
        UUID playerId = mc.player.getUuid();
        MinecraftServer server = bikeServer;
        int controlGeneration = generation;
        server.execute(() -> {
            if (!isState() || generation != controlGeneration) return;
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerId);
            if (player != null && player.getVehicle() instanceof PitBikeEntity vehicle
                    && vehicle.getUuid().equals(vehicleId)) {
                vehicle.setDriveSettings(speed, throttle);
                vehicle.setManualTransmission(manual);
                vehicle.setWheelieRequested(wheelie);
            }
        });
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isSend() || clientBike == null || mc.player == null || mc.player.getVehicle() != clientBike) return;
        if (event.getPacket() instanceof PlayerMoveC2SPacket || event.getPacket() instanceof VehicleMoveC2SPacket
                || event.getPacket() instanceof BoatPaddleStateC2SPacket) {
            event.cancel();
        }
    }

    private void spawnClientBike() {
        if (mc.player.hasVehicle()) {
            mc.execute(() -> setState(false));
            return;
        }
        generation++;
        PitBikeEntity bike = new PitBikeEntity(PitBikeRegistry.TYPE, mc.world);
        bike.setId(CLIENT_BIKE_ID);
        bike.refreshPositionAndAngles(mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getYaw(), 0.0F);
        mc.world.addEntity(bike);
        if (!mc.player.startRiding(bike, true, false)) {
            mc.world.removeEntity(bike.getId(), Entity.RemovalReason.DISCARDED);
            mc.execute(() -> setState(false));
            return;
        }
        clientBike = bike;
    }

    private void tickClientBike() {
        PitBikeEntity bike = clientBike;
        if (mc.player == null || mc.world == null || bike.isRemoved() || bike.getEntityWorld() != mc.world
                || mc.player.getVehicle() != bike || mc.options.sneakKey.isPressed()) {
            removeClientBike();
            setState(false);
            return;
        }
        bike.setManualTransmission(manualGears.isValue());
        bike.setDriveSettings(topSpeed.getValue(), acceleration.getValue());
        bike.setWheelieRequested(PlayerIntersectionUtil.isKey(wheelieBind));
        PlayerIntersectionUtil.sendPacketWithOutEvent(new PlayerMoveC2SPacket.Full(
                bike.getX(), bike.getY(), bike.getZ(), mc.player.getYaw(), mc.player.getPitch(),
                bike.isOnGround(), bike.horizontalCollision));
    }

    private void removeClientBike() {
        PitBikeEntity bike = clientBike;
        clientBike = null;
        if (bike == null) return;
        if (mc.player != null && mc.player.getVehicle() == bike) mc.player.stopRiding();
        if (mc.world != null && bike.getEntityWorld() == mc.world) {
            mc.world.removeEntity(bike.getId(), Entity.RemovalReason.DISCARDED);
        }
    }

    @Override
    public void deactivate() {
        generation++;
        effects.clear();
        if (clientBike != null) {
            removeClientBike();
            return;
        }
        if (mc.player != null && mc.player.getVehicle() instanceof PitBikeEntity bike) bike.setWheelieRequested(false);
        releaseControls();
    }

    private void releaseControls() {
        UUID id = controlledBike != null ? controlledBike : bikeId;
        controlledBike = null;
        bikeId = null;
        lastWheelie = false;
        lastTopSpeed = lastAcceleration = -1.0F;
        MinecraftServer server = bikeServer;
        if (id == null || server == null || mc.getServer() != server) return;
        server.execute(() -> {
            for (ServerWorld world : server.getWorlds()) {
                if (world.getEntity(id) instanceof PitBikeEntity bike) {
                    if (bike.hasPassengers()) bike.removeAllPassengers();
                    bike.setWheelieRequested(false);
                    bike.discard();
                    break;
                }
            }
        });
    }
}
