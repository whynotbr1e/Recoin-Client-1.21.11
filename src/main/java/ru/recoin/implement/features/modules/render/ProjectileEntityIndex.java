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

    EntityHitResult raycast(ClientWorld world, float progress, Vec3d from, Vec3d to, Entity owner) {
        long tick = world.getTime();
        if (world != indexedWorld || tick != indexedTick || progress != indexedProgress) rebuild(world, tick, progress);
        if (count == 0) return null;

        double minX = Math.min(from.x, to.x) - SEARCH_PADDING, maxX = Math.max(from.x, to.x) + SEARCH_PADDING;
        double minY = Math.min(from.y, to.y) - SEARCH_PADDING, maxY = Math.max(from.y, to.y) + SEARCH_PADDING;
        double minZ = Math.min(from.z, to.z) - SEARCH_PADDING, maxZ = Math.max(from.z, to.z) + SEARCH_PADDING;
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
                    List<Candidate> bucket = cells.get(key(x, z));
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
        if (candidate.entity == owner || !candidate.entity.isAlive()) return;
        Box bounds = candidate.bounds;
        if (bounds.maxX < minX || bounds.minX > maxX || bounds.maxY < minY || bounds.minY > maxY
                || bounds.maxZ < minZ || bounds.minZ > maxZ) return;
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

    private void rebuild(ClientWorld world, long tick, float progress) {
        clear();
        indexedWorld = world;
        indexedTick = tick;
        indexedProgress = progress;
        for (Entity entity : RenderEntityIndex.WORLD.collisionTargets(world)) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) continue;
            if (count == candidates.size()) candidates.add(new Candidate(count));
            Candidate candidate = candidates.get(count++);
            candidate.entity = living;
            candidate.bounds = living.getBoundingBox();
        }
        if (count < MIN_INDEX_SIZE) return;
        for (int i = 0; i < count; i++) {
            Candidate candidate = candidates.get(i);
            Box bounds = candidate.bounds;
            int firstX = cell(bounds.minX), lastX = cell(bounds.maxX);
            int firstZ = cell(bounds.minZ), lastZ = cell(bounds.maxZ);
            if (cellCount(firstX, lastX, firstZ, lastZ) > 16 || bounds.isNaN()) {
                largeCandidates.add(candidate);
                continue;
            }
            for (int x = firstX; x <= lastX; x++) {
                for (int z = firstZ; z <= lastZ; z++) {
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

    void clear() {
        for (int i = 0; i < cells.size(); i++) cellPool.get(i).clear();
        for (int i = 0; i < count; i++) {
            Candidate candidate = candidates.get(i);
            candidate.entity = null;
            candidate.bounds = null;
            candidate.hitBox = null;
        }
        cells.clear();
        largeCandidates.clear();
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

        private Candidate(int order) {
            this.order = order;
        }
    }
}
