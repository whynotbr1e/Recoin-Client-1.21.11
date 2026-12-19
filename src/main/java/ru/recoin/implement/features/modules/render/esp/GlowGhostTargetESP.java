package ru.recoin.implement.features.modules.render.esp;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.GlStateManager;
import ru.recoin.compat.render.ShaderProgramKeys;

import java.util.Arrays;

public final class GlowGhostTargetESP implements QuickImports {
    private static final Identifier GLOW = Identifier.of("recoin", "textures/target/ghost_glow.png");
    private static final int LENGTH = 20;
    private static final float SIZE = 0.4F;
    private static final double RADIUS = 0.67D;
    private final Vec3d[] trailPositions = new Vec3d[LENGTH * 3];
    private final double[] sines = new double[LENGTH], cosines = new double[LENGTH];
    private final Matrix4f billboard = new Matrix4f();
    private LivingEntity lastTarget;
    private ClientWorld lastWorld;
    private long startedAt;

    public void reset() {
        if (lastTarget == null && lastWorld == null) return;
        Arrays.fill(trailPositions, null);
        lastTarget = null;
        lastWorld = null;
        startedAt = 0L;
    }

    public void render(MatrixStack matrices, LivingEntity target, float anim, float hurt, float speed, boolean redGhosts) {
        if (target == null || target == mc.player || mc.world == null || anim <= 0.0F) {
            reset();
            return;
        }
        Vec3d center = MathUtil.interpolate(target);
        if (target != lastTarget || mc.world != lastWorld) {
            reset();
            lastTarget = target;
            lastWorld = mc.world;
            startedAt = System.currentTimeMillis();
            Arrays.fill(trailPositions, center);
        }
        if (trailPositions[0].distanceTo(center) > 8.0D) Arrays.fill(trailPositions, center);
        trailPositions[0] = trailPositions[0].lerp(center, 0.7D);
        for (int i = 1; i < trailPositions.length; i++) {
            trailPositions[i] = trailPositions[i].lerp(trailPositions[i - 1], 0.7D);
        }

        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        float scale = MathHelper.clamp(anim, 0.0F, 1.0F);
        int maxAlpha = Math.round(255.0F * scale);
        long elapsed = System.currentTimeMillis() - startedAt;
        int channel = (int) (200.0F * (1.0F - hurt * 0.6F));
        int redTint = 0xFFC70000 | channel << 8 | channel;
        Matrix4f base = matrices.peek().getPositionMatrix();

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        LegacyRenderSystem.setShaderTexture(0, GLOW);
        try {
            BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            for (int segment = 0; segment < LENGTH; segment++) {
                double angle = 0.15D * (elapsed * speed - segment * 19.0D) / 45.0D;
                sines[segment] = Math.sin(angle) * RADIUS;
                cosines[segment] = Math.cos(angle) * RADIUS;
            }
            for (int orbit = 0; orbit < 3; orbit++) {
                int colorOffset = orbit == 0 ? 0 : orbit == 1 ? 120 : 200;
                for (int segment = 0; segment < LENGTH; segment++) {
                    int alpha = MathHelper.clamp(maxAlpha - segment * 15, 0, maxAlpha);
                    double sine = sines[segment], cosine = cosines[segment];
                    double x = orbit == 0 ? sine : -sine;
                    double y = orbit == 0 ? cosine : orbit == 1 ? sine : -sine;
                    double z = orbit == 2 ? cosine : -cosine;
                    Vec3d position = trailPositions[orbit * LENGTH + segment];
                    Matrix4f matrix = billboard.set(base)
                            .translate((float) (position.x + 0.2D - cameraPos.x),
                                    (float) (position.y + 1.25D - cameraPos.y), (float) (position.z - cameraPos.z))
                            .translate(((float) x - SIZE / 2.0F) * scale, ((float) y - SIZE / 2.0F) * scale, (float) z * scale)
                            .rotate(camera.getRotation());
                    if (segment == 0) {
                        Render3DUtil.drawGhostGlow(matrices, matrix, SIZE * scale, scale, hurt, redGhosts);
                        continue;
                    }
                    int color = redGhosts ? 0xFFFF2424
                            : ColorUtil.overCol(ColorUtil.fade(segment * 10 + colorOffset), redTint, hurt * 0.5F);
                    quad(buffer, matrix.scale(scale), ColorUtil.replAlpha(color, Math.round(alpha * 0.54F)));
                }
            }
            BufferRenderer.drawWithGlobalProgram(buffer.end());
        } finally {
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.defaultBlendFunc();
            LegacyRenderSystem.disableBlend();
        }
    }

    private static void quad(BufferBuilder buffer, Matrix4f matrix, int color) {
        float half = SIZE * 0.5F;
        buffer.vertex(matrix, half, -half, 0.0F).texture(0.0F, 0.0F).color(color);
        buffer.vertex(matrix, -half, -half, 0.0F).texture(0.0F, 1.0F).color(color);
        buffer.vertex(matrix, -half, half, 0.0F).texture(1.0F, 1.0F).color(color);
        buffer.vertex(matrix, half, half, 0.0F).texture(1.0F, 0.0F).color(color);
    }
}
