package ru.recoin.implement.features.modules.movement.pitbike;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.zip.GZIPInputStream;

record CarMesh(PitBikeMesh.Part body, PitBikeMesh.Part bodyGlass, PitBikeMesh.Part windshield,
               PitBikeMesh.Part[] doors, PitBikeMesh.Part[] doorGlass, PitBikeMesh.Part wheel) {
    enum Detail {
        FULL(""), MID("_mid"), FAR("_far");
        final String suffix;
        final EnumMap<BikeModel, CarMesh> cache = new EnumMap<>(BikeModel.class);
        Detail(String suffix) { this.suffix = suffix; }
    }

    static CarMesh of(BikeModel model, Detail detail) {
        return detail.cache.computeIfAbsent(model, key -> load(key, detail.suffix));
    }

    private static CarMesh load(BikeModel model, String suffix) {
        try (var resource = CarMesh.class.getResourceAsStream("/assets/recoin/models/" + model.asset + suffix + ".mesh.gz")) {
            if (resource == null) throw new IOException("Missing vehicle mesh: " + model.asset);
            try (var input = new DataInputStream(new BufferedInputStream(new GZIPInputStream(resource)))) {
                if (input.readInt() != 0x43415231) throw new IOException("Invalid CAR1 header");
                var body = PitBikeMesh.read(input);
                var glass = PitBikeMesh.read(input);
                var doors = new PitBikeMesh.Part[model.doorCount];
                var doorGlass = new PitBikeMesh.Part[model.doorCount];
                for (int i = 0; i < doors.length; i++) {
                    var part = PitBikeMesh.read(input);
                    doors[i] = part.glazing(false).smooth();
                    doorGlass[i] = part.glazing(true).smooth();
                }
                var mesh = new CarMesh(body.glazing(false).smooth(), body.glazing(true).smooth(), glass.glazing(true).smooth(),
                        doors, doorGlass, PitBikeMesh.read(input));
                if (input.read() != -1) throw new IOException("Unexpected trailing mesh data");
                return mesh;
            }
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    void draw(MatrixStack.Entry base, VertexConsumer out, PitBikeRenderer.State state, boolean translucent) {
        BikeModel model = state.model;
        MatrixStack.Entry chassis = base.copy();
        chassis.translate(0, -state.suspension + Math.abs(state.bounce) * .035F, 0);
        chassis.rotateAround(RotationAxis.POSITIVE_X.rotationDegrees(-state.terrainPitch * .48F), 0, model.radius, 0);
        chassis.rotateAround(RotationAxis.POSITIVE_Z.rotationDegrees(state.lean * .19F + state.bounce * 5), 0, model.radius, 0);
        if (translucent) {
            bodyGlass.draw(chassis, out, state.light);
            if (!state.cockpit) windshield.draw(chassis, out, state.light);
        } else {
            body.draw(chassis, out, state.light);
        }
        for (int i = 0; i < doors.length; i++) {
            int side = i % 2 == 0 ? -1 : 1;
            float hinge = i >= 2 ? -.15F : model.suv() ? .81F : .74F;
            var door = chassis.copy();
            door.rotateAround(RotationAxis.POSITIVE_Y.rotationDegrees(-side * 65F * state.doors),
                    side * model.width, model.hood, hinge);
            (translucent ? doorGlass[i] : doors[i]).draw(door, out, state.light);
        }
        if (translucent) return;
        for (int side = -1; side <= 1; side += 2) {
            for (int axle = -1; axle <= 1; axle += 2) {
                var tire = base.copy();
                tire.translate(side * (model.width - .108F), model.radius, axle * model.axle);
                if (axle > 0) tire.rotate(RotationAxis.POSITIVE_Y.rotationDegrees(-state.steering));
                if (side < 0) tire.rotate(RotationAxis.POSITIVE_Y.rotationDegrees(180));
                tire.rotate(RotationAxis.POSITIVE_X.rotation(side * state.wheelAngle));
                wheel.draw(tire, out, state.light);
            }
        }
    }
}
