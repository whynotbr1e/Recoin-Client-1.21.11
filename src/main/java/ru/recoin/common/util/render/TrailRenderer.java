package ru.recoin.common.util.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import lombok.experimental.UtilityClass;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.ShaderProgramKeys;
import ru.recoin.implement.features.modules.render.Trails;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

@UtilityClass
public class TrailRenderer implements QuickImports {
    private static final int MAX_THREAD_SAMPLES = 160;
    private static final double THREAD_FLARE_DISTANCE = 0.85;
    private static final Vec3d UP = new Vec3d(0.0, 1.0, 0.0);
    private static final ConcurrentLinkedQueue<TrailData> TRAIL_QUEUE = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<TrailData> THREAD_QUEUE = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<List<Trails.Trail>> OUTLINE_QUEUE = new ConcurrentLinkedQueue<>();

    public void queueTrails(MatrixStack stack, List<Trails.Trail> trails, Trails module) {
        if (trails.size() < 2 || module.trailAlpha.getValue() <= 0.0F) return;
        TRAIL_QUEUE.add(new TrailData(new Matrix4f(stack.peek().getPositionMatrix()), trails, module));
    }

    public void queueOutline(List<Trails.Trail> trails) {
        if (trails.size() >= 2) OUTLINE_QUEUE.add(trails);
    }

    public void queueThreads(MatrixStack stack, List<Trails.Trail> trails, Trails module) {
        if (trails.size() < 2 || module.trailAlpha.getValue() <= 0.0F) return;
        THREAD_QUEUE.add(new TrailData(new Matrix4f(stack.peek().getPositionMatrix()), trails, module));
    }

    public void renderBatches() {
        long now = System.currentTimeMillis();
        if (!TRAIL_QUEUE.isEmpty()) renderBatch(TRAIL_QUEUE, false, now);
        if (!OUTLINE_QUEUE.isEmpty()) renderOutlines(now);
        if (!THREAD_QUEUE.isEmpty()) renderBatch(THREAD_QUEUE, true, now);
    }

    public void clearFrameBatches() {
        TRAIL_QUEUE.clear();
        THREAD_QUEUE.clear();
        OUTLINE_QUEUE.clear();
    }

    private void renderBatch(ConcurrentLinkedQueue<TrailData> queue, boolean threads, long now) {
        boolean depthTest = LegacyRenderSystem.isDepthTestEnabled();
        boolean depthWrite = LegacyRenderSystem.isDepthWriteEnabled();
        boolean additive = LegacyRenderSystem.isAdditiveBlend();
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GL11.GL_SRC_ALPHA, threads ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        try {
            BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
            TrailData data;
            while ((data = queue.poll()) != null) {
                if (threads) appendThreads(buffer, data, camera, now);
                else appendRibbons(buffer, data, camera, now);
            }
            BuiltBuffer built = buffer.endNullable();
            if (built != null) BufferRenderer.drawWithGlobalProgram(built);
        } finally {
            LegacyRenderSystem.depthMask(depthWrite);
            LegacyRenderSystem.depthFunc(GL11.GL_LESS);
            if (depthTest) LegacyRenderSystem.enableDepthTest();
            else LegacyRenderSystem.disableDepthTest();
            LegacyRenderSystem.enableCull();
            if (additive) LegacyRenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            else LegacyRenderSystem.defaultBlendFunc();
            LegacyRenderSystem.disableBlend();
        }
    }

    private void appendRibbons(BufferBuilder buffer, TrailData data, Vec3d camera, long now) {
        Trails module = data.module;
        float opacity = module.trailAlpha.getValue() / 100.0F;
        boolean faded = module.style.isSelected("Faded");
        boolean invert = module.style.isSelected("Invert");
        float edgeOpacity = opacity * (invert ? module.alphaFactor.getValue() / 100.0F : 1.0F);
        float midOpacity = faded ? 0.0F : opacity;
        Palette palette = palette();

        for (int i = 0; i < data.trails.size() - 1; i++) {
            Trails.Trail from = data.trails.get(i);
            Trails.Trail to = data.trails.get(i + 1);
            float fromAge = from.progress(now);
            float toAge = to.progress(now);
            int fromColor = palette.color(fromAge);
            int toColor = palette.color(toAge);
            int fromEdge = ColorUtil.multAlpha(fromColor, (1.0F - fromAge) * edgeOpacity);
            int toEdge = ColorUtil.multAlpha(toColor, (1.0F - toAge) * edgeOpacity);
            int fromMid = ColorUtil.multAlpha(fromColor, (1.0F - fromAge) * midOpacity);
            int toMid = ColorUtil.multAlpha(toColor, (1.0F - toAge) * midOpacity);
            Vec3d fromCenter = from.anchor().point(0.5).subtract(camera);
            Vec3d toCenter = to.anchor().point(0.5).subtract(camera);

            vertex(buffer, data.matrix, from.anchor().lower().subtract(camera), fromEdge);
            vertex(buffer, data.matrix, to.anchor().lower().subtract(camera), toEdge);
            vertex(buffer, data.matrix, toCenter, toMid);
            vertex(buffer, data.matrix, fromCenter, fromMid);
            vertex(buffer, data.matrix, fromCenter, fromMid);
            vertex(buffer, data.matrix, toCenter, toMid);
            vertex(buffer, data.matrix, to.anchor().upper().subtract(camera), toEdge);
            vertex(buffer, data.matrix, from.anchor().upper().subtract(camera), fromEdge);
        }
    }

