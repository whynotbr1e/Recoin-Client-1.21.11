package ru.recoin.common.util.warden;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

public final class WardenPathfinder {
    public record Point(int x, int y, int z) {
        public Point offset(int dx, int dy, int dz) {
            return new Point(x + dx, y + dy, z + dz);
        }

        public double distanceSquared(Point other) {
            double dx = x - other.x, dy = y - other.y, dz = z - other.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }

    public interface Terrain {
        boolean canStand(Point point);
        boolean canTraverse(Point from, Point to);
    }

    private record Entry(Point point, double cost, double estimate) implements Comparable<Entry> {
        @Override
        public int compareTo(Entry other) {
            return Double.compare(estimate, other.estimate);
        }
    }

    private static final int[][] DIRECTIONS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[] HEIGHTS = {0, 1, -1};

    private WardenPathfinder() {}

    public static List<Point> find(Point start, Point goal, int radius, Terrain terrain, int maxVisited) {
        PriorityQueue<Entry> open = new PriorityQueue<>();
        Map<Point, Double> costs = new HashMap<>();
        Map<Point, Point> previous = new HashMap<>();
        costs.put(start, 0.0D);
        open.add(new Entry(start, 0.0D, estimate(start, goal)));
        Point closest = start;
        double closestEstimate = estimate(start, goal);
        int visited = 0;
        while (!open.isEmpty() && visited < maxVisited) {
            Entry current = open.poll();
            if (current.cost() > costs.getOrDefault(current.point(), Double.MAX_VALUE)) continue;
            visited++;
            double remaining = estimate(current.point(), goal);
            if (terrain.canStand(current.point())) {
                if (remaining < closestEstimate) {
                    closest = current.point();
                    closestEstimate = remaining;
                }
                if (current.point().distanceSquared(goal) <= radius * (double) radius) {
                    return reconstruct(current.point(), previous);
                }
            }
            for (int[] direction : DIRECTIONS) {
                for (int dy : HEIGHTS) {
                    Point next = current.point().offset(direction[0], dy, direction[1]);
                    if (Math.abs(next.x() - start.x()) > 96 || Math.abs(next.z() - start.z()) > 96
                            || Math.abs(next.y() - start.y()) > 16) continue;
                    if (!terrain.canStand(next) || !terrain.canTraverse(current.point(), next)) continue;
                    double cost = current.cost() + (dy == 0 ? 1.0D : 1.5D);
                    if (cost >= costs.getOrDefault(next, Double.MAX_VALUE)) continue;
                    costs.put(next, cost);
                    previous.put(next, current.point());
                    open.add(new Entry(next, cost, cost + estimate(next, goal)));
                }
            }
        }
        return closest.equals(start) ? List.of() : reconstruct(closest, previous);
    }

    private static double estimate(Point point, Point goal) {
        return Math.abs(point.x() - goal.x()) + Math.abs(point.z() - goal.z())
                + Math.abs(point.y() - goal.y()) * 0.5D;
    }

    private static List<Point> reconstruct(Point end, Map<Point, Point> previous) {
        List<Point> path = new ArrayList<>();
        for (Point point = end; point != null; point = previous.get(point)) path.add(point);
        Collections.reverse(path);
        return path;
    }
}
