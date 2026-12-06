package ru.recoin.implement.features.modules.combat.killaura.rotation.funtime;

public record FunTimeSentLook(FunTimeLook target, long started, double yaw, double pitch, double guideYaw, double guidePitch) {
    public static FunTimeSentLook update(FunTimeSentLook previous, FunTimeLook target, long now, boolean teleport) {
        if (previous == null || teleport) return new FunTimeSentLook(target, now, target.yaw(), target.pitch(), target.yaw(), target.pitch());
        if (previous.target.equals(target)) return previous;
        double elapsed = previous.elapsed(now);
        double decay = decay(elapsed);
        double yaw = position(previous.target.yaw(), previous.yaw, previous.guideYaw, elapsed, decay);
        double pitch = position(previous.target.pitch(), previous.pitch, previous.guidePitch, elapsed, decay);
        double wrap = 360.0 * Math.rint((target.yaw() - yaw) / 360.0);
        return new FunTimeSentLook(target, now, yaw + wrap, pitch,
                previous.target.yaw() + (previous.guideYaw - previous.target.yaw()) * decay + wrap,
                previous.target.pitch() + (previous.guidePitch - previous.target.pitch()) * decay);
    }

    public FunTimeLook at(long now) {
        double elapsed = elapsed(now);
        double decay = decay(elapsed);
        if (decay == 0.0) return target;
        return new FunTimeLook((float) position(target.yaw(), yaw, guideYaw, elapsed, decay),
                (float) position(target.pitch(), pitch, guidePitch, elapsed, decay));
    }

    private double elapsed(long now) {
        return Math.max(0.0, (now - started) / 2.2e7);
    }

    private static double decay(double elapsed) {
        return elapsed >= 18.0 ? 0.0 : Math.exp(-elapsed);
    }

    private static double position(double target, double previous, double guide, double elapsed, double decay) {
        return target + (previous - target + (guide - target) * elapsed) * decay;
    }
}
