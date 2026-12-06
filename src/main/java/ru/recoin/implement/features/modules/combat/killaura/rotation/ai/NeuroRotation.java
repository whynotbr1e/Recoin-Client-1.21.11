package ru.recoin.implement.features.modules.combat.killaura.rotation.ai;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.other.PythonLocator;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;

import java.io.BufferedWriter;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

public final class NeuroRotation {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final NeuroController CONTROLLER = new NeuroController();
    private static final NeuroController RETURN_CONTROLLER = new NeuroController();
    private static final String HEADER = "t,gcd,clean,yaw,pitch,dyaw,dpitch,has,tid,rx,ry,rz,bw,bh,dist,vis,on,atk,hp,ground,sprint\n";
    private static String profile = "default";
    private static NeuroModel model;
    private static BufferedWriter writer;
    private static boolean running;
    private static volatile boolean learning;
    private static volatile String status = "Нейро-модель не запущена";
    private static int targetId = Integer.MIN_VALUE;
    private static int attackTargetId = -1;
    private static int attackTick = -100;
    private static int tick;
    private static int recorded;
    private static int recentTargetTicks;
    private static float previousYaw;
    private static float previousPitch;
    private static boolean previousValid;
    private static boolean attacked;
    private static int returnTicks;

    private NeuroRotation() { }

    public static synchronized String startRecording(String requested) {
        if (writer != null) return "Запись уже идёт";
        if (learning) return "Дождись окончания обучения";
        String selected = sanitize(requested);
        try {
            Files.createDirectories(dataDirectory());
            Path path = dataDirectory().resolve(selected + ".csv");
            boolean empty = !Files.exists(path) || Files.size(path) == 0;
            writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            if (empty) writer.write(HEADER);
            profile = selected;
            running = false;
            model = null;
            CONTROLLER.reset();
            RETURN_CONTROLLER.reset();
            previousValid = false;
            attackTargetId = -1;
            attackTick = -100;
            attacked = false;
            recorded = 0;
            tick = 0;
            recentTargetTicks = 0;
            status = "Запись: " + selected;
            return "Запись ручного аима: " + path.toAbsolutePath();
        } catch (Exception error) {
            writer = null;
            status = "Ошибка записи: " + error.getMessage();
            return status;
        }
    }

    public static synchronized String stop() {
        if (writer != null) {
            try { writer.close(); } catch (Exception ignored) { }
            writer = null;
            status = "Сохранено " + recorded + " тиков: " + profile;
            return status;
        }
        running = false;
        model = null;
        targetId = Integer.MIN_VALUE;
        CONTROLLER.reset();
        RETURN_CONTROLLER.reset();
        status = learning ? "Обучение продолжается" : "Нейро-ротация остановлена";
        return status;
    }

    public static synchronized String run(String requested) {
        if (writer != null) return "Сначала останови запись";
        String selected = sanitizeModel(requested);
        try {
            NeuroModel loaded = NeuroModel.load(rootDirectory().resolve(selected + ".json"));
            if (loaded == null) return "Модель " + selected + " не найдена. Обучи её через .ai train и .ai learn";
            profile = selected;
            model = loaded;
            running = true;
            targetId = Integer.MIN_VALUE;
            CONTROLLER.reset();
            RETURN_CONTROLLER.reset();
            status = loaded.kind().toUpperCase(Locale.ROOT) + " запущена: " + selected + " (" + loaded.features() + " входов)";
            return status;
        } catch (Exception error) {
            status = "Ошибка модели: " + error.getMessage();
            return status;
        }
    }

    public static synchronized boolean ensureRunning() {
        if (running && model != null) return true;
        if (writer != null) return false;
        run(profile);
        return running && model != null;
    }

    public static synchronized Angle predict(Angle current, LivingEntity target) {
        if (model == null || MC.player == null) return current;
        Box box = ru.recoin.implement.features.modules.combat.BackTrack.boundingBox(target);
        Vec3d eyes = MC.player.getEyePos();
        Vec3d delta = box.getCenter().subtract(eyes);
        double flat = Math.max(Math.hypot(delta.x, delta.z), 0.05);
        float desiredYaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90;
        float desiredPitch = (float) -Math.toDegrees(Math.atan2(delta.y, flat));
        float widthYaw = Math.max((float) Math.toDegrees(Math.atan2(box.getLengthX() / 2, flat)), 0.5f);
        float widthPitch = Math.max((float) Math.toDegrees(Math.atan2(box.getLengthY() / 2, flat)), 0.5f);
        double distance = distance(eyes, box);
        if (targetId != target.getId()) {
            CONTROLLER.reset();
            targetId = target.getId();
        }
        RETURN_CONTROLLER.reset();
        returnTicks = 0;
        float error = 0.45f * model.error(ThreadLocalRandom.current().nextFloat());
        float[] step = CONTROLLER.step(model, current.getYaw(), current.getPitch(), desiredYaw, desiredPitch,
                widthYaw, widthPitch, distance, error, gcd(), 0.7f, 4, 1.1f,
                delta, MC.player.isOnGround(), MC.player.isSprinting());
        return new Angle(current.getYaw() + step[0], MathHelper.clamp(current.getPitch() + step[1], -90, 90));
    }

