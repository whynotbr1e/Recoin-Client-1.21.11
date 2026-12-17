package ru.recoin.common.util.mining;

import ru.recoin.common.navigation.NavMoveInput;

final class MineMovement {
    private MineMovement() {}

    // Resolve a world-space step independently of the direction the pickaxe is facing.
    static void steer(NavMoveInput input, double dx, double dz, float yaw) {
        steer(input, dx, dz, yaw, false, false);
    }

    static void steer(NavMoveInput input, double dx, double dz, float yaw, boolean jump, boolean sprint) {
        double angle = Math.toRadians(yaw);
        double forward = dz * Math.cos(angle) - dx * Math.sin(angle);
        double left = dx * Math.cos(angle) + dz * Math.sin(angle);
        double threshold = Math.max(0.08, Math.hypot(dx, dz) * 0.383);
        float fwd = Math.abs(forward) > threshold ? Math.signum((float) forward) : 0;
        float str = Math.abs(left) > threshold ? Math.signum((float) left) : 0;
        input.setForward(fwd);
        input.setStrafe(str);
        input.setSprint(sprint && fwd > 0);
        input.setSneak(false);
        input.setJump(jump);
    }
}
