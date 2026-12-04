import ru.recoin.common.util.warden.MedkaLootPolicy;

public final class MedkaLootChecks {
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        check(MedkaLootPolicy.pursuePot(4, 1600, false, 0), "nearby pot interrupts travel to distant ready chest");
        check(MedkaLootPolicy.pursuePot(4, 9, false, 0), "chest behind wall cannot block visible pot");
        check(MedkaLootPolicy.pursuePot(100, 36, false, 0), "local pots remain available while moving to a chest");
        check(MedkaLootPolicy.pursuePot(4, 9, true, 5000), "chest on cooldown cannot block pot");
        check(!MedkaLootPolicy.pursuePot(4, 9, true, 0), "open immediately reachable ready chest first");
        check(MedkaLootPolicy.pursuePot(4, Double.POSITIVE_INFINITY, false, 0), "pot without chest");
        check(!MedkaLootPolicy.pursuePot(Double.POSITIVE_INFINITY, 400, false, 0), "no pot keeps chest travel active");
        check(!MedkaLootPolicy.pursuePot(900, 400, false, 0), "distant pot does not steal a closer chest");
        check(MedkaLootPolicy.pursuePot(400, 900, false, 0), "closer pot wins over distant chest");
        check(MedkaLootPolicy.pursuePot(900, 400, false, 30000), "long chest cooldown permits pot search");
        System.out.println("Medka loot regressions passed: " + checks);
    }
}
