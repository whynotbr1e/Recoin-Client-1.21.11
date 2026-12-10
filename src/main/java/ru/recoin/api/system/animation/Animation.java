package ru.recoin.api.system.animation;

import lombok.Setter;
import lombok.experimental.Accessors;
import ru.recoin.common.util.math.Counter;

import static ru.recoin.api.system.animation.Direction.FORWARDS;

@Setter
@Accessors(chain = true)
public abstract class Animation implements AnimationCalculation {
    private final Counter counter = new Counter();
    protected int ms;
    protected double value;

    protected Direction direction = FORWARDS;
    private boolean settled;

    public Animation setMs(int ms) {
        this.ms = ms;
        this.settled = false;
        return this;
    }

    public Animation setValue(double value) {
        this.value = value;
        this.settled = false;
        return this;
    }

    public void reset() {
        settled = false;
        counter.resetCounter();
    }

    public Animation complete() {
        counter.setTime(System.currentTimeMillis() - ms - 1);
        settled = true;
        return this;
    }

    public boolean isDone() {
        if (settled) return true;
        if (counter.isReached(ms)) {
            settled = true;
            return true;
        }
        return false;
    }

    public boolean isFinished(Direction direction) {
        return this.direction == direction && isDone();
    }

    public void setDirection(Direction direction) {
        if (this.direction != direction) {
            this.direction = direction;
            this.settled = false;
            adjustTimer();
        }
    }

    public boolean isDirection(Direction direction) {
        return this.direction == direction;
    }

    private void adjustTimer() {
        counter.setTime(
                System.currentTimeMillis() - ((long) ms - Math.min(ms, counter.getTime()))
        );
    }

    public Double getOutput() {
        return getOutputValue();
    }

    public double getOutputValue() {
        if (settled) return direction == FORWARDS ? value : 0.0;
        long elapsed = counter.getTime();
        if (elapsed > ms) {
            settled = true;
            return direction == FORWARDS ? value : 0.0;
        }
        double progress = calculation(elapsed);
        return direction == FORWARDS ? progress * value : (1.0 - progress) * value;
    }
}
