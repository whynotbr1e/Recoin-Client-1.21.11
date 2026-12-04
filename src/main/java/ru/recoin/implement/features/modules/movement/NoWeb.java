package ru.recoin.implement.features.modules.movement;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.Blocks;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.TickEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class NoWeb extends Module {
    public static NoWeb getInstance() {
        return Instance.get(NoWeb.class);
    }
    SelectSetting mode = new SelectSetting("Mode", "No web bypass mode")
            .value("Vanilla", "Grim", "Reallyworld")
            .selected("Grim");
    public NoWeb() {
        super("NoWeb", "No Web", ModuleCategory.MOVEMENT);
        setup(mode);
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || !PlayerIntersectionUtil.isPlayerInBlock(Blocks.COBWEB)) {
            return;
        }

        if (mode.isSelected("Vanilla") || mode.isSelected("Reallyworld")) {
            return;
        }

        double[] speed = MovingUtil.calculateDirection(0.64);
        mc.player.addVelocity(speed[0], 0, speed[1]);
        mc.player.velocity.y = mc.options.jumpKey.isPressed() ? 1.2 : mc.options.sneakKey.isPressed() ? -2 : 0;
    }

    public boolean isVanilla() {
        return isState() && mode.isSelected("Vanilla");
    }

    public boolean shouldBypassCobwebCollision() {
        return isState() && mode.isSelected("Reallyworld");
    }

    public void onCobwebCollision(BlockPos pos) {
        if (!shouldBypassCobwebCollision() || mc.player == null || mc.world == null
                || mc.player.networkHandler == null) return;
        PlayerIntersectionUtil.sendSequencedPacket(sequence -> new PlayerActionC2SPacket(
                PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK, pos, Direction.UP, sequence));
    }
}
