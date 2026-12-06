package celestial.core;

public final class AnimValue {
    private float value;
    private float target;
    private long lastTime = System.nanoTime();

    public AnimValue(float initial) {
        this.value = initial;
        this.target = initial;
    }

    public void setTarget(float target) {
        this.target = target;
    }

    public void setImmediate(float v) {
        this.value = v;
        this.target = v;
        this.lastTime = System.nanoTime();
    }

    public float update(float speed) {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - lastTime) / 1_000_000_000f);
        lastTime = now;
        float factor = 1.0f - (float) Math.exp(-speed * dt);
        value += (target - value) * factor;
        if (Math.abs(target - value) < 0.001f) {
            value = target;
        }
        return value;
    }

    public float get() {
        return value;
    }

    public float getTarget() {
        return target;
    }
}
