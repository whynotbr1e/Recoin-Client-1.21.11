package ru.recoin.api.system.shape.implement;

import net.minecraft.client.render.BufferBuilder;
import ru.recoin.compat.render.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import ru.recoin.api.system.shape.Shape;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.ShapeShaderRenderer;

public class Arc implements Shape, QuickImports {
    @Override
    public void render(ShapeProperties shape) {
        if (ShapeShaderRenderer.renderArc(shape)) return;

        Matrix4f matrix4f = shape.getMatrix().peek().getPositionMatrix();
        BufferBuilder buffer = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        drawEngine.quad(matrix4f, buffer, shape.getX(), shape.getY(), shape.getWidth(), shape.getHeight(), shape.getColor().x);

        BufferRenderer.drawWithGlobalProgram(buffer.end());
    }
}
