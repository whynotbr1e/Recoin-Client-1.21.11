package ru.recoin.common.util.render;

import ru.recoin.compat.render.BufferRenderer;

import com.mojang.blaze3d.vertex.VertexFormat;

import ru.recoin.compat.render.GlStateManager;
import ru.recoin.common.util.render.LegacyRenderSystem;
import lombok.experimental.UtilityClass;
import ru.recoin.compat.render.ShaderProgramKeys;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL11;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.implement.features.modules.render.Trails;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

@UtilityClass
public class TrailRenderer implements QuickImports {
    private static final ConcurrentLinkedQueue<TrailData> TRAIL_QUEUE = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<DebugLineData> DEBUG_LINE_QUEUE = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<TailData> TAIL_QUEUE = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<TrailData> THREAD_QUEUE = new ConcurrentLinkedQueue<>();
    private static final int MAX_THREAD_SAMPLES = 160;
    private static final Identifier FIREFLY = Identifier.of("textures/particles/firefly.png");
    private static final Matrix4f TAIL_MATRIX = new Matrix4f();

    public void queueTrails(MatrixStack stack, List<Trails.Trail> trails, Trails module) {
        if (trails.size() < 2) {
            return;
        }

        TRAIL_QUEUE.add(new TrailData(new Matrix4f(stack.peek().getPositionMatrix()), trails, module));
    }

    public void queueDebugLines(MatrixStack stack, List<Trails.Trail> trails, Trails module) {
        if (trails.size() < 2) {
            return;
        }

        DEBUG_LINE_QUEUE.add(new DebugLineData(new Matrix4f(stack.peek().getPositionMatrix()), trails, module));
    }

    public void queueTails(MatrixStack stack, List<Trails.Trail> trails, Trails module) {
        if (trails.isEmpty()) {
            return;
        }

        TAIL_QUEUE.add(new TailData(new Matrix4f(stack.peek().getPositionMatrix()), trails, module));
    }

    public void queueThreads(MatrixStack stack, List<Trails.Trail> trails, Trails module) {
        if (trails.size() < 2 || module.trailAlpha.getValue() <= 0.0F) return;
        THREAD_QUEUE.add(new TrailData(new Matrix4f(stack.peek().getPositionMatrix()), trails, module));
    }

    public void renderBatches() {
        if (!TRAIL_QUEUE.isEmpty()) {
            renderTrailBatch();
        }
        if (!DEBUG_LINE_QUEUE.isEmpty()) {
            renderDebugLineBatch();
        }
        if (!TAIL_QUEUE.isEmpty()) {
            renderTailBatch();
        }
        if (!THREAD_QUEUE.isEmpty()) {
            renderThreadBatch();
        }
    }

    private void renderThreadBatch() {
        boolean depthTest = LegacyRenderSystem.isDepthTestEnabled();
        boolean depthWrite = LegacyRenderSystem.isDepthWriteEnabled();
        boolean additive = LegacyRenderSystem.isAdditiveBlend();
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        try {
            BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            TrailData data;
            while ((data = THREAD_QUEUE.poll()) != null) {
                appendThreads(buffer, data, cameraPos);
            }
            BuiltBuffer built = buffer.endNullable();
            if (built != null) BufferRenderer.drawWithGlobalProgram(built);
        } finally {
            THREAD_QUEUE.clear();
            LegacyRenderSystem.depthMask(depthWrite);
            if (depthTest) LegacyRenderSystem.enableDepthTest();
            else LegacyRenderSystem.disableDepthTest();
            LegacyRenderSystem.enableCull();
            if (additive) LegacyRenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            else LegacyRenderSystem.defaultBlendFunc();
            LegacyRenderSystem.disableBlend();
        }
    }

