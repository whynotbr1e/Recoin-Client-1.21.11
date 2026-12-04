package ru.recoin.common.util.render;

import com.mojang.blaze3d.opengl.GlStateManager;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.texture.GlTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

public final class LegacyRenderSystem {
    private static final float[] SHADER_COLOR = {1.0F, 1.0F, 1.0F, 1.0F};
    private static Identifier shaderTexture;
    private static boolean additiveBlend;
    private static boolean depthTestEnabled;
    private static boolean depthWriteEnabled = true;
    private static int depthFunc = GL11.GL_LEQUAL;
    private static float lastFov;

    private LegacyRenderSystem() {
    }

    public static void enableBlend() {
        GlStateManager._enableBlend();
    }

    public static void disableBlend() {
        GlStateManager._disableBlend();
    }

    public static void defaultBlendFunc() {
        additiveBlend = false;
        GlStateManager._blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    public static void blendFunc(int src, int dst) {
        additiveBlend = src == GL11.GL_SRC_ALPHA && dst == GL11.GL_ONE;
        GlStateManager._blendFuncSeparate(src, dst, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    public static void blendFunc(Object src, Object dst) {
        blendFunc(toGlBlendFactor(src), toGlBlendFactor(dst));
    }

    public static void blendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        additiveBlend = srcRgb == GL11.GL_SRC_ALPHA && dstRgb == GL11.GL_ONE;
        GlStateManager._blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
    }

    public static void enableDepthTest() {
        depthTestEnabled = true;
        GlStateManager._enableDepthTest();
    }

    public static void disableDepthTest() {
        depthTestEnabled = false;
        GlStateManager._disableDepthTest();
    }

    public static void enableCull() {
        GlStateManager._enableCull();
    }

    public static void disableCull() {
        GlStateManager._disableCull();
    }

    public static void depthMask(boolean mask) {
        depthWriteEnabled = mask;
        GlStateManager._depthMask(mask);
    }

    public static void depthFunc(int function) {
        depthFunc = function;
        GlStateManager._depthFunc(function);
    }

    public static void colorMask(boolean red, boolean green, boolean blue, boolean alpha) {
        GlStateManager._colorMask(red, green, blue, alpha);
    }

    public static void lineWidth(float width) {
    }

    public static void activeTexture(int texture) {
        GlStateManager._activeTexture(texture);
    }

    public static void bindTexture(int texture) {
        GlStateManager._bindTexture(texture);
    }

    public static void bindTexture(Object texture) {
        if (texture instanceof GlTexture glTexture) {
            bindTexture(glTexture.getGlId());
        }
    }

    public static int getTextureId(Object texture) {
        if (texture instanceof GlTexture glTexture) {
            return glTexture.getGlId();
        }
        return 0;
    }

    public static void setShaderTexture(int slot, Identifier texture) {
        shaderTexture = texture;
    }

    public static void setShaderTexture(int slot, int texture) {
        shaderTexture = null;
    }

    public static Identifier getShaderTexture() {
        return shaderTexture;
    }

    public static boolean isAdditiveBlend() {
        return additiveBlend;
    }

    public static boolean isDepthTestEnabled() {
        return depthTestEnabled;
    }

    public static boolean isDepthWriteEnabled() {
        return depthWriteEnabled;
    }

    public static int getDepthFunc() {
        return depthFunc;
    }

    public static void setLastFov(float fov) {
        lastFov = fov;
    }

    public static float getLastFov() {
        return lastFov;
    }

    public static ShaderProgram setShader(Object ignored) {
        return ShaderProgram.INVALID;
    }

    public static void setShaderColor(float red, float green, float blue, float alpha) {
        SHADER_COLOR[0] = red;
        SHADER_COLOR[1] = green;
        SHADER_COLOR[2] = blue;
        SHADER_COLOR[3] = alpha;
    }

    public static float[] getShaderColor() {
        return SHADER_COLOR;
    }

    private static final Matrix4f PROJECTION_MATRIX = new Matrix4f();

    public static Matrix4f getProjectionMatrix() {
        return PROJECTION_MATRIX;
    }

    public static Tessellator renderThreadTesselator() {
        return Tessellator.getInstance();
    }

    public static void assertOnRenderThread() {
    }

    public static boolean isOnRenderThread() {
        return true;
    }

    public static void recordRenderCall(Runnable runnable) {
        runnable.run();
    }

    public static void clearColor(float red, float green, float blue, float alpha) {
    }

    public static void clear(int mask) {
    }

    public static void enableScissor(int x, int y, int width, int height) {
        GlStateManager._enableScissorTest();
        GL11.glScissor(x, y, width, height);
    }

    public static void disableScissor() {
        GlStateManager._disableScissorTest();
    }

    private static int toGlBlendFactor(Object factor) {
        if (factor instanceof Number number) {
            return number.intValue();
        }

        String name = String.valueOf(factor);
        int dot = name.lastIndexOf('.');
        if (dot >= 0) {
            name = name.substring(dot + 1);
        }

        return switch (name) {
            case "ZERO" -> GL11.GL_ZERO;
            case "ONE" -> GL11.GL_ONE;
            case "SRC_COLOR" -> GL11.GL_SRC_COLOR;
            case "ONE_MINUS_SRC_COLOR" -> GL11.GL_ONE_MINUS_SRC_COLOR;
            case "DST_COLOR" -> GL11.GL_DST_COLOR;
            case "ONE_MINUS_DST_COLOR" -> GL11.GL_ONE_MINUS_DST_COLOR;
            case "SRC_ALPHA" -> GL11.GL_SRC_ALPHA;
            case "ONE_MINUS_SRC_ALPHA" -> GL11.GL_ONE_MINUS_SRC_ALPHA;
            case "DST_ALPHA" -> GL11.GL_DST_ALPHA;
            case "ONE_MINUS_DST_ALPHA" -> GL11.GL_ONE_MINUS_DST_ALPHA;
            case "CONSTANT_COLOR" -> GL14.GL_CONSTANT_COLOR;
            case "ONE_MINUS_CONSTANT_COLOR" -> GL14.GL_ONE_MINUS_CONSTANT_COLOR;
            case "CONSTANT_ALPHA" -> GL14.GL_CONSTANT_ALPHA;
            case "ONE_MINUS_CONSTANT_ALPHA" -> GL14.GL_ONE_MINUS_CONSTANT_ALPHA;
            case "SRC_ALPHA_SATURATE" -> GL11.GL_SRC_ALPHA_SATURATE;
            default -> GL11.GL_ONE;
        };
    }
}
