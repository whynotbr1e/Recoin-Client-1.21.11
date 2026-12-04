package ru.recoin.api.event.events.callables;

import lombok.Setter;
import ru.recoin.api.event.events.Cancellable;
import ru.recoin.api.event.events.Event;

public abstract class EventCancellable implements Event, Cancellable {

    @Setter
    private boolean cancelled;

    protected EventCancellable() {
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void cancel() {
        cancelled = true;
    }
}