    private void appendThreads(BufferBuilder buffer, TrailData data, Vec3d cameraPos) {
        List<Trails.Trail> trails = data.trails;
        int samples = Math.min(trails.size(), MAX_THREAD_SAMPLES);
        if (samples < 2) return;
        Trails module = data.module;
        int count = Math.max(1, Math.min(24, module.threadCount.getInt()));
        float opacity = module.trailAlpha.getValue() / 100.0F;
        float glow = module.threadGlow.isValue() ? module.threadGlowStrength.getValue() / 100.0F : 0.0F;
        Vec3d[] centers = new Vec3d[samples];
        Vec3d[] sides = new Vec3d[samples];
        float[] fades = new float[samples];
        float[] widths = new float[samples];
        for (int thread = 0; thread < count; thread++) {
            double phase = thread * 2.399963229728653;
            for (int sample = 0; sample < samples; sample++) {
                int index = sample * (trails.size() - 1) / (samples - 1);
                Trails.Trail trail = trails.get(index);
                Vec3d before = trails.get(Math.max(0, index - 1)).currentPos;
                Vec3d after = trails.get(Math.min(trails.size() - 1, index + 1)).currentPos;
                Vec3d direction = after.subtract(before).multiply(1.0, 0.0, 1.0);
                Vec3d sideways = direction.lengthSquared() > 1.0E-8
                        ? new Vec3d(-direction.z, 0.0, direction.x).normalize() : new Vec3d(1.0, 0.0, 0.0);
                float age = trail.getProgress();
                double time = trail.getCreationTime() / 1000.0;
                double wave = time * 1.8 + phase;
                double spread = 0.24 + Math.sin(age * Math.PI) * (0.55 + 0.2 * Math.sin(phase));
                double lateral = Math.cos(phase) * spread + Math.sin(wave + age * 3.0) * age * 0.3;
                double vertical = trail.entityHeight * (0.55 + Math.sin(phase) * 0.34)
                        + Math.sin(age * Math.PI) * Math.sin(wave * 0.8 + phase) * 0.55
                        + Math.sin(wave + age * 4.0) * 0.08;
                centers[sample] = trail.currentPos.add(sideways.multiply(lateral)).add(0.0, vertical, 0.0)
                        .subtract(cameraPos);
                fades[sample] = opacity * (float) Math.pow(trail.getAlpha(), 0.8)
                        * (0.85F + 0.15F * (float) Math.sin(wave));
                widths[sample] = (0.007F + (float) Math.sin(phase) * 0.0015F)
                        * (float) Math.pow(trail.getAlpha(), 0.45);
            }
            for (int sample = 0; sample < samples; sample++) {
                Vec3d tangent = centers[Math.min(samples - 1, sample + 1)]
                        .subtract(centers[Math.max(0, sample - 1)]);
                Vec3d side = tangent.crossProduct(centers[sample].negate());
                if (side.lengthSquared() < 1.0E-10) side = tangent.crossProduct(new Vec3d(0.0, 1.0, 0.0));
                side = side.lengthSquared() < 1.0E-10 ? new Vec3d(1.0, 0.0, 0.0) : side.normalize();
                if (sample > 0 && side.dotProduct(sides[sample - 1]) < 0.0) side = side.negate();
                sides[sample] = side;
            }
            int color = ColorUtil.fade(thread * 360 / count);
            int core = ColorUtil.overCol(color, 0xFFFFFFFF, 0.85F);
            for (int sample = 0; sample < samples - 1; sample++) {
                if (centers[sample].squaredDistanceTo(centers[sample + 1]) > 16.0) continue;
                if (glow > 0.0F) {
                    threadBand(buffer, data.matrix, centers, sides, widths, fades, sample,
                            10.0F, 0.12F * glow, color);
                    threadBand(buffer, data.matrix, centers, sides, widths, fades, sample,
                            3.5F, 0.32F * glow, color);
                }
                threadBand(buffer, data.matrix, centers, sides, widths, fades, sample, 1.0F, 1.0F, core);
            }
        }
    }

