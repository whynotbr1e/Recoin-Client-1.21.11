package ru.recoin.implement.events.player;

import lombok.AllArgsConstructor;
import lombok.Getter;
import ru.recoin.api.event.events.Event;

@Getter
@AllArgsConstructor
public class RotationUpdateEvent implements Event {
    byte type;
}
