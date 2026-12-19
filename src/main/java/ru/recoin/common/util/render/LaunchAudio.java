package ru.recoin.common.util.render;

import net.minecraft.util.Util;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioSystem;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class LaunchAudio {
    private static volatile boolean cancelled;
    private LaunchAudio() {}

    public static void stop() {
        cancelled = true;
    }

    public static void play(long startMs, float master) {
        if (master <= 0F) return;
        Thread.ofPlatform().daemon().name("Recoin intro audio").start(() -> {
            try (var resource = LaunchAudio.class.getResourceAsStream("/assets/recoin/sounds/launch.wav")) {
                if (resource == null) throw new IOException("Missing startup cue");
                try (var stream = AudioSystem.getAudioInputStream(new BufferedInputStream(resource));
                     var line = AudioSystem.getSourceDataLine(stream.getFormat())) {
                    byte[] data = stream.readAllBytes();
                    var samples = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
                    for (int i = 0; i < samples.limit(); i++) {
                        samples.put(i, (short) Math.round(samples.get(i) * master));
                    }
                    var format = stream.getFormat();
                    line.open(format, 4096);
                    // Device startup time is part of the visual timeline.
                    long elapsed = Math.max(0, Util.getMeasuringTimeMs() - startMs);
                    long skip = (long) (elapsed * format.getFrameRate() / 1000) * format.getFrameSize();
                    if (skip >= data.length || cancelled) return;
                    line.start();
                    for (int pos = (int) skip; pos < data.length && !cancelled;) {
                        int written = line.write(data, pos, Math.min(2048, data.length - pos));
                        if (written <= 0) break;
                        pos += written;
                    }
                    if (cancelled) line.flush();
                    else line.drain();
                }
            } catch (Exception ex) {
                LoggerFactory.getLogger(LaunchAudio.class).debug("Intro audio unavailable", ex);
            }
        });
    }
}
