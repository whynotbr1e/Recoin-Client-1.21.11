package ru.recoin.implement.features.modules.combat;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.TridentItem;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.common.util.entity.EntityCompat;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RaytracingUtil;

import java.util.ArrayList;
import java.util.Comparator;

public final class AimBot extends Module {
    private final SelectSetting mode = new SelectSetting("Mode", "Выбор момента наведения")
            .value("Packet", "Tracking").selected("Packet");
    private final MultiSelectSetting targets = new MultiSelectSetting("Targets", "Цели для лука и арбалета")
            .value("Players", "Mobs", "Animals", "Friends", "Naked")
            .selected("Players");
    private final MultiSelectSetting weapons = new MultiSelectSetting("Weapons", "Оружие для наведения")
            .value("Bow", "Crossbow", "Trident")
            .selected("Bow", "Crossbow", "Trident");
    private final ValueSetting range = new ValueSetting("Range", "Дистанция наведения")
            .setValue(40.0F).range(10.0F, 100.0F).step(1.0F);
    private final ValueSetting aimTime = new ValueSetting("Aim Time", "Время доводки в тиках")
            .setValue(10.0F).range(0.0F, 40.0F).step(1.0F).visible(() -> !packetMode());
    private final ValueSetting prediction = new ValueSetting("Prediction", "Extra lead ticks on top of projectile flight time")
            .setValue(2.0F).range(0.0F, 10.0F).step(0.25F);
    private final BooleanSetting silent = new BooleanSetting("Silent", "Тихий поворот")
            .setValue(true).visible(() -> !packetMode());
    private final BooleanSetting showTarget = new BooleanSetting("Show Target", "Show a marker at the current aim point")
            .setValue(true).visible(() -> !packetMode());
    private transient LivingEntity target;
    private transient float progress;
    private transient Vec3d aimPoint;

    public AimBot() {
        super("AimBot", "Aim Bot", ModuleCategory.COMBAT);
        setup(mode, targets, weapons, range, aimTime, prediction, silent, showTarget);
    }

    private boolean packetMode() {
        return mode.isSelected("Packet");
    }

    public static Angle packetShotAngle(PlayerEntity player, Hand hand) {
        if (player == null || player != mc.player || mc.world == null || !mc.isOnThread() || BotSessions.isBackground()
                || !player.isAlive() || player.isSpectator()) return null;
        AimBot module = ru.recoin.common.util.other.Instance.get(AimBot.class);
        if (module == null || !module.isState() || !module.packetMode()) return null;

        // A non-null hand denotes an interaction with a loaded crossbow.
        // A null hand denotes release of the item currently being drawn.
        ItemStack stack;
        if (hand != null) {
            stack = player.getStackInHand(hand);
            if (!module.weapons.isSelected("Crossbow") || !(stack.getItem() instanceof CrossbowItem)
                    || !CrossbowItem.isCharged(stack) || player.getItemCooldownManager().isCoolingDown(stack)) return null;
        } else {
            if (!player.isUsingItem()) return null;
            stack = module.weapon();
            if (!(stack.getItem() instanceof BowItem) && !(stack.getItem() instanceof TridentItem)) return null;
        }

        TargetShot shot = module.findTarget(AngleUtil.cameraAngle(), stack);
        if (shot == null) return null;
        return shot.shot().angle().adjustSensitivity();
    }

