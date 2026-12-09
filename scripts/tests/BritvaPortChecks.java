import ru.recoin.common.util.mining.MiningRoutePlanner;
import ru.recoin.common.util.mining.MiningRoutePlanner.Cell;
import ru.recoin.common.util.mining.RotationNeuralNetwork;
import ru.recoin.common.util.mining.RotationDataset;
import ru.recoin.common.util.mining.MiningServerRules;

import java.nio.file.Files;
import java.util.List;

public final class BritvaPortChecks {
    public static void main(String[] args) throws Exception {
        tunnelThroughStone();
        preferOpenPassage();
        rejectUnbreakableWall();
        respectBoundsAndBudget();
        descendWithinMine();
        preserveNeuralModel();
        loadBundledPatterns();
        detectSupportedServers();
        readAnarchyNumbers();
        detectHubTitles();
        readMineCountdowns();
        System.out.println("Britva port: 11 regression checks passed");
    }

    private static void tunnelThroughStone() {
        var grid = flat(4, 0, cell -> cell.x() > 0 && cell.x() < 4 ? 4 : 0);
        List<Cell> route = MiningRoutePlanner.find(grid, new Cell(0, 1, 0), new Cell(4, 1, 0),
                cell -> cell.equals(new Cell(4, 1, 0)), 100);
        require(route.size() == 5, "A buried ore must be reachable by digging a passage");
        for (int i = 1; i < route.size(); i++) require(route.get(i).distanceTo(route.get(i - 1)) == 1, "No teleporting between nodes");
    }

    private static void preferOpenPassage() {
        var grid = flat(6, 2, cell -> cell.x() == 3 && cell.z() > 0 ? 50 : 0);
        List<Cell> route = MiningRoutePlanner.find(grid, new Cell(0, 1, 1), new Cell(6, 1, 1),
                cell -> cell.equals(new Cell(6, 1, 1)), 200);
        require(!route.isEmpty() && route.contains(new Cell(3, 1, 0)), "Use an open detour before breaking expensive blocks");
    }

    private static void rejectUnbreakableWall() {
        var grid = flat(4, 2, cell -> cell.x() == 2 ? Double.POSITIVE_INFINITY : 0);
        require(MiningRoutePlanner.find(grid, new Cell(0, 1, 1), new Cell(4, 1, 1),
                cell -> cell.equals(new Cell(4, 1, 1)), 200).isEmpty(), "Never route through bedrock");
    }

    private static void respectBoundsAndBudget() {
        var grid = flat(4, 2, cell -> 0);
        require(MiningRoutePlanner.find(grid, new Cell(-1, 1, 0), new Cell(4, 1, 0), cell -> cell.x() == 4, 200).isEmpty(), "Reject starts outside the mine");
        require(MiningRoutePlanner.find(grid, new Cell(0, 1, 0), new Cell(4, 1, 0), cell -> cell.x() == 4, 1).isEmpty(), "Honor search budget");
        require(MiningRoutePlanner.find(grid, new Cell(0, 1, 0), new Cell(5, 1, 0), cell -> cell.x() == 5, 200).isEmpty(), "Never leave the mine to reach a goal");
    }

    private static void descendWithinMine() {
        MiningRoutePlanner.Grid grid = new MiningRoutePlanner.Grid() {
            public boolean contains(Cell cell) { return cell.x() == 0 && cell.z() == 0 && cell.y() >= 1 && cell.y() <= 2; }
            public double breakCost(Cell cell) { return cell.y() == 1 ? 2 : 0; }
            public boolean supports(Cell cell) { return cell.y() == 0 || cell.y() == 1; }
        };
        var route = MiningRoutePlanner.find(grid, new Cell(0, 2, 0), new Cell(0, 1, 0), cell -> cell.y() == 1, 20);
        require(route.size() == 2, "Allow digging down to a supported level");
    }