    public static synchronized Angle returnTo(Angle current, Angle desired) {
        if (model == null) return null;
        if (targetId != Integer.MIN_VALUE) {
            CONTROLLER.reset();
            targetId = Integer.MIN_VALUE;
            RETURN_CONTROLLER.reset();
            returnTicks = 0;
        }
        if (model.features() == NeuroModel.FEATURES) return null;
        float differenceYaw = MathHelper.wrapDegrees(desired.getYaw() - current.getYaw());
        float differencePitch = desired.getPitch() - current.getPitch();
        if (Math.abs(differenceYaw) <= Math.max(3, gcd()) && Math.abs(differencePitch) <= Math.max(3, gcd())) {
            RETURN_CONTROLLER.reset();
            returnTicks = 0;
            return null;
        }
        if (++returnTicks > 30) {
            RETURN_CONTROLLER.reset();
            return null;
        }
        float[] step = RETURN_CONTROLLER.step(model, current.getYaw(), current.getPitch(), desired.getYaw(),
                desired.getPitch(), 5, 15, 3, 0, gcd(), 0.7f, 4, 1.1f, Vec3d.ZERO, false, false);
        return new Angle(current.getYaw() + step[0], MathHelper.clamp(current.getPitch() + step[1], -90, 90));
    }

    public static synchronized void attacked() { CONTROLLER.attacked(); }

    public static synchronized void onAttack(AttackEvent event) {
        if (writer == null || !event.isPre() || !(event.getEntity() instanceof LivingEntity target)) return;
        attackTargetId = target.getId();
        attackTick = tick;
        attacked = true;
    }

    public static synchronized void tickRecording() {
        if (writer == null || MC.player == null || MC.world == null) return;
        tick++;
        float yaw = MC.player.getYaw();
        float pitch = MC.player.getPitch();
        float dyaw = previousValid ? MathHelper.wrapDegrees(yaw - previousYaw) : 0;
        float dpitch = previousValid ? pitch - previousPitch : 0;
        previousYaw = yaw;
        previousPitch = pitch;
        previousValid = true;
        LivingEntity target = recordingTarget();
        if (target != null) recentTargetTicks = 40;
        else if (recentTargetTicks-- <= 0) { attacked = false; return; }
        Box box = target == null ? null : target.getBoundingBox();
        Vec3d eyes = MC.player.getEyePos();
        Vec3d relative = box == null ? Vec3d.ZERO : box.getCenter().subtract(eyes);
        Aura aura = Aura.getInstance();
        int clean = aura == null || !aura.isState() ? 1 : 0;
        int on = box != null && rayHits(eyes, yaw, pitch, box) ? 1 : 0;
        int attack = attacked ? 1 : 0;
        attacked = false;
        try {
            writer.write(String.format(Locale.ROOT,
                    "%d,%.6f,%d,%.4f,%.4f,%.4f,%.4f,%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%d,%d,%d,%.1f,%d,%d%n",
                    tick, gcd(), clean, yaw, pitch, dyaw, dpitch, target == null ? 0 : 1,
                    target == null ? -1 : target.getId(), relative.x, relative.y, relative.z,
                    box == null ? 0 : box.getLengthX(), box == null ? 0 : box.getLengthY(),
                    box == null ? -1 : distance(eyes, box), target == null ? 0 : 1, on, attack,
                    target == null ? -1 : target.getHealth(), MC.player.isOnGround() ? 1 : 0, MC.player.isSprinting() ? 1 : 0));
            if (++recorded % 256 == 0) writer.flush();
        } catch (Exception error) {
            try { writer.close(); } catch (Exception ignored) { }
            writer = null;
            status = "Ошибка записи: " + error.getMessage();
        }
    }

    private static LivingEntity recordingTarget() {
        Vec3d eyes = MC.player.getEyePos();
        if (tick - attackTick <= 60 && MC.world.getEntityById(attackTargetId) instanceof LivingEntity target
                && target.isAlive() && distance(eyes, target.getBoundingBox()) <= 5) return target;
        LivingEntity nearest = null;
        double best = 5;
        for (Entity entity : MC.world.getEntities()) {
            if (!(entity instanceof LivingEntity target) || target == MC.player || !target.isAlive()) continue;
            double candidate = distance(eyes, target.getBoundingBox());
            if (candidate >= best) continue;
            best = candidate;
            nearest = target;
        }
        return nearest;
    }