    private void threadBand(BufferBuilder buffer, Matrix4f matrix, Vec3d[] centers, Vec3d[] sides,
                            float[] widths, float[] fades, int index, float scale, float strength, int color) {
        Vec3d from = centers[index];
        Vec3d to = centers[index + 1];
        Vec3d fromSide = sides[index].multiply(widths[index] * scale);
        Vec3d toSide = sides[index + 1].multiply(widths[index + 1] * scale);
        int fromColor = ColorUtil.replAlpha(color, Math.min(255, Math.round(255.0F * fades[index] * strength)));
        int toColor = ColorUtil.replAlpha(color, Math.min(255, Math.round(255.0F * fades[index + 1] * strength)));
        int edge = ColorUtil.replAlpha(color, 0);
        threadVertex(buffer, matrix, from.subtract(fromSide), edge);
        threadVertex(buffer, matrix, to.subtract(toSide), edge);
        threadVertex(buffer, matrix, to, toColor);
        threadVertex(buffer, matrix, from, fromColor);
        threadVertex(buffer, matrix, from, fromColor);
        threadVertex(buffer, matrix, to, toColor);
        threadVertex(buffer, matrix, to.add(toSide), edge);
        threadVertex(buffer, matrix, from.add(fromSide), edge);
    }

    private void threadVertex(BufferBuilder buffer, Matrix4f matrix, Vec3d position, int color) {
        buffer.vertex(matrix, (float) position.x, (float) position.y, (float) position.z).color(color);
    }

