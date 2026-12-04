import ru.recoin.common.navigation.control.NavPathSafety;

public final class NavigationChecks {
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static boolean clearOfCorner(double x, double y, double z) {
        double radius = 0.31;
        return x + radius <= 1.0 || x - radius >= 2.0 || z + radius <= 0.0 || z - radius >= 1.0;
    }

    private static boolean traverses(double fromX, double fromZ, double toX, double toZ) {
        return NavPathSafety.canTraverse(fromX, 0.0, fromZ, toX, 0.0, toZ, NavigationChecks::clearOfCorner);
    }

    public static void main(String[] args) {
        check(!NavPathSafety.canJumpOnto(1.5), "fence or wall cannot be jumped as a one-block step");
        check(NavPathSafety.canJumpOnto(1.0), "normal full block remains jumpable");
        check(NavPathSafety.canJumpOnto(0.5), "slab remains jumpable");
        check(!NavPathSafety.canJumpOnto(0.0), "air is not a jump target");
        check(!traverses(0.5, 0.5, 1.5, 1.5), "player must not clip a wall corner even when center ray misses it");
        check(traverses(0.5, 0.5, 0.5, 1.5), "first leg around wall remains accessible");
        check(traverses(0.5, 1.5, 1.5, 1.5), "second leg around wall remains accessible");
        check(traverses(1.5, 1.5, 2.5, 1.5), "third leg around wall remains accessible");
        check(!traverses(0.5, 0.5, 2.5, 0.5), "solid wall blocks path");
        check(!traverses(2.5, 0.5, 0.5, 0.5), "collision check works in reverse");
        check(!NavPathSafety.canTraverse(0.0, 0.0, 0.0, 4.0, 0.0, 0.0,
                (x, y, z) -> x < 1.9 || x > 2.1), "thin obstacle between endpoints is detected");
        check(!NavPathSafety.canTraverse(0.0, 0.0, 0.0, 0.05, 0.0, 0.0,
                (x, y, z) -> false), "short blocked movement is checked");
        for (int width = 50; width <= 120; width++) {
            double corridorWidth = width / 100.0;
            boolean fits = NavPathSafety.canTraverse(corridorWidth / 2.0, 0.0, 0.5,
                    corridorWidth / 2.0, 0.0, 5.5,
                    (x, y, z) -> x - 0.31 >= 0.0 && x + 0.31 <= corridorWidth);
            check(fits == (width >= 62), "corridor respects player width: " + width);
        }
        System.out.println("Navigation checks passed: " + checks);
    }
}