    private static void preserveNeuralModel() throws Exception {
        double[][] input = new double[16][7];
        double[][] output = new double[16][2];
        for (int row = 0; row < input.length; row++) {
            for (int col = 0; col < 7; col++) input[row][col] = (row + 1) * (col + 1) * 0.17;
            output[row][0] = 0.2 + row * 0.35;
            output[row][1] = 0.1 + row * 0.19;
        }
        var first = RotationNeuralNetwork.train(input, output, 12, 0.0005, 1234);
        var second = RotationNeuralNetwork.train(input, output, 12, 0.0005, 1234);
        double[] predicted = first.predict(input[7]);
        require(java.util.Arrays.equals(predicted, second.predict(input[7])), "Neural training must remain deterministic");
        var directory = Files.createTempDirectory("recoin-britva-check-");
        var file = directory.resolve("weights.bin");
        try {
            first.save(file.toFile());
            var restored = RotationNeuralNetwork.load(file.toFile());
            require(restored != null && java.util.Arrays.equals(predicted, restored.predict(input[7])), "Model serialization must preserve rotations");
            Files.writeString(file, "invalid model");
            require(RotationNeuralNetwork.load(file.toFile()) == null, "Reject a corrupt neural model");
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(directory);
        }
    }

    private static MiningRoutePlanner.Grid flat(int maxX, int maxZ, java.util.function.ToDoubleFunction<Cell> cost) {
        return new MiningRoutePlanner.Grid() {
            public boolean contains(Cell cell) { return cell.x() >= 0 && cell.x() <= maxX && cell.z() >= 0 && cell.z() <= maxZ && cell.y() == 1; }
            public double breakCost(Cell cell) { return cell.y() == 1 ? cost.applyAsDouble(cell) : 0; }
            public boolean supports(Cell cell) { return cell.y() == 0; }
        };
    }

    private static void loadBundledPatterns() {
        var dataset = RotationDataset.loadBundled();
        require(dataset != null && dataset.size() >= 100, "The original CSV must be accepted by the loader");
        for (int i = 0; i < dataset.size(); i++) {
            var sample = dataset.getCyclic(i);
            require(Float.isFinite(sample.yawError) && Float.isFinite(sample.pitchError)
                    && Float.isFinite(sample.yawStep) && Float.isFinite(sample.pitchStep), "Rotation samples must be finite");
        }
        System.out.println("Bundled rotation samples: " + dataset.size());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void detectSupportedServers() {
        require(MiningServerRules.supports("agent.spookytime.net", "Paper"), "Accept the user's SpookyTime server");
        require(MiningServerRules.supports("play.spookytime.su:25565", null), "Accept SpookyTime before the brand arrives");
        require(MiningServerRules.supports("127.0.0.1", "§6Spooky§cCore"), "Accept the SpookyCore brand");
        require(MiningServerRules.supports("play.funtime.su", "Paper"), "Preserve FunTime support");
        require(MiningServerRules.supports("127.0.0.1", "BotFilter"), "Preserve BotFilter support");
        require(!MiningServerRules.supports("example.org", "vanilla"), "Reject unsupported servers");
    }

    private static void readAnarchyNumbers() {
        require(MiningServerRules.anarchy("§6Анархия-215").equals("215"), "Read the donor title");
        require(MiningServerRules.anarchy("Анархия № 101").equals("101"), "Read a numbered anarchy");
        require(MiningServerRules.anarchy("Режим: Анархия — 503").equals("503"), "Read sidebar anarchy rows");
        require(MiningServerRules.anarchy("SpookyTime.net - 201").equals("201"), "Read a server-prefixed title");
        require(MiningServerRules.anarchy("Анархия-101 (1.21.11)").equals("101"), "Ignore game version digits");
        require(MiningServerRules.anarchy("Баланс: 500000").isEmpty(), "Do not treat balances as anarchies");
        require(MiningServerRules.anarchy("13:24").isEmpty(), "Do not treat a timer as an anarchy");
    }

    private static void detectHubTitles() {
        require(MiningServerRules.isHub("§6SpookyTime | Хаб #2"), "Recognize SpookyTime hub titles");
        require(MiningServerRules.isHub("Лобби"), "Recognize lobby titles");
        require(!MiningServerRules.isHub("Анархия-215"), "Do not confuse an anarchy with a hub");
        require(!MiningServerRules.isHub("Команда /hub"), "A command hint is not a hub title");
    }

    private static void readMineCountdowns() {
        require(Long.valueOf(125000).equals(MiningServerRules.countdownMillis("§eОбновление через 02:05")), "Read colored mine countdowns");
        require(Long.valueOf(0).equals(MiningServerRules.countdownMillis("00:00")), "Accept a reset at zero");
        require(MiningServerRules.countdownMillis("01:99") == null, "Reject invalid seconds");
        require(MiningServerRules.isMineTitle("§6Авто-шахта"), "Find a split mine hologram title");
    }
}
