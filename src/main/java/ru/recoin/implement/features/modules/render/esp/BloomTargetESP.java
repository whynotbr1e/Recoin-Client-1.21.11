package ru.recoin.implement.features.modules.render.esp;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.GlStateManager;
import ru.recoin.compat.render.ShaderProgramKeys;

import java.util.Random;

public final class BloomTargetESP implements QuickImports {
    public static final int MAX_PARTICLES = 64;
    private static final float PARTICLE_SIZE = 0.20F;
    private static final float PARTICLE_SPEED = 1.0F;
    private static final Identifier BLOOM_TEXTURE = Identifier.of("minecraft", "textures/bloom.png");
    private static final BloomSeed[] SEEDS = createSeeds();
    private final Matrix4f particleMatrix = new Matrix4f();
    private final Quaternionf spinRotation = new Quaternionf();

    public void render(MatrixStack matrices, float tickDelta, LivingEntity target, float appear, float hurt, int count) {
        if (target == null || appear <= 0.001F || mc.gameRenderer == null) return;
        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) return;

        Vec3d cameraPos = camera.getCameraPos();
        Vec3d center = new Vec3d(
                MathHelper.lerp(tickDelta, target.lastRenderX, target.getX()),
                MathHelper.lerp(tickDelta, target.lastRenderY, target.getY()),
                MathHelper.lerp(tickDelta, target.lastRenderZ, target.getZ())
        );
        double time = System.currentTimeMillis() / 1000.0D * PARTICLE_SPEED;
        int particleCount = MathHelper.clamp(count, 1, MAX_PARTICLES);
        float entityHeight = target.getHeight();
        float entityWidth = target.getWidth();
        int theme = ColorUtil.overCol(ColorUtil.getClientColor(), ColorUtil.getColor(255, 85, 105), hurt);

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        LegacyRenderSystem.setShaderTexture(0, BLOOM_TEXTURE);

        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        float yaw = camera.getYaw();
        float pitch = camera.getPitch();
        Quaternionf yawRotation = RotationAxis.POSITIVE_Y.rotationDegrees(-yaw);
        Quaternionf pitchRotation = RotationAxis.POSITIVE_X.rotationDegrees(pitch);
        Matrix4f baseMatrix = matrices.peek().getPositionMatrix();

        for (int i = 0; i < particleCount; i++) {
            BloomSeed seed = SEEDS[i];
            float rawHeight = (float) ((seed.height + time * seed.verticalSpeed * 0.22D) % 1.15D);
            if (rawHeight < 0.0F) rawHeight += 1.15F;
            float heightFade = rawHeight < 0.12F ? rawHeight / 0.12F
                    : rawHeight > 0.92F ? Math.max(0.0F, (1.15F - rawHeight) / 0.23F) : 1.0F;
            double angle = seed.angle + time * seed.orbitSpeed
                    + Math.sin(time * seed.radialFrequency + seed.pulsePhase) * 0.35D;
            double radius = entityWidth * 0.65D * seed.radius
                    + Math.sin(time * seed.radialFrequency * 1.4D + seed.pulsePhase) * seed.radialAmplitude;
            double worldX = center.x + Math.cos(angle) * radius;
            double worldY = center.y + rawHeight * entityHeight;
            double worldZ = center.z + Math.sin(angle) * radius;
            float pulse = 0.78F + 0.32F * (float) Math.sin(time * seed.pulseSpeed + seed.pulsePhase);
            float particleSize = PARTICLE_SIZE * seed.sizeFactor * pulse * appear;
            float alpha = appear * heightFade * (0.6F + 0.4F * (float) Math.cos(time * seed.pulseSpeed + seed.pulsePhase));
            if (particleSize <= 0.01F || alpha <= 0.01F) continue;

            int color = ColorUtil.multAlpha(theme, alpha);
            int red = ColorUtil.red(color);
            int green = ColorUtil.green(color);
            int blue = ColorUtil.blue(color);
            int outerAlpha = Math.round(ColorUtil.alpha(color) * 0.55F);
            int coreAlpha = Math.round(ColorUtil.alpha(color) * 0.9F);
            float rotation = seed.spin + (float) (time * seed.spinSpeed);

            particleMatrix.set(baseMatrix)
                    .translate((float) (worldX - cameraPos.x), (float) (worldY - cameraPos.y), (float) (worldZ - cameraPos.z))
                    .rotate(yawRotation)
                    .rotate(pitchRotation)
                    .rotate(spinRotation.rotationZ(rotation * 0.017453292F));
            emitQuad(buffer, particleMatrix, particleSize * 1.55F, red, green, blue, outerAlpha);
            emitQuad(buffer, particleMatrix, particleSize, red, green, blue, coreAlpha);
        }

        try {
            BuiltBuffer builtBuffer = buffer.endNullable();
            if (builtBuffer != null) {
                BufferRenderer.drawWithGlobalProgram(builtBuffer);
            }
        } finally {
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.defaultBlendFunc();
            LegacyRenderSystem.disableBlend();
        }
    }

    private static void emitQuad(BufferBuilder buffer, Matrix4f matrix, float size,
                                 int red, int green, int blue, int alpha) {
        float half = size * 0.5F;
        buffer.vertex(matrix, -half, -half, 0.0F).texture(0.0F, 1.0F).color(red, green, blue, alpha);
        buffer.vertex(matrix, half, -half, 0.0F).texture(1.0F, 1.0F).color(red, green, blue, alpha);
        buffer.vertex(matrix, half, half, 0.0F).texture(1.0F, 0.0F).color(red, green, blue, alpha);
        buffer.vertex(matrix, -half, half, 0.0F).texture(0.0F, 0.0F).color(red, green, blue, alpha);
    }

    private static BloomSeed[] createSeeds() {
        BloomSeed[] seeds = new BloomSeed[MAX_PARTICLES];
        for (int i = 0; i < seeds.length; i++) {
            Random random = new Random((long) i * 2654435761L + 987654321L);
            seeds[i] = new BloomSeed(
                    i / (float) MAX_PARTICLES + (random.nextFloat() - 0.5F) * 0.06F,
                    0.45F + random.nextFloat() * 0.55F,
                    random.nextFloat() * (float) (Math.PI * 2.0D),
                    (i % 2 == 0 ? 1.0F : -1.0F) * (0.8F + random.nextFloat() * 1.2F),
                    0.25F + random.nextFloat() * 0.45F,
                    2.0F + random.nextFloat() * 3.5F,
                    random.nextFloat() * (float) (Math.PI * 2.0D),
                    (random.nextFloat() - 0.5F) * 90.0F,
                    random.nextFloat() * 360.0F,
                    0.75F + random.nextFloat() * 0.5F,
                    1.2F + random.nextFloat() * 2.0F,
                    0.04F + random.nextFloat() * 0.09F
            );
        }
        return seeds;
    }

    private record BloomSeed(float height, float radius, float angle, float orbitSpeed,
                             float verticalSpeed, float pulseSpeed, float pulsePhase,
                             float spinSpeed, float spin, float sizeFactor,
                             float radialFrequency, float radialAmplitude) {
    }
}
