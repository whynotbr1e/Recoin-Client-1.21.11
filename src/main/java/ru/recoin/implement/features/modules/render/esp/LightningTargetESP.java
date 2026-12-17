package ru.recoin.implement.features.modules.render.esp;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;

import java.util.Arrays;

public class LightningTargetESP implements QuickImports {
    private static final RenderLayer VISIBLE_LINES = createLayer("target_lightning", DepthTestFunction.LEQUAL_DEPTH_TEST);
    private static final RenderLayer OCCLUDED_LINES = createLayer("target_lightning_xray", DepthTestFunction.GREATER_DEPTH_TEST);
    private float lightningTime = 0.0F;
    private long lastLightningNano = 0L;
    private float occlusion;
    private float occlusionFrom;
    private float occlusionTo;
    private float occlusionElapsed;
    private static final int RAW_STRIDE = 8;
    private static final int PREPARED_STRIDE = 12;
    private float[] rawSegments = new float[64 * RAW_STRIDE];
    private int rawCount;
    private float[] preparedSegments = new float[64 * PREPARED_STRIDE];
    private int preparedCount;
    private final Vector3f transformed = new Vector3f();

    private static RenderLayer createLayer(String name, DepthTestFunction depthTest) {
        RenderPipeline pipeline = RenderPipeline.builder(RenderPipelines.RENDERTYPE_LINES_SNIPPET)
                .withLocation(Identifier.of("recoin", "pipeline/" + name))
                .withBlend(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE))
                .withDepthTestFunction(depthTest)
                .withDepthWrite(false)
                .withCull(false)
                .build();
        return RenderLayer.of(name, RenderSetup.builder(pipeline).translucent().expectedBufferSize(65536).build());
    }

    public void reset() {
        lightningTime = 0.0F;
        lastLightningNano = 0L;
        occlusion = 0.0F;
        occlusionFrom = 0.0F;
        occlusionTo = 0.0F;
        occlusionElapsed = 0.0F;
    }

    public void render(MatrixStack matrices, float tickDelta, LivingEntity target, float animProgress, float width) {
        render(matrices, tickDelta, target, animProgress, width, true);
    }

    public void render(MatrixStack matrices, float tickDelta, LivingEntity target, float animProgress, float width, boolean hitEffect) {
        if (target == null || animProgress <= 0.01F || mc.gameRenderer == null || mc.world == null || mc.player == null) return;
        long nowNano = System.nanoTime();
        float delta = lastLightningNano == 0L ? 0.01666F : Math.min((float) (nowNano - lastLightningNano) / 1.0E9F, 0.05F);
        lastLightningNano = nowNano;
        lightningTime += delta;

        Camera camera = mc.gameRenderer.getCamera();
        Vec3d camPos = camera.getCameraPos();
        boolean hidden = target.isTouchingWater() || mc.world.raycast(new RaycastContext(
                camPos, target.getEyePos(), RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, mc.player)).getType() != HitResult.Type.MISS;
        updateOcclusion(hidden, delta);

        Vec3d relativeCenter = new Vec3d(
                    MathHelper.lerp(tickDelta, target.lastRenderX, target.getX()),
                    MathHelper.lerp(tickDelta, target.lastRenderY, target.getY()),
                    MathHelper.lerp(tickDelta, target.lastRenderZ, target.getZ())).subtract(camPos);
        float relX = (float) relativeCenter.x;
        float relY = (float) relativeCenter.y;
        float relZ = (float) relativeCenter.z;

        float height = target.getHeight();
        float radius = target.getWidth() * 0.75F + 0.16F;

        float hurt = hitEffect ? Math.max(0.0F, target.hurtTime - tickDelta) : 0.0F;
        float hurtFactor = (float) Math.sin(hurt * (Math.PI / 10)) * 0.5F;
        int baseColor = ColorUtil.getClientColor();
        int col = blendColors(baseColor, rgba(255, 0, 0, (baseColor >> 24) & 0xFF), hurtFactor);

        MatrixStack.Entry entry = matrices.peek();
        collectSegments(relX, relY, height, relZ, radius, animProgress);
        if (rawCount == 0) return;
        prepareSegments(entry);

        drawPass(VISIBLE_LINES, col, width, 1.0F);
        if (occlusion > 0.01F) {
            drawPass(OCCLUDED_LINES, col, width, occlusion * 0.6F);
        }
    }

    private void prepareSegments(MatrixStack.Entry entry) {
        if (preparedSegments.length < rawCount * PREPARED_STRIDE) {
            preparedSegments = new float[rawCount * PREPARED_STRIDE];
        }
        Matrix4f posMat = entry.getPositionMatrix();
        float[] raw = rawSegments;
        float[] out = preparedSegments;
        int count = 0;
        for (int i = 0; i < rawCount; i++) {
            int r = i * RAW_STRIDE;
            float x1 = raw[r], y1 = raw[r + 1], z1 = raw[r + 2];
            float x2 = raw[r + 3], y2 = raw[r + 4], z2 = raw[r + 5];
            float dx = x2 - x1;
            float dy = y2 - y1;
            float dz = z2 - z1;
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (length < 1.0E-5F) continue;
            int o = count * PREPARED_STRIDE;
            posMat.transformPosition(x1, y1, z1, transformed);
            out[o] = transformed.x();
            out[o + 1] = transformed.y();
            out[o + 2] = transformed.z();
            posMat.transformPosition(x2, y2, z2, transformed);
            out[o + 3] = transformed.x();
            out[o + 4] = transformed.y();
            out[o + 5] = transformed.z();
            entry.transformNormal(dx / length, dy / length, dz / length, transformed);
            out[o + 6] = transformed.x();
            out[o + 7] = transformed.y();
            out[o + 8] = transformed.z();
            float a1 = raw[r + 6];
            float a2 = raw[r + 7];
            out[o + 9] = a1;
            out[o + 10] = a2;
            out[o + 11] = 0.35F + 0.65F * Math.max(a1, a2);
            count++;
        }
        preparedCount = count;
    }

    private void updateOcclusion(boolean hidden, float delta) {
        float goal = hidden ? 1.0F : 0.0F;
        if (goal != occlusionTo) {
            occlusionFrom = occlusion;
            occlusionTo = goal;
            occlusionElapsed = 0.0F;
        }
        occlusionElapsed = Math.min(occlusionElapsed + delta, 0.35F);
        float t = occlusionElapsed / 0.35F;
        float eased = t < 0.5F ? 4.0F * t * t * t : 1.0F - (float) Math.pow(-2.0F * t + 2.0F, 3.0) / 2.0F;
        occlusion = MathHelper.lerp(eased, occlusionFrom, occlusionTo);
    }

    private void addSegment(float x1, float y1, float z1, float x2, float y2, float z2, float a1, float a2) {
        int offset = rawCount * RAW_STRIDE;
        if (offset + RAW_STRIDE > rawSegments.length) {
            rawSegments = Arrays.copyOf(rawSegments, rawSegments.length * 2);
        }
        float[] raw = rawSegments;
        raw[offset] = x1;
        raw[offset + 1] = y1;
        raw[offset + 2] = z1;
        raw[offset + 3] = x2;
        raw[offset + 4] = y2;
        raw[offset + 5] = z2;
        raw[offset + 6] = a1;
        raw[offset + 7] = a2;
        rawCount++;
    }

    private void drawPass(RenderLayer layer, int color, float width, float alphaScale) {
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.LINES, VertexFormats.POSITION_COLOR_NORMAL_LINE_WIDTH);

        int glowColor = brighten(color, 0.15F);
        int bodyColor = brighten(color, 0.35F);
        int coreColor = brighten(color, 0.85F);
        for (int i = 0; i < GLOW_WIDTHS.length; i++) {
            drawLayer(buffer, glowColor, GLOW_WIDTHS[i] * width, GLOW_ALPHAS[i] * alphaScale);
        }
        drawLayer(buffer, bodyColor, 4.0F * width, 0.75F * alphaScale);
        drawLayer(buffer, coreColor, 1.6F * width, alphaScale);

        BuiltBuffer built = buffer.endNullable();
        if (built != null) {
            layer.draw(built);
        }
    }

    private static final float[] GLOW_WIDTHS = {30.0F, 20.0F, 13.0F, 8.0F};
    private static final float[] GLOW_ALPHAS = {0.035F, 0.06F, 0.1F, 0.18F};

    private void drawLayer(BufferBuilder buffer, int color, float lineWidth, float alpha) {
        float[] data = preparedSegments;
        for (int i = 0; i < preparedCount; i++) {
            int o = i * PREPARED_STRIDE;
            float segmentWidth = lineWidth * data[o + 11];
            int col1 = applyAlpha(color, data[o + 9] * alpha);
            int col2 = applyAlpha(color, data[o + 10] * alpha);
            float nx = data[o + 6], ny = data[o + 7], nz = data[o + 8];
            buffer.vertex(data[o], data[o + 1], data[o + 2]).color(col1).normal(nx, ny, nz).lineWidth(segmentWidth);
            buffer.vertex(data[o + 3], data[o + 4], data[o + 5]).color(col2).normal(nx, ny, nz).lineWidth(segmentWidth);
        }
    }

    private static int brighten(int color, float amount) {
        return blendColors(color, (color & 0xFF000000) | 0x00FFFFFF, amount);
    }

    private void collectSegments(
            float centerX, float centerY, float height, float centerZ, float radius, float alpha
    ) {
        rawCount = 0;
        int branchCount = 3;
        int subSteps = 3;
        float rate = lightningTime * 6.0F;
        int frameIndex = (int) rate;
        float frameProgress = rate - frameIndex;
        float twoPi = (float) (Math.PI * 2);

        for (int b = 0; b < branchCount; b++) {
            float branchPhase = lightningTime * 1.3F + (float) b / branchCount;
            int floorPhase = (int) Math.floor(branchPhase);
            float fractPhase = branchPhase - floorPhase;
            float fadeIn = MathHelper.clamp(fractPhase / 0.08F, 0.0F, 1.0F);
            float fadeOut = 1.0F - MathHelper.clamp((fractPhase - 0.42F) / 0.3F, 0.0F, 1.0F);
            float noiseFactor = MathHelper.clamp(0.55F + 0.45F * noiseInterpolate(b, 900, 0, frameIndex, frameProgress), 0.0F, 1.0F);
            float weight = fadeIn * fadeOut * noiseFactor;

            if (weight <= 0.01F) continue;

            float branchAlpha = alpha * weight;
            float rotOffset = lightningTime * 0.9F;
            float yJitter = height * 0.16F * (float) Math.sin(lightningTime * 1.7F + b * 2.1F);
            float startAngle = hashFloat(b, 11, floorPhase) * (float) Math.PI;
            float sweep = 0.6F + 0.5F * Math.abs(hashFloat(b, 12, floorPhase));
            float dir = hashFloat(b, 13, floorPhase) >= 0.0F ? 1.0F : -1.0F;
            float startY = centerY + height * (0.85F + 0.05F * hashFloat(b, 14, floorPhase));
            float spanY = height * 0.67F;
            float curRadius = radius * (1.0F + 0.12F * hashFloat(b, 15, floorPhase));

            float prevX = 0.0F;
            float prevY = 0.0F;
            float prevZ = 0.0F;

            for (int s = 0; s <= subSteps; s++) {
                float stepFraction = (float) s / subSteps;
                float angle = startAngle + rotOffset + dir * sweep * twoPi * stepFraction;
                float stepX = centerX + (float) Math.cos(angle) * curRadius;
                float stepZ = centerZ + (float) Math.sin(angle) * curRadius;
                float stepY = startY - spanY * stepFraction + yJitter;

                if (s > 0) {
                    int seed = (b * 131 + s) * 17 + floorPhase * 101 | 1;
                    subdivideLightningArc(prevX, prevY, prevZ, stepX, stepY, stepZ, 4, branchAlpha, branchAlpha, seed, 0, frameIndex, frameProgress);
                }

                prevX = stepX;
                prevY = stepY;
                prevZ = stepZ;
            }
        }
    }

    private void subdivideLightningArc(
            float x1, float y1, float z1, float x2, float y2, float z2,
            int depth, float a1, float a2,
            int seed, int branchLevel, int frameIdx, float frameProg
    ) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dz = z2 - z1;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (depth > 0 && len >= 1.0E-4F) {
            float nx = dx / len;
            float ny = dy / len;
            float nz = dz / len;

            float perpY = Math.abs(ny) < 0.9F ? 0.0F : 1.0F;
            float perpX = Math.abs(ny) < 0.9F ? 1.0F : 0.0F;
            float px = -nz * perpX;
            float py = nz * perpY;
            float pz = nx * perpX - ny * perpY;
            float pLen = (float) Math.sqrt(px * px + py * py + pz * pz);
            if (pLen < 1.0E-5F) pLen = 1.0F;
            px /= pLen;
            py /= pLen;
            pz /= pLen;

            float qx = ny * pz - nz * py;
            float qy = nz * px - nx * pz;
            float qz = nx * py - ny * px;

            float offset1 = noiseInterpolate(seed, 0, 0, frameIdx, frameProg);
            float offset2 = noiseInterpolate(seed, 1, 0, frameIdx, frameProg);
            float dispScale = len * 0.30F;

            float midX = (x1 + x2) * 0.5F + (px * offset1 + qx * offset2) * dispScale;
            float midY = (y1 + y2) * 0.5F + (py * offset1 + qy * offset2) * dispScale;
            float midZ = (z1 + z2) * 0.5F + (pz * offset1 + qz * offset2) * dispScale;
            float midAlpha = (a1 + a2) * 0.5F;

            subdivideLightningArc(x1, y1, z1, midX, midY, midZ, depth - 1, a1, midAlpha, seed * 2 + 7, branchLevel, frameIdx, frameProg);
            subdivideLightningArc(midX, midY, midZ, x2, y2, z2, depth - 1, midAlpha, a2, seed * 2 + 9, branchLevel, frameIdx, frameProg);

            if (branchLevel < 2 && depth >= 2 && noiseInterpolate(seed, 2, 0, frameIdx, frameProg) > 0.45F) {
                float forkDir1 = noiseInterpolate(seed, 3, 0, frameIdx, frameProg);
                float forkDir2 = noiseInterpolate(seed, 4, 0, frameIdx, frameProg);
                float forkX = nx * 0.4F + px * forkDir1 + qx * forkDir2;
                float forkY = ny * 0.4F + py * forkDir1 + qy * forkDir2;
                float forkZ = nz * 0.4F + pz * forkDir1 + qz * forkDir2;
                float fLen = (float) Math.sqrt(forkX * forkX + forkY * forkY + forkZ * forkZ);
                if (fLen < 1.0E-5F) fLen = 1.0F;

                float forkDist = len * 0.65F;
                subdivideLightningArc(
                        midX, midY, midZ,
                        midX + forkX / fLen * forkDist,
                        midY + forkY / fLen * forkDist,
                        midZ + forkZ / fLen * forkDist,
                        depth - 1, midAlpha * 0.7F, 0.0F,
                        seed * 3 + 13, branchLevel + 1, frameIdx, frameProg
                );
            }
        } else {
            addSegment(x1, y1, z1, x2, y2, z2, a1, a2);
        }
    }

    private static float noiseInterpolate(int a, int b, int c, int frameIndex, float frameProgress) {
        float v1 = hashFloat(a, b, frameIndex * 4 + c);
        float v2 = hashFloat(a, b, (frameIndex + 1) * 4 + c);
        float smooth = frameProgress * frameProgress * (3.0F - 2.0F * frameProgress);
        return v1 + (v2 - v1) * smooth;
    }

    private static float hashFloat(int a, int b, int c) {
        int hash = a * 374761393 + b * 668265263 + c * 1274126177;
        hash = (hash ^ hash >>> 13) * 1274126177;
        hash ^= hash >>> 16;
        return (hash & 65535) / 32768.0F - 1.0F;
    }

    private static int applyAlpha(int color, float alpha) {
        int a = (int) (MathHelper.clamp(alpha, 0.0F, 1.0F) * ((color >> 24) & 0xFF));
        return (color & 0x00FFFFFF) | (a << 24);
    }

    private static int rgba(int r, int g, int b, int a) {
        return (MathHelper.clamp(a, 0, 255) << 24) |
                (MathHelper.clamp(r, 0, 255) << 16) |
                (MathHelper.clamp(g, 0, 255) << 8) |
                MathHelper.clamp(b, 0, 255);
    }

    private static int blendColors(int c1, int c2, float ratio) {
        float f = MathHelper.clamp(ratio, 0.0F, 1.0F);
        float inv = 1.0F - f;
        int a = (int) (((c1 >> 24) & 0xFF) * inv + ((c2 >> 24) & 0xFF) * f);
        int r = (int) (((c1 >> 16) & 0xFF) * inv + ((c2 >> 16) & 0xFF) * f);
        int g = (int) (((c1 >> 8) & 0xFF) * inv + ((c2 >> 8) & 0xFF) * f);
        int b = (int) ((c1 & 0xFF) * inv + (c2 & 0xFF) * f);
        return rgba(r, g, b, a);
    }
}
