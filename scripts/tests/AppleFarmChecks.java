import ru.recoin.common.util.warden.AppleHarvestCycle;
import ru.recoin.common.util.warden.AppleHarvestCycle.Target;

public final class AppleFarmChecks {
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        AppleHarvestCycle cycle = new AppleHarvestCycle();
        check(cycle.choose(true, true) == Target.LEAVES, "start by harvesting reachable leaves");
        check(cycle.choose(false, true) == Target.LOGS, "switch to trunk after reachable leaves");
        for (int i = 0; i < 300; i++) {
            check(cycle.choose(i % 2 == 0, true) == Target.LOGS,
                    "newly exposed leaves must not switch the axe back to the hoe");
        }
        check(cycle.choose(true, false) == Target.LEAVES, "clean up leaves after finishing reachable logs");
        check(cycle.choose(false, false) == Target.NONE,
                "no reachable harvest targets permits planting despite distant canopy");
        check(cycle.choose(true, true) == Target.LEAVES, "next tree starts with leaves");
        cycle.choose(false, true);
        cycle.reset();
        check(cycle.choose(true, true) == Target.LEAVES, "planting or re-enabling resets the cycle");
        check(cycle.choose(false, true) == Target.LOGS, "bare trunk can be harvested");
        check(cycle.choose(false, false) == Target.NONE, "completed trunk releases planting");
        System.out.println("AppleFarm cycle regressions passed: " + checks);
    }
}
