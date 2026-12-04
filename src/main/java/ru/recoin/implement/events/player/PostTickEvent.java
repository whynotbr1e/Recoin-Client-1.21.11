package ru.recoin.implement.events.player;

import ru.recoin.api.event.events.Event;

public class PostTickEvent implements Event {
    public static final PostTickEvent INSTANCE = new PostTickEvent();
}
