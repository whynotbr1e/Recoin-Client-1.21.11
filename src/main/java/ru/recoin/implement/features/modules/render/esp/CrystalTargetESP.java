package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.client.render.BuiltBuffer;
import ru.recoin.common.util.render.pipeline.HitBubblePipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.GlStateManager;
import ru.recoin.compat.render.ShaderProgramKeys;

public final class CrystalTargetESP implements QuickImports {
    private static final net.minecraft.util.Identifier NEON_GLOW = net.minecraft.util.Identifier.of("recoin", "textures/neon_glow.png");
    private final HitBubblePipeline hazePipeline = new HitBubblePipeline(true);
    private static final Vector3f[] CRYSTAL_VERTICES = {
            new Vector3f(0.0F, 1.5F, 0.0F), new Vector3f(0.0F, -1.5F, 0.0F),
            new Vector3f(1.0F, 0.0F, 0.0F), new Vector3f(-1.0F, 0.0F, 0.0F),
            new Vector3f(0.0F, 0.0F, 1.0F), new Vector3f(0.0F, 0.0F, -1.0F)
    };

    private static final int[][] CRYSTAL_FACES = {
            {0, 4, 2}, {0, 3, 4}, {0, 5, 3}, {0, 2, 5},
            {1, 2, 4}, {1, 4, 3}, {1, 3, 5}, {1, 5, 2}
    };

    private static final float[] CRYSTAL_BRIGHTNESS = {
            1.0F, 0.8F, 0.6F, 0.9F, 0.7F, 0.5F, 0.4F, 0.6F
    };

    private static final int COUNT = 18;
    private final double[] offsets = new double[COUNT * 3];
    private final double[] hazeOffsets = new double[COUNT * 3];
    private final Vector3f up = new Vector3f(0, 1, 0);
    private final Vector3f direction = new Vector3f();
    private final Quaternionf rotation = new Quaternionf();

    public void render(MatrixStack matrices, LivingEntity target, float anim) {
        render(matrices, target, anim, 0.0F);
    }