    @Override
    public void deactivate() {
        target = null;
        aimPoint = null;
        progress = 0.0F;
        RotationController.INSTANCE.release(this);
        super.deactivate();
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (event.getType() != EventType.PRE) return;
        ItemStack stack = packetMode() || mc.player == null || mc.world == null ? ItemStack.EMPTY : weapon();
        if (stack.isEmpty()) {
            target = null;
            aimPoint = null;
            progress = 0.0F;
            RotationController.INSTANCE.release(this);
            return;
        }
        Angle current = silent.isValue() ? RotationController.INSTANCE.getRotation() : AngleUtil.cameraAngle();
        if (current == null) current = AngleUtil.cameraAngle();
        TargetShot selected = findTarget(current, stack);
        LivingEntity found = selected == null ? null : selected.target();
        if (target != found) {
            target = found;
            progress = 0.0F;
        }
        if (target == null) {
            aimPoint = null;
            RotationController.INSTANCE.release(this);
            return;
        }
        progress = Math.min(1.0F, progress + 1.0F / Math.max(1.0F, aimTime.getValue()));
        Shot shot = selected.shot();
        aimPoint = shot == null ? null : shot.point();
        if (shot == null) {
            RotationController.INSTANCE.release(this);
            return;
        }
        Angle desired = shot.angle();
        float desiredYaw = desired.getYaw();
        float desiredPitch = desired.getPitch();
        float yaw = current.getYaw() + MathHelper.wrapDegrees(desiredYaw - current.getYaw()) * progress;
        float pitch = MathHelper.clamp(current.getPitch()
                + (desiredPitch - current.getPitch()) * progress, -90.0F, 90.0F);
        if (silent.isValue()) {
            Aura aura = Aura.getInstance();
            TaskPriority priority = aura != null && aura.isState() && aura.getTarget() != null
                    ? TaskPriority.STANDARD
                    : TaskPriority.HIGH_IMPORTANCE_2;
            RotationController.INSTANCE.rotateTo(new Angle(yaw, pitch), 1,
                    new RotationConfig(true, true), priority, this);
        } else {
            RotationController.INSTANCE.release(this);
            mc.player.setYaw(yaw);
            mc.player.setPitch(pitch);
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (packetMode() || !showTarget.isValue() || target == null || aimPoint == null || mc.player == null) return;
        Vec3d center = aimPoint;
        Box marker = new Box(center.x - 0.08D, center.y - 0.08D, center.z - 0.08D,
                center.x + 0.08D, center.y + 0.08D, center.z + 0.08D);
        Render3DUtil.drawBox(marker, ColorUtil.getClientColor(), 1.0F, true, false, false);
    }

    private ItemStack weapon() {
        if (mc.player.isUsingItem()) {
            ItemStack active = mc.player.getActiveItem();
            if (active.getItem() instanceof BowItem && weapons.isSelected("Bow")
                    || active.getItem() instanceof CrossbowItem && weapons.isSelected("Crossbow")) return active;
            if (active.getItem() instanceof TridentItem && weapons.isSelected("Trident")
                    && mc.player.getItemUseTime() >= 10
                    && EnchantmentHelper.getTridentSpinAttackStrength(active, mc.player) <= 0.0F) return active;
            return ItemStack.EMPTY;
        }
        for (ItemStack stack : new ItemStack[]{mc.player.getMainHandStack(), mc.player.getOffHandStack()}) {
            if (weapons.isSelected("Crossbow") && stack.getItem() instanceof CrossbowItem
                    && CrossbowItem.isCharged(stack)) return stack;
        }
        return ItemStack.EMPTY;
    }

    private TargetShot findTarget(Angle current, ItemStack stack) {
        var candidates = new ArrayList<LivingEntity>();
        for (var entity : mc.world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || !valid(living)) continue;
            if (mc.player.squaredDistanceTo(living) <= range.getValue() * range.getValue()) candidates.add(living);
        }
        candidates.sort(Comparator.comparingDouble(entity -> mc.player.squaredDistanceTo(entity) * (entity == target ? 0.9D : 1.0D)));
        for (int i = 0; i < Math.min(4, candidates.size()); i++) {
            LivingEntity candidate = candidates.get(i);
            Shot shot = findAimPoint(candidate, current, stack);
            if (shot != null) return new TargetShot(candidate, shot);
        }
        return null;
    }

    private boolean valid(LivingEntity living) {
        if (living == mc.player || !living.isAlive() || living.isSpectator()) return false;
        if (living instanceof PlayerEntity player) {
            if (FriendUtils.isFriend(player)) return targets.isSelected("Friends");
            boolean naked = true;
            for (var stack : EntityCompat.getArmorItems(player)) if (!stack.isEmpty()) { naked = false; break; }
            return targets.isSelected("Players") || (naked && targets.isSelected("Naked"));
        }
        if (living instanceof AnimalEntity) return targets.isSelected("Animals");
        return living instanceof MobEntity && targets.isSelected("Mobs");
    }

