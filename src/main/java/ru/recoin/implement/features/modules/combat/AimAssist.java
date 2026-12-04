package ru.recoin.implement.features.modules.combat;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.item.ItemUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.keyboard.MouseRotationEvent;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RaytracingUtil;

import java.util.concurrent.ThreadLocalRandom;

public class AimAssist extends Module {
    private final SelectSetting rotation = new SelectSetting("Rotation", "Aim rotation mode")
            .value("Free", "Legit").selected("Free");
    private final SelectSetting priority = new SelectSetting("Priority", "AimAssist target selection")
            .value("Distance", "Health", "FOV").selected("Distance");
    private final ValueSetting distance = new ValueSetting("Aim Distance", "Maximum aim reach")
            .setValue(4.5F).range(1.0F, 6.0F).step(0.1F);
    private final ValueSetting fov = new ValueSetting("Aim FOV", "Angle around the crosshair to search for a target")
            .setValue(360.0F).range(20.0F, 360.0F).step(1.0F);
    private final ValueSetting sticky = new ValueSetting("Sticky", "Seconds to keep aiming at the last target you hit")
            .setValue(5.0F).range(0.0F, 30.0F).step(0.5F);
    private final BooleanSetting lastHitOnly = new BooleanSetting("Last Hit Only", "Aim only at the last entity you hit")
            .setValue(false);
    private final MultiSelectSetting targets = new MultiSelectSetting("Aim Targets", "Entities that may be selected")
            .value("Players Only", "Invisible", "Armored Only", "Netherite Only", "Naked", "Bots")
            .selected("Players Only");
    private final MultiSelectSetting conditions = new MultiSelectSetting("Aim Conditions", "Conditions for aiming")
            .value("Weapon Only", "No Inventory", "No Eating", "Wall Check", "Horizontal Only", "Off On Dimension")
            .selected("Weapon Only", "No Inventory", "No Eating", "Wall Check", "Horizontal Only");
    private final ValueSetting speed = new ValueSetting("Free Speed", "Base aim speed")
            .setValue(15.0F).range(5.0F, 20.0F).step(0.1F).visible(this::isFree);
    private final ValueSetting strength = new ValueSetting("Strength", "How strongly rotation follows the target")
            .setValue(0.5F).range(0.1F, 1.0F).step(0.05F).visible(this::isFree);
    private final ValueSetting verticalFreedom = new ValueSetting("Vertical Freedom", "Bias the aim point vertically")
            .setValue(0.0F).range(-1.0F, 1.0F).step(0.05F).visible(this::isFree);
    private final MultiSelectSetting behavior = new MultiSelectSetting("Behavior", "Free rotation options")
            .value("Smooth Entry", "Sensitivity", "Slow Near", "Noise")
            .selected("Smooth Entry", "Sensitivity", "Slow Near", "Noise").visible(this::isFree);
    private final ValueSetting slowThreshold = new ValueSetting("Slow Threshold", "Angle at which Free begins to slow down")
            .setValue(6.0F).range(1.0F, 20.0F).step(0.5F)
            .visible(() -> isFree() && behavior.isSelected("Slow Near"));
    private final ValueSetting legitSpeed = new ValueSetting("Legit Speed", "Legit rotation speed")
            .setValue(1.0F).range(0.1F, 3.0F).step(0.05F).visible(() -> !isFree());
    private final BooleanSetting randomize = new BooleanSetting("Randomize", "Vary the Legit speed between targets")
            .setValue(true).visible(() -> !isFree());

    private LivingEntity target;
    private LivingEntity lastHit;
    private ClientWorld world;
    private RegistryKey<World> dimension;
    private long lastHitAt;
    private long targetSince;
    private long lastTurnAt;
    private float targetRate = 1.0F;
    private boolean freeLastTurn;

    public AimAssist() {
        super("AimAssist", "Aim Assist", ModuleCategory.COMBAT);
        setup(rotation, priority, distance, fov, sticky, lastHitOnly, targets, conditions,
                speed, strength, verticalFreedom, behavior, slowThreshold, legitSpeed, randomize);
    }

    public static AimAssist getInstance() {
        return Instance.get(AimAssist.class);
    }

    public LivingEntity getTarget() {
        return mc.world == world && target != null && target.isAlive() && !target.isRemoved() ? target : null;
    }

    @Override
    public void activate() {
        clearSession();
        super.activate();
    }

    @Override
    public void deactivate() {
        clearSession();
        super.deactivate();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.isPre() || !(event.getTarget() instanceof LivingEntity hit) || mc.world == null) return;
        if (!syncWorld() || hit.getEntityWorld() != world) return;

