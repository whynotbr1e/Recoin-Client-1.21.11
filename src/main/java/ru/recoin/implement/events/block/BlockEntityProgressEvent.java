package ru.recoin.implement.events.block;

import net.minecraft.block.entity.BlockEntity;
import ru.recoin.api.event.events.Event;

public record BlockEntityProgressEvent(BlockEntity blockEntity, Type type) implements Event {
    public enum Type {
        ADD, REMOVE
    }
}
