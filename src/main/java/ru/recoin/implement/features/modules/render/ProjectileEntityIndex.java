package ru.recoin.implement.features.modules.render;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

final class ProjectileEntityIndex {
    private static final int CELL_SHIFT = 3;
    private static final int MIN_INDEX_SIZE = 16;
    private static final double HIT_PADDING = 0.3D;
    private static final double SEARCH_PADDING = HIT_PADDING + 1.0E-6D;
    private final List<Candidate> candidates = new ArrayList<>();
    private final List<Candidate> largeCandidates = new ArrayList<>();
    private final Long2ObjectOpenHashMap<List<Candidate>> cells = new Long2ObjectOpenHashMap<>();
    private final List<List<Candidate>> cellPool = new ArrayList<>();
    private ClientWorld indexedWorld;
    private long indexedTick;
    private float indexedProgress;
    private int count;
    private long queryId;
    private Candidate nearest;
    private Vec3d hitPosition;
    private double nearestDistance;
    private double lowX, highX, lowY, highY, lowZ, highZ;
    private long lastCell = Long.MIN_VALUE;
    private List<Candidate> lastBucket;

    EntityHitResult raycast(ClientWorld world, float progress, Vec3d from, Vec3d to, Entity owner) {
        long tick = world.getTime();
        if (world != indexedWorld || tick != indexedTick || progress != indexedProgress) refresh(world, tick, progress);
        if (count == 0) return null;

        double minX = Math.min(from.x, to.x) - SEARCH_PADDING, maxX = Math.max(from.x, to.x) + SEARCH_PADDING;
        double minY = Math.min(from.y, to.y) - SEARCH_PADDING, maxY = Math.max(from.y, to.y) + SEARCH_PADDING;
        double minZ = Math.min(from.z, to.z) - SEARCH_PADDING, maxZ = Math.max(from.z, to.z) + SEARCH_PADDING;
        // Reject segments outside the union before walking cells or the small-world list.
        if (minY > highY || maxY < lowY || minX > highX || maxX < lowX || minZ > highZ || maxZ < lowZ) return null;
        int firstX = cell(minX), lastX = cell(maxX), firstZ = cell(minZ), lastZ = cell(maxZ);
        nearest = null;
        hitPosition = null;
        nearestDistance = Double.MAX_VALUE;
        queryId++;
        if (cells.isEmpty() || cellCount(firstX, lastX, firstZ, lastZ) >= cells.size()) {
            for (int i = 0; i < count; i++) {
                test(candidates.get(i), owner, from, to, minX, maxX, minY, maxY, minZ, maxZ);
            }
        } else {
            for (int x = firstX; x <= lastX; x++) {
                for (int z = firstZ; z <= lastZ; z++) {
                    long cell = key(x, z);
                    if (lastCell != cell) {
                        lastCell = cell;
                        lastBucket = cells.get(cell);
                    }
                    List<Candidate> bucket = lastBucket;
                    if (bucket == null) continue;
                    for (int i = 0; i < bucket.size(); i++) {
                        test(bucket.get(i), owner, from, to, minX, maxX, minY, maxY, minZ, maxZ);
                    }
                }
            }
            for (int i = 0; i < largeCandidates.size(); i++) {
                test(largeCandidates.get(i), owner, from, to, minX, maxX, minY, maxY, minZ, maxZ);
            }
        }
        return nearest == null ? null : new EntityHitResult(nearest.entity, hitPosition);
    }

    private void test(Candidate candidate, Entity owner, Vec3d from, Vec3d to,
                      double minX, double maxX, double minY, double maxY, double minZ, double maxZ) {
        if (candidate.queryId == queryId) return;
        candidate.queryId = queryId;
        if (candidate.entity == owner) return;
        Box bounds = candidate.bounds;
        if (bounds.maxX < minX || bounds.minX > maxX || bounds.maxY < minY || bounds.minY > maxY
                || bounds.maxZ < minZ || bounds.minZ > maxZ) return;
        if (!candidate.entity.isAlive()) return;
        if (candidate.hitBox == null) candidate.hitBox = bounds.expand(HIT_PADDING);
        Vec3d position = candidate.hitBox.raycast(from, to).orElse(null);
        if (position == null) return;

        double distance = from.squaredDistanceTo(position);
        if (distance < nearestDistance || distance == nearestDistance
                && nearest != null && candidate.order < nearest.order) {
            nearest = candidate;
            hitPosition = position;
            nearestDistance = distance;
        }
    }

