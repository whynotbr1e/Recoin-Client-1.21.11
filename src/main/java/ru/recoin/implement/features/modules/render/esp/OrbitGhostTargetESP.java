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

public final class OrbitGhostTargetESP implements QuickImports {
    private static final Identifier GLOW = Identifier.of("recoin", "textures/target/orbit_glow.png");
    private final Vec3d[][] ghostTrails = new Vec3d[3][46];
    private final Vec3d[][] soulTrails = new Vec3d[4][18];
    private final Matrix4f billboard = new Matrix4f();
    private LivingEntity lastTarget;
    private ClientWorld lastWorld;
    private int lastStyle = -1;
    private boolean lastWorldTrails;
    private Vec3d lastCenter;
    private long lastFrame;
    private double elapsed;
    private double orbitPhase;
    private double swingPhase;

    public void reset() {
        for (Vec3d[] trail : ghostTrails) Arrays.fill(trail, null);
        for (Vec3d[] trail : soulTrails) Arrays.fill(trail, null);
        lastTarget = null;
        lastWorld = null;
        lastCenter = null;
        lastStyle = -1;
        lastFrame = 0L;
        elapsed = orbitPhase = swingPhase = 0.0;
    }

    public void render(MatrixStack matrices, LivingEntity target, float animation, float hurt, float speed,
                       int style, float radiusScale, float sizeScale, float swingSpeed, boolean worldTrails, boolean redGhosts) {
        if (target == null || target == mc.player || mc.world == null || animation <= 0.0F) {
            reset();
            return;
        }
        Vec3d center = MathUtil.interpolate(target);
        if (lastTarget != target || lastWorld != mc.world || lastStyle != style || lastWorldTrails != worldTrails
                || lastCenter != null && lastCenter.squaredDistanceTo(center) > 64.0) {
            reset();
            lastTarget = target;
            lastWorld = mc.world;
            lastStyle = style;
            lastWorldTrails = worldTrails;
        }
        lastCenter = center;
        long now = System.nanoTime();
        double delta = lastFrame == 0L ? 0.0 : MathHelper.clamp((now - lastFrame) / 1.0E9, 0.0, 0.1);
        lastFrame = now;
        elapsed += delta;
        orbitPhase += delta * speed * (style == 0 ? 5.8 : 3.0);
        swingPhase += delta * swingSpeed * 1.5;
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        Matrix4f base = matrices.peek().getPositionMatrix();
        int alpha = Math.round(255.0F * MathHelper.clamp(animation, 0.0F, 1.0F));

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        LegacyRenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        LegacyRenderSystem.setShaderTexture(0, GLOW);
        try {
            BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            if (style == 3) {
                renderArcs(matrices, buffer, base, camera, cameraPos, center, target, alpha, hurt, radiusScale, sizeScale, redGhosts);
            } else {
                boolean souls = style != 0;
                Vec3d[][] trails = souls ? soulTrails : ghostTrails;
                float size = (souls ? 0.3F : 0.25F) * sizeScale;
                double radius = (souls ? 0.6 : 0.4) * radiusScale;
                Vec3d origin = worldTrails ? Vec3d.ZERO : center;
                for (int orbit = 0; orbit < trails.length; orbit++) {
                    double phase = orbit * Math.PI * 2.0 / trails.length;
                    double verticalPhase = style == 2 ? swingPhase : swingPhase + phase;
                    double vertical;
                    if (souls) {
                        double wave = (Math.sin(verticalPhase) + 1.0) * 0.5;
                        vertical = wave * wave * (3.0 - 2.0 * wave) * target.getHeight() * 0.9 + target.getHeight() * 0.05;
                    } else {
                        double wave = Math.sin(orbitPhase * 0.45 + phase) * 0.5 + 0.5;
                        vertical = (wave + Math.sin(orbitPhase * 0.9 + phase) * 0.06) * target.getHeight() * 0.85 + target.getHeight() * 0.08;
                    }
                    Vec3d head = center.add(Math.sin(orbitPhase + phase) * radius, vertical, Math.cos(orbitPhase + phase) * radius);
                    updateTrail(trails[orbit], head.subtract(origin), souls ? 0.03 : 0.018);
                    int color = redGhosts ? 0xFFFF2424 : tint(ColorUtil.fade(orbit * 360 / trails.length), hurt);
                    if (souls) {
                        float pulse = 1.0F + 0.08F * (float) Math.sin(orbitPhase * 1.7 + orbit * 1.3);
                        float opacity = (float) (0.82 + 0.18 * (Math.cos(verticalPhase) + 1.0) * 0.5);
                        for (int segment = 1; segment < trails[orbit].length; segment++) {
                            if (trails[orbit][segment] == null) continue;
                            float progress = (float) segment / (trails[orbit].length - 1);
                            float tailSize = size * (1.0F - progress * 0.85F);
                            int tailAlpha = (int) (alpha * opacity * 0.55F * (1.0F - progress * progress));
                            if (tailAlpha >= 5) sphere(buffer, base, camera, cameraPos, trails[orbit][segment].add(origin),
                                    tailSize * pulse, tailAlpha, color);
                        }
                        Render3DUtil.drawGhostGlow(matrices, billboard(base, camera, cameraPos, head),
                                size * pulse * 1.35F, alpha * opacity / 255.0F, hurt, redGhosts);
                    } else {
                        renderGhostTrail(buffer, base, camera, cameraPos, trails[orbit], origin, size, alpha, color);
                        double offset = orbit * 6.0;
                        float pulse = 1.0F + 0.08F * (float) Math.sin(elapsed * 1.7 + offset);
                        float opacity = (float) (0.82 + 0.18 * (Math.sin(elapsed * 1.5 + offset) + 1.0) * 0.5);
                        Render3DUtil.drawGhostGlow(matrices, billboard(base, camera, cameraPos, head),
                                size * pulse * 1.6F, alpha * opacity / 255.0F, hurt, redGhosts);
                    }
                }
            }
            var trail = buffer.endNullable();
            if (trail != null) BufferRenderer.drawWithGlobalProgram(trail);
        } finally {
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.defaultBlendFunc();
            LegacyRenderSystem.disableBlend();
        }
    }

