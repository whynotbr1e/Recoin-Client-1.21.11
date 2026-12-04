package ru.recoin.implement.features.commands.defaults;

import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class VClipCommand extends Command {
    public VClipCommand() {
        super("vclip");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        args.requireExactly(1);
        if (mc.player == null || mc.world == null || mc.player.networkHandler == null) return;
        String input = args.getString();
        double offset;
        switch (input.toLowerCase(Locale.ROOT)) {
            case "up" -> offset = findOffset(true);
            case "down" -> offset = findOffset(false);
            default -> {
                try {
                    offset = Double.parseDouble(input);
                } catch (NumberFormatException error) {
                    logDirect(input + " не является числом", Formatting.RED);
                    return;
                }
            }
        }
        if (!Double.isFinite(offset) || offset == 0.0D) {
            logDirect("Не удалось выполнить телепортацию", Formatting.RED);
            return;
        }
        double x = mc.player.getX();
        double y = mc.player.getY();
        double z = mc.player.getZ();
        for (int i = 0; i < 3; i++) {
            mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.OnGroundOnly(
                    mc.player.isOnGround(), mc.player.horizontalCollision));
        }
        mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
                x, y + offset, z, false, mc.player.horizontalCollision));
        mc.player.setPosition(x, y + offset, z);
        logDirect("Телепортировано на " + (int) offset + " блоков по вертикали", Formatting.GRAY);
    }

    private double findOffset(boolean up) {
        BlockPos origin = mc.player.getBlockPos();
        if (up) {
            for (int i = 3; i < 255; i++) {
                BlockPos feet = origin.up(i);
                if (mc.world.getBlockState(feet).isAir() && mc.world.getBlockState(feet.up()).isAir()) {
                    return feet.getY() - mc.player.getY();
                }
            }
        } else {
            for (int i = -1; i > -255; i--) {
                BlockPos solid = origin.add(0, i, 0);
                if (!mc.world.getBlockState(solid).isAir()
                        && mc.world.getBlockState(solid.down()).isAir()
                        && mc.world.getBlockState(solid.down(2)).isAir()) {
                    return solid.down(2).getY() - mc.player.getY();
                }
            }
        }
        return 0.0D;
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) {
        return args.hasExactlyOne() ? Stream.of("up", "down") : Stream.empty();
    }

    @Override
    public String getShortDesc() {
        return "Телепорт по вертикали";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of("vclip <расстояние>", "vclip up", "vclip down");
    }
}
