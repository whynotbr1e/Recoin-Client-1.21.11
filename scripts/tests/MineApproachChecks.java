package ru.recoin.common.util.mining;

import ru.recoin.common.navigation.NavMoveInput;

public final class MineApproachChecks {
    public static void main(String[] args) {
        int checks = 0;
        for (MineEntrance side : MineEntrance.values()) {
            int x = MineBounds.CENTER_X - side.dx * 11;
            int z = MineBounds.CENTER_Z - side.dz * 11;
            if (!MineEntrance.atBottom(x, 76, z) || MineEntrance.atBottom(x, 77, z)
                    || MineEntrance.atBottom(side.x, side.y, side.z)
                    || MineBounds.containsBlock(x, 76, z)
                    || !MineBounds.containsBlock(x + side.dx, 76, z + side.dz)) {
                throw new AssertionError("Invalid landing " + side);
            }
            for (int yaw = -180; yaw < 180; yaw++) {
                NavMoveInput input = new NavMoveInput(0, 0, true, true, true);
                MineMovement.steer(input, side.dx, side.dz, yaw);
                double rad = Math.toRadians(yaw);
                double dx = input.getStrafe() * Math.cos(rad) - input.getForward() * Math.sin(rad);
                double dz = input.getForward() * Math.cos(rad) + input.getStrafe() * Math.sin(rad);
                if (dx * side.dx + dz * side.dz < 0.9 || input.isJump() || input.isSneak() || input.isSprint()) {
                    throw new AssertionError("Wrong movement " + side + " at " + yaw);
                }
                MineMovement.steer(input, 0, 0, yaw);
                if (input.getForward() != 0 || input.getStrafe() != 0) throw new AssertionError("Ladder hold");
                checks++;
            }
        }
        System.out.println("Four mine entrances and " + checks + " movement checks passed");
    }
}
