package ru.recoin.implement.events.player;

import net.minecraft.entity.Entity;
import ru.recoin.api.event.events.Event;

public record EntityRemovalEvent(Entity entity) implements Event {
}
