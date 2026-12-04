package ru.recoin.common.util.audio;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Pointer;

import java.util.Locale;
import java.util.UUID;
import java.util.function.BooleanSupplier;

public final class SystemAudioCapture {
    private static final UUID CLSID_DEVICE_ENUMERATOR = UUID.fromString("BCDE0395-E52F-467C-8E3D-C4579291692E");
    private static final UUID IID_DEVICE_ENUMERATOR = UUID.fromString("A95664D2-9614-4F35-A746-DE8DB63617E6");
    private static final UUID IID_AUDIO_CLIENT = UUID.fromString("1CB9AD4C-DBFA-4C32-B178-C2F568A703B2");
    private static final UUID IID_CAPTURE_CLIENT = UUID.fromString("C8ADBD64-E71E-48A0-A4DE-185C395CD317");
    private static final int CLSCTX_ALL = 23;
    private static final int STREAM_LOOPBACK = 0x00020000;
    private static final int BUFFER_SILENT = 0x2;
    private static final long BUFFER_DURATION = 2_000_000L;
    private static final int FORMAT_PCM = 1;
    private static final int FORMAT_FLOAT = 3;
    private static final int FORMAT_EXTENSIBLE = 0xFFFE;
    private static final long POLL_MS = 8L;
    private static final long REOPEN_SILENT_MS = 5_000L;
    private static final long RETRY_MS = 3_000L;

    private final BooleanSupplier active;
    private volatile BassDetector detector;
    private volatile boolean running;

    public SystemAudioCapture(BooleanSupplier active) {
        this.active = active;
    }

    public static boolean isSupported() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    public synchronized void start() {
        if (running || !isSupported()) return;
        running = true;
        Thread thread = new Thread(this::run, "Recoin-AudioCapture");
        thread.setDaemon(true);
        thread.start();
    }

    public float level() {
        BassDetector current = detector;
        return current == null ? 0.0F : current.level();
    }

    private void run() {
        try {
            Function.getFunction("ole32", "CoInitializeEx").invokeInt(new Object[]{null, 0});
            while (active.getAsBoolean()) {
                try {
                    capture();
                } catch (RuntimeException | LinkageError ignored) {
                }
                silence();
                if (active.getAsBoolean()) sleep(RETRY_MS);
            }
        } catch (LinkageError ignored) {
        } finally {
            silence();
            running = false;
        }
    }

    private void silence() {
        BassDetector current = detector;
        if (current != null) current.silence();
    }

    private void capture() {
        Pointer enumerator = null;
        Pointer device = null;
        Pointer client = null;
        Pointer capture = null;
        Pointer format = null;
        try {
            Memory slot = new Memory(Native8.POINTER);
            check(Function.getFunction("ole32", "CoCreateInstance").invokeInt(new Object[]{
                    guid(CLSID_DEVICE_ENUMERATOR), null, CLSCTX_ALL, guid(IID_DEVICE_ENUMERATOR), slot}));
            enumerator = slot.getPointer(0);
            check(call(enumerator, 4, 0, 0, slot));
            device = slot.getPointer(0);
            check(call(device, 3, guid(IID_AUDIO_CLIENT), CLSCTX_ALL, null, slot));
            client = slot.getPointer(0);
            check(call(client, 8, slot));
            format = slot.getPointer(0);
            Sample sample = Sample.of(format);
            if (sample == null) return;
            int channels = format.getShort(2) & 0xFFFF;
            int rate = format.getInt(4);
            check(call(client, 3, 0, STREAM_LOOPBACK, BUFFER_DURATION, 0L, format, null));
            check(call(client, 14, guid(IID_CAPTURE_CLIENT), slot));
            capture = slot.getPointer(0);
            check(call(client, 10));
            BassDetector current = new BassDetector(rate);
            detector = current;
            pump(capture, current, sample, channels);
            call(client, 11);
        } finally {
            if (format != null) Function.getFunction("ole32", "CoTaskMemFree").invokeVoid(new Object[]{format});
            release(capture);
            release(client);
            release(device);
            release(enumerator);
        }
    }

    private void pump(Pointer capture, BassDetector current, Sample sample, int channels) {
        Memory data = new Memory(Native8.POINTER);
        Memory frames = new Memory(4);
        Memory flags = new Memory(4);
        long lastAudio = System.currentTimeMillis();
        while (active.getAsBoolean()) {
            check(call(capture, 5, frames));
            if (frames.getInt(0) == 0) {
                long silent = System.currentTimeMillis() - lastAudio;
                if (silent > 200L) current.silence();
                if (silent > REOPEN_SILENT_MS) return;
                sleep(POLL_MS);
                continue;
            }
            check(call(capture, 3, data, frames, flags, null, null));
            int count = frames.getInt(0);
            if ((flags.getInt(0) & BUFFER_SILENT) != 0) {
                for (int i = 0; i < count; i++) current.accept(0.0F);
            } else {
                Pointer buffer = data.getPointer(0);
                for (int i = 0; i < count; i++) {
                    float mixed = 0.0F;
                    for (int channel = 0; channel < channels; channel++) {
                        mixed += sample.read(buffer, (long) (i * channels + channel) * sample.bytes);
                    }
                    current.accept(mixed / channels);
                }
                lastAudio = System.currentTimeMillis();
            }
            check(call(capture, 4, count));
        }
    }

    private static int call(Pointer object, int index, Object... args) {
        Pointer table = object.getPointer(0);
        Function function = Function.getFunction(table.getPointer((long) index * Native8.POINTER), Function.ALT_CONVENTION);
        Object[] full = new Object[args.length + 1];
        full[0] = object;
        System.arraycopy(args, 0, full, 1, args.length);
        return function.invokeInt(full);
    }

    private static void release(Pointer object) {
        if (object != null) call(object, 2);
    }

    private static void check(int result) {
        if (result < 0) throw new IllegalStateException(Integer.toHexString(result));
    }

    private static Memory guid(UUID uuid) {
        Memory memory = new Memory(16);
        long high = uuid.getMostSignificantBits();
        long low = uuid.getLeastSignificantBits();
        memory.setInt(0, (int) (high >>> 32));
        memory.setShort(4, (short) (high >>> 16));
        memory.setShort(6, (short) high);
        for (int i = 0; i < 8; i++) memory.setByte(8L + i, (byte) (low >>> (56 - i * 8)));
        return memory;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static final class Native8 {
        private static final int POINTER = com.sun.jna.Native.POINTER_SIZE;
    }

    private enum Sample {
        FLOAT32(4) {
            @Override
            float read(Pointer buffer, long offset) {
                return buffer.getFloat(offset);
            }
        },
        PCM16(2) {
            @Override
            float read(Pointer buffer, long offset) {
                return buffer.getShort(offset) / 32768.0F;
            }
        },
        PCM32(4) {
            @Override
            float read(Pointer buffer, long offset) {
                return buffer.getInt(offset) / 2147483648.0F;
            }
        };

        final int bytes;

        Sample(int bytes) {
            this.bytes = bytes;
        }

        abstract float read(Pointer buffer, long offset);

        static Sample of(Pointer format) {
            int tag = format.getShort(0) & 0xFFFF;
            int bits = format.getShort(14) & 0xFFFF;
            if (tag == FORMAT_EXTENSIBLE) tag = format.getInt(24);
            if (tag == FORMAT_FLOAT && bits == 32) return FLOAT32;
            if (tag == FORMAT_PCM && bits == 16) return PCM16;
            if (tag == FORMAT_PCM && bits == 32) return PCM32;
            return null;
        }
    }
}
