package ru.recoin.implement.features.modules.combat.killaura.target;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.entity.EntityCompat;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.features.modules.combat.AntiBot;
import ru.recoin.implement.features.modules.combat.BackTrack;
import ru.recoin.implement.features.modules.combat.killaura.rotation.*;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.LinearSmoothMode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TargetSelector implements QuickImports {
    final PointFinder pointFinder = new PointFinder();
    LivingEntity currentTarget;
    Stream<LivingEntity> potentialTargets;

    public TargetSelector() {
        this.currentTarget = null;
    }

    public void lockTarget(LivingEntity target) {
        if (this.currentTarget == null) {
            this.currentTarget = target;
        }
    }

    public void releaseTarget() {
        this.currentTarget = null;
    }

    public void validateTarget(Predicate<LivingEntity> predicate) {
        findFirstMatch(predicate).ifPresent(this::lockTarget);

        if (this.currentTarget != null && !predicate.test(this.currentTarget)) {
            releaseTarget();
        }
    }

    LivingEntity lockedFovTarget;

    public void resetFovLock() {
        lockedFovTarget = null;
    }

    public void setLockedFovTarget(LivingEntity target) {
        this.lockedFovTarget = target;
    }

    public void searchTargets(Iterable<Entity> entities, float maxDistance, float maxFov, boolean ignoreWalls) {
        searchTargets(entities, maxDistance, maxFov, ignoreWalls, "Distance");
    }

    public void searchTargets(Iterable<Entity> entities, float maxDistance, float maxFov, boolean ignoreWalls, String priority) {
        searchTargets(entities, maxDistance, maxFov, ignoreWalls, false, priority);
    }

    public void searchTargets(Iterable<Entity> entities, float maxDistance, float maxFov, boolean ignoreWalls,
                              boolean onlyThroughPartialBlocks, String priority) {
        searchTargets(entities, maxDistance, maxFov, ignoreWalls, onlyThroughPartialBlocks, priority,
                entity -> true);
    }

    public void searchTargets(Iterable<Entity> entities, float maxDistance, float maxFov, boolean ignoreWalls,
                              boolean onlyThroughPartialBlocks, String priority,
                              Predicate<LivingEntity> candidateFilter) {
        if (currentTarget != null && (!pointFinder.hasValidPoint(currentTarget, maxDistance, ignoreWalls, onlyThroughPartialBlocks)
                || getFov(currentTarget, maxDistance, ignoreWalls, onlyThroughPartialBlocks) > maxFov)) {
            releaseTarget();
        }

        this.potentialTargets = createStreamFromEntities(entities, maxDistance, maxFov, ignoreWalls,
                onlyThroughPartialBlocks, priority, candidateFilter);
    }

    private double getFov(LivingEntity entity, float maxDistance, boolean ignoreWalls) {
        return getFov(entity, maxDistance, ignoreWalls, false);
    }

    private double getFov(LivingEntity entity, float maxDistance, boolean ignoreWalls, boolean onlyThroughPartialBlocks) {
        Vec3d attackVector = pointFinder.computeVector(entity, maxDistance, RotationController.INSTANCE.getRotation(),
                Vec3d.ZERO, ignoreWalls, onlyThroughPartialBlocks).getLeft();
        return RaytracingUtil.rayTrace(maxDistance, BackTrack.boundingBox(entity), onlyThroughPartialBlocks) ? 0 : RotationController.computeRotationDifference(AngleUtil.cameraAngle(), AngleUtil.calculateAngle(attackVector));
    }

    private Stream<LivingEntity> createStreamFromEntities(Iterable<Entity> entities, float maxDistance, float maxFov,
                                                          boolean ignoreWalls, boolean onlyThroughPartialBlocks, String priority,
                                                          Predicate<LivingEntity> candidateFilter) {
        String sortPriority = priority == null ? "" : priority.toLowerCase();
        List<TargetCandidate> candidates = new ArrayList<>();
        Vec3d eye = mc.player.getEyePos();
        double maxDistanceSquared = (double) maxDistance * maxDistance;
        for (Entity entity : entities) {
            if (!(entity instanceof LivingEntity living)
                    || !candidateFilter.test(living)) continue;
            Box box = BackTrack.boundingBox(living);
            double dx = eye.x < box.minX ? box.minX - eye.x : Math.max(0.0D, eye.x - box.maxX);
            double dy = eye.y < box.minY ? box.minY - eye.y : Math.max(0.0D, eye.y - box.maxY);
            double dz = eye.z < box.minZ ? box.minZ - eye.z : Math.max(0.0D, eye.z - box.maxZ);
            if (dx * dx + dy * dy + dz * dz > maxDistanceSquared
                    || !pointFinder.hasValidPoint(living, maxDistance, ignoreWalls, onlyThroughPartialBlocks)) continue;
            double fov = getFov(living, maxDistance, ignoreWalls, onlyThroughPartialBlocks);
            if (!(fov < maxFov)) continue;
            double score = switch (sortPriority) {
                case "fov" -> getFov(living, maxDistance, ignoreWalls, onlyThroughPartialBlocks);
                case "health" -> living.getHealth() + living.getAbsorptionAmount();
                case "armor" -> living.getArmor();
                default -> living.squaredDistanceTo(mc.player);
            };
            candidates.add(new TargetCandidate(living, score));
        }
        candidates.sort(Comparator.comparingDouble(TargetCandidate::score));
        return candidates.stream().map(TargetCandidate::entity);
    }

    private record TargetCandidate(LivingEntity entity, double score) { }

    private Optional<LivingEntity> findFirstMatch(Predicate<LivingEntity> predicate) {
        return this.potentialTargets.filter(predicate).findFirst();
    }

    @RequiredArgsConstructor
    @FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
    public static class EntityFilter {
        List<String> targetSettings;

        public boolean isValid(LivingEntity entity) {
            if (isLocalPlayer(entity)) return false;
            if (isInvalidHealth(entity)) return false;
            if (isBotPlayer(entity)) return false;
            return isValidEntityType(entity);
        }

        private boolean isLocalPlayer(LivingEntity entity) {
            return entity == mc.player;
        }

        private boolean isInvalidHealth(LivingEntity entity) {
            return !entity.isAlive() || entity.getHealth() <= 0;
        }

        private boolean isBotPlayer(LivingEntity entity) {
            return entity instanceof PlayerEntity player && AntiBot.getInstance().isBot(player);
        }

        private boolean isNakedPlayer(PlayerEntity player) {
            for (var stack : EntityCompat.getArmorItems(player)) if (!stack.isEmpty()) return false;
            return true;
        }

        private boolean isValidEntityType(LivingEntity entity) {
            return switch (entity) {
                case PlayerEntity player when FriendUtils.isFriend(player) -> targetSettings.contains("Friends");
                case PlayerEntity player -> targetSettings.contains("Players")
                        || (targetSettings.contains("Naked Player") && isNakedPlayer(player));
                case AnimalEntity animal -> targetSettings.contains("Animals");
                case MobEntity mob -> targetSettings.contains("Mobs");
                default -> false;
            };
        }
    }
}
