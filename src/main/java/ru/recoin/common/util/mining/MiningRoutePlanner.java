package ru.recoin.common.util.mining;

import java.util.*;
import java.util.function.Predicate;

public final class MiningRoutePlanner {
    private static final int[][] DIRECTIONS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private MiningRoutePlanner() { }

    public record Cell(int x, int y, int z) {
        public Cell add(int dx, int dy, int dz) { return new Cell(x + dx, y + dy, z + dz); }
        public double distanceTo(Cell other) {
            return Math.sqrt((double) (x - other.x) * (x - other.x)
                    + (double) (y - other.y) * (y - other.y) + (double) (z - other.z) * (z - other.z));
        }
    }

    public interface Grid {
        boolean contains(Cell cell);
        double breakCost(Cell cell);
        boolean supports(Cell cell);
    }

    public static List<Cell> find(Grid grid, Cell start, Cell target, Predicate<Cell> goal, int maxNodes) {
        if (!grid.contains(start) || maxNodes <= 0) return List.of();
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::priority));
        Map<Cell, Double> best = new HashMap<>();
        open.add(new Node(start, null, 0, start.distanceTo(target)));
        best.put(start, 0.0);
        int visited = 0;
        while (!open.isEmpty() && visited++ < maxNodes) {
            Node current = open.poll();
            if (current.cost() > best.getOrDefault(current.cell(), Double.POSITIVE_INFINITY)) continue;
            if (goal.test(current.cell())) return reconstruct(current);
            for (int[] direction : DIRECTIONS) {
                for (int dy = -1; dy <= 1; dy++) {
                    Cell next = current.cell().add(direction[0], dy, direction[1]);
                    if (!grid.contains(next) || !grid.supports(next.add(0, -1, 0))) continue;
                    double cost = occupancyCost(grid, next);
                    if (dy > 0) cost += grid.breakCost(current.cell().add(0, 2, 0));
                    double verticalPenalty = dy > 0 && target.y() <= current.cell().y() + 2 ? 3.0 : Math.abs(dy) * 0.5;
                    offer(open, best, current, next, 1 + verticalPenalty + cost, target);
                }
            }
            Cell down = current.cell().add(0, -1, 0);
            if (grid.contains(down) && grid.supports(down.add(0, -1, 0))) {
                offer(open, best, current, down, 1.5 + occupancyCost(grid, down), target);
            }
        }
        return List.of();
    }

    private static double occupancyCost(Grid grid, Cell cell) {
        double feet = grid.breakCost(cell);
        double head = grid.breakCost(cell.add(0, 1, 0));
        return Math.max(feet, head);
    }

    private static void offer(PriorityQueue<Node> open, Map<Cell, Double> best, Node current,
                              Cell next, double stepCost, Cell target) {
        if (!Double.isFinite(stepCost) || stepCost < 0) return;
        double cost = current.cost() + stepCost;
        if (cost >= best.getOrDefault(next, Double.POSITIVE_INFINITY)) return;
        best.put(next, cost);
        open.add(new Node(next, current, cost, cost + next.distanceTo(target)));
    }

    private static List<Cell> reconstruct(Node end) {
        List<Cell> path = new ArrayList<>();
        for (Node node = end; node != null; node = node.parent()) path.add(node.cell());
        Collections.reverse(path);
        return List.copyOf(path);
    }

    private record Node(Cell cell, Node parent, double cost, double priority) { }
}
