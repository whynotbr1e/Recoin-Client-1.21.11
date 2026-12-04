package ru.recoin.common.script;

import lombok.experimental.UtilityClass;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

@UtilityClass
public class ScriptTasks {
    private final List<Task> TASKS = new CopyOnWriteArrayList<>();
    private final AtomicInteger IDS = new AtomicInteger();

    public int schedule(Object owner, long delay, long period, int times, Runnable body) {
        if (owner == null || body == null) return -1;
        Task task = new Task(IDS.incrementAndGet(), owner, System.currentTimeMillis() + Math.max(0L, delay), Math.max(0L, period), times, body);
        TASKS.add(task);
        return task.id;
    }

    public boolean cancel(Object owner, int id) {
        for (Task task : TASKS) {
            if (task.id == id && task.owner == owner) return TASKS.remove(task);
        }
        return false;
    }

    public int cancelAll(Object owner) {
        int before = TASKS.size();
        TASKS.removeIf(task -> task.owner == owner);
        return before - TASKS.size();
    }

    public int size() {
        return TASKS.size();
    }

    void run() {
        if (TASKS.isEmpty()) return;
        long now = System.currentTimeMillis();
        List<Task> due = null;
        for (Task task : TASKS) {
            if (task.next <= now) {
                if (due == null) due = new ArrayList<>();
                due.add(task);
            }
        }
        if (due == null) return;
        for (Task task : due) {
            if (task.times > 0) task.times--;
            if (task.times == 0 || task.period == 0L) TASKS.remove(task);
            else task.next = now + task.period;
            ScriptJar previous = ScriptContext.enter(task.owner);
            try {
                task.body.run();
            } catch (Throwable e) {
                TASKS.remove(task);
                ScriptRuntime.INSTANCE.crash(task.owner, e);
            } finally {
                ScriptContext.leave(previous);
            }
        }
    }

    private static final class Task {
        final int id;
        final Object owner;
        final long period;
        final Runnable body;
        long next;
        int times;

        Task(int id, Object owner, long next, long period, int times, Runnable body) {
            this.id = id;
            this.owner = owner;
            this.next = next;
            this.period = period;
            this.times = times;
            this.body = body;
        }
    }
}
