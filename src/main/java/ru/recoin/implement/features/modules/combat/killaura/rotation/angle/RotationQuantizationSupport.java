package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;

final class RotationQuantizationSupport implements QuickImports {
    private static final double FIXED_SENSITIVITY_BASE = 0.502112676056338;
    private static final double SENSITIVITY_SCALE = 0.6F;
    private static final double SENSITIVITY_OFFSET = 0.2F;
    private static final double ROTATION_SCALE = 0.15F;

    private RotationQuantizationSupport() {
    }

    static Vec2f toVec2(Angle angle) {
        return angle == null ? null : new Vec2f(angle.getYaw(), angle.getPitch());
    }

    static Angle toAngle(Vec2f rotation) {
        return rotation == null ? null : new Angle(rotation.x, rotation.y);
    }

    static Vec2f targetRotation(Vec3d point) {
        Vec3d direction = point.subtract(mc.player.getEyePos()).normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float pitch = (float) Math.toDegrees(Math.asin(direction.y));
        return new Vec2f(yaw, -pitch);
    }

    static float quantizeFixed(float rotation) {
        double step = FIXED_SENSITIVITY_BASE * FIXED_SENSITIVITY_BASE * FIXED_SENSITIVITY_BASE * 1.2;
        return step <= 0.0 ? rotation : (float) (Math.round(rotation / step) * step);
    }

    static float quantizeSensitivity(float rotation) {
        double sensitivity = mc.options.getMouseSensitivity().getValue();
        if (!Double.isFinite(sensitivity) || sensitivity < 0.0 || sensitivity > 1.0) {
            throw new IllegalArgumentException("Sensitivity must be within 0..1");
        }
        boolean scoped = mc.player != null && !mc.options.smoothCameraEnabled
                && mc.options.getPerspective().isFirstPerson() && mc.player.isUsingSpyglass();
        double base = sensitivity * SENSITIVITY_SCALE + SENSITIVITY_OFFSET;
        double gain = base * base * base * (scoped ? 1.0 : 8.0);
        if (!Float.isFinite(rotation) || !Double.isFinite(gain) || gain <= 0.0) {
            throw new IllegalArgumentException("Invalid mouse delta or gain");
        }
        long counts = Math.round(rotation / (gain * ROTATION_SCALE));
        return (float) (counts * gain) * (float) ROTATION_SCALE;
    }
}
