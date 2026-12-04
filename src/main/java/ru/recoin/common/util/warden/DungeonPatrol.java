package ru.recoin.common.util.warden;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

public final class DungeonPatrol {
    private final List<Sector> sectors = new ArrayList<>();
    private final BitSet scanned = new BitSet();
    private final BitSet visited = new BitSet();
    private final int minChunkX;
    private final int maxChunkX;
    private final int minChunkZ;
    private final int maxChunkZ;
    private final long[] retryAfter;
    private final int[] attempts;
    private int cursor;
    private int active = -1;
    private int completedPasses;
    private long lastVisitAt;

    public DungeonPatrol(int minX, int maxX, int minZ, int maxZ) {
        if (minX > maxX || minZ > maxZ) throw new IllegalArgumentException("Invalid patrol bounds");
        minChunkX = minX >> 4;
        maxChunkX = maxX >> 4;
        minChunkZ = minZ >> 4;
        maxChunkZ = maxZ >> 4;
        for (int z = minChunkZ; z <= maxChunkZ; z++) {
            boolean reverse = ((z - minChunkZ) & 1) != 0;
            for (int offset = 0; offset <= maxChunkX - minChunkX; offset++) {
                int x = reverse ? maxChunkX - offset : minChunkX + offset;
                sectors.add(new Sector(x, z, Math.max(minX, x << 4), Math.min(maxX, (x << 4) + 15),
                        Math.max(minZ, z << 4), Math.min(maxZ, (z << 4) + 15)));
            }
        }
        retryAfter = new long[sectors.size()];
        attempts = new int[sectors.size()];
    }

    public void recordScan(int chunkX, int chunkZ) {
        int index = indexOf(chunkX, chunkZ);
        if (index >= 0) scanned.set(index);
    }

    public boolean recordVisit(int blockX, int blockZ, long now) {
        int index = indexOf(blockX >> 4, blockZ >> 4);
        if (index < 0 || !scanned.get(index) || visited.get(index)) return false;
        Sector sector = sectors.get(index);
        if (blockX < sector.minX || blockX > sector.maxX || blockZ < sector.minZ || blockZ > sector.maxZ) return false;
        int dx = blockX - sector.centerX();
        int dz = blockZ - sector.centerZ();
        if (dx * dx + dz * dz > 36) return false;
        visited.set(index);
        lastVisitAt = now;
        retryAfter[index] = 0L;
        if (visited.cardinality() == sectors.size()) {
            completedPasses++;
            scanned.clear();
            visited.clear();
            Arrays.fill(retryAfter, 0L);
            Arrays.fill(attempts, 0);
            cursor = 0;
            active = -1;
        }
        return true;
    }

    public Sector next(long now) {
        if (active >= 0 && !visited.get(active) && retryAfter[active] <= now) return sectors.get(active);
        active = -1;
        for (int offset = 0; offset < sectors.size(); offset++) {
            int index = (cursor + offset) % sectors.size();
            if (!visited.get(index) && retryAfter[index] <= now) {
                active = index;
                cursor = (index + 1) % sectors.size();
                return sectors.get(index);
            }
        }
        return null;
    }

    public Sector next(long now, int blockX, int blockZ) {
        if (active >= 0 && !visited.get(active) && retryAfter[active] <= now) return sectors.get(active);
        active = -1;
        long best = Long.MAX_VALUE;
        for (int index = 0; index < sectors.size(); index++) {
            if (visited.get(index) || retryAfter[index] > now) continue;
            Sector sector = sectors.get(index);
            long dx = sector.centerX() - blockX;
            long dz = sector.centerZ() - blockZ;
            long distance = dx * dx + dz * dz;
            if (distance < best) {
                best = distance;
                active = index;
            }
        }
        if (active < 0) return null;
        cursor = (active + 1) % sectors.size();
        return sectors.get(active);
    }

    public boolean hasPending(long now) {
        for (int index = 0; index < sectors.size(); index++) {
            if (!visited.get(index) && retryAfter[index] <= now) return true;
        }
        return false;
    }

    public void defer(long now, long delay) {
        if (active < 0) return;
        retryAfter[active] = now + delay;
        attempts[active]++;
        active = -1;
    }

    public int attempts() { return active < 0 ? 0 : attempts[active]; }
    public int total() { return sectors.size(); }
    public int scannedCount() { return scanned.cardinality(); }
    public int visitedCount() { return visited.cardinality(); }
    public int completedPasses() { return completedPasses; }
    public long lastVisitAt() { return lastVisitAt; }

    public int deferredCount(long now) {
        int count = 0;
        for (int i = 0; i < retryAfter.length; i++) {
            if (!visited.get(i) && retryAfter[i] > now) count++;
        }
        return count;
    }

    private int indexOf(int chunkX, int chunkZ) {
        if (chunkX < minChunkX || chunkX > maxChunkX || chunkZ < minChunkZ || chunkZ > maxChunkZ) return -1;
        int row = chunkZ - minChunkZ;
        int column = (row & 1) == 0 ? chunkX - minChunkX : maxChunkX - chunkX;
        return row * (maxChunkX - minChunkX + 1) + column;
    }

    public record Sector(int chunkX, int chunkZ, int minX, int maxX, int minZ, int maxZ) {
        public int centerX() { return (minX + maxX) >> 1; }
        public int centerZ() { return (minZ + maxZ) >> 1; }
    }
}
