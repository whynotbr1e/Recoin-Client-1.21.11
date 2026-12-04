package ru.recoin.api.system.shape.implement;

import ru.recoin.common.util.render.LegacyRenderSystem;
import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import ru.recoin.common.QuickImports;
import ru.recoin.api.system.shape.Shape;
import ru.recoin.api.system.shape.ShapeProperties;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Setter
@Accessors(chain = true)
public class Image implements Shape, QuickImports {
    private static final Map<String, Identifier> TEXTURE_CACHE = new ConcurrentHashMap<>();
    private String texture;

    @Override
    public void render(ShapeProperties shape) {
        Identifier id = TEXTURE_CACHE.computeIfAbsent(texture, Identifier::of);

        if (ru.recoin.common.util.render.ShapeShaderRenderer.renderIcon(shape, id, shape.getColor().x)) {
            return;
        }

        MatrixStack matrix = shape.getMatrix();

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.setShaderTexture(0, id);

        float width = shape.getWidth();
        float x = shape.getX() + width;
        float y = shape.getY();

        matrix.push();
        matrix.translate(x, y, 0.0F);
        matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90));
        matrix.translate(-x, -y, 0.0F);

        drawEngine.quad(matrix.peek().getPositionMatrix(), x, y, shape.getHeight(), width, shape.getColor().x);

        matrix.pop();

        LegacyRenderSystem.disableBlend();
    }
}