    private void renderGhostTrail(BufferBuilder buffer, Matrix4f base, Camera camera, Vec3d cameraPos,
                                  Vec3d[] trail, Vec3d origin, float size, int alpha, int color) {
        int last = 0;
        while (last + 1 < trail.length && trail[last + 1] != null) last++;
        if (last == 0) return;
        float pulse = 0.85F + 0.15F * (float) ((Math.sin(elapsed * 1.6) + 1.0) * 0.5);
        int coreColor = ColorUtil.overCol(color, 0xFFFFFFFF, 0.4F);
        for (int i = 0; i <= last; i++) {
            float fade = (float) Math.pow(1.0 - (double) i / last, 0.6);
            float tailSize = size * fade;
            int tailAlpha = (int) (alpha * fade * pulse * 0.6F);
            if (tailSize < 0.003F || tailAlpha < 3) continue;
            Vec3d position = trail[i].add(origin);
            quad(buffer, base, camera, cameraPos, position, tailSize * 1.7F, color, (int) (tailAlpha * 0.4F));
            quad(buffer, base, camera, cameraPos, position, tailSize, coreColor, tailAlpha);
        }
    }

    private void sphere(BufferBuilder buffer, Matrix4f base, Camera camera, Vec3d cameraPos,
                        Vec3d position, float size, int alpha, int color) {
        quad(buffer, base, camera, cameraPos, position, size * 1.95F, color, (int) (alpha * 0.2F));
        quad(buffer, base, camera, cameraPos, position, size * 1.4F, color, (int) (alpha * 0.4F));
        quad(buffer, base, camera, cameraPos, position, size, color, (int) (alpha * 0.75F));
        quad(buffer, base, camera, cameraPos, position, size * 0.55F, ColorUtil.overCol(color, 0xFFFFFFFF, 0.55F), alpha);
    }

