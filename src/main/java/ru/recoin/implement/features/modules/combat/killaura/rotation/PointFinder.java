package ru.recoin.implement.features.modules.combat.killaura.rotation;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Pair;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.features.modules.combat.BackTrack;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PointFinder implements QuickImports {
    private final Random random = new SecureRandom();
    private Vec3d offset = Vec3d.ZERO;
    public Pair<Vec3d, Box> computeVector(LivingEntity entity, float maxDistance, Angle initialAngle, Vec3d velocity, boolean ignoreWalls) {
        return computeVector(entity, maxDistance, initialAngle, velocity, ignoreWalls, false);
    }

    public Pair<Vec3d, Box> computeVector(LivingEntity entity, float maxDistance, Angle initialAngle, Vec3d velocity,
                                          boolean ignoreWalls, boolean onlyThroughPartialBlocks) {
        Pair<List<Vec3d>, Box> candidatePoints = generateCandidatePoints(entity, maxDistance, ignoreWalls, onlyThroughPartialBlocks);
        Vec3d bestVector = findBestVector(candidatePoints.getLeft(), initialAngle);
        updateOffset(velocity);
        return new Pair<>((bestVector == null ? BackTrack.eyePosition(entity) : bestVector).add(offset), candidatePoints.getRight());
    }

    public Pair<Vec3d, Box> computeMultiPointVector(LivingEntity entity, float maxDistance, Angle initialAngle, Vec3d velocity, boolean ignoreWalls) {
        return computeMultiPointVector(entity, maxDistance, initialAngle, velocity, ignoreWalls, false);
    }

    public Pair<Vec3d, Box> computeMultiPointVector(LivingEntity entity, float maxDistance, Angle initialAngle, Vec3d velocity,
                                                    boolean ignoreWalls, boolean onlyThroughPartialBlocks) {
        Pair<List<Vec3d>, Box> candidatePoints = generateMultiPointCandidatePoints(entity, maxDistance, ignoreWalls, onlyThroughPartialBlocks);
        Vec3d bestVector = findBestVector(candidatePoints.getLeft(), initialAngle);
        updateOffset(velocity);
        return new Pair<>((bestVector == null ? BackTrack.eyePosition(entity) : bestVector).add(offset), candidatePoints.getRight());
    }

    public Pair<Vec3d, Box> computeRandomMultiPointVector(LivingEntity entity, float maxDistance, boolean ignoreWalls) {
        Pair<List<Vec3d>, Box> candidates = generateMultiPointCandidatePoints(entity, maxDistance, ignoreWalls);
        List<Vec3d> points = candidates.getLeft();
        Vec3d point = points.isEmpty() ? BackTrack.eyePosition(entity) : points.get(random.nextInt(points.size()));
        return new Pair<>(point, candidates.getRight());
    }

    public Pair<Vec3d, Box> computeSnapHitVector(LivingEntity entity, float maxDistance, Angle cameraAngle, boolean ignoreWalls) {
        return computeSnapHitVector(entity, maxDistance, cameraAngle, ignoreWalls, false);
    }

    public Pair<Vec3d, Box> computeSnapHitVector(LivingEntity entity, float maxDistance, Angle cameraAngle,
                                                 boolean ignoreWalls, boolean onlyThroughPartialBlocks) {
        Box entityBox = BackTrack.boundingBox(entity);
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d endPos = eyePos.add(cameraAngle.toVector().multiply(maxDistance));

        return entityBox.raycast(eyePos, endPos)
                .filter(point -> isValidPoint(eyePos, point, maxDistance, ignoreWalls, onlyThroughPartialBlocks))
                .map(point -> new Pair<>(point, entityBox))
                .orElseGet(() -> computeVector(entity, maxDistance, cameraAngle, Vec3d.ZERO,
                        ignoreWalls, onlyThroughPartialBlocks));
    }

    public Pair<List<Vec3d>, Box> generateCandidatePoints(LivingEntity entity, float maxDistance, boolean ignoreWalls) {
        return generateCandidatePoints(entity, maxDistance, ignoreWalls, false);
    }

    public Pair<List<Vec3d>, Box> generateCandidatePoints(LivingEntity entity, float maxDistance,
                                                           boolean ignoreWalls, boolean onlyThroughPartialBlocks) {
        Box entityBox = BackTrack.boundingBox(entity);
        double stepY = entityBox.getLengthY() / 10.0F;
        List<Vec3d> list = new ArrayList<>(11);
        Vec3d center = entityBox.getCenter();
        Vec3d eye = mc.player.getEyePos();
        if (stepY > 0.0D) {
            for (double y = entityBox.minY; y <= entityBox.maxY; y += stepY) {
                Vec3d point = new Vec3d(center.x, y, center.z);
                if (isValidPoint(eye, point, maxDistance, ignoreWalls, onlyThroughPartialBlocks)) list.add(point);
            }
        }

        return new Pair<>(list, entityBox);
    }

    public Pair<List<Vec3d>, Box> generateMultiPointCandidatePoints(LivingEntity entity, float maxDistance, boolean ignoreWalls) {
        return generateMultiPointCandidatePoints(entity, maxDistance, ignoreWalls, false);
    }

    public Pair<List<Vec3d>, Box> generateMultiPointCandidatePoints(LivingEntity entity, float maxDistance,
                                                                     boolean ignoreWalls, boolean onlyThroughPartialBlocks) {
        Box entityBox = BackTrack.boundingBox(entity);
        double stepX = Math.max(entityBox.getLengthX() / 4.0D, 0.04D);
        double stepY = Math.max(entityBox.getLengthY() / 10.0D, 0.04D);
        double stepZ = Math.max(entityBox.getLengthZ() / 4.0D, 0.04D);

        double minAimY = entityBox.minY + entityBox.getLengthY() * 0.22D;

        List<Vec3d> list = new ArrayList<>();
        Vec3d eye = mc.player.getEyePos();
        for (double x = entityBox.minX; x <= entityBox.maxX + 1.0E-4D; x += stepX) {
            for (double y = minAimY; y <= entityBox.maxY + 1.0E-4D; y += stepY) {
                for (double z = entityBox.minZ; z <= entityBox.maxZ + 1.0E-4D; z += stepZ) {
                    Vec3d point = new Vec3d(clamp(x, entityBox.minX, entityBox.maxX),
                            clamp(y, minAimY, entityBox.maxY), clamp(z, entityBox.minZ, entityBox.maxZ));
                    if (isValidPoint(eye, point, maxDistance, ignoreWalls, onlyThroughPartialBlocks)) list.add(point);
                }
            }
        }

        return new Pair<>(list, entityBox);
    }

    public boolean hasValidPoint(LivingEntity entity, float maxDistance, boolean ignoreWalls) {
        return hasValidPoint(entity, maxDistance, ignoreWalls, false);
    }

    public boolean hasValidPoint(LivingEntity entity, float maxDistance, boolean ignoreWalls,
                                 boolean onlyThroughPartialBlocks) {
        Box entityBox = BackTrack.boundingBox(entity);
        double stepY = entityBox.getLengthY() / 10.0F;
        if (stepY <= 0.0D) return false;
        Vec3d center = entityBox.getCenter();
        Vec3d eye = mc.player.getEyePos();
        for (double y = entityBox.minY; y < entityBox.maxY; y += stepY) {
            if (isValidPoint(eye, new Vec3d(center.x, y, center.z), maxDistance,
                    ignoreWalls, onlyThroughPartialBlocks)) return true;
        }
        return false;
    }

    private boolean isValidPoint(Vec3d startPoint, Vec3d endPoint, float maxDistance, boolean ignoreWalls,
                                 boolean onlyThroughPartialBlocks) {
        if (maxDistance < 0.0F || startPoint.squaredDistanceTo(endPoint) > (double) maxDistance * maxDistance) return false;
        if (!ignoreWalls) {
            return RaytracingUtil.raycast(startPoint, endPoint, RaycastContext.ShapeType.COLLIDER).getType() != HitResult.Type.BLOCK;
        }
        return !onlyThroughPartialBlocks || RaytracingUtil.canSeeThroughPartialBlocks(startPoint, endPoint);
    }

    private Vec3d findBestVector(List<Vec3d> candidatePoints, Angle initialAngle) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d best = null;
        double bestDifference = Double.POSITIVE_INFINITY;
        for (Vec3d point : candidatePoints) {
            double difference = calculateRotationDifference(eye, point, initialAngle);
            if (difference < bestDifference) {
                bestDifference = difference;
                best = point;
            }
        }
        return best;
    }

    private double calculateRotationDifference(Vec3d startPoint, Vec3d endPoint, Angle initialAngle) {
        Angle targetAngle = AngleUtil.fromVec3d(endPoint.subtract(startPoint));
        Angle delta = AngleUtil.calculateDelta(initialAngle, targetAngle);
        return Math.hypot(delta.getYaw(), delta.getPitch());
    }

    private void updateOffset(Vec3d velocity) {
        if (velocity.lengthSquared() == 0.0D) {
            offset = Vec3d.ZERO;
            return;
        }
        offset = offset.add(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).multiply(velocity);
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
