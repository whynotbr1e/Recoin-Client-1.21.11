package ru.recoin.implement.features.modules.movement;

import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class Timer extends Module {
    private static final long CHARGE_NANOS = 1_250_000_000L;
    private static final long BOOST_NANOS = 2_400_000_000L;
    private static volatile float rate = 1.0F;
    private final Queue<CommonPongC2SPacket> delayedPongs = new ConcurrentLinkedQueue<>();
    private transient boolean active;
    private transient boolean boosting;
    private transient boolean airborne;
    private transient int jumps;
    private transient int groundTicks;
    private transient long phaseStart;

    public Timer() {
        super("Timer", "Timer", ModuleCategory.MOVEMENT);
    }

    public static float getRate() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player == null || client.world == null ? 1.0F : rate;
    }

    @Override
    public void activate() {
        stopCycle();
        super.activate();
    }

    @Override
    public void deactivate() {
        stopCycle();
        super.deactivate();
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null || !moving()) {
            stopCycle();
            return;
        }
        long now = System.nanoTime();
        if (!active) {
            active = true;
            beginCharging();
        } else if (!boosting && now - phaseStart >= CHARGE_NANOS) {
            beginBoosting();
        } else if (boosting && now - phaseStart >= BOOST_NANOS) {
            beginCharging();
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) {
            stopCycle();
        } else if (active && boosting) {
            if (mc.player.isOnGround()) {
                if (airborne) {
                    airborne = false;
                    jumps++;
                }
            } else {
                airborne = true;
                if (jumps >= 4 && mc.player.getVelocity().y <= 0.0D) beginCharging();
            }
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (mc.player != null && boosting && event.forward() != 0 || mc.player != null && boosting && event.sideways() != 0) {
            groundTicks = mc.player.isOnGround() ? groundTicks + 1 : 0;
            mc.player.setSprinting(true);
            if (groundTicks > 0) event.setJumping(true);
        } else {
            groundTicks = 0;
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!active) return;
        if (event.isSend() && event.getPacket() instanceof CommonPongC2SPacket pong) {
            delayedPongs.add(pong);
            event.cancel();
        } else if (event.isReceive() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
            mc.execute(() -> {
                if (isState()) beginCharging();
            });
        }
    }

    private boolean moving() {
        return mc.options.forwardKey.isPressed() || mc.options.backKey.isPressed()
                || mc.options.leftKey.isPressed() || mc.options.rightKey.isPressed();
    }

    private void beginCharging() {
        flushPongs();
        boosting = false;
        airborne = false;
        jumps = 0;
        groundTicks = 0;
        phaseStart = System.nanoTime();
        rate = 0.05F;
    }

    private void beginBoosting() {
        boosting = true;
        airborne = false;
        jumps = 0;
        groundTicks = 0;
        phaseStart = System.nanoTime();
        rate = 1.7F;
    }

    private void stopCycle() {
        flushPongs();
        active = false;
        boosting = false;
        airborne = false;
        jumps = 0;
        groundTicks = 0;
        phaseStart = 0L;
        rate = 1.0F;
    }

    private void flushPongs() {
        if (mc.getNetworkHandler() == null) {
            delayedPongs.clear();
            return;
        }
        CommonPongC2SPacket pong;
        while ((pong = delayedPongs.poll()) != null) {
            mc.getNetworkHandler().getConnection().send(pong, null);
        }
    }
}
