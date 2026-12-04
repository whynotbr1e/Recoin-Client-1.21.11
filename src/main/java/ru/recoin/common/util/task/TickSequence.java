package ru.recoin.common.util.task;

import java.util.ArrayList;
import java.util.List;

public class TickSequence {
    private final List<Step> steps = new ArrayList<>();
    private int index;

    public TickSequence clear() {
        steps.clear();
        index = 0;
        return this;
    }

    public TickSequence then(int delayTicks, Runnable action) {
        steps.add(new Step(delayTicks, action));
        return this;
    }

    public void tick() {
        if (index >= steps.size()) return;
        Step step = steps.get(index);
        if (step.ticks <= 0) {
            index++;
            step.action.run();
        } else {
            step.ticks--;
        }
    }

    public boolean isFinished() {
        return index >= steps.size();
    }

    private static final class Step {
        private int ticks;
        private final Runnable action;

        private Step(int ticks, Runnable action) {
            this.ticks = ticks;
            this.action = action;
        }
    }
}
