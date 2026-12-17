package ru.recoin.implement.features.modules.misc;

import java.util.*;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;
import ru.recoin.common.util.wardentest.Class_3a810343;

final class AncientDeposits {
    private final Map<WorldChunk, List<BlockPos>> scanned = new IdentityHashMap<>();
    private final Deque<WorldChunk> queue = new ArrayDeque<>();
    private int revision = -1;
    private ClientWorld lastWorld;

    void reset() {
        scanned.clear();
        queue.clear();
        revision = -1;
        lastWorld = null;
    }

    void tick(ClientWorld world, BlockPos center) {
        if (world != lastWorld) {
            reset();
            lastWorld = world;
        }
        int current = Class_3a810343.方徺();
        if (revision != current) {
            revision = current;
            List<WorldChunk> loaded = Class_3a810343.loadedChunks(world);
            scanned.keySet().retainAll(new HashSet<>(loaded));
            queue.clear();
            loaded.stream().filter(c -> !scanned.containsKey(c))
                    .sorted(Comparator.comparingDouble(c -> c.getPos().getCenterAtY(center.getY()).getSquaredDistance(center)))
                    .forEach(queue::addLast);
        }
        for (int n=0;n<24 && !queue.isEmpty();n++) {
            WorldChunk chunk=queue.removeFirst();
            var sections=chunk.getSectionArray();
            List<BlockPos> found=new ArrayList<>();
            for (int i=0;i<sections.length;i++) {
                var section=sections[i];
                if (section.isEmpty() || !section.hasAny(s -> s.isOf(Blocks.ANCIENT_DEBRIS))) continue;
                int baseY=world.getBottomY()+16*i;
                for (int y=0;y<16;y++) for (int x=0;x<16;x++) for (int z=0;z<16;z++)
                    if (section.getBlockState(x,y,z).isOf(Blocks.ANCIENT_DEBRIS))
                        found.add(new BlockPos(chunk.getPos().getStartX()+x,baseY+y,chunk.getPos().getStartZ()+z));
            }
            scanned.put(chunk,found);
        }
    }

    Set<BlockPos> nearby(BlockPos center, Set<BlockPos> updates) {
        Set<BlockPos> result=new HashSet<>();
        for (var entry:scanned.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            var chunk=entry.getKey().getPos();
            if (Math.abs(chunk.x-(center.getX()>>4))>3 || Math.abs(chunk.z-(center.getZ()>>4))>3) continue;
            for (BlockPos p:entry.getValue()) if (p.getSquaredDistance(center)<=2304) result.add(p);
        }
        for (BlockPos p:updates) if (p.getSquaredDistance(center)<=2304) result.add(p);
        return result;
    }
}
