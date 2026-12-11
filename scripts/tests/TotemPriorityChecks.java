import java.util.Comparator;
import java.util.List;
import ru.recoin.implement.features.modules.combat.TotemPreservationPriority;

public final class TotemPriorityChecks {
    private static int rank(String name) {
        return TotemPreservationPriority.rank(name, true);
    }

    private static String choose(String... names) {
        return List.of(names).stream().min(Comparator.comparingInt(TotemPriorityChecks::rank)).orElseThrow();
    }

    private static void expect(String expected, String... inventory) {
        if (!expected.equals(choose(inventory))) throw new AssertionError(List.of(inventory) + " should use " + expected);
    }

    public static void main(String[] args) {
        expect("Талисман Карателя", "Талисман Крушителя", "Талисман Карателя");
        expect("Талисман Ярости", "Талисман Карателя", "Талисман Ярости");
        expect("Талисман Вихря", "Талисман Ярости", "Талисман Вихря");
        for (String other : List.of("Талисман Тирана", "Талисман Раздора", "Талисман Демона", "Талисман Мрака", "Талисман Гидры")) {
            expect(other, "Талисман Крушителя", "Талисман Карателя", "Талисман Ярости", "Талисман Вихря", other);
            expect(other, "Талисман Ярости", other);
        }
        expect("Талисман Ярости", "Талисман Ярости");
        expect("Талисман Крушителя", "Талисман Крушителя");
        int plain = TotemPreservationPriority.rank("Тотем бессмертия", false);
        int enchanted = TotemPreservationPriority.rank("Тотем бессмертия", true);
        if (plain >= enchanted || plain >= TotemPreservationPriority.rank("Талисман Гидры", false)) {
            throw new AssertionError("Plain totem must be used before enchanted totems and talismans");
        }
        if (rank("§c[★] ТАЛИСМАН КРУШИТЕЛЯ") != rank("Талисман Крушителя")) {
            throw new AssertionError("Display formatting/case must not affect priority");
        }
        System.out.println("PASS: talisman hierarchy, other talismans, sole remaining totem, plain preference, formatted names");
    }
}
