import ru.recoin.common.util.entity.PickaxeDurabilityGuard;

public final class BaseAssistantChecks {
    public static void main(String[] args) {
        check(PickaxeDurabilityGuard.shouldStop(100, 97, 3), "3% threshold inclusive");
        check(!PickaxeDurabilityGuard.shouldStop(1000, 969, 3), "3.1% must remain usable");
        check(PickaxeDurabilityGuard.shouldStop(1000, 970, 3), "3% exact threshold");
        check(!PickaxeDurabilityGuard.shouldStop(1561, 1514, 3), "diamond: 47 durability above 3%");
        check(PickaxeDurabilityGuard.shouldStop(1561, 1515, 3), "diamond: 46 durability below 3%");
        check(!PickaxeDurabilityGuard.shouldStop(2031, 1970, 3), "netherite: 61 durability above 3%");
        check(PickaxeDurabilityGuard.shouldStop(2031, 1971, 3), "netherite: 60 durability below 3%");
        check(!PickaxeDurabilityGuard.shouldStop(100, 97, 2), "changing threshold to 2%");
        check(PickaxeDurabilityGuard.shouldStop(100, 98, 2), "2% threshold inclusive");
        check(!PickaxeDurabilityGuard.shouldStop(0, 0, 3), "non-damageable item");
        check(!PickaxeDurabilityGuard.shouldStop(100, 99, 0), "disabled threshold");
        check(PickaxeDurabilityGuard.shouldStop(100, 100, 3), "no durability remaining");
        check(PickaxeDurabilityGuard.shouldStop(100, 101, 3), "invalid over-damaged stack");
        check(!PickaxeDurabilityGuard.shouldStop(Integer.MAX_VALUE, 0, 3), "large durability without overflow");
        int damage = 90;
        while (!PickaxeDurabilityGuard.shouldStop(100, damage, 3)) damage++;
        check(damage == 97, "mining stops before spending protected durability");
        System.out.println("Base Assistant durability checks passed (15 cases).");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
