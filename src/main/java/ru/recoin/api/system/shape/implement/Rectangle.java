package ru.recoin.api.system.shape.implement;

import net.minecraft.client.render.BufferBuilder;
import ru.recoin.compat.render.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.common.QuickImports;
import ru.recoin.api.system.shape.Shape;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.pipeline.DirectRectPipeline;

public class Rectangle implements Shape, QuickImports {
    private static final DirectRectPipeline DIRECT_PIPELINE = new DirectRectPipeline();
    private final int[] directColors = new int[4];
    private final float[] directRadii = new float[4];
    private final Vector3f p1 = new Vector3f();
    private final Vector3f p2 = new Vector3f();
    private final Vector3f p3 = new Vector3f();
    private final Vector3f p4 = new Vector3f();
    private final Bounds directBounds = new Bounds();

    public static void beginBatch() {
        DIRECT_PIPELINE.beginBatch();
    }

    public static void endBatch() {
        DIRECT_PIPELINE.endBatch();
    }

    public static void beginFrame() {
        DIRECT_PIPELINE.beginFrame();
    }

    public static void closePipeline() {
        DIRECT_PIPELINE.close();
    }

    @Override
    public void render(ShapeProperties shape) {
        if (Render2DUtil.getRenderAlpha() <= 0.0F) return;
        if (Render2DUtil.isQueuedShapeActive() && ShapeShaderRenderer.renderRound(shape)) return;
        if (renderDirect(shape)) return;
        if (ShapeShaderRenderer.renderRound(shape)) return;

        Matrix4f matrix4f = shape.getMatrix().peek().getPositionMatrix();
        BufferBuilder buffer = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        drawEngine.quad(matrix4f, buffer, shape.getX(), shape.getY(), shape.getWidth(), shape.getHeight(), shape.getColor().x);

        BufferRenderer.drawWithGlobalProgram(buffer.end());
    }

    private boolean renderDirect(ShapeProperties shape) {
        try {
            Bounds bounds = bounds(shape);
            if (bounds.width <= 0.0F || bounds.height <= 0.0F) return true;
            directColors[0] = Render2DUtil.applyRenderAlpha(shape.getColor().x);
            directColors[1] = Render2DUtil.applyRenderAlpha(shape.getColor().z);
            directColors[2] = Render2DUtil.applyRenderAlpha(shape.getColor().w);
            directColors[3] = Render2DUtil.applyRenderAlpha(shape.getColor().y);
            if (ColorUtil.alpha(directColors[0]) <= 0
                    && ColorUtil.alpha(directColors[1]) <= 0
                    && ColorUtil.alpha(directColors[2]) <= 0
                    && ColorUtil.alpha(directColors[3]) <= 0) {
                return true;
            }
            float scale = Render2DUtil.hudShapeScale(shape.getMatrix());
            DIRECT_PIPELINE.drawRect(bounds.x, bounds.y, bounds.width, bounds.height,
                    directColors,
                    remapRadii(shape, scale),
                    shape.getSoftness() * scale);
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private float[] remapRadii(ShapeProperties shape, float scale) {
        directRadii[0] = shape.getRound().x * scale;
        directRadii[1] = shape.getRound().z * scale;
        directRadii[2] = shape.getRound().w * scale;
        directRadii[3] = shape.getRound().y * scale;
        return directRadii;
    }

    private Bounds bounds(ShapeProperties shape) {
        Matrix4f matrix = shape.getMatrix().peek().getPositionMatrix();
        matrix.transformPosition(shape.getX(), shape.getY(), 0.0F, p1);
        matrix.transformPosition(shape.getX() + shape.getWidth(), shape.getY(), 0.0F, p2);
        matrix.transformPosition(shape.getX() + shape.getWidth(), shape.getY() + shape.getHeight(), 0.0F, p3);
        matrix.transformPosition(shape.getX(), shape.getY() + shape.getHeight(), 0.0F, p4);
        float minX = Math.min(Math.min(p1.x, p2.x), Math.min(p3.x, p4.x));
        float maxX = Math.max(Math.max(p1.x, p2.x), Math.max(p3.x, p4.x));
        float minY = Math.min(Math.min(p1.y, p2.y), Math.min(p3.y, p4.y));
        float maxY = Math.max(Math.max(p1.y, p2.y), Math.max(p3.y, p4.y));
        directBounds.set(minX, minY, maxX - minX, maxY - minY);
        return directBounds;
    }

    private static final class Bounds {
        private float x, y, width, height;

        private void set(float x, float y, float width, float height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }
}
