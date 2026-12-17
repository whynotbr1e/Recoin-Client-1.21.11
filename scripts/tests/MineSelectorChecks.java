import java.util.List;
import ru.recoin.common.util.mining.MineSelector;
import ru.recoin.implement.screens.menu.TelegramEventsService.Mine;

public class MineSelectorChecks {
    private static void check(int expected, boolean rareOnly, String storage, Mine... mines) {
        Mine result = MineSelector.choose(List.of(mines), 100_000, 45_000, rareOnly, storage);
        if ((result == null ? 0 : result.anarchy()) != expected) {
            throw new AssertionError("Expected " + expected + ", got " + result);
        }
    }

    public static void main(String[] args) {
        Mine common = new Mine(509, "обычная", 105_000);
        Mine mythic = new Mine(215, "мифическая", 145_000);
        Mine legendary = new Mine(303, "легендарная", 118_000);
        Mine late = new Mine(302, "легендарная", 145_001);
        Mine expired = new Mine(301, "мифическая", 99_999);
        check(303, false, "", common, mythic, legendary);
        check(215, false, "", common, mythic, late, expired);
        check(215, true, "303", legendary, common, mythic);
        check(509, false, "", late, expired, new Mine(503, "обычная", 115_000), common);
        check(0, true, "", common, late, expired, new Mine(104, null, 105_000));
        check(0, false, "509", common);
        check(0, false, "");
        System.out.println("Mine selection checks passed");
    }
}
