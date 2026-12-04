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

    public void reset() {
        counter.resetCounter();
    }

    public Animation complete() {
        counter.setTime(System.currentTimeMillis() - ms - 1);
        return this;
    }

    public boolean isDone() {
        return counter.isReached(ms);
    }

    public boolean isFinished(Direction direction) {
        return this.direction == direction && isDone();
    }

    public void setDirection(Direction direction) {
        if (this.direction != direction) {
            this.direction = direction;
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
        long elapsed = counter.getTime();
        if (elapsed > ms) return direction == FORWARDS ? value : 0.0;
        double progress = calculation(elapsed);
        return direction == FORWARDS ? progress * value : (1.0 - progress) * value;
    }
}
