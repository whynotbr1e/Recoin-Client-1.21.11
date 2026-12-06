package ru.recoin.implement.features.modules.combat.killaura.rotation.funtime;

import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.BackTrack;
import ru.recoin.implement.features.modules.combat.MaceUtil;
import ru.recoin.implement.features.modules.combat.killaura.attack.AttackPerpetrator.AttackPerpetratorConfigurable;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.mixins.ClientPlayerEntityRotationAccessor;
import ru.recoin.implement.features.modules.combat.killaura.target.TargetSelector;

import java.util.Random;

public final class FunTimeCombat implements QuickImports {
    private final Random random = new Random();
    private ClientPlayerEntity player;
    private ClientWorld world;
    private Item item;
    private int slot = -1;
    private int nextAttackTick;
    private int sprintTick = -1;
    private float swordThreshold;
    private boolean smashed;

    public void reset() {
        player = null;
        world = null;
        item = null;
        slot = -1;
        nextAttackTick = 0;
        sprintTick = -1;
        smashed = false;
        swordThreshold = random.nextFloat(0.72F, 0.92F);
    }

    private boolean context() {
        if (mc.player == null || mc.world == null) return false;
        if (player != mc.player || world != mc.world) {
            reset();
            player = mc.player;
            world = mc.world;
        }
        Item held = player.getMainHandStack().getItem();
        int selected = player.getInventory().getSelectedSlot();
        if (held != item || selected != slot) {
            swordThreshold = random.nextFloat(0.72F, 0.92F);
            item = held;
            slot = selected;
        }
        if (player.isTouchingWater() || player.isOnGround() || player.getVelocity().y >= 0.0) smashed = false;
        return true;
    }

    public boolean enabled(Aura aura) {
        return aura != null && aura.isState() && aura.getAimMode().isSelected("FunTime");
    }

    public boolean canPrepareAim(AttackPerpetratorConfigurable config, int lead) {
        return ready(config, lead, false, true);
    }

    public boolean canPrepareAttack(AttackPerpetratorConfigurable config, int lead) {
        return ready(config, lead, true, true);
    }

    public boolean canCommitAttack(AttackPerpetratorConfigurable config) {
        return ready(config, 0, true, false);
    }

