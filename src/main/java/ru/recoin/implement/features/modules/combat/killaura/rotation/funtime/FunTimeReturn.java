package ru.recoin.implement.features.modules.combat.killaura.rotation.funtime;

public final class FunTimeReturn {
    private long started;
    private float yaw;
    private float pitch;

    public void start(long now, float yaw, float pitch) {
        if (started != 0L) return;
        started = now;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public FunTimeLook at(long now, float cameraYaw, float cameraPitch) {
        float progress = Math.clamp((float) (now - started) / 250_000_000.0F, 0.0F, 1.0F);
        float eased = progress * progress * (3.0F - 2.0F * progress);
        float difference = (float) FunTimeRotationModel.wrap(cameraYaw - yaw);
        return new FunTimeLook(yaw + eased * difference, Math.clamp(pitch + eased * (cameraPitch - pitch), -90.0F, 90.0F));
    }

    public boolean finished(long now) {
        return started != 0L && now - started >= 250_000_000L;
    }

    public void reset() {
        started = 0L;
    }
}
