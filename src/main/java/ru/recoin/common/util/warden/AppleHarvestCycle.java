package ru.recoin.common.util.warden;

public final class AppleHarvestCycle {
    public enum Target { NONE, LEAVES, LOGS }

    public Target choose(boolean leavesAvailable, boolean logsAvailable) {
        if (logsAvailable) return Target.LOGS;
        if (leavesAvailable) return Target.LEAVES;
        return Target.NONE;
    }
}
