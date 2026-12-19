package ru.recoin.implement.features.modules.combat.killaura.rotation.funtime;

import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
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
import ru.recoin.implement.features.modules.movement.AirStuck;
import ru.recoin.implement.features.modules.combat.killaura.attack.AttackPerpetrator.AttackPerpetratorConfigurable;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.mixins.ClientPlayerEntityRotationAccessor;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RaytracingUtil;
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
        var motion = combatMotion();
        if (player.isTouchingWater() || motion.onGround() || motion.velocityY() >= 0.0) smashed = false;
        return true;
    }

    private AirStuck.FrozenMotion combatMotion() {
        AirStuck airStuck = AirStuck.getInstance();
        AirStuck.FrozenMotion frozen = airStuck == null ? null : airStuck.getRakejTestMotion();
        return frozen != null ? frozen
                : new AirStuck.FrozenMotion(player.isOnGround(), player.fallDistance, player.getVelocity().y);
    }

    private boolean smashReady(AirStuck.FrozenMotion motion) {
        return !motion.onGround() && motion.fallDistance() >= MaceUtil.SMASH_FALL
                && !MaceUtil.isFallDamageExempt(player);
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

    public int aimTicks(AttackPerpetratorConfigurable config, boolean second) {
        if (canPrepareAttack(config, 0)) return 0;
        if (second) {
            if (canPrepareAim(config, 4)) return 4;
            if (player != null && hasLowCeiling() && config.isOnlyCritical() && !player.isOnGround()
                    && player.getVelocity().y < 0 && !player.isTouchingWater() && !player.isClimbing()
                    && !immobile() && !player.hasVehicle() && !restrictedEffect() && canPrepareAim(config, 1)) return 1;
            return 20;
        }
        if (!canPrepareAim(config, 20)) return 20;
        int low = 0, high = 20;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (canPrepareAim(config, mid)) high = mid;
            else low = mid + 1;
        }
        return Math.min(20, Math.max(1, Math.max(low, ticksUntilCritical(config))));
    }

    private int ticksUntilCritical(AttackPerpetratorConfigurable config) {
        var state = criticalState(config);
        if (!state.onlyCritical() || state.water() || state.web() || state.restrictedEffect()) return 0;
        boolean jumping = state.jumpPressed() || state.inputJump();
        if (state.smartCritical() && state.onGround() && !jumping) return 0;
        if (state.climbing() || state.immobile() || state.riding()) return 20;
        int cooldown = 0;
        while (cooldown < 20 && player.getAttackCooldownProgress(cooldown + .5F) <= .9F) cooldown++;
        if (!state.onGround() && state.fallDistance() > 0) return cooldown;
        if (state.onGround() && !jumping) return 20;
        double velocity = state.onGround()
                ? player.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.JUMP_STRENGTH)
                    + player.getJumpBoostVelocityModifier()
                : player.getVelocity().y;
        return Math.max(cooldown, FunTimeCombatRules.ticksUntilDescent(velocity, player.getFinalGravity(), 20));
    }

    public boolean canCommitAttack(AttackPerpetratorConfigurable config) {
        return ready(config, 0, true, false) && !player.isSprinting();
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
        BackTrack backTrack = BackTrack.getInstance();
        boolean visible = player.canSee(target) || backTrack != null && backTrack.box(target) != null
                && visiblePoint(player.getEyePos(), box) != null;
        return visible || aura.ignoreWalls() && (!aura.partialOnly() || wallTargetAllowed(box));
    }

    private boolean ready(AttackPerpetratorConfigurable config, int lead, boolean checkCritical, boolean preparing) {
        if (!context() || config == null || config.getTarget() == null || mc.interactionManager == null
                || mc.getNetworkHandler() == null || !mc.getNetworkHandler().isLoaded()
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
            } else if (action == UseAction.BOW || action == UseAction.CROSSBOW || action == UseAction.TRIDENT
                    || action == UseAction.SPEAR || action == UseAction.SPYGLASS || action == UseAction.BRUSH) return false;
        }
        var stack = player.getMainHandStack();
        if (!stack.isItemEnabled(world.getEnabledFeatures()) || stack.contains(DataComponentTypes.PIERCING_WEAPON)
                || player.isBelowMinimumAttackCharge(stack, checkCritical ? 0 : lead)) return false;
        var motion = combatMotion();
        if (!FunTimeCombatRules.cooldownAllowed(player.isTouchingWater(), stack.isOf(Items.MACE), stack.isIn(ItemTags.SWORDS),
                player.getAttackCooldownProgress(lead), swordThreshold, smashed, motion.onGround(), motion.velocityY(),
                smashReady(motion), player.age, lead, nextAttackTick)) return false;
        if (checkCritical && !FunTimeCombatRules.criticalAllowed(criticalState(config), preparing)) return false;
        Box box = BackTrack.boundingBox(target);
        return box.squaredMagnitude(player.getEyePos()) <= config.getMaximumRange() * config.getMaximumRange()
                && targetVisible(config, box);
    }

    private FunTimeCombatRules.CriticalState criticalState(AttackPerpetratorConfigurable config) {
        boolean web = PlayerIntersectionUtil.isBoxInBlock(player.getBoundingBox(), Blocks.COBWEB);
        var motion = combatMotion();
        return new FunTimeCombatRules.CriticalState(config.isOnlyCritical(), config.isCritsOnlySpace(), player.isTouchingWater(),
                web, restrictedEffect(), motion.onGround(), mc.options.jumpKey.isPressed(),
                player.input != null && player.input.playerInput.jump(), player.getMainHandStack().isOf(Items.MACE),
                smashReady(motion), player.getAttackCooldownProgress(0.5F), motion.fallDistance(),
                player.isClimbing(), immobile(), player.hasVehicle(), player.isSprinting());
    }

    private boolean immobile() {
        return player.isSleeping() || !player.isAlive();
    }

    public boolean shouldDelayCeilingJump(AttackPerpetratorConfigurable config, boolean jumping) {
        if (!context() || config == null || config.getTarget() == null || !config.isOnlyCritical()
                || !jumping || !player.isOnGround() || player.isTouchingWater() || player.isClimbing()
                || player.hasVehicle() || immobile() || restrictedEffect() || player.getMainHandStack().isOf(Items.MACE)
                || PlayerIntersectionUtil.isBoxInBlock(player.getBoundingBox(), Blocks.COBWEB)) return false;
        double range = config.getMaximumRange() + 1.0;
        if (BackTrack.boundingBox(config.getTarget()).squaredMagnitude(player.getEyePos()) > range * range) return false;
        if (!hasLowCeiling()) return false;
        var stack = player.getMainHandStack();
        return player.getAttackCooldownProgress(2.5F) <= 0.9F
                || !FunTimeCombatRules.cooldownAllowed(false, false, stack.isIn(ItemTags.SWORDS),
                player.getAttackCooldownProgress(2.0F), swordThreshold, smashed, true, player.getVelocity().y,
                false, player.age, 2, nextAttackTick);
    }

    private boolean hasLowCeiling() {
        Box body = player.getBoundingBox().contract(0.001, 0.0, 0.001);
        Box ceiling = new Box(body.minX, body.maxY, body.minZ, body.maxX, body.maxY + 0.42, body.maxZ);
        return !world.isSpaceEmpty(player, ceiling);
    }

    private boolean restrictedEffect() {
        return player.hasStatusEffect(StatusEffects.BLINDNESS) || player.hasStatusEffect(StatusEffects.SLOW_FALLING)
                || player.hasStatusEffect(StatusEffects.LEVITATION);
    }

    private boolean targetVisible(AttackPerpetratorConfigurable config, Box box) {
        Vec3d eye = player.getEyePos();
        if (player.canSee(config.getTarget())) return true;
        BackTrack backTrack = BackTrack.getInstance();
        if (backTrack != null && backTrack.box(config.getTarget()) != null && visiblePoint(eye, box) != null) return true;
        return config.isIgnoreWalls() && (!config.isPartialBlocksOnly() || wallTargetAllowed(box));
    }

    private boolean wallTargetAllowed(Box box) {
        Vec3d eye = player.getEyePos();
        Vec3d center = box.getCenter();
        return wallRayAllowed(eye, center)
                || wallRayAllowed(eye, new Vec3d(center.x, box.maxY - 0.2, center.z))
                || wallRayAllowed(eye, new Vec3d(center.x, box.minY + 0.3, center.z));
    }

    private boolean wallRayAllowed(Vec3d from, Vec3d to) {
        return RaytracingUtil.canSeeThroughPartialBlocks(from, to);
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
                || config.isIgnoreWalls() && (!config.isPartialBlocksOnly() || wallRayAllowed(eye, hit));
    }

    public void attack(Aura aura, AttackPerpetratorConfigurable config) {
        if (!enabled(aura) || !context()) return;
        boolean readyNextTick = canPrepareAttack(config, 1);
        sprintTick = -1;
        if (config.isLegitSprintReset()) {
            var motion = combatMotion();
            boolean hold = FunTimeCombatRules.prepareSprintReset(readyNextTick, config.isOnlyCritical(),
                    !motion.onGround() && motion.velocityY() < 0.0, player.isTouchingWater(), player.isClimbing(),
                    immobile(), player.hasVehicle(), restrictedEffect(), canPrepareAim(config, 1));
            sprintTick = hold ? player.age : -1;
            if (hold && (player.isSprinting() || ((ClientPlayerEntityRotationAccessor) player).recoin$lastSprinting())) {
                player.setSprinting(false);
                return;
            }
        }
        if (player.isSprinting() || ((ClientPlayerEntityRotationAccessor) player).recoin$lastSprinting()) return;
        if (!canPrepareAttack(config, 0)
                || !intersects(config, ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController.INSTANCE.getRotation())) return;
        Main.getInstance().getAttackPerpetrator().getAttackHandler().attackPrepared(config, () -> canCommitAttack(config));
    }

    public boolean holdsSprint(Aura aura) {
        return enabled(aura) && aura.isLegitSprintReset() && player == mc.player && world == mc.world
                && player != null && sprintTick == player.age;
    }

    public void onAttack() {
        if (!context()) return;
        var stack = player.getMainHandStack();
        if (stack.isOf(Items.MACE) && !player.isTouchingWater()) smashed = true;
        if (stack.isIn(ItemTags.SWORDS)) swordThreshold = random.nextFloat(0.72F, 0.92F);
        nextAttackTick = player.age + random.nextInt(4);
    }
}