    private void renderArcs(MatrixStack matrices, BufferBuilder buffer, Matrix4f base, Camera camera, Vec3d cameraPos, Vec3d center,
                            LivingEntity target, int alpha, float hurt, float radiusScale, float sizeScale, boolean redGhosts) {
        double radius = target.getWidth() * radiusScale;
        for (int orbit = 0; orbit < 4; orbit++) {
            double phase = orbit * Math.PI * 0.5;
            for (int segment = 0; segment <= 14; segment++) {
                double arc = segment * Math.toRadians(60.0) / 14.0;
                double angle = arc + orbitPhase + phase;
                Vec3d position = center.add(radius * Math.cos(angle), target.getHeight() * 0.5 + 0.2
                        + Math.sin(elapsed + orbit * 15.0 + arc + orbit) * 0.7, radius * Math.sin(angle));
                if (segment == 14) {
                    Render3DUtil.drawGhostGlow(matrices, billboard(base, camera, cameraPos, position),
                            0.46F * sizeScale, alpha / 255.0F, hurt, redGhosts);
                    continue;
                }
                float progress = segment / 14.0F;
                float blend = (float) ((Math.sin(segment * 0.24434609527920614 - elapsed * 2.0) + 1.0) * 0.5);
                int color = ColorUtil.overCol(ColorUtil.fade(segment * 12), ColorUtil.fade(segment * 12 + 180), blend);
                quad(buffer, base, camera, cameraPos, position, 0.32F * sizeScale * (0.5F + progress),
                        redGhosts ? 0xFFFF2424 : tint(color, hurt), Math.round(alpha * (0.12F + 0.3F * progress)));
            }
        }
    }

    private static void updateTrail(Vec3d[] trail, Vec3d position, double spacing) {
        if (trail[0] == null) {
            trail[0] = position;
            return;
        }
        double distance = trail[0].distanceTo(position);
        if (distance < spacing) return;
        int steps = MathHelper.clamp((int) (distance / spacing), 1, trail.length);
        Vec3d previous = trail[0];
        for (int step = 1; step <= steps; step++) {
            System.arraycopy(trail, 0, trail, 1, trail.length - 1);
            trail[0] = previous.lerp(position, (double) step / steps);
        }
    }

    private static int tint(int color, float hurt) {
        int channel = (int) (200.0F * (1.0F - hurt * 0.6F));
        return ColorUtil.overCol(color, 0xFFFF0000 | channel << 8 | channel, hurt * 0.5F);
    }

    private Matrix4f billboard(Matrix4f base, Camera camera, Vec3d cameraPos, Vec3d position) {
        return billboard.set(base)
                .translate((float) (position.x - cameraPos.x), (float) (position.y - cameraPos.y), (float) (position.z - cameraPos.z))
                .rotate(camera.getRotation());
    }

    private void quad(BufferBuilder buffer, Matrix4f base, Camera camera, Vec3d cameraPos, Vec3d position,
                      float size, int color, int alpha) {
        Matrix4f matrix = billboard(base, camera, cameraPos, position);
        float half = size * 0.5F;
        int argb = ColorUtil.replAlpha(color, MathHelper.clamp(alpha, 0, 255));
        buffer.vertex(matrix, -half, -half, 0.0F).texture(0.0F, 1.0F).color(argb);
        buffer.vertex(matrix, -half, half, 0.0F).texture(0.0F, 0.0F).color(argb);
        buffer.vertex(matrix, half, half, 0.0F).texture(1.0F, 0.0F).color(argb);
        buffer.vertex(matrix, half, -half, 0.0F).texture(1.0F, 1.0F).color(argb);
    }
}
