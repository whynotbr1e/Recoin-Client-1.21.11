import java.util.Random;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.api.system.shape.ShapeBounds;

/** Run with the main classes and compile classpath. No game or OpenGL context needed. */
public final class ShapeBoundsChecks {
    private static void same(float expected, float actual) {
        if (Float.floatToRawIntBits(expected) != Float.floatToRawIntBits(actual)) {
            throw new AssertionError(expected + " != " + actual);
        }
    }

    public static void main(String[] args) {
        Random random = new Random(231517);
        ShapeBounds bounds = new ShapeBounds();
        Matrix4f matrix = new Matrix4f();
        Vector3f a = new Vector3f(), b = new Vector3f(), c = new Vector3f(), d = new Vector3f();
        for (int i = 0; i < 500_000; ++i) {
            float x = random.nextFloat(-2000, 4000), y = random.nextFloat(-1000, 2000);
            float w = i % 23 == 0 ? 0 : random.nextFloat(-50, 700);
            float h = i % 17 == 0 ? 0 : random.nextFloat(-50, 400);
            matrix.identity();
            if (i % 7 != 0) {
                matrix.translate(random.nextFloat(-1300, 1300), random.nextFloat(-880, 880), 1);
                matrix.scale(random.nextFloat(-4, 4), random.nextFloat(-4, 4), 1);
                switch (i % 5) {
                    case 0 -> matrix.rotateZ(random.nextFloat(-4, 4));
                    case 1 -> matrix.m10(random.nextFloat(-1, 1));
                    case 2 -> matrix.m01(0.0000001F);
                }
            }
            matrix.transformPosition(x, y, 0, a);
            matrix.transformPosition(x + w, y, 0, b);
            matrix.transformPosition(x + w, y + h, 0, c);
            matrix.transformPosition(x, y + h, 0, d);
            float minX = Math.min(Math.min(a.x, b.x), Math.min(c.x, d.x));
            float minY = Math.min(Math.min(a.y, b.y), Math.min(c.y, d.y));
            bounds.project(matrix, x, y, w, h);
            same(minX, bounds.x());
            same(minY, bounds.y());
            same(Math.max(Math.max(a.x, b.x), Math.max(c.x, d.x)) - minX, bounds.width());
            same(Math.max(Math.max(a.y, b.y), Math.max(c.y, d.y)) - minY, bounds.height());
        }
        System.out.println("OK 500000 transformed rectangles match all four corners exactly.");
    }
}
