package ru.recoin.implement.features.modules.combat;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.entity.*;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.common.util.task.scripts.Script;
import ru.recoin.implement.events.player.EntitySpawnEvent;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.SnapSmoothMode;
import ru.recoin.implement.features.modules.render.ProjectilePrediction;

import java.util.Comparator;
import java.util.Objects;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class TargetPearl extends Module {
    static double MAX_LANDING_ERROR = 3.0D;
    StopWatch stopWatch = new StopWatch();
    Script script = new Script();
    @NonFinal Angle pendingAngle;
    @NonFinal boolean throwScheduled;
    @NonFinal int pendingSince;

    SelectSetting modeSetting = new SelectSetting("Mode", "When will target pearl work")
            .value("Bind", "Always").selected("Always");

    SelectSetting targetSetting = new SelectSetting("Targets", "Targets for which pearls will be thrown")
            .value("Aura Target", "All").selected("All");

    BindSetting throwSetting = new BindSetting("Throw","Throw Key").visible(()-> modeSetting.isSelected("Bind"));

    ValueSetting distanceSetting = new ValueSetting("Distance", "Minimum distance to the enemy pearl's predicted landing point")
            .setValue(10).range(8, 20);

    public TargetPearl() {
        super("TargetPearl","Target Pearl", ModuleCategory.COMBAT);
        setup(modeSetting, targetSetting, throwSetting, distanceSetting);
    }

    @EventHandler
    public void onEntitySpawn(EntitySpawnEvent e) {
        if (mc.world != null && e.getEntity() instanceof EnderPearlEntity pearl && pearl.getOwner() == null)
            mc.world.getPlayers().stream().filter(p -> p.distanceTo(pearl) <= 4.5)
                    .min(Comparator.comparingDouble(p -> p.distanceTo(pearl))).ifPresent(pearl::setOwner);
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (e.getType() == EventType.PRE) {
            if (pendingAngle != null) {
                RotationController.INSTANCE.rotateTo(pendingAngle, 1,
                        new RotationConfig(new SnapSmoothMode(), true, true), TaskPriority.HIGH_IMPORTANCE_3, this);
                return;
            }
            if (mc.player == null || mc.world == null || mc.currentScreen != null || mc.player.isUsingItem()
                    || mc.player.isGliding() || mc.player.getItemCooldownManager().isCoolingDown(Items.ENDER_PEARL.getDefaultStack())) return;
            LivingEntity target = Aura.getInstance().getLastTarget();
            Slot slot = PlayerInventoryUtil.getSlot(Items.ENDER_PEARL);

            if (slot == null || !stopWatch.finished(2000)) return;
            if (modeSetting.isSelected("Bind") && !PlayerIntersectionUtil.isKey(throwSetting)) return;
            if (PlayerIntersectionUtil.streamEntities().filter(EnderPearlEntity.class::isInstance).map(EnderPearlEntity.class::cast)
                    .anyMatch(pearl -> Objects.equals(pearl.getOwner(), mc.player))) {
                stopWatch.reset();
                return;
            }

            ProjectilePrediction prediction = ProjectilePrediction.getInstance();
            Map<EnderPearlEntity, HitResult> landings = new HashMap<>();
            PlayerIntersectionUtil.streamEntities().filter(EnderPearlEntity.class::isInstance).map(EnderPearlEntity.class::cast)
                    .filter(pearl -> pearl.getOwner() != null && pearl.getOwner() != mc.player && !FriendUtils.isFriend(pearl.getOwner())
                            && (targetSetting.isSelected("All") || (target != null && target.equals(pearl.getOwner()))))
                    .filter(pearl -> landing(landings, prediction, pearl) != null)
                    .min(Comparator.comparingDouble(pearl -> mc.player.squaredDistanceTo(landings.get(pearl).getPos())))
                    .ifPresent(pearl -> {
                        HitResult targetResult = landings.get(pearl);
                        if (targetResult == null || mc.player.getEntityPos().distanceTo(targetResult.getPos()) <= distanceSetting.getInt()
                                || mc.player.getEntityPos().distanceTo(targetResult.getPos()) > 120) return;
                        Vec3d eyePos = mc.player.getEyePos().add(mc.player.getEntityPos().subtract(SimulatedPlayer.simulateLocalPlayer(1).pos));
                        float yaw = AngleUtil.fromVec3d(targetResult.getPos().subtract(eyePos)).getYaw();
                        findThrowAngle(prediction, slot, yaw, targetResult.getPos()).ifPresent(angle -> {
                            pendingAngle = angle;
                            throwScheduled = false;
                            pendingSince = mc.player.age;
                            RotationController.INSTANCE.rotateTo(angle, 1, new RotationConfig(new SnapSmoothMode(),true,true), TaskPriority.HIGH_IMPORTANCE_3, this);
                        });
                    });
        }
    }

    @EventHandler
    public void onPostMotion(PostMotionEvent e) {
        script.update();
        if (pendingAngle == null || mc.player == null || mc.world == null) return;
        if (mc.player.age - pendingSince > 40) { cancelThrow(); return; }
        if (throwScheduled) {
            if (!PlayerInventoryComponent.isInventoryActionBusy()) cancelThrow();
            return;
        }
        Slot slot = PlayerInventoryUtil.getSlot(Items.ENDER_PEARL);
        if (slot == null || mc.player.getItemCooldownManager().isCoolingDown(Items.ENDER_PEARL.getDefaultStack())) { cancelThrow(); return; }
        if (RotationController.computeRotationDifference(RotationController.INSTANCE.getServerAngle(), pendingAngle) > 1.0D) return;
        throwScheduled = true;
        ScreenWalkInventorySync.swapUseRestore(slot, () -> {
            Angle sent = RotationController.INSTANCE.getRotation();
            RotationController.setForcedInteractAngle(sent);
            try {
                PlayerIntersectionUtil.interactItem(net.minecraft.util.Hand.MAIN_HAND, sent);
            } finally {
                RotationController.setForcedInteractAngle(null);
            }
        });
        stopWatch.reset();
    }

    private HitResult landing(Map<EnderPearlEntity, HitResult> cache, ProjectilePrediction prediction, EnderPearlEntity pearl) {
        if (cache.containsKey(pearl)) return cache.get(pearl);
        HitResult result = prediction.calcTrajectory(pearl);
        cache.put(pearl, result);
        return result;
    }

    private Optional<Angle> findThrowAngle(ProjectilePrediction prediction, Slot slot, float yaw, Vec3d goal) {
        float bestPitch = Float.NaN;
        double bestError = MAX_LANDING_ERROR;
        for (int pitch = -89; pitch <= 89; pitch += 3) {
            double error = landingError(prediction, slot, yaw, pitch, goal);
            if (error < bestError || error == bestError && pitch > bestPitch) {
                bestError = error;
                bestPitch = pitch;
            }
        }
        if (Float.isNaN(bestPitch)) return Optional.empty();
        float coarse = bestPitch;
        for (float pitch = Math.max(-89.0F, coarse - 3.0F); pitch <= Math.min(89.0F, coarse + 3.0F); pitch += 0.25F) {
            double error = landingError(prediction, slot, yaw, pitch, goal);
            if (error < bestError) {
                bestError = error;
                bestPitch = pitch;
            }
        }
        return Optional.of(new Angle(yaw, bestPitch));
    }

    private double landingError(ProjectilePrediction prediction, Slot slot, float yaw, float pitch, Vec3d goal) {
        HitResult result = prediction.checkTrajectory(new Angle(yaw, pitch).toVector(),
                new EnderPearlEntity(mc.world, mc.player, slot.getStack()), 1.5);
        return result == null ? Double.MAX_VALUE : result.getPos().distanceTo(goal);
    }

    private void cancelThrow() {
        pendingAngle = null;
        throwScheduled = false;
        RotationController.INSTANCE.release(this);
    }

    @Override
    public void deactivate() {
        cancelThrow();
        super.deactivate();
    }
}