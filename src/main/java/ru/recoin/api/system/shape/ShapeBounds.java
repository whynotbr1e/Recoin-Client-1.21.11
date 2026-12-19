package ru.recoin.api.system.shape;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Reusable render-thread scratch. Copy the values before queuing geometry. */
public final class ShapeBounds {
    private final Vector3f point = new Vector3f();
    private float x, y, width, height;

    public float x() { return x; }
    public float y() { return y; }
    public float width() { return width; }
    public float height() { return height; }

    public ShapeBounds project(ShapeProperties shape) {
        return project(shape.getMatrix().peek().getPositionMatrix(),
                shape.getX(), shape.getY(), shape.getWidth(), shape.getHeight());
    }

    public ShapeBounds project(Matrix4f matrix, float left, float top, float w, float h) {
        float right = left + w, bottom = top + h;
        matrix.transformPosition(left, top, 0.0F, point);
        float x1 = point.x, y1 = point.y;
        matrix.transformPosition(right, bottom, 0.0F, point);
        float x3 = point.x, y3 = point.y;
        // Keep the original corner transforms (including their rounding) even for mirrored scales.
        if (matrix.m01() == 0.0F && matrix.m10() == 0.0F) {
            x = Math.min(x1, x3);
            y = Math.min(y1, y3);
            width = Math.max(x1, x3) - x;
            height = Math.max(y1, y3) - y;
        } else {
            matrix.transformPosition(right, top, 0.0F, point);
            float x2 = point.x, y2 = point.y;
            matrix.transformPosition(left, bottom, 0.0F, point);
            x = Math.min(Math.min(x1, x2), Math.min(x3, point.x));
            y = Math.min(Math.min(y1, y2), Math.min(y3, point.y));
            width = Math.max(Math.max(x1, x2), Math.max(x3, point.x)) - x;
            height = Math.max(Math.max(y1, y2), Math.max(y3, point.y)) - y;
        }
        return this;
    }
}
