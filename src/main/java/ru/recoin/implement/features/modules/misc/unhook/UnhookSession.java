package ru.recoin.implement.features.modules.misc.unhook;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class UnhookSession<T> {
    private final Predicate<T> enabled;
    private final Consumer<T> disable;
    private final Consumer<T> enable;
    private volatile List<T> snapshot = List.of();
    private volatile boolean paused;
    private volatile boolean transitioning;

    public UnhookSession(Predicate<T> enabled, Consumer<T> disable, Consumer<T> enable) {
        this.enabled = enabled;
        this.disable = disable;
        this.enable = enable;
    }

    public boolean isPaused() {
        return paused;
    }

    public boolean isHidden() {
        return paused || transitioning;
    }

    public synchronized boolean persistedState(T feature) {
        return isHidden() ? snapshot.contains(feature) : enabled.test(feature);
    }

    public synchronized void pause(Collection<T> features) {
        if (isHidden()) return;
        snapshot = features.stream().filter(enabled).toList();
        transitioning = true;
        paused = true;
        try {
            RuntimeException failure = apply(snapshot, disable);
            if (failure != null) {
                paused = false;
                RuntimeException rollback = apply(snapshot, enable);
                if (rollback != null && rollback != failure) failure.addSuppressed(rollback);
                snapshot = List.of();
                throw failure;
            }
        } finally {
            transitioning = false;
        }
    }

    public synchronized void restore() {
        if (!paused || transitioning) return;
        transitioning = true;
        paused = false;
        try {
            RuntimeException failure = apply(snapshot, enable);
            if (failure != null) throw failure;
        } finally {
            snapshot = List.of();
            transitioning = false;
        }
    }

    private RuntimeException apply(List<T> features, Consumer<T> action) {
        RuntimeException failure = null;
        for (T feature : features) {
            try {
                action.accept(feature);
            } catch (RuntimeException error) {
                if (failure == null) failure = error;
                else if (error != failure) failure.addSuppressed(error);
            }
        }
        return failure;
    }
}
