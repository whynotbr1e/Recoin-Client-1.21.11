package ru.recoin.implement.features.modules.combat.killaura.rotation.neurotest;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.HoweMineSmoothMode;

import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

public final class NeuroTestChecks {
    public static void main(String[] args) throws Exception {
        MotionModel model = MotionModel.load();
        NeuroTestMode mode = new NeuroTestMode();
        if (!mode.isReady() || !"neurotest".equals(mode.getName())) throw new AssertionError("neurotest");
        if (!"HoweMine".equals(new HoweMineSmoothMode().getName())) throw new AssertionError("HoweMine");
        if (args.length > 0) compare(model, Path.of(args[0]));
        checkTargetSwitch(model);
        for (int timing : new int[]{-1, 0, 3, 10}) simulate(model, timing);
    }

    private static void checkTargetSwitch(MotionModel model) {
        MotionController used = new MotionController(model);
        Box box = new Box(-0.3, -1.62, 2.2, 0.3, 0.18, 2.8);
        TargetPoint points = new TargetPoint(Vec3d.ZERO, box, 3, p -> true);
        MotionFrame first = new MotionFrame(1, Vec3d.ZERO, Vec3d.ZERO, Vec3d.ZERO, box, Vec3d.ZERO,
                points, true, true, 1, 12.5f, 15, 0, .15f,
                angle -> box.raycast(Vec3d.ZERO, angle.toVector().multiply(3)).isEmpty());
        Angle view = new Angle(0, 0);
        Random random = new Random(41);
        int pauses = 0;
        for (int i = 0; i < 80; i++) {
            Angle next = used.step(first, view, random);
            if (next.getYaw() == view.getYaw() && next.getPitch() == view.getPitch()) pauses++;
            view = next;
        }
        if (pauses == 0) throw new AssertionError("Never stopped on stationary target");
        MotionFrame other = new MotionFrame(2, Vec3d.ZERO, Vec3d.ZERO, Vec3d.ZERO, box, Vec3d.ZERO,
                points, true, true, 1, 12.5f, 15, 0, .15f, first.misses());
        Angle turn = new Angle(120, -25);
        Angle afterSwitch = used.step(other, turn, new Random(7));
        Angle fresh = new MotionController(model).step(other, turn, new Random(7));
        if (fresh.getYaw() != afterSwitch.getYaw() || fresh.getPitch() != afterSwitch.getPitch())
            throw new AssertionError("Motion from previous target leaked into turn");
    }

    private static void compare(MotionModel model, Path reference) throws Exception {
        MotionModel.Workspace work = new MotionModel.Workspace();
        MotionModel.Output out = new MotionModel.Output();
        float[] state = new float[128], x = new float[28];
        float max = 0;
        try (DataInputStream data = new DataInputStream(Files.newInputStream(reference))) {
            for (int tick = 0; tick < 192; tick++) {
                for (int i = 0; i < x.length; i++) x[i] = data.readFloat();
                model.step(x, state, work, out);
                for (float[] row : new float[][]{state, out.yaw, out.pitch, out.modes, out.noise, out.residual}) {
                    for (float value : row) max = Math.max(max, Math.abs(value - data.readFloat()));
                }
            }
            if (data.read() != -1) throw new AssertionError("Reference data left over");
        }
        System.out.println("Maximum model error " + max);
        if (!(max < 0.0001f)) throw new AssertionError("Model mismatch");
    }

    private static void simulate(MotionModel model, int timing) {
        MotionController controller = new MotionController(model);
        Random random = new Random(16);
        Angle view = new Angle(179, 10);
        int hits = 0;
        for (int i = 0; i < 500; i++) {
            double z = i < 150 ? -2.7 : i < 350 ? 2.7 : 0.31;
            double x = Math.sin(i * 0.07);
            Vec3d step = new Vec3d(x - Math.sin((i - 1) * 0.07), 0, 0);
            Box box = new Box(x - .3, -1.62, z - .3, x + .3, .18, z + .3);
            TargetPoint point = new TargetPoint(Vec3d.ZERO, box, 3, p -> true);
            if (!box.contains(point.find(view, true))) throw new AssertionError("Point outside box");
            MotionFrame frame = new MotionFrame(i / 150, Vec3d.ZERO, Vec3d.ZERO, Vec3d.ZERO, box, step, point,
                    true, true, Math.min(1, (i % 16) / 12.5f), 12.5f, i % 16, timing, .15f,
                    angle -> box.raycast(Vec3d.ZERO, angle.toVector().multiply(3)).isEmpty());
            float[] features = frame.capture(view, new MotionHistory(), 0, 1, -1);
            if (features.length != 28 || (i == 0 && Math.abs(features[0]) > 2))
                throw new AssertionError("Features or yaw wrap");
            Angle previous = view;
            view = controller.step(frame, view, random);
            if (Math.hypot(view.getYaw() - previous.getYaw(), view.getPitch() - previous.getPitch()) > 60.001)
                throw new AssertionError("Turn exceeded one tick's motion budget");
            if (!Float.isFinite(view.getYaw()) || !(Math.abs(view.getPitch()) <= 90))
                throw new AssertionError("Invalid rotation");
            if (!frame.misses().test(view)) hits++;
        }
        System.out.println("Timing " + timing + ", on target " + hits + "/500");
        if (hits < 200) throw new AssertionError("Tracking failed");
    }
}