    private Shot findAimPoint(LivingEntity entity, Angle current, ItemStack stack) {
        boolean bow = stack.getItem() instanceof BowItem;
        boolean trident = stack.getItem() instanceof TridentItem;
        ChargedProjectilesComponent projectiles = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
        boolean rocket = !bow && projectiles != null && projectiles.contains(Items.FIREWORK_ROCKET);
        double speed = bow ? BowItem.getPullProgress(mc.player.getItemUseTime()) * 3.0D
                : trident ? 2.5D : rocket ? 1.6D : 3.15D;
        if (speed < 0.3D) return null;
        double drag = rocket ? 1.0D : (double) 0.99F;
        double gravity = rocket ? 0 : 0.05D;
        Vec3d origin = mc.player.getEyePos().add(0, rocket ? -0.15D : -0.1D, 0);
        Vec3d movement = mc.player.getMovement();
        Vec3d inherited = bow || trident
                ? new Vec3d(movement.x, mc.player.isOnGround() ? 0 : movement.y, movement.z) : Vec3d.ZERO;
        double lead = prediction.getValue();
        if (mc.getNetworkHandler() != null) {
            var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (entry != null) lead += MathHelper.clamp(entry.getLatency() / 100.0D, 0, 4);
        }
        Vec3d[] path = CombatMotionPrediction.path(entity, 96);
        Box box = entity.getBoundingBox();
        double[][] samples = {{0.5, 0.6, 0.5}, {0.5, 0.78, 0.5}, {0.5, 0.38, 0.5},
                {0.25, 0.6, 0.5}, {0.75, 0.6, 0.5}, {0.5, 0.6, 0.25}, {0.5, 0.6, 0.75},
                {0.5, 0.88, 0.5}, {0.5, 0.22, 0.5}};
        Shot best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (double[] sample : samples) {
            Vec3d offset = new Vec3d(MathHelper.lerp(sample[0], box.minX, box.maxX),
                    MathHelper.lerp(sample[1], box.minY, box.maxY),
                    MathHelper.lerp(sample[2], box.minZ, box.maxZ)).subtract(path[0]);
            double lower = 0.05D;
            for (double upper = 0.5D; upper <= 80; upper += 0.5D) {
                Vec3d needed = launchVelocity(origin, CombatMotionPrediction.at(path, upper + lead).add(offset),
                        inherited, upper, drag, gravity);
                if (needed.lengthSquared() > speed * speed) {
                    lower = upper;
                    continue;
                }
                double high = upper;
                for (int iteration = 0; iteration < 16; iteration++) {
                    double middle = (lower + high) * 0.5D;
                    Vec3d test = launchVelocity(origin, CombatMotionPrediction.at(path, middle + lead).add(offset),
                            inherited, middle, drag, gravity);
                    if (test.lengthSquared() > speed * speed) lower = middle;
                    else high = middle;
                }
                double time = (lower + high) * 0.5D;
                Vec3d point = CombatMotionPrediction.at(path, time + lead).add(offset);
                Vec3d launch = launchVelocity(origin, point, inherited, time, drag, gravity).normalize().multiply(speed);
                if (!clearTrajectory(entity, origin, launch.add(inherited), path, lead, time, drag, gravity)) break;
                Angle angle = AngleUtil.fromVec3d(launch);
                double turn = Math.abs(MathHelper.wrapDegrees(angle.getYaw() - current.getYaw()))
                        + Math.abs(angle.getPitch() - current.getPitch());
                double score = Math.abs(sample[1] - 0.6D) * 4.0D
                        + Math.abs(sample[0] - 0.5D) + Math.abs(sample[2] - 0.5D) + time * 0.015D + turn * 0.002D;
                if (score < bestScore) {
                    bestScore = score;
                    best = new Shot(angle, point);
                }
                break;
            }
        }
        return best;
    }

    private Vec3d launchVelocity(Vec3d origin, Vec3d point, Vec3d inherited, double time, double drag, double gravity) {
        int ticks = (int) time;
        double fraction = time - ticks;
        double decay = Math.pow(drag, ticks);
        double sum = drag == 1 ? time : (1.0D - decay) / (1.0D - drag) + fraction * decay;
        double drop = drag == 1 ? gravity * (ticks * (ticks - 1) * 0.5D + fraction * ticks)
                : gravity * (time - sum) / (1.0D - drag);
        return point.subtract(origin).add(0, drop, 0).multiply(1.0D / sum).subtract(inherited);
    }

    private boolean clearTrajectory(LivingEntity entity, Vec3d position, Vec3d velocity, Vec3d[] path,
                                    double lead, double flightTime, double drag, double gravity) {
        Box interior = entity.getBoundingBox().contract(0.035D);
        for (int tick = 0; tick <= Math.ceil(flightTime); tick++) {
            Vec3d next = position.add(velocity);
            Vec3d fromOffset = CombatMotionPrediction.at(path, tick + lead).subtract(path[0]);
            Vec3d toOffset = CombatMotionPrediction.at(path, tick + 1 + lead).subtract(path[0]);
            Vec3d relativeStart = position.subtract(fromOffset);
            Vec3d relativeEnd = next.subtract(toOffset);
            var intersection = interior.raycast(relativeStart, relativeEnd);
            double hitFraction = interior.contains(relativeStart) ? 0 : intersection.isPresent()
                    ? relativeStart.distanceTo(intersection.get()) / Math.max(1.0E-9D, relativeStart.distanceTo(relativeEnd)) : 2;
            HitResult block = RaytracingUtil.raycast(position, next, RaycastContext.ShapeType.COLLIDER, mc.player);
            double blockFraction = block.getType() == HitResult.Type.MISS ? 2
                    : position.distanceTo(block.getPos()) / Math.max(1.0E-9D, position.distanceTo(next));
            for (var obstacle : mc.world.getOtherEntities(mc.player, new Box(position, next).expand(0.3D),
                    other -> other != entity && other.isAlive() && other.canHit())) {
                Box obstacleBox = obstacle.getBoundingBox();
                var obstacleHit = obstacleBox.raycast(position, next);
                double fraction = obstacleBox.contains(position) ? 0 : obstacleHit.isPresent()
                        ? position.distanceTo(obstacleHit.get()) / Math.max(1.0E-9D, position.distanceTo(next)) : 2;
                if (fraction <= 1 && fraction <= Math.min(hitFraction, blockFraction)) return false;
            }
            if (hitFraction <= 1 && hitFraction < blockFraction) return true;
            if (blockFraction <= 1) return false;
            if (!mc.world.getFluidState(BlockPos.ofFloored(next)).isEmpty()) return false;
            position = next;
            velocity = velocity.multiply(drag).add(0, -gravity, 0);
        }
        return false;
    }

    private record Shot(Angle angle, Vec3d point) { }
    private record TargetShot(LivingEntity target, Shot shot) { }
}