    public LivingEntity selectTarget(Aura aura, LivingEntity current, float range, TargetSelector.EntityFilter filter) {
        if (!context()) return null;
        if (validTarget(aura, current, range, filter)) return current;
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0F);
        LivingEntity best = null;
        double bestAngle = Double.POSITIVE_INFINITY;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (var entity : world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || !validTarget(aura, living, range, filter)) continue;
            Box box = BackTrack.boundingBox(living);
            double margin = Math.min(0.05, box.getLengthY() * 0.1);
            Vec3d point = new Vec3d((box.minX + box.maxX) * 0.5, Math.clamp(eye.y, box.minY + margin, box.maxY - margin),
                    (box.minZ + box.maxZ) * 0.5).subtract(eye);
            double angle = point.lengthSquared() < 1e-12 ? 0.0 : 1.0 - look.dotProduct(point.normalize());
            double distance = box.squaredMagnitude(eye);
            if (angle < bestAngle || angle == bestAngle && (distance < bestDistance
                    || distance == bestDistance && (best == null || living.getId() < best.getId()))) {
                best = living;
                bestAngle = angle;
                bestDistance = distance;
            }
        }
        return best;
    }

    private boolean validTarget(Aura aura, LivingEntity target, float range, TargetSelector.EntityFilter filter) {
        if (target == null || target == player || !target.isAlive() || target.isRemoved() || target.isSpectator()
                || !target.isAttackable() || !target.canHit() || world.getEntityById(target.getId()) != target
                || !filter.isValid(target)) return false;
        Box box = BackTrack.boundingBox(target);
        if (box.squaredMagnitude(player.getEyePos()) > range * range) return false;
        if (aura.getAttackSetting().isSelected("Ignore The Walls") || aura.getAttackSetting().isSelected("Wall Bypass")) return true;
        return player.canSee(target) || visiblePoint(player.getEyePos(), box) != null;
    }

    private boolean ready(AttackPerpetratorConfigurable config, int lead, boolean checkCritical, boolean preparing) {
        if (!context() || config == null || config.getTarget() == null || mc.interactionManager == null
                || mc.isPaused() || !player.isAlive() || player.isSpectator() || mc.getCameraEntity() != player
                || mc.interactionManager.isBreakingBlock() || PlayerInventoryComponent.isInventoryActionBusy()) return false;
        var target = config.getTarget();
        if (target.isRemoved() || !target.isAlive() || !target.isAttackable() || !target.canHit() || target.getEntityWorld() != world) return false;
        var clickAction = ru.recoin.implement.features.modules.misc.ClickAction.getInstance();
        if (clickAction != null && clickAction.isSilentWindChargeActive()) return false;
        if (config.isNoAttackInContainers() && mc.currentScreen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?>) return false;
        if (player.isUsingItem()) {
            UseAction action = player.getActiveItem().getUseAction();
            if (action == UseAction.EAT || action == UseAction.DRINK) {
                if (config.isEatAndAttack()) return false;
            } else if (action != UseAction.NONE) return false;
        }
        var stack = player.getMainHandStack();
        if (!stack.isItemEnabled(world.getEnabledFeatures()) || player.isBelowMinimumAttackCharge(stack, checkCritical ? 0 : lead)) return false;
        if (!FunTimeCombatRules.cooldownAllowed(player.isTouchingWater(), stack.isOf(Items.MACE), stack.isIn(ItemTags.SWORDS),
                player.getAttackCooldownProgress(lead), swordThreshold, smashed, player.isOnGround(), player.getVelocity().y,
                MaceUtil.isSmashReady(player), player.age, lead, nextAttackTick)) return false;
        if (checkCritical && !FunTimeCombatRules.criticalAllowed(criticalState(config), preparing)) return false;
        Box box = BackTrack.boundingBox(target);
        return box.squaredMagnitude(player.getEyePos()) <= config.getMaximumRange() * config.getMaximumRange()
                && targetVisible(config, box);
    }

    private FunTimeCombatRules.CriticalState criticalState(AttackPerpetratorConfigurable config) {
        boolean web = PlayerIntersectionUtil.isBoxInBlock(player.getBoundingBox(), Blocks.COBWEB);
        return new FunTimeCombatRules.CriticalState(config.isOnlyCritical(), config.isCritsOnlySpace(), player.isTouchingWater(),
                web, restrictedEffect(), player.isOnGround(), mc.options.jumpKey.isPressed(),
                player.input != null && player.input.playerInput.jump(), player.getMainHandStack().isOf(Items.MACE),
                MaceUtil.isSmashReady(player), player.getAttackCooldownProgress(0.5F), player.fallDistance,
                player.isClimbing(), immobile(), player.hasVehicle(), player.isSprinting());
    }

    private boolean immobile() {
        return player.isSleeping() || !player.isAlive();
    }

    private boolean restrictedEffect() {
        return player.hasStatusEffect(StatusEffects.BLINDNESS) || player.hasStatusEffect(StatusEffects.SLOW_FALLING)
                || player.hasStatusEffect(StatusEffects.LEVITATION);
    }

    private boolean targetVisible(AttackPerpetratorConfigurable config, Box box) {
        if (config.isIgnoreWalls()) return true;
        Vec3d eye = player.getEyePos();
        if (player.canSee(config.getTarget()) && box.equals(config.getTarget().getBoundingBox())) return true;
        return visiblePoint(eye, box) != null;
    }

    public static Vec3d visiblePoint(Vec3d eye, Box box) {
        Vec3d center = box.getCenter();
        Vec3d best = null;
        double distance = Double.MAX_VALUE;
        for (double y : new double[]{0.75, 0.55, 0.9, 0.35, 0.15}) {
            for (double x : new double[]{0.5, 0.15, 0.85}) for (double z : new double[]{0.5, 0.15, 0.85}) {
                Vec3d point = new Vec3d(box.minX + box.getLengthX() * x, box.minY + box.getLengthY() * y, box.minZ + box.getLengthZ() * z);
                double nextDistance = point.squaredDistanceTo(center);
                if (nextDistance < distance && mc.world.raycast(new RaycastContext(eye, point, RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, mc.player)).getType() == HitResult.Type.MISS) {
                    best = point;
                    distance = nextDistance;
                }
            }
            if (best != null) return best;
        }
        return null;
    }

    public boolean intersects(AttackPerpetratorConfigurable config, Angle rotation) {
        if (config == null || config.getTarget() == null || player == null) return false;
        Vec3d eye = player.getEyePos();
        Vec3d end = eye.add(rotation.toVector().multiply(config.getMaximumRange()));
        Box box = BackTrack.boundingBox(config.getTarget()).expand(config.getTarget().getTargetingMargin());
        Vec3d hit = box.contains(eye) ? eye : box.raycast(eye, end).orElse(null);
        if (hit == null) return false;
        var block = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, player));
        return block.getType() == HitResult.Type.MISS || eye.squaredDistanceTo(block.getPos()) >= eye.squaredDistanceTo(hit)
                || config.isIgnoreWalls();
    }

    public void attack(Aura aura, AttackPerpetratorConfigurable config) {
        if (!enabled(aura) || !context()) return;
        boolean readyNow = canPrepareAttack(config, 0);
        boolean prepareAim = canPrepareAim(config, 1);
        boolean hold = FunTimeCombatRules.prepareSprintReset(readyNow, config.isOnlyCritical(),
                !player.isOnGround() && player.getVelocity().y < 0.0, player.isTouchingWater(), player.isClimbing(),
                immobile(), player.hasVehicle(), restrictedEffect(), prepareAim);
        sprintTick = hold ? player.age : -1;
        boolean lastSentSprint = ((ClientPlayerEntityRotationAccessor) player).recoin$lastSprinting();
        if (hold && (player.isSprinting() || lastSentSprint)) {
            player.setSprinting(false);
            return;
        }
        if (!readyNow || !canCommitAttack(config) || lastSentSprint
                || !intersects(config, ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController.INSTANCE.getRotation())) return;
        Main.getInstance().getAttackPerpetrator().getAttackHandler().attackEntity(config);
    }

    public boolean holdsSprint(Aura aura) {
        return enabled(aura) && player == mc.player && world == mc.world && player != null && sprintTick == player.age;
    }

    public void onAttack() {
        if (!context()) return;
        var stack = player.getMainHandStack();
        if (stack.isOf(Items.MACE) && !player.isTouchingWater()) smashed = true;
        if (stack.isIn(ItemTags.SWORDS)) swordThreshold = random.nextFloat(0.72F, 0.92F);
        nextAttackTick = player.age + random.nextInt(4);
    }
}
