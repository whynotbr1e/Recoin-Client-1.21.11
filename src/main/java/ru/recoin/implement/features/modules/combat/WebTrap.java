package ru.recoin.implement.features.modules.combat;

import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.SnapSmoothMode;
import ru.recoin.common.util.task.TaskPriority;

import java.util.Comparator;

public class WebTrap extends Module {
    private final ValueSetting range = new ValueSetting("Range", "Target range").range(2, 6).setValue(5).step(0.1F);
    private final ValueSetting prediction = new ValueSetting("Prediction", "Movement prediction in ticks").range(0, 5).setValue(2).step(1);
    private final RotationConfig rotation = new RotationConfig(new SnapSmoothMode(), true, true);
    private Placement planned;
    private int lastPlaceTick = -100;

    public WebTrap() {
        super("WebTrap", "Web Trap", ModuleCategory.COMBAT);
        setup(range, prediction);
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (event.getType() != EventType.PRE) return;
        planned = null;
        if (mc.player == null || mc.world == null
                || mc.interactionManager == null || mc.currentScreen != null || mc.player.age - lastPlaceTick < 2) return;
        int slot = -1;
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.COBWEB)) { slot = i; break; }
        }
        if (slot < 0) return;
        PlayerEntity target = mc.world.getPlayers().stream()
                .filter(player -> player != mc.player && player.isAlive() && !FriendUtils.isFriend(player))
                .filter(player -> mc.player.squaredDistanceTo(player) <= range.getValue() * range.getValue())
                .min(Comparator.comparingDouble(mc.player::squaredDistanceTo)).orElse(null);
        if (target == null) return;
        Vec3d predicted = target.getEntityPos().add(target.getVelocity().multiply(prediction.getValue()));
        BlockPos feet = BlockPos.ofFloored(predicted);
        Placement place = findPlacement(feet, slot);
        if (place == null) place = findPlacement(feet.up(), slot);
        if (place == null) return;
        planned = place;
        RotationController.INSTANCE.rotateTo(AngleUtil.calculateAngle(place.hit().getPos()), 2,
                rotation, TaskPriority.HIGH_IMPORTANCE_3, this);
    }

    @EventHandler
    public void onPostMotion(PostMotionEvent event) {
        Placement place = planned;
        planned = null;
        if (place == null || mc.player == null || mc.world == null || mc.interactionManager == null
                || !mc.world.getBlockState(place.position()).isReplaceable()
                || !mc.player.getInventory().getStack(place.slot()).isOf(Items.COBWEB)) return;
        int previous = mc.player.getInventory().getSelectedSlot();
        try {
            mc.player.getInventory().setSelectedSlot(place.slot());
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, place.hit());
            mc.player.swingHand(Hand.MAIN_HAND);
            lastPlaceTick = mc.player.age;
        } finally {
            mc.player.getInventory().setSelectedSlot(previous);
        }
    }

    private Placement findPlacement(BlockPos position, int slot) {
        if (!mc.world.getBlockState(position).isReplaceable()
                || mc.player.squaredDistanceTo(Vec3d.ofCenter(position)) > 20.25) return null;
        for (Direction side : Direction.values()) {
            BlockPos support = position.offset(side);
            if (mc.world.getBlockState(support).isReplaceable()) continue;
            Direction face = side.getOpposite();
            Vec3d hit = Vec3d.ofCenter(support).add(Vec3d.of(face.getVector()).multiply(0.5));
            if (mc.player.getEyePos().squaredDistanceTo(hit) > 20.25) continue;
            return new Placement(position, slot, new BlockHitResult(hit, face, support, false));
        }
        return null;
    }

    @Override
    public void deactivate() {
        planned = null;
        RotationController.INSTANCE.release(this);
        super.deactivate();
    }

    private record Placement(BlockPos position, int slot, BlockHitResult hit) { }
}
