package ru.recoin.implement.events.block;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.experimental.FieldDefaults;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import ru.recoin.api.event.events.callables.EventCancellable;

@Getter
@Accessors(fluent = true)
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class BlockBreakingEvent extends EventCancellable {
    BlockPos blockPos;
    Direction direction;

    public BlockBreakingEvent(BlockPos blockPos, Direction direction) {
        this.blockPos = blockPos;
        this.direction = direction;
    }
}
