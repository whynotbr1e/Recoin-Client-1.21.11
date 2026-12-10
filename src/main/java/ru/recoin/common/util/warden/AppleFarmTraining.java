package ru.recoin.common.util.warden;

import net.minecraft.util.math.Vec3d;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.IntConsumer;

/** Records manual approaches to farm blocks; validation keeps whole approaches separate. */
public final class AppleFarmTraining {
    public static final int MIN_SAMPLES = 300;
    public static final int MIN_APPROACHES = 10;
    private static final int MAGIC = 0x41465032;
    private static final int MAX_SAMPLES = 20_000;
    private record View(float yaw, float pitch, Vec3d eye) {}
    private record Sample(int approach, float[] features, float yaw, float pitch) {}
    public record Result(AppleFarmRotationModel model, int samples, float errorDegrees) {}
    private final ArrayList<Sample> samples = new ArrayList<>();
    private final ArrayList<View> views = new ArrayList<>();
    private int nextApproach;
    private long tick, lastRecordedTick = -1;

    public static AppleFarmTraining open(Path file) throws IOException {
        var recording = new AppleFarmTraining();
        if (!Files.exists(file)) return recording;
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            if (in.readInt() != MAGIC) throw new IOException("Неизвестный формат записи");
            int count = in.readInt();
            recording.nextApproach = in.readInt();
            if (count < 0 || count > MAX_SAMPLES || recording.nextApproach < 0
                    || recording.nextApproach == Integer.MAX_VALUE) throw new IOException("Повреждённая запись");
            for (int i = 0; i < count; i++) {
                int group = in.readInt();
                if (group < 0 || group >= recording.nextApproach) throw new IOException("Повреждённый номер наведения");
                float[] features = new float[6];
                for (int j = 0; j < features.length; j++) features[j] = finite(in.readFloat());
                recording.samples.add(new Sample(group, features, finite(in.readFloat()), finite(in.readFloat())));
            }
            if (in.read() != -1) throw new IOException("Лишние данные в записи");
        }
        return recording;
    }

    private static float finite(float value) throws IOException {
        if (!Float.isFinite(value) || Math.abs(value) > 100) throw new IOException("Некорректные углы в записи");
        return value;
    }

    public int size() { return samples.size(); }
    public int revision() { return nextApproach; }
    public int approaches() { return (int) samples.stream().map(Sample::approach).distinct().count(); }
    public void discardPending() { views.clear(); }

    public void tick(float yaw, float pitch, Vec3d eye) {
        tick++;
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch) || !Double.isFinite(eye.x)
                || !Double.isFinite(eye.y) || !Double.isFinite(eye.z)) { discardPending(); return; }
        if (!views.isEmpty()) {
            var previous = views.getLast();
            if (Math.abs(wrap(yaw - previous.yaw)) > 100 || Math.abs(pitch - previous.pitch) > 80
                    || eye.squaredDistanceTo(previous.eye) > 4) views.clear();
        }
        views.add(new View(yaw, pitch, eye));
        if (views.size() > 20) views.removeFirst();
    }

    public void record(Vec3d point) {
        if (tick == lastRecordedTick || views.size() < 6 || nextApproach == Integer.MAX_VALUE) return;
        lastRecordedTick = tick;
        var added = new ArrayList<Sample>();
        boolean moved = false;
        for (int i = 2; i < views.size() - 1; i++) {
            View view = views.get(i), before = views.get(i - 1), earlier = views.get(i - 2), after = views.get(i + 1);
            Vec3d delta = point.subtract(view.eye);
            float wantedYaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90;
            float wantedPitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z)));
            float yaw = wrap(after.yaw - view.yaw), pitch = after.pitch - view.pitch;
            float errYaw = wrap(wantedYaw - view.yaw), errPitch = wantedPitch - view.pitch;
            if (Math.abs(errYaw) > 90 || Math.abs(yaw) > 90 || Math.abs(pitch) > 80) continue;
            moved |= Math.hypot(yaw, pitch) > 0.05;
            added.add(new Sample(nextApproach, AppleFarmRotationModel.features(errYaw, errPitch,
                    new AppleFarmRotationModel.Step(wrap(view.yaw - before.yaw), view.pitch - before.pitch),
                    new AppleFarmRotationModel.Step(wrap(before.yaw - earlier.yaw), before.pitch - earlier.pitch)),
                    yaw / 10, pitch / 10));
        }
        views.clear(); // Held use/mining cannot duplicate the same approach on following ticks.
        if (!moved || added.isEmpty()) return;
        nextApproach++;
        samples.addAll(added);
        if (samples.size() > MAX_SAMPLES) samples.subList(0, samples.size() - MAX_SAMPLES).clear();
    }

    public void save(Path file) throws IOException {
        atomicWrite(file, out -> {
            out.writeInt(MAGIC); out.writeInt(samples.size()); out.writeInt(nextApproach);
            for (Sample sample : samples) {
                out.writeInt(sample.approach);
                for (float value : sample.features) out.writeFloat(value);
                out.writeFloat(sample.yaw); out.writeFloat(sample.pitch);
            }
        });
    }

    @FunctionalInterface private interface Writer { void write(DataOutputStream out) throws IOException; }
    private static void atomicWrite(Path file, Writer writer) throws IOException {
        Path destination = file.toAbsolutePath();
        Files.createDirectories(destination.getParent());
        Path temporary = Files.createTempFile(destination.getParent(), ".applefarm-", ".tmp");
        try {
            try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temporary)))) { writer.write(out); }
            try { Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }

    public static Result train(Path recording, Path destination, IntConsumer progress) throws IOException {
        var data = open(recording);
        if (data.size() < MIN_SAMPLES || data.approaches() < MIN_APPROACHES)
            throw new IOException("Нужно минимум 300 примеров и 10 отдельных наведений. Запиши ещё несколько циклов фарма.");
        var groups = data.samples.stream().map(Sample::approach).distinct().sorted().toList();
        int split = groups.get(Math.max(1, groups.size() * 4 / 5));
        var training = new ArrayList<>(data.samples.stream().filter(s -> s.approach < split).toList());
        var validation = data.samples.stream().filter(s -> s.approach >= split).toList();
        var model = new AppleFarmRotationModel();
        var random = new Random(20261210);
        float[][] p = model.parameters();
        for (int layer : new int[]{0, 2, 4}) {
            double scale = Math.sqrt(1.0 / (layer == 0 ? 6 : 32));
            for (int i = 0; i < p[layer].length; i++) p[layer][i] = (float) (random.nextGaussian() * scale);
        }
        p[5][2] = p[5][3] = -5;
        var best = new AppleFarmRotationModel();
        double bestError = Double.POSITIVE_INFINITY;
        int epochs = Math.clamp(150_000 / training.size(), 12, 60);
        for (int epoch = 0; epoch < epochs; epoch++) {
            Collections.shuffle(training, random);
            float rate = 0.003F * (1 - 0.7F * epoch / epochs);
            for (Sample sample : training) trainSample(p, sample, rate);
            double error = error(model, validation);
            if (error < bestError) {
                bestError = error;
                for (int i = 0; i < p.length; i++) System.arraycopy(p[i], 0, best.parameters()[i], 0, p[i].length);
            }
            progress.accept((epoch + 1) * 100 / epochs);
        }
        if (!Double.isFinite(bestError)) throw new IOException("Обучение не сошлось. Предыдущая модель сохранена.");
        double baseline = validation.stream().mapToDouble(s -> s.yaw * s.yaw + s.pitch * s.pitch).average().orElse(0);
        if (bestError >= baseline) throw new IOException("Модель не улучшила наведение на проверке. Запиши больше разных движений; прежняя модель сохранена.");
        float degrees = (float) (Math.sqrt(bestError) * 10);
        atomicWrite(destination, out -> best.write(out, degrees, data.size()));
        return new Result(best, data.size(), degrees);
    }

    private static double error(AppleFarmRotationModel model, List<Sample> samples) {
        double sum = 0;
        var p = model.parameters();
        for (Sample s : samples) {
            float[] a = AppleFarmRotationModel.layer(s.features, p[0], p[1], true);
            float[] b = AppleFarmRotationModel.layer(a, p[2], p[3], true);
            float[] out = AppleFarmRotationModel.layer(b, p[4], p[5], false);
            sum += Math.pow(out[0] - s.yaw, 2) + Math.pow(out[1] - s.pitch, 2);
        }
        return sum / samples.size();
    }

    private static void trainSample(float[][] p, Sample s, float rate) {
        float[] a = AppleFarmRotationModel.layer(s.features, p[0], p[1], true);
        float[] b = AppleFarmRotationModel.layer(a, p[2], p[3], true);
        float[] out = AppleFarmRotationModel.layer(b, p[4], p[5], false);
        float[] d = {clip(out[0] - s.yaw), clip(out[1] - s.pitch)};
        float[] db = new float[32], da = new float[32];
        for (int j = 0; j < 32; j++) {
            for (int k = 0; k < 2; k++) db[j] += d[k] * p[4][k * 32 + j];
            db[j] *= 1 - b[j] * b[j];
        }
        for (int j = 0; j < 32; j++) {
            for (int k = 0; k < 32; k++) da[j] += db[k] * p[2][k * 32 + j];
            da[j] *= 1 - a[j] * a[j];
        }
        update(p[4], p[5], b, d, rate);
        update(p[2], p[3], a, db, rate);
        update(p[0], p[1], s.features, da, rate);
    }

    private static void update(float[] weights, float[] bias, float[] input, float[] delta, float rate) {
        for (int i = 0; i < delta.length; i++) {
            bias[i] -= rate * clip(delta[i]);
            for (int j = 0; j < input.length; j++) weights[i * input.length + j] -= rate * clip(delta[i] * input[j]);
        }
    }
    private static float clip(float value) { return Math.clamp(value, -1, 1); }
    private static float wrap(float degrees) { return (float) (degrees - Math.floor((degrees + 180) / 360) * 360); }
}