    private void refresh(ClientWorld world, long tick, float progress) {
        if (world != indexedWorld) clear();
        indexedWorld = world;
        indexedTick = tick;
        indexedProgress = progress;
        // Buckets contain ordered slots, not entity references. An immutable Box
        // can survive many rendered frames. Movement within the same cells only
        // invalidates the narrow-phase box and the overall rejection bounds.
        int previousCount = count;
        count = 0;
        boolean boundsChanged = false;
        boolean cellsChanged = false;
        for (LivingEntity living : RenderEntityIndex.of(world).living) {
            if (!living.isAlive()) continue;
            if (count == candidates.size()) candidates.add(new Candidate(count));
            Candidate candidate = candidates.get(count++);
            candidate.entity = living;
            Box box = living.getBoundingBox();
            if (box != candidate.bounds) {
                boundsChanged = true;
                cellsChanged |= candidate.setBounds(box);
            }
        }
        for (int i = count; i < previousCount; i++) candidates.get(i).release();
        if (!boundsChanged && count == previousCount) return;
        lowX = lowY = lowZ = Double.POSITIVE_INFINITY;
        highX = highY = highZ = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++) {
            Box box = candidates.get(i).bounds;
            lowX = Math.min(lowX, box.minX);
            lowY = Math.min(lowY, box.minY);
            lowZ = Math.min(lowZ, box.minZ);
            highX = Math.max(highX, box.maxX);
            highY = Math.max(highY, box.maxY);
            highZ = Math.max(highZ, box.maxZ);
        }
        if (!cellsChanged && count == previousCount) return;
        clearCells();
        if (count < MIN_INDEX_SIZE) return;
        for (int i = 0; i < count; i++) {
            Candidate candidate = candidates.get(i);
            if (candidate.large) {
                largeCandidates.add(candidate);
                continue;
            }
            for (int x = candidate.firstX; x <= candidate.lastX; x++) {
                for (int z = candidate.firstZ; z <= candidate.lastZ; z++) {
                    long key = key(x, z);
                    List<Candidate> bucket = cells.get(key);
                    if (bucket == null) {
                        int index = cells.size();
                        if (index == cellPool.size()) cellPool.add(new ArrayList<>());
                        bucket = cellPool.get(index);
                        cells.put(key, bucket);
                    }
                    bucket.add(candidate);
                }
            }
        }
    }

    private void clearCells() {
        lastCell = Long.MIN_VALUE;
        lastBucket = null;
        for (int i = 0; i < cells.size(); i++) cellPool.get(i).clear();
        cells.clear();
        largeCandidates.clear();
    }

    void clear() {
        clearCells();
        for (int i = 0; i < count; i++) candidates.get(i).release();
        count = 0;
        indexedWorld = null;
        nearest = null;
        hitPosition = null;
    }

    private static int cell(double coordinate) {
        return MathHelper.floor(coordinate) >> CELL_SHIFT;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | (z & 0xFFFFFFFFL);
    }

    private static long cellCount(int firstX, int lastX, int firstZ, int lastZ) {
        return (lastX - firstX + 1L) * (lastZ - firstZ + 1L);
    }

    private static final class Candidate {
        private final int order;
        private LivingEntity entity;
        private Box bounds;
        private Box hitBox;
        private long queryId;
        private int firstX, lastX, firstZ, lastZ;
        private boolean large;

        private boolean setBounds(Box box) {
            int x0 = cell(box.minX), x1 = cell(box.maxX);
            int z0 = cell(box.minZ), z1 = cell(box.maxZ);
            boolean oversized = cellCount(x0, x1, z0, z1) > 16 || box.isNaN();
            boolean changed = x0 != firstX || x1 != lastX || z0 != firstZ || z1 != lastZ || large != oversized;
            firstX = x0;
            lastX = x1;
            firstZ = z0;
            lastZ = z1;
            large = oversized;
            bounds = box;
            hitBox = null;
            return changed;
        }

        private void release() {
            entity = null;
            bounds = hitBox = null;
        }

        private Candidate(int order) {
            this.order = order;
        }
    }
}
