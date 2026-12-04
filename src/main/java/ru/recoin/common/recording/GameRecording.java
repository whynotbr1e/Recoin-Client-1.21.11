package ru.recoin.common.recording;

import com.mojang.logging.LogUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.misc.SelfDestruct;
import ru.recoin.implement.features.modules.render.Hud;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class GameRecording {
    public static final GameRecording INSTANCE = new GameRecording();
    private static final int WIDTH = 854;
    private static final int HEIGHT = 480;
    private static final int FPS = 15;
    private static final long FRAME_INTERVAL = TimeUnit.SECONDS.toNanos(1) / FPS;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd_HH-mm-ss");

    private final ExecutorService captureWorker = worker("Recoin recording encoder");
    private final ExecutorService folderWorker = worker("Recoin recording folder");
    private final AtomicBoolean framePending = new AtomicBoolean();
    private volatile State state = State.IDLE;
    private volatile boolean closing;
    private long nextFrame;
    private Clip recording;

    public enum State { IDLE, RECORDING, SAVING }

    private GameRecording() {}

    public State state() {
        return state;
    }

    public void start(MinecraftClient client) {
        if (state != State.IDLE || closing) return;
        nextFrame = 0L;
        state = State.RECORDING;
        long start = System.nanoTime();
        captureWorker.execute(() -> recording = new Clip(directory(client), fileName("recording"), start));
        notify(client, "Запись включена", true);
    }

    public void stop(MinecraftClient client) {
        if (state != State.RECORDING || closing) return;
        state = State.SAVING;
        long end = System.nanoTime();
        captureWorker.execute(() -> finishRecording(client, end));
        notify(client, "Запись выключена", false);
    }

    public void openFolder(MinecraftClient client) {
        if (closing) return;
        folderWorker.execute(() -> {
            try {
                Util.getOperatingSystem().open(Files.createDirectories(directory(client)));
            } catch (IOException failure) {
                reportFailure(client, "Не удалось открыть папку записей", failure);
            }
        });
    }

    public void capture(MinecraftClient client) {
        if (state != State.RECORDING || closing || SelfDestruct.isLocked()) return;
        long now = System.nanoTime();
        if ((nextFrame != 0L && now - nextFrame < 0) || !framePending.compareAndSet(false, true)) return;
        nextFrame = nextFrame != 0L && now - nextFrame < FRAME_INTERVAL
                ? nextFrame + FRAME_INTERVAL : now + FRAME_INTERVAL;
        Framebuffer framebuffer = client.getFramebuffer();
        int divisor = captureDivisor(framebuffer.textureWidth, framebuffer.textureHeight);
        try {
            ScreenshotRecorder.takeScreenshot(framebuffer, divisor, image -> submitFrame(client, image, now));
        } catch (RuntimeException failure) {
            framePending.set(false);
            nextFrame = now + TimeUnit.SECONDS.toNanos(1);
            LOGGER.warn("Unable to capture a Minecraft frame", failure);
        }
    }

    private void submitFrame(MinecraftClient client, NativeImage image, long time) {
        try {
            captureWorker.execute(() -> encodeFrame(client, image, time));
        } catch (RejectedExecutionException stopped) {
            image.close();
            framePending.set(false);
        }
    }

    private void encodeFrame(MinecraftClient client, NativeImage image, long time) {
        try (image) {
            if (recording == null || time < recording.requestedStart) return;
            recording.add(new Frame(time, jpeg(image)));
        } catch (IOException | RuntimeException failure) {
            if (recording != null) {
                recording.abort(failure);
                recording = null;
                state = State.IDLE;
                reportFailure(client, "Запись прервана из-за ошибки", failure);
            } else {
                LOGGER.warn("Unable to encode a Minecraft frame", failure);
            }
        } finally {
            framePending.set(false);
        }
    }

    private void finishRecording(MinecraftClient client, long end) {
        Clip clip = recording;
        recording = null;
        try {
            if (clip == null) return;
            clip.finish(end);
            notify(client, clip.lastFile == null ? "Запись не содержит кадров"
                    : "Запись сохранена: " + clip.lastFile.getFileName(), null);
        } catch (IOException | RuntimeException failure) {
            clip.abort(failure);
            reportFailure(client, "Не удалось сохранить запись", failure);
        } finally {
            state = State.IDLE;
        }
    }

    public void shutdown(MinecraftClient client) {
        if (closing) return;
        closing = true;
        long end = System.nanoTime();
        captureWorker.execute(() -> finishRecording(client, end));
        folderWorker.shutdown();
        captureWorker.shutdown();
        await(captureWorker);
        await(folderWorker);
    }

    private static void await(ExecutorService worker) {
        try {
            worker.awaitTermination(4, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static byte[] jpeg(NativeImage image) throws IOException {
        int width = image.getWidth();
        int height = image.getHeight();
        BufferedImage source = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        source.setRGB(0, 0, width, height, image.copyPixelsArgb(), 0, width);
        BufferedImage target = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        float scale = Math.min((float) WIDTH / width, (float) HEIGHT / height);
        int drawWidth = Math.round(width * scale);
        int drawHeight = Math.round(height * scale);
        var graphics = target.createGraphics();
        try {
            graphics.setColor(Color.BLACK);
            graphics.fillRect(0, 0, WIDTH, HEIGHT);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source, (WIDTH - drawWidth) / 2, (HEIGHT - drawHeight) / 2, drawWidth, drawHeight, null);
        } finally {
            graphics.dispose();
        }
        var writer = ImageIO.getImageWritersByFormatName("JPEG").next();
        var output = new ByteArrayOutputStream(48 * 1024);
        try (var stream = new MemoryCacheImageOutputStream(output)) {
            writer.setOutput(stream);
            var settings = writer.getDefaultWriteParam();
            settings.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            settings.setCompressionQuality(0.70F);
            writer.write(null, new IIOImage(target, null, null), settings);
        } finally {
            writer.dispose();
        }
        return output.toByteArray();
    }

    private static int captureDivisor(int width, int height) {
        for (int divisor = 4; divisor >= 2; divisor--) {
            if (width / divisor >= WIDTH && height / divisor >= HEIGHT && width % divisor == 0 && height % divisor == 0) {
                return divisor;
            }
        }
        return 1;
    }

    private static Path directory(MinecraftClient client) {
        return client.runDirectory.toPath().resolve("recordings");
    }

    private static String fileName(String prefix) {
        return prefix + "-" + FILE_TIME.format(LocalDateTime.now()) + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static ExecutorService worker(String name) {
        return Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, name);
            thread.setDaemon(true);
            return thread;
        });
    }

    private static void reportFailure(MinecraftClient client, String message, Exception failure) {
        LOGGER.warn(message, failure);
        notify(client, message, null);
    }

    private static void notify(MinecraftClient client, String message, Boolean enabled) {
        if (INSTANCE.closing) return;
        client.execute(() -> {
            Text text = Text.literal(message);
            Hud hud = Hud.getInstance();
            if (hud == null || !hud.isState() || !hud.interfaceSettings.isSelected("Notifications")
                    || client.options.hudHidden || client.world == null) {
                client.getToastManager().add(SystemToast.create(client, SystemToast.Type.PERIODIC_NOTIFICATION,
                        Text.literal("Запись"), text));
            } else if (enabled != null) {
                Notifications.getInstance().addModuleSwitchList(text, 3000, null, enabled);
            } else {
                Notifications.getInstance().addList(text, 3500);
            }
        });
    }

    private record Frame(long time, byte[] data) {}

    private static final class Clip {
        private final Path directory;
        private final String name;
        private final long requestedStart;
        private long firstFrame;
        private long nextSlot;
        private byte[] previous;
        private MjpegVideo video;
        private int part;
        private Path currentFile;
        private Path lastFile;

        private Clip(Path directory, String name, long requestedStart) {
            this.directory = directory;
            this.name = name;
            this.requestedStart = requestedStart;
        }

        private void add(Frame frame) throws IOException {
            if (previous == null) {
                firstFrame = frame.time();
            } else {
                writeUntil((frame.time() - firstFrame) / FRAME_INTERVAL);
            }
            previous = frame.data();
        }

        private void finish(long end) throws IOException {
            if (previous == null) return;
            writeUntil(Math.max(nextSlot + 1, (end - firstFrame) / FRAME_INTERVAL));
            closePart();
        }

        private void writeUntil(long endSlot) throws IOException {
            long count = Math.min(endSlot - nextSlot, 2L * FPS);
            for (long slot = 0; slot < count; slot++) {
                if (video == null || !video.canAppend(previous.length)) {
                    closePart();
                    Files.createDirectories(directory);
                    part++;
                    currentFile = directory.resolve(name + (part == 1 ? "" : "-" + part) + ".avi");
                    video = new MjpegVideo(currentFile, WIDTH, HEIGHT, FPS);
                }
                video.frame(previous);
            }
            nextSlot = endSlot;
        }

        private void closePart() throws IOException {
            if (video == null) return;
            MjpegVideo finished = video;
            video = null;
            finished.close();
            lastFile = currentFile;
        }

        private void abort(Exception failure) {
            if (video == null) return;
            try {
                video.abort();
            } catch (IOException suppressed) {
                failure.addSuppressed(suppressed);
            } finally {
                video = null;
            }
        }
    }
}
