package ru.recoin.implement.features.modules.movement;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.entity.Entity;
import ru.recoin.implement.features.modules.movement.pitbike.VehicleNetwork;
import ru.recoin.implement.features.modules.movement.pitbike.VehicleShare;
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

import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;

import java.util.Comparator;
import java.util.UUID;
import java.util.EnumMap;
import ru.recoin.implement.features.modules.movement.pitbike.BikeAudio;
import ru.recoin.implement.features.modules.movement.pitbike.BikeGarageScreen;
import ru.recoin.implement.features.modules.movement.pitbike.BikeModel;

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
    private final BindSetting garage = new BindSetting("Гараж", "Выбор и парковка транспорта").setKey(GLFW.GLFW_KEY_G);
    private final BindSetting doors = new BindSetting("Двери", "Открыть или закрыть двери стоящей машины").setKey(GLFW.GLFW_KEY_B);
    private final BindSetting hood = new BindSetting("Капот", "Сесть на капот стоящей машины или вернуться за руль").setKey(GLFW.GLFW_KEY_H);
    private final BindSetting bounce = new BindSetting("Раскачка подвески", "Раскачать кузов и улучшить тягу на песке на малой скорости").setKey(GLFW.GLFW_KEY_J);
    private final BooleanSetting engineSounds = new BooleanSetting("Звуки мотора", "Запуск, обороты, передачи и подвеска").setValue(true);
    private final transient BikeAudio audio = new BikeAudio();
    private final BooleanSetting share = new BooleanSetting("Показывать транспорт через IRC",
            "Публикует состояние транспорта в общем IRC. Старые клиенты увидят служебные сообщения.").setValue(false);
    private final transient EnumMap<BikeModel, PitBikeEntity> local = new EnumMap<>(BikeModel.class);
    private final transient java.util.Map<BikeModel, UUID> fleet = new java.util.concurrent.ConcurrentHashMap<>();
    private transient net.minecraft.client.world.ClientWorld activeWorld;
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
        super("PITBIKE", "Vehicles", ModuleCategory.MOVEMENT);
        setup(garage, share, doors, hood, bounce, engineSounds, wheelieBind, topSpeed, acceleration, manualGears, gearUp, gearDown,
                dashboard, particles, tireTracks, handlebarView, cameraShake);
        for (var setting : settings()) {
            if (!(setting instanceof BindSetting)) {
                setting.setInternal(true);
                setting.setVisible(() -> false);
            }
        }
    }

    public static PitBike getInstance() { return Instance.get(PitBike.class); }

    @Override
    public String getVisibleName() {
        return MenuDescriptionLocalizer.isRussian() ? "Транспорт" : "Vehicles";
    }

    public String carControls() {
        return StringUtil.getBindName(doors.getKey()) + " Двери   " + StringUtil.getBindName(hood.getKey())
                + " Капот   " + StringUtil.getBindName(bounce.getKey()) + " Раскачка";
    }

    public boolean isHandlebarViewActive() {
        return isState() && handlebarView.isValue() && mc.options.getPerspective().isFirstPerson()
                && mc.player != null && mc.getCameraEntity() == mc.player
                && mc.player.getVehicle() instanceof PitBikeEntity bike && !bike.model().car();
    }

    public float getCameraShake() { return cameraShake.getValue(); }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (mc.player != null && event.isKeyDown(garage.getKey())) {
            mc.setScreen(new BikeGarageScreen(this));
            return;
        }
        PitBikeEntity.CarAction action = event.isKeyDown(doors.getKey()) ? PitBikeEntity.CarAction.DOORS
                : event.isKeyDown(hood.getKey()) ? PitBikeEntity.CarAction.HOOD
                : event.isKeyDown(bounce.getKey()) ? PitBikeEntity.CarAction.BOUNCE : null;
        if (action != null && mc.currentScreen == null) {
            if (applyCarAction(action)) return;
        }
        if (!manualGears.isValue() || mc.player == null
                || !(mc.player.getVehicle() instanceof PitBikeEntity bike) || !bike.canShift()) return;
        boolean clientSide = bike == clientBike;

        int change = event.isKeyDown(gearUp.getKey()) ? 1 : event.isKeyDown(gearDown.getKey()) ? -1 : 0;
        if (change == 0) return;
        if (!clientSide && bikeServer == null) {
            sendRemote(VehicleNetwork.Action.SHIFT, change);
            return;
        }
        if (!clientSide && mc.getServer() != bikeServer) return;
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

    private boolean sendRemote(VehicleNetwork.Action action, int argument) {
        if (mc.getNetworkHandler() == null || !ClientPlayNetworking.canSend(VehicleNetwork.Request.ID)) return false;
        ClientPlayNetworking.send(new VehicleNetwork.Request(action, argument));
        return true;
    }

    private boolean applyCarAction(PitBikeEntity.CarAction action) {
        MinecraftServer server = bikeServer;
        if (mc.player == null || mc.world == null) return false;
        if (server == null && sendRemote(VehicleNetwork.Action.valueOf(action.name()), 0)) return true;
        if (mc.getServer() != server) return false;
        PitBikeEntity car;
        if (mc.player.hasVehicle()) {
            if (!(mc.player.getVehicle() instanceof PitBikeEntity vehicle) || !vehicle.model().car()) return false;
            car = vehicle;
        } else {
            car = mc.world.getEntitiesByClass(PitBikeEntity.class, mc.player.getBoundingBox().expand(5),
                            vehicle -> vehicle.model().car() && !vehicle.hasPassengers() && (server != null || local.containsValue(vehicle)))
                    .stream().min(Comparator.comparingDouble(mc.player::squaredDistanceTo)).orElse(null);
            if (car == null) return false;
        }
        if (server == null) {
            if (!local.containsValue(car)) return false;
            car.useCarAction(mc.player, action);
            if (mc.player.getVehicle() == car) clientBike = car;
            return true;
        }
        UUID playerId = mc.player.getUuid();
        UUID carId = car.getUuid();
        int epoch = generation;
        server.execute(() -> {
            if (!isState() || generation != epoch) return;
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerId);
            if (player != null && ((ServerWorld) player.getEntityWorld()).getEntity(carId) instanceof PitBikeEntity vehicle)
                vehicle.useCarAction(player, action);
        });
        return true;
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (dashboard.isValue() && mc.player != null && mc.player.getVehicle() instanceof PitBikeEntity bike) {
            boolean oldHud = Render2DUtil.isHudDecorationActive();
            boolean oldGui = Render2DUtil.isGuiDecorationActive();
            Render2DUtil.setHudDecorationActive(true);
            Render2DUtil.setGuiDecorationActive(false);
            try {
                effects.drawDashboard(event, bike, manualGears.isValue(),
                    StringUtil.getBindName(gearDown.getKey()), StringUtil.getBindName(gearUp.getKey()), StringUtil.getBindName(garage.getKey()));
            } finally {
                Render2DUtil.setHudDecorationActive(oldHud);
                Render2DUtil.setGuiDecorationActive(oldGui);
            }
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (tireTracks.isValue()) effects.renderTracks(event);
    }

    @Override
    public void activate() {
        if (mc.player == null || mc.world == null) {
            mc.execute(() -> setState(false));
            return;
        }
        activeWorld = mc.world;
        bikeServer = mc.getServer();
        mc.setScreen(new BikeGarageScreen(this));
    }

    public boolean spawned(BikeModel model) {
        return local.containsKey(model) || fleet.containsKey(model);
    }

    public void spawnAll() {
        if (bikeServer == null && sendRemote(VehicleNetwork.Action.PARK_ALL, 0)) return;
        for (BikeModel model : BikeModel.values()) spawn(model, false);
    }

    private static PitBikeEntity create(Entity player, BikeModel model, boolean mount) {
        var pos = mount ? player.getEntityPos() : VehicleNetwork.parkingSpot(player, model);
        PitBikeEntity bike = new PitBikeEntity(PitBikeRegistry.TYPE, player.getEntityWorld());
        bike.setModel(model);
        bike.refreshPositionAndAngles(pos.x, pos.y, pos.z, player.getYaw(), 0);
        return bike;
    }

    private void notice(String message) {
        mc.execute(() -> Notifications.getInstance().addIconList(Text.literal(message), 2500L, "\uE07E", 0xFFFFB658));
    }

    public void spawn(BikeModel model, boolean mount) {
        if (!isState() || mc.player == null || mc.world == null || activeWorld != mc.world) return;
        if (mount && mc.player.hasVehicle()) {
            if (mc.player.getVehicle() instanceof PitBikeEntity ridden && ridden.model() == model) return;
            notice("Сначала слезьте с транспорта");
            return;
        }
        MinecraftServer server = bikeServer;
        int epoch = generation;
        if (server == null) {
            if (mount && sendRemote(VehicleNetwork.Action.MOUNT, model.ordinal())) return;
            PitBikeEntity bike = local.get(model);
            if (bike == null || bike.isRemoved()) {
                bike = create(mc.player, model, mount);
                if (!mount && !mc.world.isSpaceEmpty(bike, bike.getBoundingBox())) {
                    notice(model.title + " — нет места");
                    return;
                }
                bike.setId(CLIENT_BIKE_ID - model.ordinal());
                mc.world.addEntity(bike);
                local.put(model, bike);
            }
            if (mount) {
                if (mc.player.squaredDistanceTo(bike) > 25) notice("Подойдите к транспорту ближе");
                else if (mc.player.startRiding(bike, true, false)) clientBike = bike;
            }
            return;
        }
        UUID playerId = mc.player.getUuid();
        server.execute(() -> {
            if (generation != epoch || !isState()) return;
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerId);
            if (player == null || (mount && player.hasVehicle())) return;
            ServerWorld world = (ServerWorld) player.getEntityWorld();
            UUID id = fleet.get(model);
            PitBikeEntity bike = id != null && world.getEntity(id) instanceof PitBikeEntity existing ? existing : null;
            if (bike == null) {
                bike = create(player, model, mount);
                if (!mount && !world.isSpaceEmpty(bike, bike.getBoundingBox())) {
                    notice(model.title + " — нет места");
                    return;
                }
                if (!world.spawnEntity(bike)) { notice("Не удалось поставить " + model.title); return; }
                fleet.put(model, bike.getUuid());
            }
            if (mount) {
                if (player.squaredDistanceTo(bike) > 25) notice("Подойдите к транспорту ближе");
                else if (!player.startRiding(bike)) notice("Не удалось сесть в транспорт");
            }
        });
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (activeWorld != mc.world || bikeServer != mc.getServer()) {
            clearGarage();
            activeWorld = mc.world;
            bikeServer = mc.getServer();
        }
        local.values().removeIf(Entity::isRemoved);
        if (bikeServer == null) VehicleShare.publish(mc, local, share.isValue());
        PitBikeEntity ridden = mc.player != null && mc.player.getVehicle() instanceof PitBikeEntity bike ? bike : null;
        clientBike = ridden != null && local.containsValue(ridden) ? ridden : null;
        audio.tick(engineSounds.isValue() ? ridden : null);
        effects.tick(ridden, particles.isValue(), tireTracks.isValue());
        if (clientBike != null) {
            tickClientBike();
            return;
        }
        if (ridden != null && bikeServer == null && ClientPlayNetworking.canSend(VehicleNetwork.Request.ID)) {
            ridden.setManualTransmission(true);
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

    private void tickClientBike() {
        PitBikeEntity bike = clientBike;
        if (mc.player == null || mc.world == null || bike.isRemoved() || bike.getEntityWorld() != mc.world
                || mc.player.getVehicle() != bike || mc.options.sneakKey.isPressed()) {
            bike.setWheelieRequested(false);
            if (mc.player != null && mc.player.getVehicle() == bike) mc.player.stopRiding();
            clientBike = null;
            return;
        }
        bike.setManualTransmission(manualGears.isValue());
        bike.setDriveSettings(topSpeed.getValue(), acceleration.getValue());
        bike.setWheelieRequested(PlayerIntersectionUtil.isKey(wheelieBind));
        PlayerIntersectionUtil.sendPacketWithOutEvent(new PlayerMoveC2SPacket.Full(
                bike.getX(), bike.getY(), bike.getZ(), mc.player.getYaw(), mc.player.getPitch(),
                bike.isOnGround(), bike.horizontalCollision));
    }

    @Override
    public void deactivate() {
        clearGarage();
        activeWorld = null;
        bikeServer = null;
    }

    public void clearGarage() {
        VehicleShare.withdraw();
        if (bikeServer == null && activeWorld == mc.world) sendRemote(VehicleNetwork.Action.CLEAR, 0);
        generation++;
        effects.clear();
        audio.stop();
        clientBike = null;
        controlledBike = null;
        lastTopSpeed = lastAcceleration = -1;
        for (PitBikeEntity bike : local.values()) {
            if (mc.player != null && mc.player.getVehicle() == bike) mc.player.stopRiding();
            if (mc.world != null && mc.world.getEntityById(bike.getId()) == bike)
                mc.world.removeEntity(bike.getId(), Entity.RemovalReason.DISCARDED);
        }
        local.clear();
        MinecraftServer server = bikeServer;
        if (server != null && mc.getServer() == server) {
            server.execute(() -> {
                for (UUID id : fleet.values()) {
                    for (ServerWorld world : server.getWorlds()) {
                        if (world.getEntity(id) instanceof PitBikeEntity bike) {
                            bike.removeAllPassengers();
                            bike.discard();
                            break;
                        }
                    }
                }
                fleet.clear();
            });
        } else fleet.clear();
    }
}