        lastHit = hit;
        lastHitAt = System.nanoTime();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!syncWorld() || !canAim()) {
            select(null, 0L);
            return;
        }

        long now = System.nanoTime();
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = Vec3d.fromPolar(mc.player.getPitch(), mc.player.getYaw());
        double maxDistanceSquared = distance.getValue() * distance.getValue();
        double minimumDot = Math.cos(Math.toRadians(fov.getValue() * 0.5));

        if (lastHitOnly.isValue() || (lastHit != null && now - lastHitAt < sticky.getValue() * 1_000_000_000.0)) {
            select(findPoint(lastHit, eye, look, maxDistanceSquared, minimumDot) == null ? null : lastHit, now);
            return;
        }

        LivingEntity best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        double reach = distance.getValue();
        for (LivingEntity candidate : world.getEntitiesByClass(LivingEntity.class,
                new Box(eye, eye).expand(reach), this::isEligible)) {
            Vec3d point = findPoint(candidate, eye, look, maxDistanceSquared, minimumDot);
            if (point == null) continue;
            double score = switch (priority.getSelected()) {
                case "Health" -> targetHealth(candidate);
                case "FOV" -> -look.dotProduct(point.subtract(eye).normalize());
                default -> eye.squaredDistanceTo(point);
            };
            if (score < bestScore || (score == bestScore && candidate == target)) {
                best = candidate;
                bestScore = score;
            }
        }
        select(best, now);
    }

    @EventHandler
    public void onLook(MouseRotationEvent event) {
        LivingEntity selected = getTarget();
        if (event.isCancelled() || selected == null || !canAim()) return;

        Vec3d eye = mc.player.getEyePos();
        Vec3d look = Vec3d.fromPolar(mc.player.getPitch(), mc.player.getYaw());
        Vec3d point = findPoint(selected, eye, look, distance.getValue() * distance.getValue(),
                Math.cos(Math.toRadians(fov.getValue() * 0.5)));
        if (point == null) return;

        Vec3d offset = point.subtract(eye);
        float desiredYaw = (float) Math.toDegrees(Math.atan2(-offset.x, offset.z));
        float desiredPitch = (float) -Math.toDegrees(Math.atan2(offset.y, Math.hypot(offset.x, offset.z)));
        float yawError = MathHelper.wrapDegrees(desiredYaw - mc.player.getYaw());
        boolean horizontal = conditions.isSelected("Horizontal Only");
        float pitchError = horizontal ? 0.0F : desiredPitch - mc.player.getPitch();
        double error = Math.hypot(yawError, pitchError);
        if (error < 0.01) return;

        long now = System.nanoTime();
        boolean free = isFree();
        if (free != freeLastTurn) {
            freeLastTurn = free;
            lastTurnAt = 0L;
            targetSince = now;
        }
        double seconds = lastTurnAt == 0L ? 1.0 / 60.0 : Math.min(0.05, (now - lastTurnAt) * 1.0e-9);
        lastTurnAt = now;
        double factor = free ? freeFactor(error, seconds, now)
                : -Math.expm1(-8.0 * legitSpeed.getValue() * (randomize.isValue() ? targetRate : 1.0F) * seconds);
        mc.player.setYaw(mc.player.getYaw() + (float) (yawError * factor));
        if (!horizontal) {
            mc.player.setPitch(MathHelper.clamp(mc.player.getPitch() + (float) (pitchError * factor), -90.0F, 90.0F));
        }
    }

    private double freeFactor(double error, double seconds, long now) {
        double rate = speed.getValue() * strength.getValue();
        if (behavior.isSelected("Sensitivity")) rate *= 0.5 + mc.options.getMouseSensitivity().getValue();
        if (behavior.isSelected("Slow Near")) rate *= MathHelper.clamp(error / slowThreshold.getValue(), 0.12, 1.0);
        if (behavior.isSelected("Smooth Entry")) {
            double entry = MathHelper.clamp((now - targetSince) / 140_000_000.0, 0.1, 1.0);
            rate *= entry * entry * (3.0 - 2.0 * entry);
        }
        if (behavior.isSelected("Noise")) rate *= 1.0 + 0.08 * Math.sin((now - targetSince) * 1.0e-8);
        return -Math.expm1(-rate * seconds);
    }

    private Vec3d findPoint(LivingEntity entity, Vec3d eye, Vec3d look, double maxDistanceSquared, double minimumDot) {
        if (!isEligible(entity)) return null;
        Box box = entity.getBoundingBox();
        Vec3d center = box.getCenter();
        double along = Math.max(0.0, center.subtract(eye).dotProduct(look));
        Vec3d projected = eye.add(look.multiply(along));
        double preferredY = isFree() ? verticalFreedom.getValue() * box.getLengthY() * 0.4 : 0.0;
        Vec3d nearest = new Vec3d(MathHelper.clamp(projected.x, box.minX, box.maxX),
                MathHelper.clamp(projected.y + preferredY, box.minY, box.maxY),
                MathHelper.clamp(projected.z, box.minZ, box.maxZ));
        if (canAimAt(eye, look, nearest, maxDistanceSquared, minimumDot)) return nearest;
        if (canAimAt(eye, look, center, maxDistanceSquared, minimumDot)) return center;

        Vec3d high = new Vec3d(center.x, box.maxY - box.getLengthY() * 0.1, center.z);
        if (canAimAt(eye, look, high, maxDistanceSquared, minimumDot)) return high;
        Vec3d low = new Vec3d(center.x, box.minY + box.getLengthY() * 0.2, center.z);
        return canAimAt(eye, look, low, maxDistanceSquared, minimumDot) ? low : null;
    }

    private boolean canAimAt(Vec3d eye, Vec3d look, Vec3d point, double maxDistanceSquared, double minimumDot) {
        Vec3d delta = point.subtract(eye);
        double lengthSquared = delta.lengthSquared();
        if (lengthSquared > maxDistanceSquared || lengthSquared < 1.0e-8
                || look.dotProduct(delta) / Math.sqrt(lengthSquared) < minimumDot) return false;
        return !conditions.isSelected("Wall Check")
                || RaytracingUtil.raycast(eye, point, RaycastContext.ShapeType.COLLIDER).getType() == HitResult.Type.MISS;
    }

    private boolean isEligible(LivingEntity entity) {
        if (entity == null || entity == mc.player || entity.getEntityWorld() != world || entity.isRemoved()
                || !entity.isAlive() || entity.isSpectator()) return false;
        if (entity instanceof PlayerEntity player) {
            if (FriendUtils.isFriend(player) || (!targets.isSelected("Bots") && AntiBot.isBot(player))) return false;
        } else if (targets.isSelected("Players Only")) {
            return false;
        }

        boolean armored = entity.getArmor() > 0;
        if ((entity.isInvisible() && !targets.isSelected("Invisible"))
                || (targets.isSelected("Armored Only") && !armored)
                || (targets.isSelected("Naked") && armored)) return false;
        if (!targets.isSelected("Netherite Only")) return true;
        return entity.getEquippedStack(EquipmentSlot.HEAD).isOf(Items.NETHERITE_HELMET)
                || entity.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.NETHERITE_CHESTPLATE)
                || entity.getEquippedStack(EquipmentSlot.LEGS).isOf(Items.NETHERITE_LEGGINGS)
                || entity.getEquippedStack(EquipmentSlot.FEET).isOf(Items.NETHERITE_BOOTS);
    }

    private boolean canAim() {
        return mc.player != null && mc.player.isAlive() && !mc.player.isSpectator() && mc.getCameraEntity() == mc.player
                && (!conditions.isSelected("No Inventory") || mc.currentScreen == null)
                && (!conditions.isSelected("Weapon Only") || ItemUtil.isMeleeWeapon(mc.player.getMainHandStack()))
                && (!conditions.isSelected("No Eating") || !mc.player.isUsingItem()
                || !mc.player.getActiveItem().contains(DataComponentTypes.FOOD));
    }

    private boolean syncWorld() {
        if (mc.world == null || mc.world == world) return mc.world != null;
        RegistryKey<World> previousDimension = dimension;
        clearSession();
        world = mc.world;
        dimension = world.getRegistryKey();
        if (previousDimension != null && !previousDimension.equals(dimension)
                && conditions.isSelected("Off On Dimension")) {
            setState(false);
            return false;
        }
        return true;
    }

    private void select(LivingEntity next, long now) {
        if (target == next) return;
        target = next;
        targetSince = now;
        lastTurnAt = 0L;
        targetRate = (float) ThreadLocalRandom.current().nextDouble(0.9, 1.1);
        freeLastTurn = isFree();
    }

    private void clearSession() {
        target = null;
        lastHit = null;
        lastHitAt = 0L;
        lastTurnAt = 0L;
        world = null;
        dimension = null;
    }

    private boolean isFree() {
        return rotation.isSelected("Free");
    }

    private float targetHealth(LivingEntity candidate) {
        float health = PlayerIntersectionUtil.getHealth(candidate);
        return health >= 0.0F ? health : candidate.getHealth();
    }
}
