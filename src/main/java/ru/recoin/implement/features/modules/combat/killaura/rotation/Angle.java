package ru.recoin.implement.features.modules.combat.killaura.rotation;

import lombok.*;
import lombok.experimental.FieldDefaults;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.math.MathUtil;

import static net.minecraft.util.math.MathHelper.wrapDegrees;

@Getter
@Setter
@ToString
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Angle {
    public static Angle DEFAULT = new Angle(0, 0);
    float yaw, pitch;

    public Angle adjustSensitivity() {
        double gcd = MathUtil.computeGcd();

        Angle previousAngle = RotationController.INSTANCE.getServerAngle();

        float adjustedYaw = adjustYaw(yaw, previousAngle.yaw, gcd);
        float adjustedPitch = adjustPitch(pitch, previousAngle.pitch, gcd);

        return new Angle(adjustedYaw, adjustedPitch);
    }

    public Angle random(float f) {
        return new Angle(yaw + MathUtil.getRandom(-f, f), pitch + MathUtil.getRandom(-f, f));
    }

    private float adjustYaw(float axisValue, float previousValue, double gcd) {
        double delta = MathHelper.wrapDegrees(axisValue - previousValue);
        long mouseSteps = Math.round(delta / gcd);
        return (float) (previousValue + mouseSteps * gcd);
    }

    private float adjustPitch(float axisValue, float previousValue, double gcd) {
        double target = MathHelper.clamp(axisValue, -90.0F, 90.0F);
        long mouseSteps = Math.round((target - previousValue) / gcd);
        double adjusted = previousValue + mouseSteps * gcd;

        if (adjusted > 90.0D) {
            mouseSteps = (long) Math.floor((90.0D - previousValue) / gcd);
        } else if (adjusted < -90.0D) {
            mouseSteps = (long) Math.ceil((-90.0D - previousValue) / gcd);
        }

        return (float) (previousValue + mouseSteps * gcd);
    }

    public final Vec3d toVector() {
        float f = pitch * 0.017453292F;
        float g = -yaw * 0.017453292F;
        float h = MathHelper.cos(g);
        float i = MathHelper.sin(g);
        float j = MathHelper.cos(f);
        float k = MathHelper.sin(f);
        return new Vec3d(i * j, -k, h * j);
    }

    public Angle addYaw(float yaw) {
        return new Angle(this.yaw + yaw, this.pitch);
    }

    public Angle addPitch(float pitch) {
        this.pitch = MathHelper.clamp(this.pitch + pitch, -90, 90);
        return this;
    }

    public Angle of(Angle angle) {
        return new Angle(angle.getYaw(), angle.getPitch());
    }

    @ToString
    @Getter
    @RequiredArgsConstructor
    @FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
    public static class VecRotation {
        final Angle angle;
        final Vec3d vec;
    }
}
