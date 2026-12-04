package ru.recoin.implement.features.modules.combat.crystalaura;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

public final class HoleScanner {
    private final Long2ObjectOpenHashMap<Region> regions = new Long2ObjectOpenHashMap<>();
    private final BlockPos.Mutable mutable = new BlockPos.Mutable();

    private HoleScanner() {
    }

    public static List<BlockPos> findHoles(BlockPos from, BlockPos to) {
        List<BlockPos> holes = new ArrayList<>();
        if (MinecraftClient.getInstance().world == null) return holes;
        HoleScanner scanner = new HoleScanner();
        for (BlockPos pos : BlockPos.iterate(from, to)) {
            if (scanner.isSafeHole(pos.getX(), pos.getY(), pos.getZ())) holes.add(pos.toImmutable());
        }
        return holes;
    }

    public static boolean isHole(BlockPos pos) {
        return !findHoles(pos, pos).isEmpty();
    }

    public static List<BlockPos> regionHoles(BlockPos pos) {
        List<BlockPos> holes = new ArrayList<>();
        if (MinecraftClient.getInstance().world == null) return holes;
        HoleScanner scanner = new HoleScanner();
        Region region = scanner.region(pos.getX(), pos.getY(), pos.getZ());
        if (region == null) return holes;
        for (int i = 0; i < region.positions.size(); i++) {
            int x = BlockPos.unpackLongX(region.positions.getLong(i));
            int z = BlockPos.unpackLongZ(region.positions.getLong(i));
            if (scanner.isSafeHole(x, region.y, z)) holes.add(new BlockPos(x, region.y, z));
        }
        return holes;
    }

    public static BlockPos bestPosition(List<BlockPos> holes, BlockPos origin) {
        BlockPos best = origin;
        int bestNeighbours = 0;
        for (BlockPos hole : holes) {
            int neighbours = 0;
            for (BlockPos other : holes) {
                if (Math.abs(other.getX() - hole.getX()) <= 1 && Math.abs(other.getZ() - hole.getZ()) <= 1) neighbours++;
            }
            if (neighbours == bestNeighbours && hole.getSquaredDistance(origin) < best.getSquaredDistance(origin)) {
                best = hole;
            } else if (neighbours > bestNeighbours) {
                bestNeighbours = neighbours;
                best = hole;
            }
        }
        return best;
    }

    private boolean isSafeHole(int x, int y, int z) {
        Region region = region(x, y, z);
        boolean open = region != null && isEnclosed(region) && isWalled(region) && region.hasOpening;
        return open && isStandable(x, y, z);
    }

    private Region region(int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        Region cached = regions.get(key);
        if (cached != null) return cached;
        if (!isEmpty(x, y, z) || !isEmpty(x, y + 1, z) || isEmpty(x, y - 1, z)) return null;

        Region region = new Region(y);
        region.positions.add(key);
        for (int i = 0; region.valid && i < region.positions.size(); i++) {
            int px = BlockPos.unpackLongX(region.positions.getLong(i));
            int pz = BlockPos.unpackLongZ(region.positions.getLong(i));
            region.valid = region.positions.size() <= 48
                    && expand(region, px + 1, pz)
                    && expand(region, px - 1, pz)
                    && expand(region, px, pz + 1)
                    && expand(region, px, pz - 1);
        }
        for (int i = 0; i < region.positions.size(); i++) regions.put(region.positions.getLong(i), region);
        return region;
    }

    private boolean expand(Region region, int x, int z) {
        long key = BlockPos.asLong(x, region.y, z);
        if (region.positions.contains(key)) return true;
        if (regions.containsKey(key)) return false;
        if (!isEmpty(x, region.y, z) || !isEmpty(x, region.y + 1, z)) return true;
        for (int depth = 0; depth <= 3; depth++) {
            if (!isEmpty(x, region.y - depth - 1, z)) {
                if (depth == 0) region.positions.add(key);
                else region.drops.add(BlockPos.asLong(x, region.y - depth, z));
                return true;
            }
        }
        return false;
    }

    private boolean isEnclosed(Region region) {
        if (region.enclosedCache != null) return region.enclosedCache;
        boolean enclosed = region.valid;
        for (int i = 0; enclosed && i < region.drops.size(); i++) enclosed = isEnclosed(regionAt(region.drops.getLong(i)));
        region.enclosedCache = enclosed;
        return enclosed;
    }

    private boolean isWalled(Region region) {
        if (region.walledCache != null) return region.walledCache;
        boolean walled = true;
        for (int i = 0; walled && i < region.positions.size(); i++) {
            int x = BlockPos.unpackLongX(region.positions.getLong(i));
            int z = BlockPos.unpackLongZ(region.positions.getLong(i));
            walled = checkSide(region, x, z, 1, 0) && checkSide(region, x, z, -1, 0)
                    && checkSide(region, x, z, 0, 1) && checkSide(region, x, z, 0, -1);
        }
        for (int i = 0; walled && i < region.drops.size(); i++) walled = isWalled(regionAt(region.drops.getLong(i)));
        region.walledCache = walled;
        return walled;
    }

    private boolean checkSide(Region region, int x, int z, int dx, int dz) {
        if (isEmpty(x + dx, region.y, z + dz)) return true;
        region.hasOpening = true;
        int fx = x + dx * 2;
        int fz = z + dz * 2;
        if (!isEmpty(fx, region.y, fz)) return true;
        for (int depth = 0; depth <= 3; depth++) {
            if (!isEmpty(fx, region.y - depth - 1, fz)) {
                Region below = region(fx, region.y - depth, fz);
                return below != null && isEnclosed(below);
            }
        }
        return false;
    }

    private Region regionAt(long key) {
        return region(BlockPos.unpackLongX(key), BlockPos.unpackLongY(key), BlockPos.unpackLongZ(key));
    }

    private boolean isStandable(int x, int y, int z) {
        return isEmptySafe(x, y, z) && isEmptySafe(x, y + 1, z) && !isEmpty(x, y - 1, z);
    }

    private boolean isEmptySafe(int x, int y, int z) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockState state = mc.world.getBlockState(mutable.set(x, y, z));
        return state.getCollisionShape(mc.world, mutable).isEmpty() && state.getFluidState().isEmpty() && !state.isIn(BlockTags.FIRE);
    }

    private boolean isEmpty(int x, int y, int z) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.world.getBlockState(mutable.set(x, y, z)).getCollisionShape(mc.world, mutable).isEmpty();
    }

    private static final class Region {
        final int y;
        final LongArrayList positions = new LongArrayList();
        final LongArrayList drops = new LongArrayList();
        boolean valid = true;
        boolean hasOpening;
        Boolean enclosedCache;
        Boolean walledCache;

        Region(int y) {
            this.y = y;
        }
    }
}
