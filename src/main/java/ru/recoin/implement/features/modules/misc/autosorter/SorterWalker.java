package ru.recoin.implement.features.modules.misc.autosorter;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import ru.recoin.common.util.other.BaritoneCompat;

final class SorterWalker {
    private final MinecraftClient mc = MinecraftClient.getInstance();

    boolean moveTo(BlockPos target, int radius) {
        if (mc.player == null) return false;
        return BaritoneCompat.goNear(BaritoneCompat.getPrimaryBaritone(), target, radius);
    }

    boolean isDriving() {
        return BaritoneCompat.isPathing(BaritoneCompat.getPrimaryBaritone());
    }

    void cancel() {
        BaritoneCompat.cancelPathing(BaritoneCompat.getPrimaryBaritone());
    }
}
