package ru.recoin.implement.features.modules.movement.pitbike;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class VehicleNetwork implements ModInitializer {
    private static final Map<UUID, EnumMap<BikeModel, PitBikeEntity>> GARAGES = new HashMap<>();
    private static final Map<UUID, Long> LAST_SPAWN = new HashMap<>();

    public enum Action { MOUNT, PARK_ALL, CLEAR, DOORS, HOOD, BOUNCE, SHIFT }

    public record Request(Action action, int argument) implements CustomPayload {
        public static final Id<Request> ID = new Id<>(Identifier.of("insidethesystem", "vehicle_request_v1"));
        public static final PacketCodec<RegistryByteBuf, Request> CODEC = PacketCodec.ofStatic(
                (buf, value) -> {
                    buf.writeEnumConstant(value.action());
                    buf.writeVarInt(value.argument());
                },
                buf -> new Request(buf.readEnumConstant(Action.class), buf.readVarInt()));

        @Override public Id<Request> getId() { return ID; }
    }

    @Override
    public void onInitialize() {
        PitBikeRegistry.initialize();
        register();
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Request.ID, Request.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Request.ID, (request, context) ->
                context.server().execute(() -> handle(context.player(), request)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                server.execute(() -> clear(handler.player.getUuid())));
    }

    private static void clear(UUID owner) {
        var garage = GARAGES.remove(owner);
        if (garage != null) garage.values().forEach(PitBikeEntity::discard);
        LAST_SPAWN.remove(owner);
    }

    private static void handle(ServerPlayerEntity player, Request request) {
        if (player.isRemoved() || player.isSpectator() || !player.isAlive()) return;
        UUID owner = player.getUuid();
        if (request.action() == Action.CLEAR) {
            clear(owner);
            return;
        }
        ServerWorld world = (ServerWorld) player.getEntityWorld();
        var garage = GARAGES.computeIfAbsent(owner, ignored -> new EnumMap<>(BikeModel.class));
        garage.values().removeIf(car -> {
            if (car.isRemoved()) return true;
            if (car.getEntityWorld() == world) return false;
            car.discard();
            return true;
        });
        switch (request.action()) {
            case MOUNT, PARK_ALL -> {
                long now = world.getTime();
                Long last = LAST_SPAWN.get(owner);
                if (last != null && now - last >= 0 && now - last < 10) return;
                LAST_SPAWN.put(owner, now);
                if (request.action() == Action.PARK_ALL) {
                    for (BikeModel model : BikeModel.values()) spawn(player, world, garage, model, false);
                } else if (!player.hasVehicle() && request.argument() >= 0 && request.argument() < BikeModel.values().length) {
                    spawn(player, world, garage, BikeModel.byId(request.argument()), true);
                }
            }
            case DOORS, HOOD, BOUNCE -> {
                PitBikeEntity car = null;
                double closest = 25;
                for (PitBikeEntity candidate : garage.values()) {
                    double distance = player.squaredDistanceTo(candidate);
                    if (!candidate.model().car() || distance > closest || candidate.hasPassengers() && candidate.getFirstPassenger() != player) continue;
                    car = candidate;
                    closest = distance;
                    if (player.getVehicle() == candidate) break;
                }
                if (car != null) car.useCarAction(player, PitBikeEntity.CarAction.valueOf(request.action().name()));
            }
            case SHIFT -> {
                if (player.getVehicle() instanceof PitBikeEntity car && garage.containsValue(car)
                        && car.canShift() && Math.abs(request.argument()) == 1)
                    car.setGear(car.getGear() + request.argument());
            }
            default -> { }
        }
    }

    private static void spawn(ServerPlayerEntity player, ServerWorld world, EnumMap<BikeModel, PitBikeEntity> garage,
                              BikeModel model, boolean mount) {
        PitBikeEntity vehicle = garage.get(model);
        if (vehicle == null) {
            Vec3d pos = mount ? player.getEntityPos() : parkingSpot(player, model);
            if (!world.isChunkLoaded(net.minecraft.util.math.BlockPos.ofFloored(pos))) return;
            vehicle = new PitBikeEntity(PitBikeRegistry.TYPE, world);
            vehicle.setModel(model);
            vehicle.markNetworkVehicle();
            vehicle.refreshPositionAndAngles(pos.x, pos.y, pos.z, player.getYaw(), 0);
            if (!world.isSpaceEmpty(vehicle, vehicle.getBoundingBox()) || !world.spawnEntity(vehicle)) {
                if (mount) player.sendMessage(Text.literal("Нет места для транспорта"), true);
                return;
            }
            garage.put(model, vehicle);
        }
        if (mount && !vehicle.hasPassengers() && player.squaredDistanceTo(vehicle) <= 25) player.startRiding(vehicle);
        else if (mount) player.sendMessage(Text.literal("Подойдите к свободному транспорту ближе"), true);
    }

    public static Vec3d parkingSpot(net.minecraft.entity.Entity player, BikeModel model) {
        double yaw = Math.toRadians(player.getYaw());
        double side = (model.ordinal() - 1.5) * 1.65;
        double forward = 3;
        if (model.car()) {
            int slot = model.ordinal() - BikeModel.M3.ordinal();
            side = (slot % 3 - 1) * 4.5;
            forward = 8 + (slot / 3) * 6;
        }
        return player.getEntityPos().add(Math.cos(yaw) * side - Math.sin(yaw) * forward, 0,
                Math.sin(yaw) * side + Math.cos(yaw) * forward);
    }
}
