package ru.recoin.api.repository.way;

import net.minecraft.util.math.BlockPos;

public record Way(String name, BlockPos pos, String server, boolean temporary) {
    public Way(String name, BlockPos pos, String server) {
        this(name, pos, server, false);
    }
}
