package ru.recoin.implement.events.block;

import net.minecraft.util.math.BlockPos;
import ru.recoin.api.event.events.Event;

public record BreakBlockEvent(BlockPos blockPos) implements Event {}
