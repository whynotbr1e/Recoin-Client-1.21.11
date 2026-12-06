package celestial.core;

import celestial.event.EventTarget;
import celestial.event.Events;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;

public final class TpsTracker {
    private final float[] samples = new float[20];
    private int index;
    private long lastTime = -1L;

    public TpsTracker() {
        for (int i = 0; i < samples.length; i++) samples[i] = 20.0f;
    }

    @EventTarget
    public void onPacket(Events.PacketEvent event) {
        if (event.direction != Events.PacketEvent.Direction.RECEIVE) return;
        if (!(event.packet instanceof WorldTimeUpdateS2CPacket)) return;
        long now = System.currentTimeMillis();
        if (lastTime != -1L) {
            float elapsed = (now - lastTime) / 1000.0f;
            if (elapsed > 0.05f) {
                float tps = Math.max(0.0f, Math.min(20.0f, 20.0f / elapsed));
                samples[index % samples.length] = tps;
                index++;
            }
        }
        lastTime = now;
    }

    public float getTps() {
        float sum = 0f;
        for (float s : samples) sum += s;
        return sum / samples.length;
    }
}