    private void renderOutlines(long now) {
        Palette palette = palette();
        List<Trails.Trail> trails;
        while ((trails = OUTLINE_QUEUE.poll()) != null) {
            for (int i = 0; i < trails.size() - 1; i++) {
                Trails.Trail from = trails.get(i);
                Trails.Trail to = trails.get(i + 1);
                float fromAge = from.progress(now);
                float toAge = to.progress(now);
                float opacity = Trails.FIXED_OUTLINE_ALPHA / 100.0F;
                int fromColor = ColorUtil.multAlpha(palette.color(fromAge), (1.0F - fromAge) * opacity);
                int toColor = ColorUtil.multAlpha(palette.color(toAge), (1.0F - toAge) * opacity);
                float width = Trails.FIXED_OUTLINE_WIDTH;
                Render3DUtil.drawLine(null, from.anchor().lower(), to.anchor().lower(), fromColor, toColor, width, true);
                Render3DUtil.drawLine(null, from.anchor().upper(), to.anchor().upper(), fromColor, toColor, width, true);
            }
        }
    }

    private final ThreadSample[] samples = new ThreadSample[MAX_THREAD_SAMPLES];
    private final Vec3d[] centers = new Vec3d[MAX_THREAD_SAMPLES], sides = new Vec3d[MAX_THREAD_SAMPLES];
    private final float[] fades = new float[MAX_THREAD_SAMPLES], widths = new float[MAX_THREAD_SAMPLES];
    private final double[] profiles = new double[MAX_THREAD_SAMPLES];
    private final float[] fadeFactors = new float[MAX_THREAD_SAMPLES], widthFactors = new float[MAX_THREAD_SAMPLES];

    private void appendThreads(BufferBuilder buffer, TrailData data, Vec3d camera, long now) {
        List<Trails.Trail> trails = data.trails;
        int count = Math.clamp(data.module.threadCount.getInt(), 1, 24);
        float opacity = data.module.trailAlpha.getValue() / 100.0F;
        float glow = data.module.threadGlow.isValue() ? data.module.threadGlowStrength.getValue() / 100.0F : 0.0F;
        int length = threadSamples(trails, now);
        for (int i = 0; i < length; i++) {
            float age = samples[i].age;
            profiles[i] = Math.sin(age * Math.PI);
            fadeFactors[i] = (float) Math.pow(1.0F - age, 0.8);
            widthFactors[i] = (float) Math.pow(1.0F - age, 0.45);
        }
        for (int thread = 0; thread < count; thread++) {
            double phase = thread * 2.399963229728653;
            double sinPhase = Math.sin(phase), cosPhase = Math.cos(phase);
            double strandHeight = 0.5 + sinPhase * 0.43;
            double sourceOffset = cosPhase * 0.85;
            for (int i = 0; i < length; i++) {
                ThreadSample sample = samples[i];
                double wave = sample.time * 1.8 + phase;
                double profile = profiles[i];
                double spread = cosPhase * (0.14 + profile * 0.24);
                double lateralDrift = (spread + Math.sin(wave + sample.age * 3.0) * 0.10) * sample.flare;
                double verticalDrift = Math.sin(wave * 0.8 + phase) * (0.06 + profile * 0.18) * sample.flare;
                List<Trails.BodyPart> parts = sample.anchor.parts();
                Trails.BodyPart source = parts.get(thread % parts.size());
                centers[i] = source.point(strandHeight, sourceOffset)
                        .add(sample.side.multiply(lateralDrift)).add(0.0, verticalDrift, 0.0).subtract(camera);
                fades[i] = opacity * fadeFactors[i]
                        * (0.88F + 0.12F * (float) Math.sin(wave));
                widths[i] = (0.006F + (float) sinPhase * 0.0015F)
                        * widthFactors[i] * (0.55F + 0.45F * sample.flare);
            }
            for (int i = 0; i < length; i++) {
                Vec3d tangent = centers[Math.min(length - 1, i + 1)].subtract(centers[Math.max(0, i - 1)]);
                Vec3d side = tangent.crossProduct(centers[i].negate());
                if (side.lengthSquared() < 1.0E-10) side = tangent.crossProduct(UP);
                side = side.lengthSquared() < 1.0E-10 ? samples[i].side : side.normalize();
                if (i > 0 && side.dotProduct(sides[i - 1]) < 0.0) side = side.negate();
                sides[i] = side;
            }
            int color = ColorUtil.fade(thread * 360 / count);
            int core = ColorUtil.overCol(color, 0xFFFFFFFF, 0.82F);
            for (int i = 0; i < length - 1; i++) {
                if (centers[i].squaredDistanceTo(centers[i + 1]) > 16.0) continue;
                if (glow > 0.0F) {
                    threadBand(buffer, data.matrix, centers, sides, widths, fades, i, 7.0F, 0.12F * glow, color);
                    threadBand(buffer, data.matrix, centers, sides, widths, fades, i, 3.0F, 0.31F * glow, color);
                }
                threadBand(buffer, data.matrix, centers, sides, widths, fades, i, 1.0F, 1.0F, core);
            }
        }
        java.util.Arrays.fill(samples, 0, length, null);
    }