    private static boolean rayHits(Vec3d eyes, float yaw, float pitch, Box box) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        Vec3d direction = new Vec3d(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
        return box.contains(eyes) || box.raycast(eyes, eyes.add(direction.multiply(5))).isPresent();
    }

    private static double distance(Vec3d point, Box box) {
        double x = Math.max(Math.max(box.minX - point.x, 0), point.x - box.maxX);
        double y = Math.max(Math.max(box.minY - point.y, 0), point.y - box.maxY);
        double z = Math.max(Math.max(box.minZ - point.z, 0), point.z - box.maxZ);
        return Math.sqrt(x * x + y * y + z * z);
    }

    private static float gcd() {
        double sensitivity = MC.options.getMouseSensitivity().getValue();
        double multiplier = sensitivity * 0.6 + 0.2;
        return (float) (multiplier * multiplier * multiplier * 1.2);
    }

    public static synchronized String learn(String requested) {
        if (learning) return "Обучение уже идёт";
        if (writer != null) return "Сначала останови запись";
        String selected = sanitize(requested);
        if (!Files.isRegularFile(dataDirectory().resolve(selected + ".csv"))) return "Нет записи " + selected + ".csv";
        profile = selected;
        learning = true;
        status = "Обучение " + selected + " запущено; подробности: .ai log";
        Thread thread = new Thread(() -> train(selected), "recoin-neuro-train");
        thread.setDaemon(true);
        thread.start();
        return status;
    }

    private static void train(String selected) {
        try {
            Path scripts = rootDirectory().resolve("trainer");
            Files.createDirectories(scripts);
            for (String name : List.of("common.py", "train_aura.py")) {
                try (InputStream input = NeuroRotation.class.getClassLoader().getResourceAsStream("assets/minecraft/neuro/trainer/" + name)) {
                    if (input == null) throw new IllegalStateException("Отсутствует " + name);
                    Files.copy(input, scripts.resolve(name), StandardCopyOption.REPLACE_EXISTING);
                }
            }
            List<String> command = new ArrayList<>();
            command.add(PythonLocator.find());
            command.add(scripts.resolve("train_aura.py").toString());
            command.add("--data");
            command.add(dataDirectory().toString());
            command.add("--out");
            command.add(rootDirectory().resolve(selected + ".json").toString());
            ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(logPath().toFile());
            builder.environment().put("PYTHONIOENCODING", "utf-8");
            builder.environment().put("PYTHONUNBUFFERED", "1");
            int exit = builder.start().waitFor();
            synchronized (NeuroRotation.class) {
                status = exit == 0 ? "Готово. GRU: .ai run " + selected + " | TCN: .ai run " + selected + "-tcn"
                        : "Обучение не удалось (код " + exit + "). Проверь .ai log и Python с numpy/torch";
            }
        } catch (Exception error) {
            synchronized (NeuroRotation.class) { status = "Ошибка обучения: " + error.getMessage(); }
        } finally {
            learning = false;
        }
    }

    public static boolean isRunning() { return running; }
    public static boolean isRecording() { return writer != null; }
    public static boolean isTraining() { return learning; }
    public static String getStatus() { return status + (writer == null ? "" : " (" + recorded + " тиков)"); }
    public static String getProfile() { return profile; }
    public static String setProfile(String requested) { profile = sanitizeModel(requested); return "Активный нейро-профиль: " + profile; }
    public static Path logPath() { return rootDirectory().resolve("training.log"); }

    public static List<String> listProfiles() {
        Set<String> profiles = new LinkedHashSet<>();
        profiles.add("default");
        for (Path directory : List.of(dataDirectory(), rootDirectory())) {
            try (Stream<Path> stream = Files.list(directory)) {
                stream.filter(Files::isRegularFile).map(path -> path.getFileName().toString())
                        .filter(name -> name.endsWith(directory.equals(dataDirectory()) ? ".csv" : ".json"))
                        .map(name -> name.substring(0, name.lastIndexOf('.'))).sorted().forEach(profiles::add);
            } catch (Exception ignored) { }
        }
        return List.copyOf(profiles);
    }

    private static Path rootDirectory() { return MC.runDirectory.toPath().resolve("Recoin").resolve("Neuro"); }
    private static Path dataDirectory() { return rootDirectory().resolve("data"); }
    private static String sanitize(String value) {
        return sanitize(value, 48);
    }
    private static String sanitizeModel(String value) {
        return sanitize(value, 52);
    }
    private static String sanitize(String value, int maxLength) {
        String name = value == null ? "" : value.trim().replaceAll("[^a-zA-Z0-9_-]", "_");
        return name.isEmpty() ? "default" : name.substring(0, Math.min(name.length(), maxLength));
    }
}