    private void renderTrailBatch() {
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        BufferBuilder bufferBuilder = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        int fade270 = ColorUtil.fade(270);
        int fade0 = ColorUtil.fade(0);
        int fade180 = ColorUtil.fade(180);
        int fade90 = ColorUtil.fade(90);

        while (!TRAIL_QUEUE.isEmpty()) {
            TrailData data = TRAIL_QUEUE.poll();
            List<Trails.Trail> trails = data.trails;
            Trails module = data.module;
            Matrix4f matrix = data.matrix;

            float heightPercent = Trails.FIXED_HEIGHT / 100.0F;
            int baseAlpha = (int) (255 * (module.trailAlpha.getValue() / 100.0F));
            boolean faded = module.style.isSelected("Faded");
            boolean invert = !faded && module.style.isSelected("Invert");

            for (int i = 0; i < trails.size() - 1; i++) {
                Trails.Trail current = trails.get(i);
                Trails.Trail next = trails.get(i + 1);

                Vec3d currentPos = current.currentPos;
                Vec3d nextPos = next.currentPos;
                float currentAlpha = current.getAlpha();
                float nextAlpha = next.getAlpha();
                float currentAlphaFactor = currentAlpha * baseAlpha;
                float nextAlphaFactor = nextAlpha * baseAlpha;

                float currentProgress = current.getProgress();
                float nextProgress = next.getProgress();
                int currentColor = getAnimatedColor(fade270, fade0, fade180, fade90, currentProgress, 1.0F - currentProgress);
                int nextColor = getAnimatedColor(fade270, fade0, fade180, fade90, nextProgress, 1.0F - nextProgress);
                int currentRed = (currentColor >> 16) & 0xFF;
                int currentGreen = (currentColor >> 8) & 0xFF;
                int currentBlue = currentColor & 0xFF;
                int nextRed = (nextColor >> 16) & 0xFF;
                int nextGreen = (nextColor >> 8) & 0xFF;
                int nextBlue = nextColor & 0xFF;

                float currentTrailHeight = current.entityHeight * heightPercent;
                float nextTrailHeight = next.entityHeight * heightPercent;
                float currentCenterOffset = current.entityHeight / 2.0F;
                float nextCenterOffset = next.entityHeight / 2.0F;

                float x1 = (float) (currentPos.x - cameraPos.x);
                float y1 = (float) (currentPos.y - cameraPos.y) + currentCenterOffset - currentTrailHeight / 2.0F + Trails.FIXED_DOWN;
                float z1 = (float) (currentPos.z - cameraPos.z);
                float x2 = (float) (nextPos.x - cameraPos.x);
                float y2 = (float) (nextPos.y - cameraPos.y) + nextCenterOffset - nextTrailHeight / 2.0F + Trails.FIXED_DOWN;
                float z2 = (float) (nextPos.z - cameraPos.z);

                int currentBottomAlpha;
                int currentMidAlpha;
                int currentTopAlpha;
                int nextBottomAlpha;
                int nextMidAlpha;
                int nextTopAlpha;

                if (faded) {
                    currentBottomAlpha = (int) (computeFadedAlpha(0, currentTrailHeight) * (currentAlphaFactor / 255.0F));
                    currentMidAlpha = (int) (computeFadedAlpha(currentTrailHeight / 2.0F, currentTrailHeight) * (currentAlphaFactor / 255.0F));
                    currentTopAlpha = (int) (computeFadedAlpha(currentTrailHeight, currentTrailHeight) * (currentAlphaFactor / 255.0F));
                    nextBottomAlpha = (int) (computeFadedAlpha(0, nextTrailHeight) * (nextAlphaFactor / 255.0F));
                    nextMidAlpha = (int) (computeFadedAlpha(nextTrailHeight / 2.0F, nextTrailHeight) * (nextAlphaFactor / 255.0F));
                    nextTopAlpha = (int) (computeFadedAlpha(nextTrailHeight, nextTrailHeight) * (nextAlphaFactor / 255.0F));
                } else if (invert) {
                    float alphaFactorValue = module.alphaFactor.getValue();
                    currentBottomAlpha = (int) (computeFadedAlphaInvert(0, currentTrailHeight, alphaFactorValue) * (currentAlphaFactor / 255.0F));
                    currentMidAlpha = (int) (computeFadedAlphaInvert(currentTrailHeight / 2.0F, currentTrailHeight, alphaFactorValue) * (currentAlphaFactor / 255.0F));
                    currentTopAlpha = (int) (computeFadedAlphaInvert(currentTrailHeight, currentTrailHeight, alphaFactorValue) * (currentAlphaFactor / 255.0F));
                    nextBottomAlpha = (int) (computeFadedAlphaInvert(0, nextTrailHeight, alphaFactorValue) * (nextAlphaFactor / 255.0F));
                    nextMidAlpha = (int) (computeFadedAlphaInvert(nextTrailHeight / 2.0F, nextTrailHeight, alphaFactorValue) * (nextAlphaFactor / 255.0F));
                    nextTopAlpha = (int) (computeFadedAlphaInvert(nextTrailHeight, nextTrailHeight, alphaFactorValue) * (nextAlphaFactor / 255.0F));
                } else {
                    currentBottomAlpha = (int) currentAlphaFactor;
                    currentMidAlpha = (int) currentAlphaFactor;
                    currentTopAlpha = (int) currentAlphaFactor;
                    nextBottomAlpha = (int) nextAlphaFactor;
                    nextMidAlpha = (int) nextAlphaFactor;
                    nextTopAlpha = (int) nextAlphaFactor;
                }

                bufferBuilder.vertex(matrix, x1, y1, z1).color(currentRed, currentGreen, currentBlue, currentBottomAlpha);
                bufferBuilder.vertex(matrix, x2, y2, z2).color(nextRed, nextGreen, nextBlue, nextBottomAlpha);
                bufferBuilder.vertex(matrix, x2, y2 + nextTrailHeight / 2.0F, z2).color(nextRed, nextGreen, nextBlue, nextMidAlpha);
                bufferBuilder.vertex(matrix, x1, y1 + currentTrailHeight / 2.0F, z1).color(currentRed, currentGreen, currentBlue, currentMidAlpha);

                bufferBuilder.vertex(matrix, x1, y1 + currentTrailHeight / 2.0F, z1).color(currentRed, currentGreen, currentBlue, currentMidAlpha);
                bufferBuilder.vertex(matrix, x2, y2 + nextTrailHeight / 2.0F, z2).color(nextRed, nextGreen, nextBlue, nextMidAlpha);
                bufferBuilder.vertex(matrix, x2, y2 + nextTrailHeight, z2).color(nextRed, nextGreen, nextBlue, nextTopAlpha);
                bufferBuilder.vertex(matrix, x1, y1 + currentTrailHeight, z1).color(currentRed, currentGreen, currentBlue, currentTopAlpha);
            }
        }

        BufferRenderer.drawWithGlobalProgram(bufferBuilder.end());

        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.depthFunc(GL11.GL_LESS);
    }

