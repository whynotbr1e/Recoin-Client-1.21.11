package ru.recoin.implement.events.block;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import ru.recoin.api.event.events.Event;

public record BreakBlockEvent(BlockPos blockPos, BlockState previousState, boolean successful) implements Event {
    public BreakBlockEvent(BlockPos blockPos) {
        this(blockPos, null, false);
    }
}
