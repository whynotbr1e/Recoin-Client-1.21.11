package ru.recoin.common.util.warden;

public final class AppleHarvestCycle {
    public enum Target { NONE, LEAVES, LOGS }

    public Target choose(boolean leavesAvailable, boolean logsAvailable) {
        if (leavesAvailable) return Target.LEAVES;
        if (logsAvailable) return Target.LOGS;
        return Target.NONE;
    }
}