    private void renderDebugLineBatch() {
        int fade270 = ColorUtil.fade(270);
        int fade0 = ColorUtil.fade(0);
        int fade180 = ColorUtil.fade(180);
        int fade90 = ColorUtil.fade(90);
        while (!DEBUG_LINE_QUEUE.isEmpty()) {
            DebugLineData data = DEBUG_LINE_QUEUE.poll();
            List<Trails.Trail> trails = data.trails;
            Trails module = data.module;

            float heightPercent = Trails.FIXED_HEIGHT / 100.0F;

            for (int i = 0; i < trails.size() - 1; i++) {
                Trails.Trail current = trails.get(i);
                Trails.Trail next = trails.get(i + 1);

                Vec3d currentPos = current.currentPos;
                Vec3d nextPos = next.currentPos;
                float currentTrailHeight = current.entityHeight * heightPercent;
                float nextTrailHeight = next.entityHeight * heightPercent;
                float currentCenterOffset = current.entityHeight / 2.0F;
                float nextCenterOffset = next.entityHeight / 2.0F;

                float currentBottomY = currentCenterOffset - currentTrailHeight / 2.0F + Trails.FIXED_DOWN;
                float currentTopY = currentCenterOffset + currentTrailHeight / 2.0F + Trails.FIXED_DOWN;
                float nextBottomY = nextCenterOffset - nextTrailHeight / 2.0F + Trails.FIXED_DOWN;
                float nextTopY = nextCenterOffset + nextTrailHeight / 2.0F + Trails.FIXED_DOWN;

                float alpha = Trails.FIXED_OUTLINE_ALPHA / 100.0F;
                int currentColor = ColorUtil.multAlpha(getAnimatedColor(fade270, fade0, fade180, fade90,
                        current.getProgress(), 1.0F - current.getProgress()), current.getAlpha() * alpha);
                int nextColor = ColorUtil.multAlpha(getAnimatedColor(fade270, fade0, fade180, fade90,
                        next.getProgress(), 1.0F - next.getProgress()), next.getAlpha() * alpha);
                float width = Trails.FIXED_OUTLINE_WIDTH;

                Vec3d bottomStart = new Vec3d(currentPos.x, currentPos.y + currentBottomY, currentPos.z);
                Vec3d bottomEnd = new Vec3d(nextPos.x, nextPos.y + nextBottomY, nextPos.z);
                Render3DUtil.drawLine(null, bottomStart, bottomEnd, currentColor, nextColor, width, true);

                Vec3d topStart = new Vec3d(currentPos.x, currentPos.y + currentTopY, currentPos.z);
                Vec3d topEnd = new Vec3d(nextPos.x, nextPos.y + nextTopY, nextPos.z);
                Render3DUtil.drawLine(null, topStart, topEnd, currentColor, nextColor, width, true);
            }
        }
    }

    private void renderTailBatch() {
        Camera camera = mc.gameRenderer.getCamera();

        LegacyRenderSystem.setShaderTexture(0, FIREFLY);
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        BufferBuilder bufferBuilder = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        Vec3d cameraPos = camera.getCameraPos();
        Quaternionf rotation = camera.getRotation();

        while (!TAIL_QUEUE.isEmpty()) {
            TailData data = TAIL_QUEUE.poll();

            for (Trails.Trail trail : data.trails) {
                Vec3d pos = trail.currentPos;
                Matrix4f matrix = TAIL_MATRIX.translation((float) (pos.x - cameraPos.x),
                        (float) (pos.y - cameraPos.y + 0.9F), (float) (pos.z - cameraPos.z)).rotate(rotation);

                float size = 0.6F;
                float animAlpha = trail.getAlpha();
                int col = lerpColor(trail.color().getRGB(), 0xFFFFFFFF, (float) Math.pow(1.0F - trail.getProgress(), 2.0F));
                int finalColor = ColorUtil.replAlpha(col, (int) (animAlpha * 255));

                bufferBuilder.vertex(matrix, -size, size, 0).texture(0F, 1F).color(finalColor);
                bufferBuilder.vertex(matrix, size, size, 0).texture(1F, 1F).color(finalColor);
                bufferBuilder.vertex(matrix, size, -size, 0).texture(1F, 0F).color(finalColor);
                bufferBuilder.vertex(matrix, -size, -size, 0).texture(0F, 0F).color(finalColor);
            }
        }

        BufferRenderer.drawWithGlobalProgram(bufferBuilder.end());
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.depthFunc(GL11.GL_LESS);
        LegacyRenderSystem.disableBlend();
    }

