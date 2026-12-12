package ru.recoin.common.util.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.GlStateManager;
import ru.recoin.compat.render.ShaderProgramKeys;

public final class Fx3D {
    public static final Identifier GLOW = Identifier.of("recoin", "textures/bloom.png");
    private static final Matrix4f WORK = new Matrix4f();
    private static final Quaternionf CAMERA_ROTATION = new Quaternionf();
    private static final float[][] CORNER_UV = {{0.0F, 0.0F}, {1.0F, 0.0F}, {1.0F, 1.0F}, {0.0F, 1.0F}};

    private static BufferBuilder buffer;
    private static Matrix4f base;
    private static double camX, camY, camZ;
    private static boolean active;
    private static boolean billboardCached;
    private static long billboardX, billboardY, billboardZ;

    private Fx3D() {
    }

    public static boolean begin(MatrixStack matrices, Identifier texture, boolean additive, boolean depthTest) {
        MinecraftClient client = MinecraftClient.getInstance();
        Camera camera = client.gameRenderer == null ? null : client.gameRenderer.getCamera();
        if (camera == null || matrices == null) return false;
        billboardCached = false;
        Vec3d cam = camera.getCameraPos();
        camX = cam.x;
        camY = cam.y;
        camZ = cam.z;
        CAMERA_ROTATION.set(camera.getRotation());
        base = matrices.peek().getPositionMatrix();
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.disableCull();
        if (depthTest) LegacyRenderSystem.enableDepthTest();
        else LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA,
                additive ? GlStateManager.DstFactor.ONE : GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        LegacyRenderSystem.setShaderTexture(0, texture);
        buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        active = true;
        return true;
    }

    public static void cull(boolean enabled) {
        if (enabled) LegacyRenderSystem.enableCull();
        else LegacyRenderSystem.disableCull();
    }

    public static void end() {
        end(null);
    }

    public static void end(RenderLayer layer) {
        if (!active) return;
        active = false;
        try {
            BuiltBuffer built = buffer.endNullable();
            if (built != null) {
                if (layer == null) BufferRenderer.drawWithGlobalProgram(built);
                else layer.draw(built);
            }
        } finally {
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.defaultBlendFunc();
            LegacyRenderSystem.disableBlend();
            buffer = null;
        }
    }

    public static Matrix4f at(double x, double y, double z) {
        billboardCached = false;
        return WORK.set(base).translate((float) (x - camX), (float) (y - camY), (float) (z - camZ));
    }

    public static void billboard(double x, double y, double z, float width, float height, float roll, int color, float alpha) {
        if (!active || alpha <= 0.004F) return;
        long bitsX = Double.doubleToRawLongBits(x);
        long bitsY = Double.doubleToRawLongBits(y);
        long bitsZ = Double.doubleToRawLongBits(z);
        Matrix4f matrix;
        if (roll == 0.0F && billboardCached && bitsX == billboardX && bitsY == billboardY && bitsZ == billboardZ) {
            matrix = WORK;
        } else {
            matrix = at(x, y, z).rotate(CAMERA_ROTATION);
            if (roll != 0.0F) {
                matrix.rotateZ(roll);
            } else {
                billboardCached = true;
                billboardX = bitsX;
                billboardY = bitsY;
                billboardZ = bitsZ;
            }
        }
        quad(matrix, width, height, 0.0F, 0.0F, 1.0F, 1.0F, color, alpha);
    }

    public static void billboard(double x, double y, double z, float size, int color, float alpha) {
        billboard(x, y, z, size, size, 0.0F, color, alpha);
    }

    public static void quad(Matrix4f matrix, float width, float height, float u0, float v0, float u1, float v1, int color, float alpha) {
        if (!active || alpha <= 0.004F) return;
        int r = color >> 16 & 255;
        int g = color >> 8 & 255;
        int b = color & 255;
        int a = Math.round(255 * MathHelper.clamp(alpha, 0.0F, 1.0F));
        float hw = width * 0.5F;
        float hh = height * 0.5F;
        buffer.vertex(matrix, -hw, -hh, 0.0F).texture(u0, v1).color(r, g, b, a);
        buffer.vertex(matrix, hw, -hh, 0.0F).texture(u1, v1).color(r, g, b, a);
        buffer.vertex(matrix, hw, hh, 0.0F).texture(u1, v0).color(r, g, b, a);
        buffer.vertex(matrix, -hw, hh, 0.0F).texture(u0, v0).color(r, g, b, a);
    }

    public static void quadBack(Matrix4f matrix, float width, float height, float u0, float v0, float u1, float v1, int color, float alpha) {
        if (!active || alpha <= 0.004F) return;
        int r = color >> 16 & 255;
        int g = color >> 8 & 255;
        int b = color & 255;
        int a = Math.round(255 * MathHelper.clamp(alpha, 0.0F, 1.0F));
        float hw = width * 0.5F;
        float hh = height * 0.5F;
        buffer.vertex(matrix, hw, -hh, 0.0F).texture(u0, v1).color(r, g, b, a);
        buffer.vertex(matrix, -hw, -hh, 0.0F).texture(u1, v1).color(r, g, b, a);
        buffer.vertex(matrix, -hw, hh, 0.0F).texture(u1, v0).color(r, g, b, a);
        buffer.vertex(matrix, hw, hh, 0.0F).texture(u0, v0).color(r, g, b, a);
    }

    public static void quadXZ(Matrix4f matrix, float x0, float x1, float z0, float z1, float u0, float u1, int color, float alpha) {
        if (!active || alpha <= 0.004F) return;
        int r = color >> 16 & 255;
        int g = color >> 8 & 255;
        int b = color & 255;
        int a = Math.round(255 * MathHelper.clamp(alpha, 0.0F, 1.0F));
        buffer.vertex(matrix, x0, 0.0F, z0).texture(u0, 0.0F).color(r, g, b, a);
        buffer.vertex(matrix, x1, 0.0F, z0).texture(u1, 0.0F).color(r, g, b, a);
        buffer.vertex(matrix, x1, 0.0F, z1).texture(u1, 1.0F).color(r, g, b, a);
        buffer.vertex(matrix, x0, 0.0F, z1).texture(u0, 1.0F).color(r, g, b, a);
    }

    public static void corners(double[] p, int color, float alpha) {
        if (!active || alpha <= 0.004F) return;
        int r = color >> 16 & 255;
        int g = color >> 8 & 255;
        int b = color & 255;
        int a = Math.round(255 * MathHelper.clamp(alpha, 0.0F, 1.0F));
        float[][] uv = CORNER_UV;
        for (int i = 0; i < 4; i++) {
            buffer.vertex(base, (float) (p[i * 3] - camX), (float) (p[i * 3 + 1] - camY), (float) (p[i * 3 + 2] - camZ))
                    .texture(uv[i][0], uv[i][1]).color(r, g, b, a);
        }
    }

    public static void depthWrite(boolean enabled) {
        LegacyRenderSystem.depthMask(enabled);
    }

    public static void vertex(double x, double y, double z, float u, float v, int color, float alpha) {
        if (!active) return;
        int a = Math.round(255 * MathHelper.clamp(alpha, 0.0F, 1.0F));
        buffer.vertex(base, (float) (x - camX), (float) (y - camY), (float) (z - camZ))
                .texture(u, v).color(color >> 16 & 255, color >> 8 & 255, color & 255, a);
    }

    public static Vec3d camera() {
        return new Vec3d(camX, camY, camZ);
    }

    public static int mix(int a, int b, float t) {
        t = MathHelper.clamp(t, 0.0F, 1.0F);
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }
}
