package ru.recoin.implement.events.block;

import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import ru.recoin.api.event.events.Event;

public record PlaceBlockEvent(Block block, BlockPos pos) implements Event {}
