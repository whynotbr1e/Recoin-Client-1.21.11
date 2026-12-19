package ru.recoin.common.util.render;

import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Render-thread scratch for POSITION_COLOR weather billboards. */
public final class WeatherVertices {
    private final Vector3f point = new Vector3f();

    public void put(VertexConsumer buffer, Matrix4f matrix, float x, float y, int argb) {
        matrix.transformPosition(x, y, 0.0F, point);
        buffer.vertex(point.x, point.y, point.z).color(argb);
    }

    public static int rgb(float r, float g, float b) {
        return (int) (r * 255.0F) << 16 | (int) (g * 255.0F) << 8 | (int) (b * 255.0F);
    }

    public static int withAlpha(int rgb, float alpha) {
        // Match VertexConsumer.color(float, float, float, float), including truncation.
        return (int) (alpha * 255.0F) << 24 | rgb;
    }
}