    private int threadSamples(List<Trails.Trail> trails, long now) {
        int count = Math.min(trails.size(), MAX_THREAD_SAMPLES);
        Vec3d previous = null;
        double distanceFromTip = 0.0;
        for (int i = count - 1; i >= 0; i--) {
            int index = i * (trails.size() - 1) / (count - 1);
            Trails.Trail trail = trails.get(index);
            Trails.Anchor anchor = trail.anchor();
            Vec3d center = anchor.point(0.5);
            if (previous != null) distanceFromTip += center.distanceTo(previous);
            previous = center;
            float spread = (float) Math.clamp(distanceFromTip / THREAD_FLARE_DISTANCE, 0.0, 1.0);
            float flare = spread * spread * (3.0F - 2.0F * spread);

            Vec3d before = trails.get(Math.max(0, index - 1)).anchor().lower();
            Vec3d after = trails.get(Math.min(trails.size() - 1, index + 1)).anchor().lower();
            Vec3d direction = after.subtract(before);
            Vec3d side = new Vec3d(-direction.z, 0.0, direction.x);
            side = side.lengthSquared() < 1.0E-8 ? anchor.side().normalize() : side.normalize();
            if (side.dotProduct(anchor.side()) < 0.0) side = side.negate();
            samples[i] = new ThreadSample(anchor, side, trail.progress(now), trail.creationTime() / 1000.0, flare);
        }
        return count;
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
        vertex(buffer, matrix, from.subtract(fromSide), edge);
        vertex(buffer, matrix, to.subtract(toSide), edge);
        vertex(buffer, matrix, to, toColor);
        vertex(buffer, matrix, from, fromColor);
        vertex(buffer, matrix, from, fromColor);
        vertex(buffer, matrix, to, toColor);
        vertex(buffer, matrix, to.add(toSide), edge);
        vertex(buffer, matrix, from.add(fromSide), edge);
    }

    private void vertex(BufferBuilder buffer, Matrix4f matrix, Vec3d position, int color) {
        buffer.vertex(matrix, (float) position.x, (float) position.y, (float) position.z).color(color);
    }

    private Palette palette() {
        return new Palette(ColorUtil.fade(270), ColorUtil.fade(0), ColorUtil.fade(180), ColorUtil.fade(90));
    }

    private record Palette(int c1, int c2, int c3, int c4) {
        int color(float progress) {
            int top = ColorUtil.overCol(c1, c2, progress);
            int bottom = ColorUtil.overCol(c4, c3, progress);
            return ColorUtil.overCol(top, bottom, 1.0F - progress);
        }
    }

    private record TrailData(Matrix4f matrix, List<Trails.Trail> trails, Trails module) {}
    private record ThreadSample(Trails.Anchor anchor, Vec3d side, float age, double time, float flare) {}
}
