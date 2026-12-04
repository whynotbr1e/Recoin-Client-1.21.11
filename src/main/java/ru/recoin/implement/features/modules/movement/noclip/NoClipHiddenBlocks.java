package ru.recoin.implement.features.modules.movement.noclip;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.util.math.BlockPos;

public final class NoClipHiddenBlocks {
    public static final Set<BlockPos> POSITIONS = ConcurrentHashMap.newKeySet();

    public static boolean contains(BlockPos pos) {
        return pos != null && !POSITIONS.isEmpty() && POSITIONS.contains(pos);
    }

    private NoClipHiddenBlocks() {
    }
}