    private int getWaveColor(int[] colors, float alpha) {
        if (colors.length == 1) {
            return ColorUtil.multAlpha(colors[0], alpha);
        }

        if (colors.length == 2) {
            int angle = (int) ((System.currentTimeMillis() / 8) % 360);
            angle = angle >= 180 ? 360 - angle : angle;
            return ColorUtil.multAlpha(ColorUtil.overCol(colors[0], colors[1], angle / 180.0F), alpha);
        }

        float timeProgress = (float) ((System.currentTimeMillis() / 10) % (colors.length * 360L)) / 360.0F;
        int index1 = (int) Math.floor(timeProgress) % colors.length;
        int index2 = (index1 + 1) % colors.length;
        float lerp = timeProgress - (int) Math.floor(timeProgress);
        return ColorUtil.multAlpha(ColorUtil.overCol(colors[index1], colors[index2], lerp), alpha);
    }

    private int getVertexGradientColor(int angleOffset, int[] colors, float alpha) {
        if (colors.length == 1) {
            return ColorUtil.multAlpha(colors[0], alpha);
        }

        int angle = (int) ((System.currentTimeMillis() / 8 + angleOffset) % 360);
        if (colors.length == 2) {
            angle = angle >= 180 ? 360 - angle : angle;
            return ColorUtil.multAlpha(ColorUtil.overCol(colors[0], colors[1], angle / 180.0F), alpha);
        }

        float progress = angle / 360.0F;
        float colorIndex = progress * colors.length;
        int index1 = (int) colorIndex % colors.length;
        int index2 = (index1 + 1) % colors.length;
        float lerp = colorIndex - (int) colorIndex;
        return ColorUtil.multAlpha(ColorUtil.overCol(colors[index1], colors[index2], lerp), alpha);
    }

    private int computeFadedAlpha(float yOffset, float height) {
        float yRelative = yOffset / height;
        if (yRelative <= 0.5F) {
            return (int) ((1.0F - yRelative / 0.5F) * 255);
        }
        return (int) (((yRelative - 0.5F) / 0.5F) * 255);
    }

    private int computeFadedAlphaInvert(float yOffset, float height, float alphaFactorPercent) {
        float yRelative = yOffset / height;
        int alphaFactor = (int) (255 * (alphaFactorPercent / 100.0F));
        if (yRelative <= 0.5F) {
            return (int) (alphaFactor + (yRelative / 0.5F) * (255 - alphaFactor));
        }
        return (int) (255 - ((yRelative - 0.5F) / 0.5F) * (255 - alphaFactor));
    }

    private int getAnimatedColor(int c1, int c2, int c3, int c4, float x, float y) {
        int top = lerpColor(c1, c2, x);
        int bottom = lerpColor(c4, c3, x);
        return lerpColor(top, bottom, y);
    }

    private int lerpColor(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int r = (int) (ar + (((b >> 16) & 0xFF) - ar) * t);
        int g = (int) (ag + (((b >> 8) & 0xFF) - ag) * t);
        int blue = (int) (ab + ((b & 0xFF) - ab) * t);
        return 0xFF000000 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | blue & 0xFF;
    }

    private record TrailData(Matrix4f matrix, List<Trails.Trail> trails, Trails module) {
    }

    private record DebugLineData(Matrix4f matrix, List<Trails.Trail> trails, Trails module) {
    }

    private record TailData(Matrix4f matrix, List<Trails.Trail> trails, Trails module) {
    }
}
