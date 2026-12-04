import ru.recoin.common.util.warden.WardenChestCircuit;

import java.util.List;

public final class WardenCircuitChecks {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        WardenChestCircuit<String> circuit = new WardenChestCircuit<>();
        var chests = List.of(new WardenChestCircuit.Candidate<>("center", 430000L, 4.0),
                new WardenChestCircuit.Candidate<>("near", 62000L, 100.0),
                new WardenChestCircuit.Candidate<>("side", 68000L, 144.0));
        String first = circuit.choose(chests, 1000L);
        check("near".equals(first), "all cooldowns above 45 seconds must still produce a patrol target");
        circuit.visit(first, 1000L);
        String second = circuit.choose(chests, 2000L);
        check("side".equals(second), "arrival switches to another chest rather than stopping");
        circuit.visit(second, 2000L);
        check("center".equals(circuit.choose(chests, 3000L)), "patrol visits remaining known chest");
        circuit.visit("center", 3000L);
        check("near".equals(circuit.choose(chests, 4000L)), "patrol repeats after a full circuit");
        circuit.defer("near", 4000L);
        check("side".equals(circuit.choose(chests, 5000L)), "blocked approach is not immediately retried");
        check("near".equals(circuit.choose(List.of(chests.get(1)), 34000L)), "blocked chest is retried later");
        check(WardenChestCircuit.holdOpeningChest(6000L, 1, 20.0), "retain chest during final six seconds");
        check(WardenChestCircuit.holdOpeningChest(0L, 1, 20.0), "a pre-opening click must not abandon a ready chest");
        check(WardenChestCircuit.holdOpeningChest(-1L, 3, 20.0), "allow opening retries after cooldown label disappears");
        check(!WardenChestCircuit.holdOpeningChest(430000L, 0, 20.0), "do not camp a seven-minute timer");
        check(!WardenChestCircuit.holdOpeningChest(0L, 6, 20.0), "failed interactions have a finite retry limit");
        check(!WardenChestCircuit.holdOpeningChest(6000L, 0, 400.0), "distant chest does not block nearer priorities");
        System.out.println("Warden circuit checks passed");
    }
}
