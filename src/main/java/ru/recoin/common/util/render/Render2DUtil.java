package ru.recoin.common.util.render;

import ru.recoin.compat.render.BufferRenderer;

import com.mojang.blaze3d.vertex.VertexFormat;

import ru.recoin.common.util.render.LegacyRenderSystem;
import lombok.experimental.UtilityClass;
import ru.recoin.compat.render.ShaderProgramKeys;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.*;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL40C;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;

import java.util.ArrayList;
import java.util.List;

@UtilityClass
public class Render2DUtil implements QuickImports {
    private final List<Quad> QUAD = new ArrayList<>();
    private DrawContext activeContext;
    private float textYOffset;
    private float renderAlpha = 1.0F;
    private boolean hudDecorationActive;
    private boolean guiDecorationActive;
    private boolean queuedShapeActive;

    public void setActiveContext(DrawContext context) {
        activeContext = context;
    }

    public DrawContext getActiveContext() {
        return activeContext;
    }

    public void setTextYOffset(float offset) {
        textYOffset = offset;
    }

    public float getTextYOffset() {
        return textYOffset;
    }

    public void setRenderAlpha(float alpha) {
        renderAlpha = Math.max(0.0F, Math.min(1.0F, alpha));
    }

    public float getRenderAlpha() {
        return renderAlpha;
    }

    public int applyRenderAlpha(int color) {
        return ColorUtil.multAlpha(color, renderAlpha);
    }

    public void setHudDecorationActive(boolean active) {
        hudDecorationActive = active;
    }

    public boolean isHudDecorationActive() {
        return hudDecorationActive;
    }

    public void setGuiDecorationActive(boolean active) {
        guiDecorationActive = active;
    }

    public boolean isGuiDecorationActive() {
        return guiDecorationActive;
    }

    public void setQueuedShapeActive(boolean active) {
        queuedShapeActive = active;
    }

    public boolean isQueuedShapeActive() {
        return queuedShapeActive;
    }

    public float hudShapeScale(MatrixStack matrix) {
        if (!hudDecorationActive || guiDecorationActive || matrix == null) return 1.0F;
        Matrix4f position = matrix.peek().getPositionMatrix();
        float scaleX = (float) Math.hypot(position.m00(), position.m01());
        float scaleY = (float) Math.hypot(position.m10(), position.m11());
        float scale = Math.min(scaleX, scaleY);
        return scale > 0.0F && Float.isFinite(scale) ? scale : 1.0F;
    }

    public void onRender(DrawContext context) {
        if (!QUAD.isEmpty()) {
            MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
            Matrix4f matrix4f = matrix.peek().getPositionMatrix();
            LegacyRenderSystem.enableBlend();
            LegacyRenderSystem.defaultBlendFunc();
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
            BufferBuilder buffer = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            QUAD.forEach(quad -> drawEngine.quad(matrix4f, buffer,quad.x,quad.y,quad.width,quad.height,applyRenderAlpha(quad.color)));
            BufferRenderer.drawWithGlobalProgram(buffer.end());
            LegacyRenderSystem.disableBlend();
            QUAD.clear();
        }
    }

    public void defaultDrawStack(DrawContext context, ItemStack stack, float x, float y, boolean rect, boolean drawItemInSlot, float scale) {
        defaultDrawStack(context, stack, x, y, rect, drawItemInSlot, scale, 1.0F);
    }

    public void defaultDrawStack(DrawContext context, ItemStack stack, float x, float y, boolean rect, boolean drawItemInSlot, float scale, float alpha) {
        defaultDrawStack(context, stack, x, y, rect, drawItemInSlot, scale, alpha, 0);
    }

