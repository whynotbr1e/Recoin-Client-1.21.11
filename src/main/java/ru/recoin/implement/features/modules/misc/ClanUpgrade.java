package ru.recoin.implement.features.modules.misc;

import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.SnapSmoothMode;

public class ClanUpgrade extends Module {
    private final StopWatch stopWatch = new StopWatch();
    private boolean shouldLookDown = false;
    private BlockPos targetPos = null;

    public ClanUpgrade() {
        super("ClanUpgrade", "Clan Upgrade", ModuleCategory.MISC);
    }

    @Override
    public void deactivate() {
        shouldLookDown = false;
        targetPos = null;
        super.deactivate();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        shouldLookDown = false;
        targetPos = null;

        if (ServerUtil.getWorldType().equals("lobby") && stopWatch.every(5000)) {
            Notifications.getInstance().addList("В этом мире нельзя " + Formatting.RED
                    + "прокачивать " + Formatting.RESET + "клан", 2500);
            return;
        }

        int slotId = PlayerInventoryUtil.getHotbarSlotId(slot ->
                mc.player.getInventory().getStack(slot).isOf(Items.TORCH)
                        || mc.player.getInventory().getStack(slot).isOf(Items.REDSTONE_TORCH)
                        || mc.player.getInventory().getStack(slot).isOf(Items.REDSTONE));
        if (slotId == -1) {
            if (stopWatch.every(5000)) {
                Notifications.getInstance().addList("Нужен " + Formatting.RED
                        + "факел, редстоуновый факел или редстоун " + Formatting.RESET + "в хотбаре", 2500);
            }
            return;
        }

        if (mc.player.getInventory().getSelectedSlot() != slotId) {
            mc.player.getInventory().setSelectedSlot(slotId);
            return;
        }

        BlockPos pos = mc.player.getBlockPos().down();
        if (!mc.world.getBlockState(pos).isSolid()) return;

        shouldLookDown = true;
        targetPos = pos;

        if (RotationController.INSTANCE.getServerAngle().getPitch() >= 89) {
            PlayerIntersectionUtil.sendSequencedPacket(sequence -> new PlayerInteractBlockC2SPacket(
                    Hand.MAIN_HAND, new BlockHitResult(mc.player.getEntityPos(), Direction.UP, pos, false), sequence));
            PlayerIntersectionUtil.sendSequencedPacket(sequence -> new PlayerActionC2SPacket(
                    PlayerActionC2SPacket.Action.START_DESTROY_BLOCK, pos.up(), Direction.UP, sequence));
        }
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (e.getType() != EventType.PRE || !shouldLookDown || targetPos == null) return;
        RotationController.INSTANCE.rotateTo(AngleUtil.pitch(90),
                new RotationConfig(new SnapSmoothMode(), true, true), TaskPriority.HIGH_IMPORTANCE_1, this);
    }
}