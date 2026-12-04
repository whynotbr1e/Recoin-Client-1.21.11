package ru.recoin.implement.events.player;

import ru.recoin.api.event.events.Event;

public class TickEvent implements Event {
    public static final TickEvent INSTANCE = new TickEvent();
}