    public void defaultDrawStack(DrawContext context, ItemStack stack, float x, float y, boolean rect, boolean drawItemInSlot, float scale, float alpha, int z) {
        if (rect) {
            MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
            blur.render(ShapeProperties.create(matrix, x, y, 16 * scale + 2, 16 * scale + 2)
                    .round(2).color(ColorUtil.HALF_BLACK).build());
        }
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x + 1, y + 1);
        matrices.scale(scale, scale);
        float[] shaderColor = LegacyRenderSystem.getShaderColor();
        float prevR = shaderColor[0], prevG = shaderColor[1], prevB = shaderColor[2], prevA = shaderColor[3];
        float clampedAlpha = Math.max(0.0F, Math.min(1.0F, alpha));
        float inheritedAlpha = prevA * clampedAlpha;
        float itemAlpha = renderAlpha * inheritedAlpha;
        boolean customAlpha = itemAlpha < 0.999F || inheritedAlpha < 0.999F
                || prevR != 1.0F || prevG != 1.0F || prevB != 1.0F;
        float prevItemAlpha = customAlpha ? ItemGuiAlpha.push(itemAlpha) : 1.0F;
        if (customAlpha) {
            LegacyRenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, Math.max(0.0F, Math.min(1.0F, inheritedAlpha)));
        }
        try {
            context.drawItem(stack, 0, 0, z);
            if (drawItemInSlot && (stack.getCount() != 1 || stack.isItemBarVisible()
                    || (mc.player != null && mc.player.getItemCooldownManager().isCoolingDown(stack)))) {
                context.drawStackOverlay(mc.textRenderer, stack, 0, 0);
            }
        } finally {
            if (customAlpha) {
                LegacyRenderSystem.setShaderColor(prevR, prevG, prevB, prevA);
                ItemGuiAlpha.pop(prevItemAlpha);
            }
            matrices.popMatrix();
        }
    }

    public void drawStack(MatrixStack matrix, ItemStack stack, float x, float y, boolean rect, float scale) {
        float posX = x + 1;
        float posY = y + 1;
        float padding = 1;

        matrix.push();
        matrix.translate(posX, posY, 0);
        if (rect) blur.render(ShapeProperties.create(matrix, -padding, -padding, 16 * scale + padding * 2, 16 * scale + padding * 2)
                    .round(1.5F).color(ColorUtil.HALF_BLACK).build());
        matrix.scale(scale, scale, 1);
        ItemRender.drawItem(matrix, stack, 0, 0, true, true);
        matrix.pop();
    }

    public void drawTexture(DrawContext context, Identifier id,float x,float y, int size) {
        if (id != null && renderAlpha > 0.0F) {
            context.drawTexture(RenderPipelines.GUI_TEXTURED, id, Math.round(x), Math.round(y), 0.0F, 0.0F,
                    size, size, size, size, size, size, applyRenderAlpha(-1));
        }
    }

    public void drawTexture(DrawContext context, Identifier id,float x,float y, float size, float round, int uvSize, int regionSize, int textureSize, int backgroundColor) {
        drawTexture(context, id, x, y, size, round, uvSize, regionSize, textureSize, backgroundColor, -1);
    }

    public void drawTexture(DrawContext context, Identifier id,float x,float y, float size, float round, int uvSize, int regionSize, int textureSize, int backgroundColor, int color) {
        int backgroundAlpha = applyRenderAlpha(backgroundColor);
        if (ColorUtil.alpha(backgroundAlpha) > 0) {
            MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
            rectangle.render(ShapeProperties.create(matrix,x,y,size,size).round(round).color(backgroundColor).build());
        }

        int textureAlpha = applyRenderAlpha(color);
        if (id != null && ColorUtil.alpha(textureAlpha) > 0) {
            int drawSize = Math.max(1, Math.round(size));
            context.drawTexture(RenderPipelines.GUI_TEXTURED, id, Math.round(x), Math.round(y), uvSize, uvSize,
                    drawSize, drawSize, regionSize, regionSize, textureSize, textureSize, textureAlpha);
        }
    }

    public void drawRoundedTexture(DrawContext context, Identifier id, float x, float y, float size, float round, int color) {
        drawRoundedTexture(context, id, x, y, size, round, 0, 0, 1, 1, 1, 1, color);
    }

    public void drawRoundedTexture(DrawContext context, Identifier id, float x, float y, float size, float round,
                                   float u, float v, int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color) {
        int alphaColor = applyRenderAlpha(color);
        if (id != null && ColorUtil.alpha(alphaColor) > 0) {
            MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
            ShapeShaderRenderer.renderRoundTexture(ShapeProperties.create(matrix, x, y, size, size)
                    .round(round)
                    .color(alphaColor)
                    .build(), id, alphaColor, u / textureWidth, v / textureHeight,
                    (u + regionWidth) / textureWidth, (v + regionHeight) / textureHeight);
        }
    }

    public void drawSprite(MatrixStack matrix, Sprite sprite, float x, float y, float width, int height) {
        if (width != 0 && height != 0) {
            drawTexturedQuad(matrix, sprite.getAtlasId(), x, x + width, y, y + height, sprite.getMinU(), sprite.getMaxU(), sprite.getMinV(), sprite.getMaxV(), -1);
        }
    }

    public void drawTexture(MatrixStack matrix, Identifier texture, int x, int y, float width, float height, float u, float v, int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color) {
        drawTexture(matrix, texture, x, x + width, y, y + height, 0, regionWidth, regionHeight, u, v, textureWidth, textureHeight, color);
    }

    public void drawTexture(MatrixStack matrix, Identifier texture, float x1, float x2, float y1, float y2, float z, int regionWidth, int regionHeight, float u, float v, int textureWidth, int textureHeight, int color) {
        drawTexturedQuad(matrix, texture, x1, x2, y1, y2, (u + 0.0F) / (float)textureWidth, (u + (float)regionWidth) / (float)textureWidth, (v + 0.0F) / (float)textureHeight, (v + (float)regionHeight) / (float)textureHeight, color);
    }

    public void drawTexturedQuad(MatrixStack matrix, Identifier texture, float x1, float x2, float y1, float y2, float u1, float u2, float v1, float v2, int color) {
        if (ColorUtil.alpha(applyRenderAlpha(color)) <= 0) return;
        LegacyRenderSystem.setShaderTexture(0, texture);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        Matrix4f matrix4f = matrix.peek().getPositionMatrix();
        int alphaColor = applyRenderAlpha(color);
        buffer.vertex(matrix4f, x1, y1, 0).texture(u1, v1).color(alphaColor);
        buffer.vertex(matrix4f, x1, y2, 0).texture(u1, v2).color(alphaColor);
        buffer.vertex(matrix4f, x2, y2, 0).texture(u2, v2).color(alphaColor);
        buffer.vertex(matrix4f, x2, y1, 0).texture(u2, v1).color(alphaColor);
        BufferRenderer.drawWithGlobalProgram(buffer.end());
    }

    public void drawQuad(float x, float y, float width, float height, int color) {
        QUAD.add(new Quad(x, y, width, height, ColorUtil.multAlpha(color,LegacyRenderSystem.getShaderColor()[3])));
    }

    public record Quad(float x, float y, float width, float height, int color) {}
}
