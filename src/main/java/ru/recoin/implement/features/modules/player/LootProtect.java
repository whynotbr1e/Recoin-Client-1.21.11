package ru.recoin.implement.features.modules.player;

import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Hand;
import net.minecraft.util.Rarity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.common.util.combat.RotationMath;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.StepAngleSmoothMode;
import ru.recoin.mixins.wardentest.WardenTestClientPlayerEntityAccessor;

public final class LootProtect extends Module {
    private final BooleanSetting underMe = new BooleanSetting("Fire under me", "Тушить огонь под ногами и рядом")
            .setValue(true);
    private final BooleanSetting nearLoot = new BooleanSetting("Fire near loot", "Тушить огонь рядом с ценным лутом")
            .setValue(true);
    private final RotationConfig rotation = new RotationConfig(
            new StepAngleSmoothMode("LootProtect", 180.0F, 90.0F, 180.0F, 90.0F), true, true);
    private BlockPos pendingFire;

    public LootProtect() {
        super("LootProtect", "Loot Protect", ModuleCategory.PLAYER);
        setup(underMe, nearLoot);
    }

    @Override
    public void deactivate() {
        clearTarget();
        super.deactivate();
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (event.getType() != EventType.PRE) return;
        if (mc.player == null || mc.world == null || mc.interactionManager == null || mc.currentScreen != null
                || mc.player.isUsingItem() || mc.player.isSpectator() || !mc.player.isAlive()
                || mc.interactionManager.isBreakingBlock() || PlayerInventoryComponent.isInventoryActionBusy()) {
            clearTarget();
            return;
        }

        Vec3d eye = mc.player.getEyePos();
        double range = mc.player.getBlockInteractionRange();
        pendingFire = findFire(eye, range);
        if (pendingFire == null) {
            clearTarget();
            return;
        }

        var playerLook = (WardenTestClientPlayerEntityAccessor) mc.player;
        Vec3d sentLook = Vec3d.fromPolar(playerLook.nightix$lastSentPitch(), playerLook.nightix$lastSentYaw());
        BlockHitResult hit = raycast(eye, eye.add(sentLook.multiply(range)));
        if (hitsFire(hit, pendingFire)) {
            if (mc.interactionManager.attackBlock(pendingFire, hit.getSide())) mc.player.swingHand(Hand.MAIN_HAND);
            if (mc.interactionManager.isBreakingBlock()) mc.interactionManager.cancelBlockBreaking();
            clearTarget();
            return;
        }

        float[] angles = RotationMath.rotations(eye, firePoint(pendingFire));
        Angle angle = new Angle(angles[0], angles[1]);
        RotationController.INSTANCE.rotateTo(rotation.createRotationPlan(angle, angle.toVector(), null, 1), 1,
                TaskPriority.HIGH_IMPORTANCE_3, this);
    }

    private BlockPos findFire(Vec3d eye, double range) {
        if (underMe.isValue()) {
            BlockPos feet = mc.player.getBlockPos();
            if (reachable(feet, eye, range)) return feet;
            for (Direction direction : Direction.Type.HORIZONTAL) {
                BlockPos neighbor = feet.offset(direction);
                if (reachable(neighbor, eye, range)) return neighbor;
            }
            BlockPos below = feet.down();
            if (reachable(below, eye, range)) return below;
        }
        if (!nearLoot.isValue()) return null;

        BlockPos best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (ItemEntity drop : mc.world.getEntitiesByClass(ItemEntity.class,
                mc.player.getBoundingBox().expand(range + 2.0D), LootProtect::isValuable)) {
            BlockPos origin = drop.getBlockPos();
            for (BlockPos pos : BlockPos.iterate(origin.add(-1, -1, -1), origin.add(1, 1, 1))) {
                double distance = eye.squaredDistanceTo(Vec3d.ofCenter(pos));
                if (distance < bestDistance && reachable(pos, eye, range)) {
                    bestDistance = distance;
                    best = pos.toImmutable();
                }
            }
        }
        return best;
    }

    private boolean reachable(BlockPos pos, Vec3d eye, double range) {
        if (!mc.world.getBlockState(pos).isIn(BlockTags.FIRE)) return false;
        Vec3d point = firePoint(pos);
        return eye.squaredDistanceTo(point) <= range * range && hitsFire(raycast(eye, point), pos);
    }

    private BlockHitResult raycast(Vec3d start, Vec3d end) {
        return mc.world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, mc.player));
    }

    private static boolean hitsFire(BlockHitResult hit, BlockPos pos) {
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
    }

    private static Vec3d firePoint(BlockPos pos) {
        return Vec3d.ofBottomCenter(pos).add(0.0D, 0.05D, 0.0D);
    }

    private static boolean isValuable(ItemEntity drop) {
        ItemStack stack = drop.getStack();
        return !drop.isRemoved() && !stack.isEmpty() && (stack.isDamageable()
                || stack.isOf(Items.TOTEM_OF_UNDYING) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)
                || stack.hasEnchantments() || stack.contains(DataComponentTypes.CUSTOM_NAME)
                || stack.getRarity() != Rarity.COMMON
                || stack.getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock);
    }

    private void clearTarget() {
        pendingFire = null;
        RotationController.INSTANCE.release(this);
    }
}
