package ru.recoin.implement.features.modules.movement.pitbike;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;

public final class BikeAudio {
    private PitBikeEntity current;
    private final Motor[] layers = new Motor[3];
    private int gear;
    private double previousY;
    private boolean grounded;

    private static SoundEvent event(String name) {
        return SoundEvent.of(Identifier.of("recoin", "bike." + name));
    }

    private void play(String name, float volume) {
        MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.ui(event(name), current.model().pitch, volume));
    }

    public void tick(PitBikeEntity bike) {
        if (bike != current) {
            if (current != null && current.getEntityWorld() == MinecraftClient.getInstance().world && !current.isRemoved())
                play("stop", .38F);
            stop();
            if (bike == null) return;
            current = bike;
            gear = bike.getGear();
            grounded = bike.isOnGround();
            previousY = 0;
            play("start", .5F);
            layers[0] = new Motor(bike, "idle", 1620);
            layers[1] = new Motor(bike, "drive", 4980);
            layers[2] = new Motor(bike, "rev", 8160);
            for (Motor layer : layers) MinecraftClient.getInstance().getSoundManager().play(layer);
        }
        if (bike == null) return;
        if (gear != bike.getGear()) play("shift", .39F);
        if (bike.isOnGround() && !grounded && previousY < -.14)
            play("landing", (float) Math.min(.75, -previousY));
        previousY = bike.getVelocity().y;
        grounded = bike.isOnGround();
        gear = bike.getGear();
    }

    public void stop() {
        for (int i = 0; i < layers.length; i++) {
            if (layers[i] != null) MinecraftClient.getInstance().getSoundManager().stop(layers[i]);
            layers[i] = null;
        }
        current = null;
    }

    private static final class Motor extends MovingSoundInstance {
        private final PitBikeEntity bike;
        private final int base;
        Motor(PitBikeEntity bike, String name, int base) {
            super(event(name), SoundCategory.PLAYERS, Random.create());
            this.bike = bike;
            this.base = base;
            repeat = true;
            volume = .001F;
            tick();
        }

        @Override public void tick() {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.player.getVehicle() != bike || bike.isRemoved()) {
                setDone();
                return;
            }
            x = bike.getX(); y = bike.getY() + .6; z = bike.getZ();
            float rpm = Math.max(1350, bike.getEngineRpm());
            float mid = MathHelper.clamp((rpm - 2450) / 700, 0, 1);
            float high = MathHelper.clamp((rpm - 5300) / 1450, 0, 1);
            float gain = base == 1620 ? 1 - mid : base == 4980 ? mid - high : high;
            volume = Math.max(.001F, gain * (.29F + .22F * bike.getThrottle()));
            pitch = MathHelper.clamp(rpm / base * bike.model().pitch, .5F, 2F);
        }
    }
}
