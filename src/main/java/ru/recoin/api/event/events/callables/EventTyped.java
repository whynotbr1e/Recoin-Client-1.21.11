package ru.recoin.api.event.events.callables;

import ru.recoin.api.event.events.Event;
import ru.recoin.api.event.events.Typed;

public abstract class EventTyped implements Event, Typed {

    private final byte type;

    protected EventTyped(byte eventType) {
        type = eventType;
    }

    @Override
    public byte getType() {
        return type;
    }

}