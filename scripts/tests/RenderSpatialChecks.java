import java.util.ArrayList;
import java.util.Random;
import ru.recoin.common.util.render.ScreenRectIndex;
import ru.recoin.common.util.render.TimedHistory;

/** Standalone JDK checks, no game or rendering context required. */
public final class RenderSpatialChecks {
    private record Rect(float left, float top, float right, float bottom) {
        boolean overlaps(Rect b) {
            return top < b.bottom && bottom > b.top && left < b.right && right > b.left;
        }
    }

    private static void rectangles() {
        Random rng = new Random(421);
        ScreenRectIndex index = new ScreenRectIndex();
        ArrayList<Rect> reference = new ArrayList<>();
        for (int i = 0; i < 1_000_000; i++) {
            if (i % 509 == 0) {
                reference.clear();
                index.clear();
                if (!index.isEmpty()) throw new AssertionError("stale batch");
            }
            float left = rng.nextInt(16384) - 8192;
            float top = rng.nextInt(8192) - 4096;
            float right = left + rng.nextInt(i % 89 == 0 ? 8192 : 240);
            float bottom = top + rng.nextInt(i % 97 == 0 ? 4096 : 110);
            Rect rect = new Rect(left, top, right, bottom);
            boolean expected = false;
            for (Rect other : reference) {
                if (rect.overlaps(other)) { expected = true; break; }
            }
            if (expected != index.overlaps(left, top, right, bottom)) throw new AssertionError("overlap " + i);
            index.add(left, top, right, bottom);
            reference.add(rect);
        }
        index.clear();
        index.add(-32, -16, 0, 0);
        if (index.overlaps(0, -16, 16, 0) || !index.overlaps(-0.1f, -1, 16, 0))
            throw new AssertionError("boundary");
    }

    private static void coverage() {
        // Check the paired Gaussian sample footprints against the sparse shader's tile span.
        for (int radius = 15; radius <= 40; radius++) {
            int pairs = (radius + 1) / 2;
            for (int center = 44; center < 300; center++) {
                int lo = (center - 2 * pairs - 2) / 16;
                int hi = (center + 2 * pairs + 2) / 16;
                for (int i = -radius - 1; i <= radius + 1; i++) {
                    int tile = (center + i) / 16;
                    if (tile < lo || tile > hi) throw new AssertionError("blur footprint");
                }
            }
        }
    }

    private static void trails() {
        Random rng = new Random(578);
        TimedHistory<Long> ring = new TimedHistory<>(Long::longValue);
        ArrayList<Long> expected = new ArrayList<>();
        long clock = 0;
        int lifetime = 350;
        for (int step = 0; step < 100_000; step++) {
            if (rng.nextInt(256) == 0) lifetime = rng.nextInt(800);
            if (rng.nextInt(1024) == 0) {
                ring.clear();
                expected.clear();
            }
            clock += rng.nextInt(12);
            long now = clock;
            long expires = now + lifetime;
            ring.add(expires);
            expected.add(expires);
            ring.expire(now);
            expected.removeIf(end -> end <= now);
            if (!ring.equals(expected)) throw new AssertionError("trail order at " + step);
        }
    }

    public static void main(String[] args) {
        rectangles();
        coverage();
        trails();
        System.out.println("OK: 1000000 rectangle queries, blur footprints and 100000 trail updates");
    }
}