    public void render(MatrixStack matrices, LivingEntity target, float anim, float red) {
        if (target == null || anim <= 0.001F || mc.gameRenderer == null || mc.player == null) return;

        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        Vec3d targetPos = MathUtil.interpolate(target);
        Vec3d targetCenter = target.getEntityPos().add(0.0D, target.getHeight() / 2.0D, 0.0D);

        float moving = (System.currentTimeMillis() % 360_000L) / 2.5F + anim;
        float radius = target.getWidth() * 1.5F;
        float scale = 1.25F - 0.5F * anim;
        int baseColor = ColorUtil.multRed(ColorUtil.getClientColor(), 1.0F + red * 10.0F);
        int color = ColorUtil.multAlpha(baseColor, anim);

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        BufferBuilder crystals = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        for (int j = 0; j < offsets.length; j += 3) {
            int i = j / 3 * 20;
            double angle = Math.toRadians(i + moving * 0.3F);
            double sin = Math.sin(angle), cos = Math.cos(angle);
            double y = 0.1F + target.getHeight() * Math.abs(Math.sin(i));
            // Haze uses double offsets, while the mesh and both glow layers use float offsets.
            double xPos = targetPos.x + (float) sin * radius * scale;
            double yPos = targetPos.y + (float) y;
            double zPos = targetPos.z + (float) cos * radius * scale;
            offsets[j] = xPos - cameraPos.x;
            offsets[j + 1] = yPos - cameraPos.y;
            offsets[j + 2] = zPos - cameraPos.z;
            hazeOffsets[j] = targetPos.x + sin * radius * scale - cameraPos.x;
            hazeOffsets[j + 1] = targetPos.y + y - cameraPos.y;
            hazeOffsets[j + 2] = targetPos.z + cos * radius * scale - cameraPos.z;
            matrices.push();
            matrices.translate(offsets[j], offsets[j + 1], offsets[j + 2]);
            direction.set((float) (targetCenter.x - xPos), (float) (targetCenter.y - yPos),
                    (float) (targetCenter.z - zPos)).normalize();
            matrices.multiply(rotation.rotationTo(up, direction));
            renderCrystalMesh(matrices, crystals, 0.0F, 0.0F, 0.0F, 0.1F, color);
            matrices.pop();
        }
        BufferRenderer.drawWithGlobalProgram(crystals.end());

        LegacyRenderSystem.setShaderTexture(0, NEON_GLOW);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        BufferBuilder glows = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        for (int layer = 0; layer < 2; layer++) {
            float glowSize = (layer == 0 ? 0.70F : 1.40F) * anim;
            int bloomColor = ColorUtil.multAlpha(baseColor, anim * (layer == 0 ? 0.60F : 0.28F));
            for (int j = 0; j < offsets.length; j += 3) {
                matrices.push();
                matrices.translate(offsets[j], offsets[j + 1], offsets[j + 2]);
                matrices.multiply(camera.getRotation());
                Matrix4f matrix = matrices.peek().getPositionMatrix();
                float half = glowSize / 2.0F;
                glows.vertex(matrix, -half, half, 0.0F).texture(0.0F, 1.0F).color(bloomColor);
                glows.vertex(matrix, half, half, 0.0F).texture(1.0F, 1.0F).color(bloomColor);
                glows.vertex(matrix, half, -half, 0.0F).texture(1.0F, 0.0F).color(bloomColor);
                glows.vertex(matrix, -half, -half, 0.0F).texture(0.0F, 0.0F).color(bloomColor);
                matrices.pop();
            }
        }
        BufferRenderer.drawWithGlobalProgram(glows.end());

        BufferBuilder haze = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        int hazeColor = ColorUtil.multAlpha(0xFFFFFFFF, anim);
        for (int j = 0; j < hazeOffsets.length; j += 3) {
            matrices.push();
            matrices.translate(hazeOffsets[j], hazeOffsets[j + 1], hazeOffsets[j + 2]);
            matrices.multiply(camera.getRotation());
            Matrix4f matrix = matrices.peek().getPositionMatrix();
            float half = 0.45F * anim;
            haze.vertex(matrix, -half, -half, 0.0F).texture(-1.0F, -1.0F).color(hazeColor);
            haze.vertex(matrix, half, -half, 0.0F).texture(1.0F, -1.0F).color(hazeColor);
            haze.vertex(matrix, half, half, 0.0F).texture(1.0F, 1.0F).color(hazeColor);
            haze.vertex(matrix, -half, half, 0.0F).texture(-1.0F, 1.0F).color(hazeColor);
            matrices.pop();
        }
        BuiltBuffer hazeBuffer = haze.endNullable();
        if (hazeBuffer != null) hazePipeline.draw(hazeBuffer, 0.8F);

        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.enableCull();
    }

    private void renderCrystalMesh(MatrixStack matrices, BufferBuilder buffer, float x, float y, float z, float size, int color) {
        matrices.push();
        matrices.translate(x, y, z);
        matrices.scale(size, size, size);
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        for (int i = 0; i < CRYSTAL_FACES.length; i++) {
            int[] face = CRYSTAL_FACES[i];
            int shaded = applyBrightness(color, CRYSTAL_BRIGHTNESS[i]);
            Vector3f v1 = CRYSTAL_VERTICES[face[0]];
            Vector3f v2 = CRYSTAL_VERTICES[face[1]];
            Vector3f v3 = CRYSTAL_VERTICES[face[2]];
            buffer.vertex(matrix, v1.x, v1.y, v1.z).color(shaded);
            buffer.vertex(matrix, v2.x, v2.y, v2.z).color(shaded);
            buffer.vertex(matrix, v3.x, v3.y, v3.z).color(shaded);
        }

        matrices.pop();
    }

    private int applyBrightness(int color, float brightness) {
        int alpha = ColorUtil.alpha(color);
        int red = Math.min(255, Math.max(0, (int) (ColorUtil.red(color) * brightness)));
        int green = Math.min(255, Math.max(0, (int) (ColorUtil.green(color) * brightness)));
        int blue = Math.min(255, Math.max(0, (int) (ColorUtil.blue(color) * brightness)));
        return ColorUtil.getColor(red, green, blue, alpha);
    }
}
