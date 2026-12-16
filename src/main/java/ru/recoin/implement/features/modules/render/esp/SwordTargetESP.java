package ru.recoin.implement.features.modules.render.esp;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.ShaderProgramKeys;
import ru.recoin.implement.features.modules.render.Hud;

public final class SwordTargetESP implements QuickImports {
    private static final int SWORD_COUNT = 7;
    private final Matrix4f[] swordMatrices = new Matrix4f[SWORD_COUNT];
    private final int[] swordColors = new int[SWORD_COUNT];
    private final double[] swordX = new double[SWORD_COUNT];
    private final double[] swordY = new double[SWORD_COUNT];
    private final double[] swordZ = new double[SWORD_COUNT];
    private final float[][] transformedMeshes = new float[SWORD_COUNT][SwordMesh.POSITIONS.length];
    private final org.joml.Vector3f transformed = new org.joml.Vector3f();

    public SwordTargetESP() {
        for (int i = 0; i < SWORD_COUNT; i++) {
            swordMatrices[i] = new Matrix4f();
        }
    }

    public void render(MatrixStack matrices, float tickDelta, LivingEntity target, float appear, float hurt) {
        if (target == null || appear <= 0.001F || mc.gameRenderer == null) return;
        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) return;

        Vec3d cameraPos = camera.getCameraPos();
        Vec3d center = new Vec3d(
                    MathHelper.lerp(tickDelta, target.lastRenderX, target.getX()),
                    MathHelper.lerp(tickDelta, target.lastRenderY, target.getY()),
                    MathHelper.lerp(tickDelta, target.lastRenderZ, target.getZ()));
        double centerX = center.x;
        double centerY = center.y + target.getHeight() / 1.4D - 0.06D;
        double centerZ = center.z;
        double radius = Math.max(target.getBoundingBox().getLengthX(), target.getBoundingBox().getLengthZ()) * 0.5D + 0.2D;
        double time = System.nanoTime() / 1_000_000_000.0D;
        double orbit = time * 2.1D % (Math.PI * 2.0D);
        float pulse = 1.0F + (float) Math.sin(time * 4.0D) * 0.025F;
        float spawnScale = 0.78F + 0.22F * appear;
        int nearestSword = 0;
        double nearestDistance = Double.MAX_VALUE;

        for (int i = 0; i < SWORD_COUNT; i++) {
            double angle = orbit + Math.PI * 2.0D * i / SWORD_COUNT;
            double orbitRadius = radius + Math.sin(time * 3.0D + i * 0.7D) * 0.025D;
            swordX[i] = centerX + Math.cos(angle) * orbitRadius;
            swordY[i] = centerY + Math.sin(time * 5.0D + i * 0.65D) * 0.032D;
            swordZ[i] = centerZ + Math.sin(angle) * orbitRadius;
            double distance = cameraPos.squaredDistanceTo(swordX[i], swordY[i], swordZ[i]);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearestSword = i;
            }
        }

        Hud hud = Hud.getInstance();
        int primary = hud.themeGradientStart();
        int secondary = hud.themeGradientEnd();
        Matrix4f baseMatrix = matrices.peek().getPositionMatrix();
        for (int i = 0; i < SWORD_COUNT; i++) {
            double angle = orbit + Math.PI * 2.0D * i / SWORD_COUNT;
            float yaw = (float) -Math.atan2(Math.cos(angle), -Math.sin(angle));
            float roll = (float) Math.toRadians(Math.sin(time * 4.0D + i) * 2.5D);
            float hit = i == nearestSword ? MathHelper.clamp(hurt, 0.0F, 1.0F) : 0.0F;
            float scale = 0.12F * pulse * spawnScale * (1.0F + hit * 0.472F);
            float colorPhase = (0.5F + 0.5F * (float) Math.sin(time * 4.2D + i * 0.9D)) * 0.48F;
            int color = ColorUtil.overCol(primary, secondary, colorPhase);
            swordColors[i] = ColorUtil.overCol(color, ColorUtil.getColor(255, 0, 60), hit);
            swordMatrices[i].set(baseMatrix)
                    .translate((float) (swordX[i] - cameraPos.x), (float) (swordY[i] - cameraPos.y), (float) (swordZ[i] - cameraPos.z))
                    .rotateY(yaw)
                    .rotateX(-(float) Math.PI * 0.5F)
                    .rotateZ(roll)
                    .scale(scale, -scale, scale);
            transformMesh(swordMatrices[i], transformedMeshes[i]);
        }

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        try {
            BufferBuilder fill = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
            for (int i = 0; i < SWORD_COUNT; i++) {
                emitMesh(fill, transformedMeshes[i], SwordMesh.TRIANGLES, ColorUtil.multAlpha(swordColors[i], appear * 0.5F));
            }
            BufferRenderer.drawWithGlobalProgram(fill.end());

            BufferBuilder outline = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
            for (int i = 0; i < SWORD_COUNT; i++) {
                emitMesh(outline, transformedMeshes[i], SwordMesh.OUTLINE, ColorUtil.multAlpha(ColorUtil.WHITE, appear * 0.8F));
            }
            BufferRenderer.drawWithGlobalProgram(outline.end());
        } finally {
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.defaultBlendFunc();
            LegacyRenderSystem.disableBlend();
        }
    }

    private void transformMesh(Matrix4f matrix, float[] out) {
        float[] positions = SwordMesh.POSITIONS;
        for (int offset = 0; offset < positions.length; offset += 3) {
            matrix.transformPosition(positions[offset], positions[offset + 1], positions[offset + 2], transformed);
            out[offset] = transformed.x();
            out[offset + 1] = transformed.y();
            out[offset + 2] = transformed.z();
        }
    }

    private static void emitMesh(BufferBuilder buffer, float[] positions, int[] indices, int color) {
        for (int vertex : indices) {
            int offset = vertex * 3;
            buffer.vertex(positions[offset], positions[offset + 1], positions[offset + 2]).color(color);
        }
    }
}
