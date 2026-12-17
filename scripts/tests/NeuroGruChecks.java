package ru.recoin.implement.features.modules.combat.killaura.rotation.ai;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.NeuroSmoothMode;
import ru.recoin.implement.features.modules.combat.killaura.rotation.neuro.*;

import java.nio.file.Path;
import java.util.Arrays;

public final class NeuroGruChecks {
    public static void main(String[] args) throws Exception {
        // Use the resources from the classpath, without a local user profile.
        NeuroModel ai = NeuroModel.load(Path.of("missing-profile/default.json"));
        float[] state = ai.state();
        float[] input = new float[17];
        float[] first = ai.forward(input, state);
        if (state.length != 32 || first.length != 19) throw new AssertionError("Original AI dimensions");
        for (float value : first) if (!Float.isFinite(value)) throw new AssertionError("Invalid AI output");

        NeuroSmoothMode mode = new NeuroSmoothMode();
        if (!"neuro".equals(mode.getName()) || !mode.isReady() || !mode.snapsSensitivity())
            throw new AssertionError("Missing embedded neuro mode");
        NeuroPredictor model = NeuroManager.getInstance().getActiveModel();
        MotionFeaturePipeline pipeline = new MotionFeaturePipeline();
        Box box = new Box(-0.3, -1.62, 2.7, 0.3, 0.18, 3.3);
        AimProjection projection = AimProjection.from(box, Vec3d.ZERO, new Vec3d(0, 0, 3));
        float gcd = CombatMotionSchema.rotationGcd(0.5f);
        float[] context = new float[MotionFeaturePipeline.CONTEXT_FEATURES];
        context[2] = 3;
        context[15] = 3;
        context[16] = 1;
        context[21] = NeuroPredictor.STEP_SECONDS;
        context[29] = 6;
        context[30] = 17;
        context[31] = 2.7f;
        context[32] = context[33] = 1;
        context[38] = gcd;
        int movements = 0;
        for (int trial = 0; trial < 8; trial++) {
            mode.onResetComplete();
            pipeline.reset();
            float yaw = trial % 2 == 0 ? 35 : -35, pitch = 12;
            for (int i = 0; i < 80; i++) {
                context[0] = -yaw;
                context[1] = -pitch;
                context[20] = projection.intersects(-yaw, -pitch) ? 1 : 0;
                context[22] = 3 * (float) Math.cos(Math.toRadians(yaw));
                context[23] = 3 * (float) Math.sin(Math.toRadians(yaw));
                RotationStep step = pipeline.update(model, context, pitch, gcd,
                        new PitchStepBounds(-90 - pitch, 90 - pitch), projection);
                yaw += step.yaw();
                pitch += step.pitch();
                if (!Float.isFinite(yaw) || !Float.isFinite(pitch) || Math.abs(pitch) > 90.001f)
                    throw new AssertionError("Invalid neuro rotation");
                if (step.yaw() != 0 || step.pitch() != 0) movements++;
                pipeline.observe(step.yaw(), step.pitch(), gcd, context[21]);
            }
        }
        if (movements == 0) throw new AssertionError("No motion from embedded model");
        if (!Arrays.equals(first, ai.forward(input, ai.state()))) throw new AssertionError("AI state changed");
        System.out.println("AI 17/32/19 and neuro 88/48/49 OK, active neuro steps: " + movements);
    }
}
