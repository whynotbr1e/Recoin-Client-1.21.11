package ru.recoin.common.util.render;

import ru.recoin.compat.render.BufferRenderer;

import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

import ru.recoin.compat.render.GlStateManager;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.shader.Shader;
import lombok.Setter;
import lombok.experimental.UtilityClass;
import ru.recoin.compat.render.ShaderProgramKeys;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Pair;
import net.minecraft.util.math.*;
import net.minecraft.util.shape.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import ru.recoin.common.util.render.pipeline.TargetScanPipeline;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4i;
import org.lwjgl.opengl.GL11;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.math.ProjectionUtil;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.particles.render.ParticleBatchRenderer;

import java.util.*;
import java.util.List;

@UtilityClass
public class Render3DUtil implements QuickImports {
    private final Map<VoxelShape, Pair<List<Box>, List<Line>>> SHAPE_OUTLINES = new LinkedHashMap<>(64, 0.75F, true);
    private final Map<VoxelShape, List<Box>> SHAPE_BOXES = new LinkedHashMap<>(64, 0.75F, true);
    private final Map<Identifier, Boolean> ADDITIVE_TEXTURES = new HashMap<>();
    private final Object2IntOpenHashMap<Identifier> ALPHA_BATCHES = new Object2IntOpenHashMap<>();
    private final Object2IntOpenHashMap<Identifier> ADDITIVE_BATCHES = new Object2IntOpenHashMap<>();
    private final Int2IntOpenHashMap LINE_BATCHES = new Int2IntOpenHashMap();
    private final Long2IntOpenHashMap LIGHTNING_BATCHES = new Long2IntOpenHashMap();
    private final FrameBatchOrder BATCH_ORDER = new FrameBatchOrder();
    public final List<Texture> TEXTURE_DEPTH = new ArrayList<>();
    public final List<Texture> TEXTURE = new ArrayList<>();
    public final List<Line> LINE_DEPTH = new ArrayList<>();
    public final List<Line> LINE = new ArrayList<>();
    public final List<Line> ADDITIVE_LINE_DEPTH = new ArrayList<>();
    public final List<Line> ADDITIVE_LINE = new ArrayList<>();
    public final List<LightningSegment> LIGHTNING_DEPTH = new ArrayList<>();
    public final List<LightningSegment> LIGHTNING = new ArrayList<>();
    public final List<Quad> QUAD_DEPTH = new ArrayList<>();
    public final List<Quad> QUAD = new ArrayList<>();
    public final List<GradientQuad> GRADIENT_QUAD_DEPTH = new ArrayList<>();
    public final List<GradientQuad> GRADIENT_QUAD = new ArrayList<>();
    private final BoxBatch BOX_LINES = new BoxBatch();
    private final BoxBatch BOX_LINES_DEPTH = new BoxBatch();
    private final BoxBatch BOX_FILLS = new BoxBatch();
    private final BoxBatch BOX_FILLS_DEPTH = new BoxBatch();
    public final Matrix4f lastProjMat = new Matrix4f();
    public final MatrixStack.Entry lastWorldSpaceMatrix = new MatrixStack().peek();
    private final Matrix4f worldViewMat = new Matrix4f();
    private final Matrix4f worldProjMat = new Matrix4f();
    private Frustum worldFrustum;
    private final Matrix4f scanInvMvp = new Matrix4f();
    private final Quaternionf scanViewRotation = new Quaternionf();
    private boolean worldMatricesCaptured;

    public void setLastProjMat(Matrix4f mat) {
        if (mat != null) {
            lastProjMat.set(mat);
        }
    }

    public void setWorldMatrices(Matrix4f view, Matrix4f projection) {
        if (view == null || projection == null) return;
        worldViewMat.set(view);
        worldProjMat.set(projection);
        worldMatricesCaptured = true;
    }

    public void copyWorldMatrices(Matrix4f view, Matrix4f projection) {
        view.set(worldMatricesCaptured ? worldViewMat : lastWorldSpaceMatrix.getPositionMatrix());
        projection.set(worldMatricesCaptured ? worldProjMat : lastProjMat);
    }

    public void setWorldFrustum(Frustum frustum) {
        worldFrustum = frustum;
    }

    public boolean visibleEffect(double x, double y, double z, double extent) {
        return worldFrustum == null || ru.recoin.common.util.bot.BotViewRenderer.isRendering()
                || worldFrustum.isVisible(new Box(x - extent, y - extent, z - extent,
                        x + extent, y + extent, z + extent));
    }

    public Frustum getWorldFrustum() {
        return worldFrustum;
    }

    public void setLastWorldSpaceMatrix(MatrixStack.Entry entry) {
        if (entry != null) {
            lastWorldSpaceMatrix.getPositionMatrix().set(entry.getPositionMatrix());
            lastWorldSpaceMatrix.getNormalMatrix().set(entry.getNormalMatrix());
        }
    }

    private final Identifier targetCube = Identifier.of("recoin", "textures/target/cube.png");
    private final Identifier bloom = Identifier.of("recoin", "textures/bloom.png"), glow = Identifier.of("recoin", "textures/glow.png");
    private final double[] GHOST_RADII = {0.62D, 0.58D, 0.56D};
    private final double[] GHOST_PHASES = {0.0D, 0.33D, 0.66D};
    private final int GHOST_SEGMENTS = 47;
    private final double[] GHOST_STRENGTH_SIZE = new double[GHOST_SEGMENTS];
    private final double[] GHOST_STRENGTH_WHITE = new double[GHOST_SEGMENTS];
    private final double[] GHOST_STRENGTH_COLOR = new double[GHOST_SEGMENTS];
    private final double[] CIRCLE_COS = new double[361];
    private final double[] CIRCLE_SIN = new double[361];
    private final float[] CIRCLE_BOTTOM = new float[361 * 3];
    private final Matrix4f EFFECT_MATRIX = new Matrix4f();
    private final Vector3f EFFECT_VECTOR = new Vector3f();
    static {
        ALPHA_BATCHES.defaultReturnValue(-1);
        ADDITIVE_BATCHES.defaultReturnValue(-1);
        LINE_BATCHES.defaultReturnValue(-1);
        LIGHTNING_BATCHES.defaultReturnValue(-1);
        for (int degree = 0; degree <= 360; degree++) {
            double angle = Math.toRadians(degree);
            CIRCLE_COS[degree] = Math.cos(angle);
            CIRCLE_SIN[degree] = Math.sin(angle);
        }
        for (int segment = 0; segment < GHOST_SEGMENTS; segment++) {
            double strength = 1.0D - segment / (double) (GHOST_SEGMENTS - 1);
            GHOST_STRENGTH_SIZE[segment] = Math.pow(strength, 0.60D);
            GHOST_STRENGTH_WHITE[segment] = Math.pow(strength, 0.90D);
            GHOST_STRENGTH_COLOR[segment] = Math.pow(strength, 1.10D);
        }
    }
    private final Vector3f[] CRYSTAL_VERTICES = {
            new Vector3f(0.0F, 1.5F, 0.0F), new Vector3f(0.0F, -1.5F, 0.0F),
            new Vector3f(1.0F, 0.0F, 0.0F), new Vector3f(-1.0F, 0.0F, 0.0F),
            new Vector3f(0.0F, 0.0F, 1.0F), new Vector3f(0.0F, 0.0F, -1.0F)
    };
    private final int[][] CRYSTAL_FACES = {
            {0, 4, 2}, {0, 3, 4}, {0, 5, 3}, {0, 2, 5},
            {1, 2, 4}, {1, 4, 3}, {1, 3, 5}, {1, 5, 2}
    };
    private final float[] CRYSTAL_BRIGHTNESS = {1.0F, 0.8F, 0.6F, 0.9F, 0.7F, 0.5F, 0.4F, 0.6F};
    private Shader lightningShader;
    private boolean lightningShaderFailed;

    public void onWorldRender(WorldRenderEvent e) {
        try {
            flushWorldBatches();
        } finally {
            clearFrameBatches();
        }
    }

    public void clearFrameBatches() {
        TEXTURE.clear();
        TEXTURE_DEPTH.clear();
        GRADIENT_QUAD.clear();
        GRADIENT_QUAD_DEPTH.clear();
        QUAD.clear();
        QUAD_DEPTH.clear();
        LINE.clear();
        LINE_DEPTH.clear();
        ADDITIVE_LINE.clear();
        ADDITIVE_LINE_DEPTH.clear();
        LIGHTNING.clear();
        LIGHTNING_DEPTH.clear();
        BOX_LINES.clear();
        BOX_LINES_DEPTH.clear();
        BOX_FILLS.clear();
        BOX_FILLS_DEPTH.clear();
        ParticleBatchRenderer.clearFrameBatches();
    }

    private void flushWorldBatches() {
        ParticleBatchRenderer.renderBatches();

        if (!TEXTURE.isEmpty()) {
            LegacyRenderSystem.enableBlend();
            LegacyRenderSystem.disableDepthTest();
            renderTextureBatches(TEXTURE);
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.disableBlend();
        }
        if (!TEXTURE_DEPTH.isEmpty()) {
            LegacyRenderSystem.enableBlend();
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
            LegacyRenderSystem.depthMask(false);
            renderTextureBatches(TEXTURE_DEPTH);
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.depthFunc(GL11.GL_LESS);
            LegacyRenderSystem.disableBlend();
        }
        if (!GRADIENT_QUAD.isEmpty()) {
            LegacyRenderSystem.enableBlend();
            LegacyRenderSystem.disableCull();
            LegacyRenderSystem.disableDepthTest();
            LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
            BufferBuilder buffer = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            GRADIENT_QUAD.forEach(quad -> vertexGradientQuad(quad.entry, buffer, quad.x, quad.y, quad.w, quad.z, quad.colorX, quad.colorY, quad.colorW, quad.colorZ));
            BufferRenderer.drawWithGlobalProgram(buffer.end());
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.disableBlend();
        }
        if (!LINE.isEmpty() || !BOX_LINES.isEmpty()) {
            LegacyRenderSystem.enableBlend();
            LegacyRenderSystem.disableCull();
            LegacyRenderSystem.disableDepthTest();
            LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
            renderLineBatches(LINE, BOX_LINES);
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.disableBlend();
        }
        if (!ADDITIVE_LINE.isEmpty()) {
            LegacyRenderSystem.enableBlend();
            LegacyRenderSystem.disableCull();
            LegacyRenderSystem.disableDepthTest();
            LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
            renderLineBatches(ADDITIVE_LINE);
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.disableBlend();
        }
        renderLightningSegments(LIGHTNING, false);
        if (!QUAD.isEmpty() || !BOX_FILLS.isEmpty()) {
            LegacyRenderSystem.enableBlend();
            LegacyRenderSystem.disableCull();
            LegacyRenderSystem.disableDepthTest();
            LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
            BufferBuilder buffer = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            QUAD.forEach(quad -> vertexQuad(quad.entry, buffer, quad.x, quad.y, quad.w, quad.z, quad.color));
            if (!BOX_FILLS.isEmpty()) {
                BOX_FILLS.writeFills(lastWorldSpaceMatrix, buffer, mc.gameRenderer.getCamera().getCameraPos());
            }
            BufferRenderer.drawWithGlobalProgram(buffer.end());
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.disableBlend();
        }
        if (!LINE_DEPTH.isEmpty() || !BOX_LINES_DEPTH.isEmpty()) {
            LegacyRenderSystem.enableBlend();
            LegacyRenderSystem.disableCull();
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
            LegacyRenderSystem.depthMask(false);
            LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
            renderLineBatches(LINE_DEPTH, BOX_LINES_DEPTH);
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.depthFunc(GL11.GL_LESS);
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.disableBlend();
        }
        if (!ADDITIVE_LINE_DEPTH.isEmpty()) {
            LegacyRenderSystem.enableBlend();
            LegacyRenderSystem.disableCull();
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
            LegacyRenderSystem.depthMask(false);
            LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
            renderLineBatches(ADDITIVE_LINE_DEPTH);
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.depthFunc(GL11.GL_LESS);
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.disableBlend();
        }
        renderLightningSegments(LIGHTNING_DEPTH, true);
        if (!GRADIENT_QUAD_DEPTH.isEmpty()) {
            LegacyRenderSystem.enableBlend();
            LegacyRenderSystem.disableCull();
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
            LegacyRenderSystem.depthMask(false);
            LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
            BufferBuilder buffer = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            GRADIENT_QUAD_DEPTH.forEach(quad -> vertexGradientQuad(quad.entry, buffer, quad.x, quad.y, quad.w, quad.z, quad.colorX, quad.colorY, quad.colorW, quad.colorZ));
            BufferRenderer.drawWithGlobalProgram(buffer.end());
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.depthFunc(GL11.GL_LESS);
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.disableBlend();
        }
        if (!QUAD_DEPTH.isEmpty() || !BOX_FILLS_DEPTH.isEmpty()) {
            LegacyRenderSystem.enableBlend();
            LegacyRenderSystem.disableCull();
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
            BufferBuilder buffer = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            QUAD_DEPTH.forEach(quad -> vertexQuad(quad.entry, buffer, quad.x, quad.y, quad.w, quad.z, quad.color));
            if (!BOX_FILLS_DEPTH.isEmpty()) {
                BOX_FILLS_DEPTH.writeFills(lastWorldSpaceMatrix, buffer, mc.gameRenderer.getCamera().getCameraPos());
            }
            BufferRenderer.drawWithGlobalProgram(buffer.end());
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.disableBlend();
        }
    }

    private void renderTextureBatches(List<Texture> textures) {
        BATCH_ORDER.reset();
        try {
            for (Texture texture : textures) {
                var lookup = texture.additiveBlend ? ADDITIVE_BATCHES : ALPHA_BATCHES;
                int nextGroup = BATCH_ORDER.groupCount();
                int group = lookup.putIfAbsent(texture.id, nextGroup);
                BATCH_ORDER.append(group < 0 ? nextGroup : group);
            }
        } finally {
            ALPHA_BATCHES.clear();
            ADDITIVE_BATCHES.clear();
        }
        for (int group = 0; group < BATCH_ORDER.groupCount(); group++) {
            int first = BATCH_ORDER.first(group);
            Texture head = textures.get(first);
            Identifier id = head.id;
            boolean additiveBlend = head.additiveBlend;
            if (additiveBlend) {
                LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
            } else {
                LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
            }
            LegacyRenderSystem.setShaderTexture(0, id);
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
            BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            for (int i = first; i >= 0; i = BATCH_ORDER.next(i)) {
                Texture texture = textures.get(i);
                quadTexture(texture.entry, buffer, texture.x, texture.y, texture.width, texture.height, texture.color);
            }
            BufferRenderer.drawWithGlobalProgram(buffer.end());
        }
    }

    private void renderLineBatches(List<Line> lines) {
        renderLineBatches(lines, null);
    }

    private void renderLineBatches(List<Line> lines, BoxBatch boxes) {
        BufferBuilder buffer = tessellator.get().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        if (!lines.isEmpty() && hasSingleLineWidth(lines)) {
            for (int i = 0; i < lines.size(); i++) {
                Line line = lines.get(i);
                vertexDebugLine(line.entry, buffer, line.start, line.end, line.colorStart, line.colorEnd);
            }
        } else if (!lines.isEmpty()) {
            BATCH_ORDER.reset();
            try {
                for (Line line : lines) {
                    int nextGroup = BATCH_ORDER.groupCount();
                    int group = LINE_BATCHES.putIfAbsent(lineWidthBits(line.width), nextGroup);
                    BATCH_ORDER.append(group < 0 ? nextGroup : group);
                }
            } finally {
                LINE_BATCHES.clear();
            }
            for (int group = 0; group < BATCH_ORDER.groupCount(); group++) {
                for (int i = BATCH_ORDER.first(group); i >= 0; i = BATCH_ORDER.next(i)) {
                    Line line = lines.get(i);
                    vertexDebugLine(line.entry, buffer, line.start, line.end, line.colorStart, line.colorEnd);
                }
            }
        }
        if (boxes != null && !boxes.isEmpty()) {
            boxes.writeOutlines(lastWorldSpaceMatrix, buffer, mc.gameRenderer.getCamera().getCameraPos());
        }
        BufferRenderer.drawWithGlobalProgram(buffer.end());
    }

    private boolean hasSingleLineWidth(List<Line> lines) {
        int first = lineWidthBits(lines.get(0).width);
        for (int i = 1; i < lines.size(); i++) {
            if (lineWidthBits(lines.get(i).width) != first) return false;
        }
        return true;
    }

    private int lineWidthBits(float width) {
        return Float.floatToIntBits(width == 0.0F ? 0.0F : width);
    }

    public void drawShape(BlockPos blockPos, VoxelShape voxelShape, int color, float width) {
        drawShape(blockPos, voxelShape, color, width, true, false);
    }

    public void drawShape(BlockPos blockPos, VoxelShape voxelShape, int color, float width, boolean fill, boolean depth) {
        if (SHAPE_BOXES.size() > 1024) {
            var keys = SHAPE_BOXES.keySet().iterator();
            for (int i = 0; i < 128 && keys.hasNext(); i++) { keys.next(); keys.remove(); }
        }
        List<Box> boxes = SHAPE_BOXES.computeIfAbsent(voxelShape, VoxelShape::getBoundingBoxes);
        int size = boxes.size();
        for (int i = 0; i < size; i++) {
            Box worldBox = boxes.get(i).offset(blockPos);
            if (ProjectionUtil.canSee(worldBox)) {
                drawBox(worldBox, color, width, true, fill, depth);
            }
        }
    }

    public void drawShapeAlternative(BlockPos blockPos, VoxelShape voxelShape, int color, float width, boolean fill, boolean depth) {
        Vec3d vec3d = Vec3d.of(blockPos);
        if (ProjectionUtil.canSee(new Box(blockPos))) {
            if (SHAPE_OUTLINES.size() > 1024) {
                var keys = SHAPE_OUTLINES.keySet().iterator();
                for (int i = 0; i < 128 && keys.hasNext(); i++) { keys.next(); keys.remove(); }
            }
            Pair<List<Box>, List<Line>> pair = SHAPE_OUTLINES.computeIfAbsent(voxelShape, shape -> {
                List<Line> lines = new ArrayList<>();
                shape.forEachEdge((minX, minY, minZ, maxX, maxY, maxZ) ->
                        lines.add(new Line(null, new Vec3d(minX, minY, minZ),
                                new Vec3d(maxX, maxY, maxZ), 0, 0, 0)));
                return new Pair<>(shape.getBoundingBoxes(), lines);
            });
            if (fill) {
                List<Box> left = pair.getLeft();
                int lSize = left.size();
                for (int i = 0; i < lSize; i++) {
                    drawBox(left.get(i).offset(vec3d), color, width, false, true, depth);
                }
            }
            List<Line> right = pair.getRight();
            int rSize = right.size();
            for (int i = 0; i < rSize; i++) {
                Line line = right.get(i);
                drawLine(line.start.add(vec3d), line.end.add(vec3d), color, width, depth);
            }
        }
    }

    public void drawBox(Box box, int color, float width) {
        drawBox(box, color, width, true, true, false);
    }

    public void drawBox(Box box, int color, float width, boolean line, boolean fill, boolean depth) {
        drawBox(null, box, color, width, line, fill, depth) ;
    }

    public void drawBox(MatrixStack.Entry entry, Box box, int color, float width, boolean line, boolean fill, boolean depth) {
        drawBox(entry, box, color, width, line, fill, depth, 0.3F);
    }

    public void drawBlockBox(BlockPos pos, int color, float width) {
        drawBlockBox(pos, color, width, true, true, false);
    }

    public void drawBlockBox(BlockPos pos, int color, float width, boolean line, boolean fill, boolean depth) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        drawBox(x, y, z, x + 1.0D, y + 1.0D, z + 1.0D, color, width, line, fill, depth, 0.3F);
    }

    public void drawBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                        int color, float width, boolean line, boolean fill, boolean depth, float fillAlpha) {
        double x1 = minX - 1e-3;
        double y1 = minY - 1e-3;
        double z1 = minZ - 1e-3;
        double x2 = maxX + 1e-3;
        double y2 = maxY + 1e-3;
        double z2 = maxZ + 1e-3;
        if (fill) {
            int fillColor = ColorUtil.multAlpha(color, fillAlpha);
            (depth ? BOX_FILLS_DEPTH : BOX_FILLS).add(x1, y1, z1, x2, y2, z2, fillColor);
        }
        if (line) {
            (depth ? BOX_LINES_DEPTH : BOX_LINES).add(x1, y1, z1, x2, y2, z2, color);
        }
    }

    public void drawBox(MatrixStack.Entry entry, Box box, int color, float width, boolean line, boolean fill, boolean depth,
                        float fillAlpha) {
        if (entry == null) {
            drawBox(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ,
                    color, width, line, fill, depth, fillAlpha);
            return;
        }
        box = box.expand(1e-3);

        double x1 = box.minX;
        double y1 = box.minY;
        double z1 = box.minZ;
        double x2 = box.maxX;
        double y2 = box.maxY;
        double z2 = box.maxZ;

        Vec3d p000 = new Vec3d(x1, y1, z1);
        Vec3d p100 = new Vec3d(x2, y1, z1);
        Vec3d p101 = new Vec3d(x2, y1, z2);
        Vec3d p001 = new Vec3d(x1, y1, z2);
        Vec3d p010 = new Vec3d(x1, y2, z1);
        Vec3d p110 = new Vec3d(x2, y2, z1);
        Vec3d p111 = new Vec3d(x2, y2, z2);
        Vec3d p011 = new Vec3d(x1, y2, z2);

        if (fill) {
            int fillColor = ColorUtil.multAlpha(color, fillAlpha);
            drawQuad(entry, p000, p100, p101, p001, fillColor, depth);
            drawQuad(entry, p000, p010, p110, p100, fillColor, depth);
            drawQuad(entry, p100, p110, p111, p101, fillColor, depth);
            drawQuad(entry, p001, p101, p111, p011, fillColor, depth);
            drawQuad(entry, p000, p001, p011, p010, fillColor, depth);
            drawQuad(entry, p010, p011, p111, p110, fillColor, depth);
        }

        if (line) {
            drawLine(entry, p000, p100, color, color, width, depth);
            drawLine(entry, p100, p101, color, color, width, depth);
            drawLine(entry, p101, p001, color, color, width, depth);
            drawLine(entry, p001, p000, color, color, width, depth);
            drawLine(entry, p001, p011, color, color, width, depth);
            drawLine(entry, p000, p010, color, color, width, depth);
            drawLine(entry, p101, p111, color, color, width, depth);
            drawLine(entry, p100, p110, color, color, width, depth);
            drawLine(entry, p010, p110, color, color, width, depth);
            drawLine(entry, p110, p111, color, color, width, depth);
            drawLine(entry, p111, p011, color, color, width, depth);
            drawLine(entry, p011, p010, color, color, width, depth);
        }
    }

    public void vertexLine(MatrixStack matrices, VertexConsumer buffer, Vec3d start, Vec3d end, int startColor, int endColor) {
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        start = start.subtract(cameraPos);
        end = end.subtract(cameraPos);
        vertexLine(matrices.peek(), buffer, start.toVector3f(), end.toVector3f(), startColor, endColor);
    }

    public void vertexLine(MatrixStack.Entry entry, VertexConsumer buffer, Vec3d start, Vec3d end, int startColor, int endColor) {
        if (entry == null) {
            entry = lastWorldSpaceMatrix;
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            start = start.subtract(cameraPos);
            end = end.subtract(cameraPos);
        }
        vertexLine(entry, buffer, start.toVector3f(), end.toVector3f(), startColor, endColor);
    }

    public void vertexLine(MatrixStack.Entry entry, VertexConsumer buffer, Vector3f start, Vector3f end, int startColor, int endColor) {
        if (entry == null) entry = lastWorldSpaceMatrix;
        Vector3f vec = getNormal(start, end);
        buffer.vertex(entry, start).color(startColor).normal(entry, vec);
        buffer.vertex(entry, end).color(endColor).normal(entry, vec);
    }

    private void vertexDebugLine(MatrixStack.Entry entry, VertexConsumer buffer, Vec3d start, Vec3d end, int startColor, int endColor) {
        Vec3d origin = Vec3d.ZERO;
        if (entry == null) {
            entry = lastWorldSpaceMatrix;
            origin = mc.gameRenderer.getCamera().getCameraPos();
        }
        vertexPosition(entry, buffer, start, origin, startColor);
        vertexPosition(entry, buffer, end, origin, endColor);
    }

    public void vertexQuad(MatrixStack.Entry entry, VertexConsumer buffer, Vec3d vec1, Vec3d vec2, Vec3d vec3, Vec3d vec4, int color) {
        Vec3d origin = Vec3d.ZERO;
        if (entry == null) {
            entry = lastWorldSpaceMatrix;
            origin = mc.gameRenderer.getCamera().getCameraPos();
        }
        vertexPosition(entry, buffer, vec1, origin, color);
        vertexPosition(entry, buffer, vec2, origin, color);
        vertexPosition(entry, buffer, vec3, origin, color);
        vertexPosition(entry, buffer, vec4, origin, color);
    }

    private void vertexPosition(MatrixStack.Entry entry, VertexConsumer buffer, Vec3d position, Vec3d origin, int color) {
        buffer.vertex(entry, (float) (position.x - origin.x), (float) (position.y - origin.y),
                (float) (position.z - origin.z)).color(color);
    }

    public void vertexQuad(MatrixStack.Entry entry, VertexConsumer buffer, Vector3f vec1, Vector3f vec2, Vector3f vec3, Vector3f vec4, int color) {
        if (entry == null) entry = lastWorldSpaceMatrix;
        buffer.vertex(entry, vec1).color(color);
        buffer.vertex(entry, vec2).color(color);
        buffer.vertex(entry, vec3).color(color);
        buffer.vertex(entry, vec4).color(color);
    }

    private void vertexGradientQuad(MatrixStack.Entry entry, VertexConsumer buffer, Vec3d vec1, Vec3d vec2, Vec3d vec3, Vec3d vec4,
                                    int color1, int color2, int color3, int color4) {
        Vec3d origin = Vec3d.ZERO;
        if (entry == null) {
            entry = lastWorldSpaceMatrix;
            origin = mc.gameRenderer.getCamera().getCameraPos();
        }

        vertexPosition(entry, buffer, vec1, origin, color1);
        vertexPosition(entry, buffer, vec2, origin, color2);
        vertexPosition(entry, buffer, vec3, origin, color3);
        vertexPosition(entry, buffer, vec4, origin, color4);
    }

    public void quadTexture(MatrixStack.Entry entry, BufferBuilder buffer, float x, float y, float width, float height, Vector4i color) {
        buffer.vertex(entry, x, y + height, 0).texture(0, 0).color(color.x);
        buffer.vertex(entry, x + width, y + height, 0).texture(0, 1).color(color.y);
        buffer.vertex(entry, x + width, y, 0).texture(1, 1).color(color.w);
        buffer.vertex(entry, x, y, 0).texture(1, 0).color(color.z);
    }

    public @NotNull Vector3f getNormal(Vector3f start, Vector3f end) {
        Vector3f normal = new Vector3f(start).sub(end);
        float sqrt = MathHelper.sqrt(normal.lengthSquared());
        return normal.div(sqrt);
    }

    private final Identifier SKULL_GLOW = Identifier.of("recoin", "textures/targetesp/glow.png");
    private final Identifier[] SKULL_FILLS = {Identifier.of("recoin", "textures/targetesp/skull_0_fill.png"),
            Identifier.of("recoin", "textures/targetesp/skull_1_fill.png"), Identifier.of("recoin", "textures/targetesp/skull_2_fill.png")};
    private final Identifier[] SKULL_LINES = {Identifier.of("recoin", "textures/targetesp/skull_0_line.png"),
            Identifier.of("recoin", "textures/targetesp/skull_1_line.png"), Identifier.of("recoin", "textures/targetesp/skull_2_line.png")};
    private final float[] skullStages = new float[3];
    private long skullStageTime;

    public void drawSkull(MatrixStack matrices, LivingEntity target, float anim, int baseColor) {
        drawSkull(matrices, target, anim, baseColor, MathHelper.clamp(target == null ? 0.0F : target.hurtTime / 10.0F, 0.0F, 1.0F));
    }

    public void drawSkull(MatrixStack matrices, LivingEntity target, float anim, int baseColor, float red) {
        if (target == null || anim <= 0.004F) return;
        long now = System.currentTimeMillis();
        float dt = Math.min(now - skullStageTime, 100L) / 1000.0F;
        skullStageTime = now;
        float health = target.getHealth() + target.getAbsorptionAmount();
        int stage = health < 8.0F ? 2 : health < 13.0F ? 1 : 0;
        for (int i = 0; i < skullStages.length; i++) {
            skullStages[i] = MathHelper.clamp(skullStages[i] + (i == stage ? dt : -dt) * 4.0F, 0.0F, 1.0F);
        }
        int color = ColorUtil.overCol(baseColor, 0xFFFF4040, MathHelper.clamp(red, 0.0F, 1.0F));
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d center = MathUtil.interpolate(target).add(0.0D, target.getHeight() * 0.55D, 0.0D).subtract(camera.getCameraPos());
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        Quaternionf rotation = camera.getRotation();

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.depthMask(false);
        float pulse = 1.0F + 0.035F * (float) Math.sin(now / 320.0D);
        float half = 0.44F * pulse;
        int lineColor = ColorUtil.overCol(color, 0xFFFFFFFF, 0.22F);

        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        skullBillboard(matrix, rotation, center, SKULL_GLOW, 0.78F * pulse, ColorUtil.multAlpha(color, 0.26F * anim));
        for (int i = 0; i < SKULL_LINES.length; i++) {
            float weight = anim * skullStages[i];
            if (weight <= 0.004F) continue;
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
            LegacyRenderSystem.setShaderTexture(0, SKULL_LINES[i]);
            BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            skullQuad(buffer, matrix, rotation, center, half * 1.07F, ColorUtil.multAlpha(color, 0.22F * weight));
            skullQuad(buffer, matrix, rotation, center, half * 1.14F, ColorUtil.multAlpha(color, 0.10F * weight));
            BufferRenderer.drawWithGlobalProgram(buffer.end());
        }
        LegacyRenderSystem.defaultBlendFunc();
        for (int i = 0; i < SKULL_FILLS.length; i++) {
            float weight = anim * skullStages[i];
            if (weight <= 0.004F) continue;
            skullBillboard(matrix, rotation, center, SKULL_FILLS[i], half, ColorUtil.multAlpha(color, 0.30F * weight));
            skullBillboard(matrix, rotation, center, SKULL_LINES[i], half, ColorUtil.multAlpha(lineColor, 0.92F * weight));
        }
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.enableCull();
    }

    private void skullBillboard(Matrix4f matrix, Quaternionf rotation, Vec3d center, Identifier texture, float half, int color) {
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        LegacyRenderSystem.setShaderTexture(0, texture);
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        skullQuad(buffer, matrix, rotation, center, half, color);
        BufferRenderer.drawWithGlobalProgram(buffer.end());
    }

    private void skullQuad(BufferBuilder buffer, Matrix4f matrix, Quaternionf rotation, Vec3d center, float half, int color) {
        skullVertex(buffer, matrix, rotation, center, -half, -half, 0, 1, color);
        skullVertex(buffer, matrix, rotation, center, -half, half, 0, 0, color);
        skullVertex(buffer, matrix, rotation, center, half, half, 1, 0, color);
        skullVertex(buffer, matrix, rotation, center, half, -half, 1, 1, color);
    }

    private void skullVertex(BufferBuilder buffer, Matrix4f matrix, Quaternionf rotation, Vec3d center,
                             float x, float y, float u, float v, int color) {
        Vector3f offset = rotation.transform(EFFECT_VECTOR.set(x, y, 0.0F));
        buffer.vertex(matrix, (float) center.x + offset.x, (float) center.y + offset.y, (float) center.z + offset.z)
                .texture(u, v).color(color);
    }

    public void drawCube(MatrixStack matrices, LivingEntity lastTarget, float anim, float red, float scale, int glowPasses) {
        float fade = smoothTargetFade(anim);
        float size = 1.2F * scale;

        Camera camera = mc.gameRenderer.getCamera();
        Vec3d vec = MathUtil.interpolate(lastTarget).subtract(camera.getCameraPos());

        matrices.push();
        matrices.translate(vec.x, vec.y + lastTarget.getBoundingBox().getLengthY() * 0.5, vec.z);
        matrices.multiply(camera.getRotation());
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathUtil.interpolate(prevEspValue, espValue)));
        MatrixStack.Entry entry = matrices.peek().copy();
        Vector4i baseColor = ColorUtil.multDark(ColorUtil.multRedAndAlpha(new Vector4i(ColorUtil.fade(90), ColorUtil.fade(0), ColorUtil.fade(180), ColorUtil.fade(270)), 1 + red * 10, fade), fade);
        Vector4i glowColor = ColorUtil.multDark(ColorUtil.multRedAndAlpha(new Vector4i(ColorUtil.fade(90), ColorUtil.fade(0), ColorUtil.fade(180), ColorUtil.fade(270)), 1 + red * 10, 0.34F * fade), fade);
        for (int i = 0; i < glowPasses; i++) {
            Render3DUtil.drawTextureAdditive(entry, targetCube, -size / 2, -size / 2, size, size, glowColor, false);
        }
        Render3DUtil.drawTextureAdditive(entry, targetCube, -size / 2, -size / 2, size, size, baseColor, false);
        matrices.pop();
    }

    public void drawGhosts(MatrixStack matrices, LivingEntity lastTarget, float anim, float red, float speed) {
        drawGhosts(matrices, lastTarget, anim, red, speed, false);
    }

    public void drawGhosts(MatrixStack matrices, LivingEntity lastTarget, float anim, float red, float speed, boolean redGhosts) {
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d vec = MathUtil.interpolate(lastTarget).subtract(camera.getCameraPos());
        double iAge = MathUtil.interpolate(mc.player.age - 1, mc.player.age);
        float halfHeight = lastTarget.getHeight() / 2 + 0.1F;
        float width = lastTarget.getWidth();
        float fade = smoothTargetFade(anim);
        int length = 10;
        Vector4i[] colors = new Vector4i[length];
        for (int i = 0; i < length; i++) {
            float progress = (i + 1.0F) / length;
            int color = ColorUtil.multRedAndAlpha(redGhosts ? 0xFFFF2424 : ColorUtil.fade(90 + i * 9),
                    1.0F + red * 10.0F, 0.45F * fade * progress * progress);
            colors[i] = new Vector4i(color);
        }

        for (int j = 0; j < 3; j++) {
            for (int i = 0; i <= length; i++) {
                double radians = Math.toRadians(((i / 2F + iAge * speed) * length + (j * 120)) % (length * 360));
                double sinQuad = Math.sin(Math.toRadians(iAge * 2.5f * speed + i * (j + halfHeight)) * 2) / 2;

                MatrixStack.Entry entry = matrices.peek().copy();
                entry.translate((float) (vec.x + Math.cos(radians) * width), (float) (vec.y + halfHeight + sinQuad),
                        (float) (vec.z + Math.sin(radians) * width));
                entry.rotate(camera.getRotation());
                if (i == length) {
                    drawGhostGlow(entry, 0.46F, fade, red, redGhosts);
                } else {
                    float size = 0.16F + 0.17F * i / length;
                    drawTextureAdditive(entry, bloom, -size / 2, -size / 2, size, size, colors[i], false);
                }
            }
        }
    }

    public void drawGhostGlow(MatrixStack matrices, Matrix4f billboard, float size, float opacity, float hurt, boolean redGhosts) {
        MatrixStack.Entry entry = matrices.peek().copy();
        entry.getPositionMatrix().set(billboard);
        drawGhostGlow(entry, size, opacity, hurt, redGhosts);
    }

    private void drawGhostGlow(MatrixStack.Entry entry, float size, float opacity, float hurt, boolean redGhosts) {
        if (opacity <= 0.0F) return;
        float warmth = redGhosts ? 1.0F : MathHelper.clamp(hurt, 0.0F, 1.0F);
        int halo = ColorUtil.overCol(0xFF66DCFF, 0xFFFF3838, warmth);
        int core = ColorUtil.overCol(0xFFF2FCFF, 0xFFFFB0B0, warmth);
        drawGhostGlowLayer(entry, size * 2.2F, ColorUtil.replAlpha(halo, opacity * 0.24F));
        drawGhostGlowLayer(entry, size * 1.32F, ColorUtil.replAlpha(halo, opacity * 0.52F));
        drawGhostGlowLayer(entry, size * 0.82F, ColorUtil.replAlpha(core, opacity));
    }

    private void drawGhostGlowLayer(MatrixStack.Entry entry, float size, int color) {
        drawTextureAdditive(entry, glow, -size / 2, -size / 2, size, size, new Vector4i(color), false);
    }

    private final TargetScanPipeline targetScanPipeline = new TargetScanPipeline();

    public void closeTargetScan() {
        targetScanPipeline.close();
    }

    private int targetPulseColor(float phaseDegrees, float hit) {
        int accent = ColorUtil.getClientColor();
        int accentLight = ColorUtil.overCol(accent, 0xFFFFFFFF, 0.45F);
        float pulse = (float) (Math.sin(System.currentTimeMillis() / 700.0D + Math.toRadians(phaseDegrees)) + 1.0D) / 2.0F;
        return ColorUtil.overCol(ColorUtil.overCol(accent, accentLight, pulse), 0xFFFF4040, MathHelper.clamp(hit, 0.0F, 1.0F));
    }

    public void drawTargetScan(MatrixStack matrices, LivingEntity target, float anim, float red) {
        if (matrices == null || target == null || anim <= 0.0F) return;

        Vec3d pos = MathUtil.interpolate(target).subtract(mc.gameRenderer.getCamera().getCameraPos());
        float height = target.getHeight();
        float radius = target.getWidth() * 0.75F + 0.2F;
        float scanHeight = height - 0.25F;
        long now = System.currentTimeMillis();
        float angle = (float) (now % 2200L) / 2200.0F * (float) (Math.PI * 2.0D);
        float progress = 0.5F + 0.5F * MathHelper.sin(angle);
        float direction = MathHelper.cos(angle) >= 0.0F ? 1.0F : -1.0F;
        float velocity = Math.abs(MathHelper.cos(angle));
        float bandY = (float) pos.y + 0.12F + scanHeight * progress;
        float time = (float) (now % 3600000L) / 1000.0F;
        if (worldMatricesCaptured) {
            scanInvMvp.set(worldProjMat).mul(worldViewMat);
        } else {
            mc.gameRenderer.getCamera().getRotation().conjugate(scanViewRotation);
            scanInvMvp.set(lastProjMat).rotate(scanViewRotation);
        }
        scanInvMvp.mul(matrices.peek().getPositionMatrix()).invert();

        targetScanPipeline.draw(scanInvMvp, (float) pos.x, (float) pos.y, (float) pos.z, radius,
                bandY, direction, velocity, time,
                (float) pos.y - 0.05F, (float) pos.y - 0.1F + height + 0.3F,
                MathHelper.clamp(anim, 0.0F, 1.0F), targetPulseColor(0.0F, red));
    }

    public void drawGhosts2(MatrixStack matrices, LivingEntity target, float anim, float red, float speed) {
        drawGhosts2(matrices, target, anim, red, speed, false);
    }

    public void drawGhosts2(MatrixStack matrices, LivingEntity target, float anim, float red, float speed, boolean redGhosts) {
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d center = MathUtil.interpolate(target).subtract(camera.getCameraPos())
                .add(0.0D, target.getHeight() / 2.0D, 0.0D);
        float fade = easeOutCubic(smoothTargetFade(anim));
        if (fade <= 0.01F) return;

        double time = System.currentTimeMillis() * 0.001D * speed;
        double height = target.getHeight();
        int haloColor = redGhosts ? 0xFFFF2424 : ColorUtil.multRed(ColorUtil.getClientColor(), 1.0F + red * 10.0F);
        float haloAlphaLimit = redGhosts ? 0.42F : 0.35F;
        int segments = GHOST_SEGMENTS;
        double tailSpan = Math.PI * 0.6D;
        double headCut = 1.0D - fade;
        float baseScale = 0.16F * Math.max(0.2F, fade);

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShaderTexture(0, bloom);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        BufferBuilder builder = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        Matrix4f base = matrices.peek().getPositionMatrix();
        Quaternionf cameraRotation = camera.getRotation();

        for (int orbit = 0; orbit < 3; orbit++) {
            double yOffset = switch (orbit) {
                case 0 -> -height * 0.35D + 0.15D;
                case 2 -> height * 0.45D - 0.15D;
                default -> 0.0D;
            };
            double headAngle = (time + GHOST_PHASES[orbit]) * Math.PI * 2.0D;
            for (int segment = 0; segment < segments; segment++) {
                double s = segment / (double) (segments - 1);
                if (s < headCut - 0.002D) continue;
                double reveal = MathHelper.clamp((s - (headCut - 0.002D)) / 0.002D, 0.0D, 1.0D);
                double angle = headAngle - s * tailSpan;
                double radius = GHOST_RADII[orbit] * (1.0D - 0.06D * s)
                        + 0.10D * Math.sin(angle * 1.45D + orbit);
                double x = Math.cos(angle) * radius;
                double z = Math.sin(angle) * radius;
                double y = yOffset + 0.12D * Math.sin(angle * 1.25D + orbit * 0.6D);
                float headSize = orbit == 1 ? 1.10F : 1.0F;
                float size = (float) (baseScale * (0.002D + (headSize - 0.002D) * GHOST_STRENGTH_SIZE[segment]));
                float whiteAlpha = (float) (0.42D * fade * GHOST_STRENGTH_WHITE[segment] * reveal);
                float colorAlpha = (float) (haloAlphaLimit * fade * GHOST_STRENGTH_COLOR[segment] * reveal);
                if (whiteAlpha < 0.001F && colorAlpha < 0.001F) continue;

                Matrix4f matrix = EFFECT_MATRIX.set(base)
                        .translate((float) (center.x + x), (float) (center.y + y), (float) (center.z + z))
                        .rotate(cameraRotation);
                if (segment == 0) {
                    drawGhostGlow(matrices, matrix, size * 2.55F, (float) (fade * reveal), red, redGhosts);
                    continue;
                }
                float whiteSize = size * 0.8F;
                float haloSize = size * 1.34F;
                drawImmediateImage(matrix, builder, -whiteSize, -whiteSize, 0.0D,
                        whiteSize * 2.0F, whiteSize * 2.0F,
                        ColorUtil.getColor(255, 255, 255, Math.round(whiteAlpha * 255.0F)));
                drawImmediateImage(matrix, builder, -haloSize, -haloSize, 0.0D,
                        haloSize * 2.0F, haloSize * 2.0F,
                        ColorUtil.replAlpha(haloColor, colorAlpha));
            }
        }

        var trail = builder.endNullable();
        if (trail != null) BufferRenderer.drawWithGlobalProgram(trail);
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();
    }

    public void drawGlowRing(MatrixStack matrices, LivingEntity lastTarget, float anim, float red) {
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d vec = MathUtil.interpolate(lastTarget).subtract(camera.getCameraPos());
        float fade = easeOutCubic(smoothTargetFade(anim));
        float radius = lastTarget.getWidth() * 0.7F;
        float height = lastTarget.getHeight();
        double step = MathUtil.interpolate(circleStep - 0.15F, circleStep);
        double headY = Math.abs(Math.sin(step)) * height;
        double tailY = Math.abs(Math.sin(step - 0.4)) * height;
        int color = ColorUtil.multRed(ColorUtil.getClientColor(), 1.0F + red * 10.0F);

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShaderTexture(0, bloom);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        BufferBuilder builder = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

        int totalPoints = 80;
        int tailSegments = 6;
        float headSize = 0.12F;
        float tailSize = 0.075F;

        for (int i = 0; i < totalPoints; i++) {
            double angle = Math.PI * 2.0 * i / totalPoints;
            float x = (float) (Math.cos(angle) * radius);
            float z = (float) (Math.sin(angle) * radius);

            matrices.push();
            matrices.translate(vec.x + x, vec.y + headY, vec.z + z);
            matrices.multiply(camera.getRotation());
            drawImmediateImage(matrices, builder, -headSize / 2.0, -headSize / 2.0, 0.0, headSize, headSize,
                    ColorUtil.multAlpha(color, fade));
            matrices.pop();

            for (int tail = 1; tail <= tailSegments; tail++) {
                float progress = (float) tail / (tailSegments + 1);
                double currentY = headY + (tailY - headY) * progress;
                float alpha = fade * (1.0F - progress) * 0.78F;

                matrices.push();
                matrices.translate(vec.x + x, vec.y + currentY, vec.z + z);
                matrices.multiply(camera.getRotation());
                drawImmediateImage(matrices, builder, -tailSize / 2.0, -tailSize / 2.0, 0.0, tailSize, tailSize,
                        ColorUtil.multAlpha(color, alpha));
                matrices.pop();
            }
        }

        BufferRenderer.drawWithGlobalProgram(builder.end());
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();
    }

    private void renderTargetCrystal(MatrixStack matrices, BufferBuilder buffer, float x, float y, float z, float size, int color) {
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

    private float smoothTargetFade(float anim) {
        float fade = MathHelper.clamp(anim, 0.0F, 1.0F);
        return fade * fade * (3.0F - 2.0F * fade);
    }

    private float easeOutCubic(float x) {
        return 1.0F - (float) Math.pow(1.0F - MathHelper.clamp(x, 0.0F, 1.0F), 3.0);
    }

    private void drawImmediateImage(MatrixStack matrices, BufferBuilder builder, double x, double y, double z, double width, double height, int color) {
        drawImmediateImage(matrices.peek().getPositionMatrix(), builder, x, y, z, width, height, color);
    }

    private void drawImmediateImage(Matrix4f matrix, BufferBuilder builder, double x, double y, double z, double width, double height, int color) {
        builder.vertex(matrix, (float) x, (float) (y + height), (float) z).texture(0.0F, 1.0F).color(color);
        builder.vertex(matrix, (float) (x + width), (float) (y + height), (float) z).texture(1.0F, 1.0F).color(color);
        builder.vertex(matrix, (float) (x + width), (float) y, (float) z).texture(1.0F, 0.0F).color(color);
        builder.vertex(matrix, (float) x, (float) y, (float) z).texture(0.0F, 0.0F).color(color);
    }

    private float espValue = 1f,espSpeed = 1f, prevEspValue, circleStep, prevCrystalEspValue, crystalEspValue, circleHitValue;
    private int targetEspUpdateAge = Integer.MIN_VALUE;
    private boolean flipSpeed;
    private double circleSmoothY;
    private double circleSmoothY2;
    private double crystalCircleY = Double.NaN;
    private double crystalCircleOffset;
    private long crystalCircleFrameTime;
    private double blackFlashPhase;
    private long blackFlashLastTime;

    public void updateTargetEsp() {
        if (mc.player != null) {
            if (targetEspUpdateAge == mc.player.age) {
                return;
            }
            targetEspUpdateAge = mc.player.age;
        }

        prevEspValue = espValue;
        prevCrystalEspValue = crystalEspValue;
        espValue += espSpeed;
        crystalEspValue += 8.0F;
        if (espSpeed > 25) flipSpeed = true;
        if (espSpeed < -25) flipSpeed = false;
        espSpeed = flipSpeed ? espSpeed - 0.5f : espSpeed + 0.5f;
        circleStep += 0.15f;
    }

    public void resetCircleSmoothing() {
        circleSmoothY = 0.0D;
        circleSmoothY2 = 0.0D;
        crystalCircleY = Double.NaN;
        crystalCircleOffset = 0.0D;
        crystalCircleFrameTime = 0L;
        circleHitValue = 0.0F;
        blackFlashLastTime = 0L;
    }

    public void drawLine(MatrixStack.Entry entry, double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int color, float width, boolean depth) {
        drawLine(entry, new Vec3d(minX, minY, minZ), new Vec3d(maxX, maxY, maxZ), color, color, width, depth);
    }

    public void drawLine(Vec3d start, Vec3d end, int color, float width, boolean depth) {
        drawLine(null, start, end, color, color, width, depth);
    }

    public void drawLine(MatrixStack.Entry entry, Vec3d start, Vec3d end, int colorStart, int colorEnd, float width, boolean depth) {
        Line line = new Line(entry, start, end, colorStart, colorEnd, width);
        if (depth) LINE_DEPTH.add(line); else LINE.add(line);
    }

    public void drawLineGradient(Vec3d start, Vec3d end, int colorStart, int colorEnd, float width, boolean depth) {
        drawLine(null, start, end, colorStart, colorEnd, width, depth);
    }

    private void renderLightningSegments(List<LightningSegment> segments, boolean depth) {
        if (segments.isEmpty()) {
            return;
        }

        Shader shader = getLightningShader();
        if (shader == null) {
            return;
        }

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.disableCull();
        if (depth) {
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
            LegacyRenderSystem.depthMask(false);
        } else {
            LegacyRenderSystem.disableDepthTest();
        }
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);

        shader.bind();
        shader.setUniformMatrix4f("ModelViewMat", lastWorldSpaceMatrix.getPositionMatrix());
        shader.setUniformMatrix4f("ProjMat", lastProjMat);
        shader.setUniform1f("Time", System.nanoTime() / 1_000_000_000.0F);

        BATCH_ORDER.reset();
        try {
            for (LightningSegment segment : segments) {
                long key = ((long) segment.color << 32) | Integer.toUnsignedLong(Float.floatToIntBits(segment.coreStrength));
                int nextGroup = BATCH_ORDER.groupCount();
                int group = LIGHTNING_BATCHES.putIfAbsent(key, nextGroup);
                BATCH_ORDER.append(group < 0 ? nextGroup : group);
            }
        } finally {
            LIGHTNING_BATCHES.clear();
        }
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        for (int group = 0; group < BATCH_ORDER.groupCount(); group++) {
            int first = BATCH_ORDER.first(group);
            LightningSegment head = segments.get(first);
            int color = head.color;
            shader.bind();
            shader.setUniform4f("Color",
                    ColorUtil.red(color) / 255.0F,
                    ColorUtil.green(color) / 255.0F,
                    ColorUtil.blue(color) / 255.0F,
                    ColorUtil.alpha(color) / 255.0F);
            shader.setUniform1f("CoreStrength", head.coreStrength);
            BufferBuilder buffer = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION);
            for (int i = first; i >= 0; i = BATCH_ORDER.next(i)) {
                LightningSegment segment = segments.get(i);
                vertexLightningQuad(buffer, segment, cameraPos);
            }
            shader.bind();
            BufferRenderer.draw(buffer.end());
        }
        shader.unbind();

        if (depth) {
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.depthFunc(GL11.GL_LESS);
        } else {
            LegacyRenderSystem.enableDepthTest();
        }
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.disableBlend();
    }

    private Shader getLightningShader() {
        if (lightningShader != null || lightningShaderFailed) {
            return lightningShader;
        }
        try {
            lightningShader = new Shader("targetesp", "lightning");
        } catch (RuntimeException exception) {
            lightningShaderFailed = true;
        }
        return lightningShader;
    }

    private void vertexLightningQuad(BufferBuilder buffer, LightningSegment segment, Vec3d cameraPos) {
        Vec3d middle = segment.start.add(segment.end).multiply(0.5D);
        Vec3d direction = segment.end.subtract(segment.start).normalize();
        Vec3d view = cameraPos.subtract(middle).normalize();
        Vec3d side = direction.crossProduct(view);
        if (side.lengthSquared() < 1.0E-6D) {
            side = new Vec3d(0.0D, 1.0D, 0.0D);
        }
        side = side.normalize().multiply(segment.width);

        Vec3d start = segment.start;
        Vec3d end = segment.end;
        buffer.vertex((float) (start.x - side.x - cameraPos.x), (float) (start.y - side.y - cameraPos.y), (float) (start.z - side.z - cameraPos.z));
        buffer.vertex((float) (start.x + side.x - cameraPos.x), (float) (start.y + side.y - cameraPos.y), (float) (start.z + side.z - cameraPos.z));
        buffer.vertex((float) (end.x + side.x - cameraPos.x), (float) (end.y + side.y - cameraPos.y), (float) (end.z + side.z - cameraPos.z));
        buffer.vertex((float) (end.x - side.x - cameraPos.x), (float) (end.y - side.y - cameraPos.y), (float) (end.z - side.z - cameraPos.z));
    }

    public void drawAdditiveLineGradient(Vec3d start, Vec3d end, int colorStart, int colorEnd, float width, boolean depth) {
        Line line = new Line(null, start, end, colorStart, colorEnd, width);
        if (depth) ADDITIVE_LINE_DEPTH.add(line); else ADDITIVE_LINE.add(line);
    }

    public void drawQuad(Vec3d x, Vec3d y, Vec3d w, Vec3d z, int color, boolean depth) {
        drawQuad(null,x,y,w,z,color,depth);
    }

    public void drawGradientQuad(Vec3d x, Vec3d y, Vec3d w, Vec3d z, int colorX, int colorY, int colorW, int colorZ, boolean depth) {
        GradientQuad quad = new GradientQuad(null, x, y, w, z, colorX, colorY, colorW, colorZ);
        if (depth) GRADIENT_QUAD_DEPTH.add(quad); else GRADIENT_QUAD.add(quad);
    }
    public void drawFOV(MatrixStack stack, net.minecraft.entity.player.PlayerEntity player, float range, float fov, int color) {
        if (fov <= 0) return;

        float radius = (float) (range * Math.tan(Math.toRadians(fov / 2.0)));

        Vec3d lookVec = player.getRotationVec(1.0F).multiply(range);
        Vec3d center = player.getEyePos().add(lookVec);

        Vec3d up = new Vec3d(0, 1, 0);
        Vec3d right = lookVec.crossProduct(up).normalize();
        if (right.lengthSquared() == 0) {
            right = new Vec3d(1, 0, 0);
        }
        up = right.crossProduct(lookVec).normalize();

        int segments = 64;
        for (int i = 0; i < segments; i++) {
            double angle = Math.toRadians((i * 360.0) / segments);
            double nextAngle = Math.toRadians(((i + 1) * 360.0) / segments);

            Vec3d p1 = center.add(right.multiply(Math.cos(angle) * radius))
                    .add(up.multiply(Math.sin(angle) * radius));
            Vec3d p2 = center.add(right.multiply(Math.cos(nextAngle) * radius))
                    .add(up.multiply(Math.sin(nextAngle) * radius));

            drawLine(p1, p2, color, 2.0F, true);
        }
    }

    public void drawQuad(MatrixStack.Entry entry, Vec3d x, Vec3d y, Vec3d w, Vec3d z, int color, boolean depth) {
        Quad quad = new Quad(entry, x, y, w, z, color);
        if (depth) QUAD_DEPTH.add(quad); else QUAD.add(quad);
    }

    public void drawCircle(MatrixStack matrix, LivingEntity targetEntity, float anim, float red, int baseColor1, int baseColor2) {
        double cs = MathUtil.interpolate(circleStep - 0.17F, circleStep);
        Vec3d target = MathUtil.interpolate(targetEntity);
        boolean canSee = false;

        circleHitValue = 0.0F;
        float hitEffect = 0.0F;
        float distanceMultiplier = 0.84F;
        int size = 240;

        float entityWidth = targetEntity.getWidth() * distanceMultiplier;
        float entityHeight = targetEntity.getHeight();
        double targetY = smoothCircleSin(cs) * entityHeight;
        double targetY2 = smoothCircleSin(cs - 0.35D) * entityHeight;

        circleSmoothY = lerp(circleSmoothY, targetY, 0.15D);
        circleSmoothY2 = lerp(circleSmoothY2, targetY2, 0.13D);

        float hitTint = hitEffect * hitEffect * (3.0F - 2.0F * hitEffect);
        int hitRed = ColorUtil.getColor(255, 62, 70, 255);
        int color1 = ColorUtil.overCol(baseColor1, hitRed, hitTint);
        int color2 = ColorUtil.overCol(baseColor2, hitRed, hitTint);

        for (int i = 0; i < size; i++) {
            float t = (float) i / size;
            float tNext = (float) ((i + 1) % size) / size;

            float gradientT = (float) (0.5D - 0.5D * Math.cos(t * Math.PI * 2.0D));
            float gradientTNext = (float) (0.5D - 0.5D * Math.cos(tNext * Math.PI * 2.0D));

            int currentColor = ColorUtil.overCol(color1, color2, gradientT);
            int nextColor = ColorUtil.overCol(color1, color2, gradientTNext);
            int brightCurrentColor = ColorUtil.multBright(currentColor, 0.96F);
            int brightNextColor = ColorUtil.multBright(nextColor, 0.96F);

            float movingAlpha = 0.7445F * anim;
            float middleAlpha = movingAlpha * 0.50F;
            int movingColor = ColorUtil.multAlpha(brightCurrentColor, movingAlpha);
            int movingColorNext = ColorUtil.multAlpha(brightNextColor, movingAlpha);
            int middleColor = ColorUtil.multAlpha(brightCurrentColor, middleAlpha);
            int middleColorNext = ColorUtil.multAlpha(brightNextColor, middleAlpha);
            int farColor = ColorUtil.multAlpha(brightCurrentColor, 0.0F);
            int farColorNext = ColorUtil.multAlpha(brightNextColor, 0.0F);

            Vec3d cosSin = MathUtil.cosSin(i, size, entityWidth);
            Vec3d nextCosSin = MathUtil.cosSin((i + 1) % size, size, entityWidth);

            Vec3d circlePoint = target.add(cosSin.x, circleSmoothY, cosSin.z);
            Vec3d trailPoint = target.add(cosSin.x, circleSmoothY2, cosSin.z);
            Vec3d nextCirclePoint = target.add(nextCosSin.x, circleSmoothY, nextCosSin.z);
            Vec3d nextTrailPoint = target.add(nextCosSin.x, circleSmoothY2, nextCosSin.z);
            Vec3d middlePoint = circlePoint.lerp(trailPoint, 0.5D);
            Vec3d nextMiddlePoint = nextCirclePoint.lerp(nextTrailPoint, 0.5D);

            drawGradientQuad(circlePoint, nextCirclePoint, nextMiddlePoint, middlePoint,
                    movingColor, movingColorNext, middleColorNext, middleColor, canSee);
            drawGradientQuad(middlePoint, nextMiddlePoint, nextTrailPoint, trailPoint,
                    middleColor, middleColorNext, farColorNext, farColor, canSee);

            int outlineColor = ColorUtil.multAlpha(0xFFFFFFFF, movingAlpha);
            int outlineColorNext = ColorUtil.multAlpha(0xFFFFFFFF, movingAlpha);
            drawLineGradient(circlePoint, nextCirclePoint, outlineColor, outlineColorNext, 1.27F, canSee);
        }
    }

    private static final int CRYSTAL_COUNT = 18;
    private final float[] crystalOffsets = new float[CRYSTAL_COUNT * 3];
    private final Vector3f crystalUp = new Vector3f(0, 1, 0);
    private final Vector3f crystalDirection = new Vector3f();
    private final Quaternionf crystalRotation = new Quaternionf();

    public void drawCrystals(MatrixStack matrices, LivingEntity target, float anim) {
        if (target == null || anim <= 0.0F) return;
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d targetPos = MathUtil.interpolate(target);
        Vec3d renderPos = targetPos.subtract(camera.getCameraPos());
        float moving = (System.currentTimeMillis() % 360_000L) / 2.5F + anim;
        float radius = target.getWidth() * 1.5F;
        float scale = 1.25F - 0.5F * anim;
        int color = ColorUtil.multAlpha(ColorUtil.getClientColor(), anim);
        int bloomColor = ColorUtil.multAlpha(ColorUtil.getClientColor(), anim * 0.2F);

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferBuilder crystals = tessellator.get().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        Vec3d targetCenter = target.getEntityPos().add(0.0D, target.getHeight() / 2.0D, 0.0D);
        Vec3d cameraPos = camera.getCameraPos();
        for (int index = 0; index < CRYSTAL_COUNT; index++) {
            int i = index * 20;
            double angle = Math.toRadians(i + moving * 0.3F);
            float x = (float) Math.sin(angle) * radius * scale;
            float z = (float) Math.cos(angle) * radius * scale;
            float y = (float) (0.1F + target.getHeight() * Math.abs(Math.sin(i)));
            crystalOffsets[index * 3] = x;
            crystalOffsets[index * 3 + 1] = y;
            crystalOffsets[index * 3 + 2] = z;
            double cx = targetPos.x + x, cy = targetPos.y + y, cz = targetPos.z + z;
            matrices.push();
            matrices.translate(cx - cameraPos.x, cy - cameraPos.y, cz - cameraPos.z);
            crystalDirection.set((float) (targetCenter.x - cx), (float) (targetCenter.y - cy),
                    (float) (targetCenter.z - cz)).normalize();
            matrices.multiply(crystalRotation.rotationTo(crystalUp, crystalDirection));
            renderTargetCrystal(matrices, crystals, 0.0F, 0.0F, 0.0F, 0.1F, color);
            matrices.pop();
        }
        BufferRenderer.drawWithGlobalProgram(crystals.end());

        LegacyRenderSystem.setShaderTexture(0, glow);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        BufferBuilder glows = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        for (int layer = 0; layer < 2; layer++) {
            float size = (layer == 0 ? 1.5F : 0.6F) * anim;
            for (int i = 0; i < crystalOffsets.length; i += 3) {
                matrices.push();
                matrices.translate(renderPos.x + crystalOffsets[i], renderPos.y + crystalOffsets[i + 1],
                        renderPos.z + crystalOffsets[i + 2]);
                matrices.multiply(camera.getRotation());
                drawImmediateImage(matrices, glows, -size / 2.0F, -size / 2.0F, 0.0F, size, size, bloomColor);
                matrices.pop();
            }
        }
        BufferRenderer.drawWithGlobalProgram(glows.end());
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.enableCull();
    }

    public void drawCrystalCircle(MatrixStack matrices, LivingEntity target, float anim, int color) {
        if (target == null || anim <= 0.0F) return;
        Vec3d position = MathUtil.interpolate(target).subtract(mc.gameRenderer.getCamera().getCameraPos());
        double height = target.getHeight() + 0.02D;
        double radius = target.getWidth() * 0.8D;
        long time = System.currentTimeMillis() % 1750L;
        boolean inverted = time > 875L;
        double progress = time / 875.0D;
        double phase = inverted ? progress - 1.0D : 1.0D - progress;
        double eased = phase < 0.5D ? 2.0D * phase * phase
                : 1.0D - Math.pow(-2.0D * phase + 2.0D, 2.0D) / 2.0D;
        double targetY = height * eased;
        double targetOffset = height * 0.8000001435473696D * Math.min(eased, 1.0D - eased)
                * (inverted ? -1.0D : 1.0D);
        long frameTime = System.nanoTime();
        double frameDelta = crystalCircleFrameTime == 0L
                ? 1.0D / 60.0D
                : MathHelper.clamp((frameTime - crystalCircleFrameTime) / 1_000_000_000.0D, 0.0D, 0.05D);
        crystalCircleFrameTime = frameTime;
        if (Double.isNaN(crystalCircleY)) {
            crystalCircleY = targetY;
            crystalCircleOffset = targetOffset;
        } else {
            crystalCircleY = lerp(crystalCircleY, targetY, 1.0D - Math.exp(-18.0D * frameDelta));
            crystalCircleOffset = lerp(crystalCircleOffset, targetOffset, 1.0D - Math.exp(-10.0D * frameDelta));
        }
        double y = position.y + crystalCircleY;
        double offset = crystalCircleOffset;

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferBuilder strip = tessellator.get().begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        int stripColor = ColorUtil.multAlpha(color, 0.55F * anim);
        int stripTopColor = ColorUtil.multAlpha(color, 0.0F);
        float bottomY = (float) y;
        float topY = (float) (y + offset);
        float[] bottom = CIRCLE_BOTTOM;
        Vector3f transformed = EFFECT_VECTOR;
        for (int degree = 0; degree <= 360; degree++) {
            float x = (float) (position.x + CIRCLE_COS[degree] * radius);
            float z = (float) (position.z + CIRCLE_SIN[degree] * radius);
            matrix.transformPosition(x, bottomY, z, transformed);
            int o = degree * 3;
            bottom[o] = transformed.x();
            bottom[o + 1] = transformed.y();
            bottom[o + 2] = transformed.z();
            strip.vertex(bottom[o], bottom[o + 1], bottom[o + 2]).color(stripColor);
            strip.vertex(matrix, x, topY, z).color(stripTopColor);
        }
        BufferRenderer.drawWithGlobalProgram(strip.end());

        BufferBuilder rim = tessellator.get().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        int rimColor = ColorUtil.multAlpha(color, anim);
        for (int degree = 0; degree < 360; degree++) {
            int a = degree * 3;
            int b = a + 3;
            rim.vertex(bottom[a], bottom[a + 1], bottom[a + 2]).color(rimColor);
            rim.vertex(bottom[b], bottom[b + 1], bottom[b + 2]).color(rimColor);
        }
        BufferRenderer.drawWithGlobalProgram(rim.end());
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.enableCull();
    }

    public void drawJello(MatrixStack matrix, LivingEntity targetEntity, float anim, float red) {
        if (targetEntity == null || anim <= 0.0F) return;

        Vec3d target = MathUtil.interpolate(targetEntity);
        double time = System.currentTimeMillis() / 1000.0D;
        int segments = 64;
        double radius = Math.max(0.35D, targetEntity.getWidth() * 0.85D);
        double height = Math.max(0.1D, targetEntity.getHeight());
        double waveY = (Math.sin(time * 2.0D) + 1.0D) * 0.5D * height;
        int hitColor = ColorUtil.getColor(255, 62, 70, 255);
        int baseColor = ColorUtil.overCol(ColorUtil.getClientColor(), hitColor,
                MathHelper.clamp(red, 0.0F, 1.0F));
        float alpha = 0.72F * MathHelper.clamp(anim, 0.0F, 1.0F);

        for (int index = 0; index < segments; index++) {
            double progress = index / (double) segments;
            double nextProgress = (index + 1.0D) / segments;
            double angle = progress * Math.PI * 2.0D;
            double nextAngle = nextProgress * Math.PI * 2.0D;
            double wobble = Math.sin(angle * 3.0D + time * 2.5D) * 0.035D;
            double nextWobble = Math.sin(nextAngle * 3.0D + time * 2.5D) * 0.035D;

            Vec3d outer = target.add(Math.cos(angle) * radius, waveY + wobble, Math.sin(angle) * radius);
            Vec3d nextOuter = target.add(Math.cos(nextAngle) * radius, waveY + nextWobble, Math.sin(nextAngle) * radius);
            Vec3d inner = target.add(Math.cos(angle) * radius * 0.97D, waveY + wobble - 0.035D,
                    Math.sin(angle) * radius * 0.97D);
            Vec3d nextInner = target.add(Math.cos(nextAngle) * radius * 0.97D, waveY + nextWobble - 0.035D,
                    Math.sin(nextAngle) * radius * 0.97D);

            float shade = 0.74F + 0.26F * (float) ((Math.sin(angle - time * 1.75D) + 1.0D) * 0.5D);
            float nextShade = 0.74F + 0.26F * (float) ((Math.sin(nextAngle - time * 1.75D) + 1.0D) * 0.5D);
            int outerColor = ColorUtil.multAlpha(ColorUtil.multBright(baseColor, shade), alpha);
            int nextOuterColor = ColorUtil.multAlpha(ColorUtil.multBright(baseColor, nextShade), alpha);
            int innerColor = ColorUtil.multAlpha(ColorUtil.multBright(baseColor, shade), alpha * 0.16F);
            int nextInnerColor = ColorUtil.multAlpha(ColorUtil.multBright(baseColor, nextShade), alpha * 0.16F);
            drawGradientQuad(outer, nextOuter, nextInner, inner,
                    outerColor, nextOuterColor, nextInnerColor, innerColor, false);

            int outlineColor = ColorUtil.multAlpha(ColorUtil.multBright(baseColor, 1.16F), alpha * 0.92F);
            int nextOutlineColor = ColorUtil.multAlpha(ColorUtil.multBright(baseColor, 1.16F), alpha * 0.92F);
            drawLineGradient(outer, nextOuter, outlineColor, nextOutlineColor, 1.15F, false);
        }
    }

    public void drawLightning(MatrixStack matrix, LivingEntity targetEntity, float anim, float red) {
        if (mc.player == null) {
            return;
        }

        Vec3d target = MathUtil.interpolate(targetEntity);
        boolean canSee = mc.player.canSee(targetEntity);
        float fade = smoothTargetFade(anim);
        float hurt = MathHelper.clamp(red, 0.0F, 1.0F);
        int theme = ColorUtil.getClientColor();
        int hitColor = ColorUtil.getColor(255, 74, 92, 255);
        int boltColor = ColorUtil.overCol(theme, hitColor, hurt * 0.82F);
        int glowColor = ColorUtil.multAlpha(ColorUtil.multBright(boltColor, 0.67F), 0.44F * fade);
        int wideGlowColor = ColorUtil.multAlpha(ColorUtil.multBright(boltColor, 0.58F), 0.38F * fade);
        int coreColor = ColorUtil.multAlpha(ColorUtil.overCol(boltColor, ColorUtil.getColor(255, 255, 255, 255), 0.78F), 0.98F * fade);

        double radius = Math.max(0.34D, targetEntity.getWidth() * 0.64D);
        double height = Math.max(0.9D, targetEntity.getHeight());
        long seedBase = ((long) targetEntity.getId() * 341873128712L) + targetEntity.age;

        for (int bolt = 0; bolt < 8; bolt++) {
            long seed = seedBase + bolt * 132897987541L;
            if (lightningNoise(seed + 17L) < -0.70D) {
                continue;
            }

            int nodes = 4 + (int) Math.round(Math.abs(lightningNoise(seed + 29L)) * 2.0D);
            double angle = Math.PI * 2.0D * bolt / 8.0D + lightningNoise(seed + 41L) * 0.48D;
            Vec3d radial = new Vec3d(Math.cos(angle), 0.0D, Math.sin(angle));
            double startRadius = radius * (0.55D + Math.abs(lightningNoise(seed + 53L)) * 0.45D);
            double startY = height * (0.12D + Math.abs(lightningNoise(seed + 67L)) * 0.72D);
            Vec3d origin = target.add(radial.x * startRadius, startY, radial.z * startRadius);

            double vertical = lightningNoise(seed + 79L) * 0.72D;
            Vec3d direction = new Vec3d(-Math.sin(angle), vertical, Math.cos(angle)).normalize();
            double length = radius * (0.85D + Math.abs(lightningNoise(seed + 83L)) * 0.85D);
            Vec3d previous = origin;

            for (int node = 1; node <= nodes; node++) {
                double progress = (double) node / nodes;
                Vec3d base = origin.add(direction.multiply(length * progress));
                double sideJitter = lightningNoise(seed + node * 97L) * radius * 0.28D;
                double yJitter = lightningNoise(seed + node * 113L) * height * 0.055D;
                Vec3d current = base.add(radial.x * sideJitter, yJitter, radial.z * sideJitter);

                drawLightningGlow(previous, current, wideGlowColor, 0.115F, 0.0F, canSee);
                drawLightningGlow(previous, current, glowColor, 0.032F, 0.30F, canSee);
                drawLineGradient(previous, current, coreColor, coreColor, 1.35F, canSee);

                if (node == 2 && lightningNoise(seed + 127L) > 0.15D) {
                    double forkLength = radius * (0.30D + Math.abs(lightningNoise(seed + 139L)) * 0.30D);
                    Vec3d forkDirection = radial.multiply(0.72D)
                            .add(direction.multiply(0.30D))
                            .add(0.0D, lightningNoise(seed + 151L) * 0.45D, 0.0D)
                            .normalize();
                    Vec3d branch = current.add(forkDirection.multiply(forkLength));
                    int branchGlow = ColorUtil.multAlpha(glowColor, 0.72F);
                    int branchCore = ColorUtil.multAlpha(coreColor, 0.86F);
                    drawLightningGlow(current, branch, branchGlow, 0.070F, 0.0F, canSee);
                    drawLineGradient(current, branch, branchCore, ColorUtil.multAlpha(branchCore, 0.0F), 0.95F, canSee);
                }

                previous = current;
            }
        }
    }

    public void drawLightningAt(Vec3d pos, float progress, float fade, long seedBase) {
        if (mc.player == null || fade <= 0.001F) {
            return;
        }

        int theme = ColorUtil.getClientColor();
        int boltColor = theme;
        int glowColor = ColorUtil.multAlpha(ColorUtil.multBright(boltColor, 0.67F), 0.50F * fade);
        int wideGlowColor = ColorUtil.multAlpha(ColorUtil.multBright(boltColor, 0.58F), 0.40F * fade);
        int coreColor = ColorUtil.multAlpha(ColorUtil.overCol(boltColor, ColorUtil.getColor(255, 255, 255, 255), 0.78F), 0.98F * fade);

        double radius = 0.5D + progress * 1.6D;
        double height = 1.8D;
        boolean canSee = true;

        for (int bolt = 0; bolt < 16; bolt++) {
            long seed = seedBase + bolt * 132897987541L;
            if (lightningNoise(seed + 17L) < -0.60D) {
                continue;
            }

            int nodes = 4 + (int) Math.round(Math.abs(lightningNoise(seed + 29L)) * 2.0D);
            double angle = Math.PI * 2.0D * bolt / 16.0D + lightningNoise(seed + 41L) * 0.48D;
            Vec3d radial = new Vec3d(Math.cos(angle), 0.0D, Math.sin(angle));
            double startRadius = radius * (0.3D + Math.abs(lightningNoise(seed + 53L)) * 0.3D);
            double startY = height * (0.12D + Math.abs(lightningNoise(seed + 67L)) * 0.72D);
            Vec3d origin = pos.add(radial.x * startRadius, startY, radial.z * startRadius);

            double vertical = lightningNoise(seed + 79L) * 0.85D;
            Vec3d direction = new Vec3d(radial.x, vertical, radial.z).normalize();
            double length = radius * (0.8D + Math.abs(lightningNoise(seed + 83L)) * 0.8D);
            Vec3d previous = origin;

            for (int node = 1; node <= nodes; node++) {
                double nodeProgress = (double) node / nodes;
                Vec3d base = origin.add(direction.multiply(length * nodeProgress));
                double sideJitter = lightningNoise(seed + node * 97L) * radius * 0.32D;
                double yJitter = lightningNoise(seed + node * 113L) * height * 0.065D;
                Vec3d current = base.add(radial.x * sideJitter, yJitter, radial.z * sideJitter);

                drawLightningGlow(previous, current, wideGlowColor, 0.12F, 0.0F, canSee);
                drawLightningGlow(previous, current, glowColor, 0.036F, 0.30F, canSee);
                drawLineGradient(previous, current, coreColor, coreColor, 1.4F, canSee);

                if (node == 2 && lightningNoise(seed + 127L) > 0.10D) {
                    double forkLength = radius * (0.35D + Math.abs(lightningNoise(seed + 139L)) * 0.35D);
                    Vec3d forkDirection = radial.multiply(0.72D)
                            .add(direction.multiply(0.30D))
                            .add(0.0D, lightningNoise(seed + 151L) * 0.5D, 0.0D)
                            .normalize();
                    Vec3d branch = current.add(forkDirection.multiply(forkLength));
                    int branchGlow = ColorUtil.multAlpha(glowColor, 0.72F);
                    int branchCore = ColorUtil.multAlpha(coreColor, 0.86F);
                    drawLightningGlow(current, branch, branchGlow, 0.075F, 0.0F, canSee);
                    drawLineGradient(current, branch, branchCore, ColorUtil.multAlpha(branchCore, 0.0F), 1.0F, canSee);
                }

                previous = current;
            }
        }
    }

    private double lightningNoise(long value) {
        value = (value ^ (value >>> 33)) * 0xff51afd7ed558ccdL;
        value = (value ^ (value >>> 33)) * 0xc4ceb9fe1a85ec53L;
        value ^= value >>> 33;
        return ((value >>> 11) * 0x1.0p-53D) * 2.0D - 1.0D;
    }

    private void drawLightningGlow(Vec3d start, Vec3d end, int color, float width, float coreStrength, boolean depth) {
        LightningSegment segment = new LightningSegment(start, end, color, width, coreStrength);
        if (depth) {
            LIGHTNING_DEPTH.add(segment);
        } else {
            LIGHTNING.add(segment);
        }
    }

    public void drawBlackFlash(MatrixStack matrices, LivingEntity targetEntity, float anim, float red) {
        if (mc.player == null || targetEntity == null) {
            return;
        }

        Camera camera = mc.gameRenderer.getCamera();
        Vec3d targetBase = MathUtil.interpolate(targetEntity);
        Vec3d cameraPos = camera.getCameraPos();
        Vec3d targetVec = targetBase.subtract(cameraPos);
        float fade = smoothTargetFade(anim);
        if (fade <= 0.001F) {
            return;
        }

        float hurt = MathHelper.clamp(red, 0.0F, 1.0F);
        double entityHeight = Math.max(0.9D, targetEntity.getHeight());
        double centerY = entityHeight * 0.52D;

        long now = System.nanoTime();
        double dt = blackFlashLastTime == 0L ? 0.016D : (now - blackFlashLastTime) * 1.0E-9D;
        blackFlashLastTime = now;
        if (dt <= 0.0D || dt > 0.1D) {
            dt = 0.016D;
        }

        double animSpeed = 15D;
        blackFlashPhase += dt * animSpeed;
        double t = blackFlashPhase;
        long targetSeed = (long) targetEntity.getId() * 492871329L;

        List<FlashBolt> boltPaths = new ArrayList<>();
        generateBlackFlashFractal(targetSeed, entityHeight, hurt, t, boltPaths);

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(false);

        matrices.push();
        matrices.translate(targetVec.x, targetVec.y + centerY, targetVec.z);
        matrices.multiply(camera.getRotation());
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        float pulse = (float) (0.94D + 0.06D * Math.sin(t * 1.3D));
        float baseStrokeWidth = 0.038F * pulse;

        LegacyRenderSystem.setShaderTexture(0, bloom);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        BufferBuilder bloomBuf = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

        float bloomPulse = (float) (0.92D + 0.08D * Math.sin(t * 1.2D));
        float centerBloomSize = (0.75F + hurt * 0.30F) * bloomPulse;
        int centerBloomColor = ColorUtil.getColor(255, 18, 32, (int) ((65 + hurt * 30) * fade));
        emitBloomParticle(bloomBuf, matrix, 0.0D, 0.0D, 0.0D, centerBloomSize, centerBloomColor);

        int wideGlowColor = ColorUtil.getColor(255, 15, 28, (int) (38 * fade));
        int tightGlowColor = ColorUtil.getColor(255, 40, 60, (int) (85 * fade));

        for (FlashBolt bolt : boltPaths) {
            float bScale = bolt.scale();
            renderPathPngGlow(bloomBuf, matrix, bolt.path(), 0.28F * bScale, wideGlowColor, 0.038D);
            renderPathPngGlow(bloomBuf, matrix, bolt.path(), 0.13F * bScale, tightGlowColor, 0.026D);
        }
        BufferRenderer.drawWithGlobalProgram(bloomBuf.end());

        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
        BufferBuilder blackCoreBuffer = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        int blackCoreColor = ColorUtil.getColor(0, 0, 0, (int) (255 * fade));
        float coreWidth = baseStrokeWidth * 0.85F;
        for (FlashBolt bolt : boltPaths) {
            renderSolidRibbon(blackCoreBuffer, matrix, bolt.path(), coreWidth * bolt.scale(), blackCoreColor);
        }
        BufferRenderer.drawWithGlobalProgram(blackCoreBuffer.end());

        matrices.pop();

        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();
    }

    public void drawBlackFlashAt(MatrixStack matrices, Vec3d worldPos, float progress, float fade, long seed) {
        if (mc.player == null || worldPos == null || fade <= 0.001F) {
            return;
        }

        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        Vec3d targetVec = worldPos.subtract(cameraPos);
        double entityHeight = 1.8D;
        double centerY = entityHeight * 0.5D;

        double t = progress * 28.0D + (seed % 1000L) * 0.01D;

        List<FlashBolt> boltPaths = new ArrayList<>();
        generateDenseKillFlashFractal(seed, entityHeight, progress, t, boltPaths);

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(false);

        matrices.push();
        matrices.translate(targetVec.x, targetVec.y + centerY, targetVec.z);
        matrices.multiply(camera.getRotation());
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        float pulse = (float) (0.94D + 0.06D * Math.sin(t * 1.3D));
        float baseStrokeWidth = 0.045F * pulse;

        LegacyRenderSystem.setShaderTexture(0, bloom);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        BufferBuilder bloomBuf = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

        float centerBloomSize = (1.3F - progress * 0.4F);
        int centerBloomColor = ColorUtil.getColor(255, 18, 32, (int) (110 * fade));
        emitBloomParticle(bloomBuf, matrix, 0.0D, 0.0D, 0.0D, centerBloomSize, centerBloomColor);

        int wideGlowColor = ColorUtil.getColor(255, 15, 28, (int) (48 * fade));
        int tightGlowColor = ColorUtil.getColor(255, 40, 60, (int) (110 * fade));

        for (FlashBolt bolt : boltPaths) {
            float bScale = bolt.scale();
            renderPathPngGlow(bloomBuf, matrix, bolt.path(), 0.34F * bScale, wideGlowColor, 0.038D);
            renderPathPngGlow(bloomBuf, matrix, bolt.path(), 0.16F * bScale, tightGlowColor, 0.026D);
        }
        BufferRenderer.drawWithGlobalProgram(bloomBuf.end());

        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
        BufferBuilder blackCoreBuffer = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        int blackCoreColor = ColorUtil.getColor(0, 0, 0, (int) (255 * fade));
        float coreWidth = baseStrokeWidth * 0.9F;
        for (FlashBolt bolt : boltPaths) {
            renderSolidRibbon(blackCoreBuffer, matrix, bolt.path(), coreWidth * bolt.scale(), blackCoreColor);
        }
        BufferRenderer.drawWithGlobalProgram(blackCoreBuffer.end());

        matrices.pop();

        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();
    }

    private void generateDenseKillFlashFractal(long seed, double h, float progress, double t, List<FlashBolt> out) {
        float slashLife = Math.max(0.0F, 1.0F - progress / 0.30F);
        if (slashLife > 0.01F) {
            double[][] slashes = {
                { 0.0D, 11L },
                { 1.05D, 37L },
                { 2.10D, 79L }
            };

            for (int s = 0; s < slashes.length; s++) {
                double ang = slashes[s][0] + t * 0.35D;
                double len = h * (0.65D + 0.15D * Math.sin(t * 0.8D + s)) * slashLife;
                double cos = Math.cos(ang) * len;
                double sin = Math.sin(ang) * len;

                Vec3d start = new Vec3d(-cos, -sin, 0.0D);
                Vec3d end = new Vec3d(cos, sin, 0.0D);
                List<Vec3d> bolt = new ArrayList<>();
                bolt.add(start);
                buildFractalSegments(start, end, 0.28D * slashLife, seed + (long) slashes[s][1], 3, t, bolt);
                out.add(new FlashBolt(bolt, slashLife));

                int pts = bolt.size();
                if (pts >= 5) {
                    Vec3d elbow = bolt.get(pts / 2);
                    Vec3d d = bolt.get(pts / 2 + 1).subtract(bolt.get(pts / 2 - 1)).normalize();
                    Vec3d perp = new Vec3d(-d.y, d.x, 0.0D);
                    double bAngle = Math.atan2(perp.y, perp.x) + Math.sin(t * 1.2D + s) * 0.5D;
                    double bLen = 0.42D * slashLife;
                    Vec3d bEnd = elbow.add(Math.cos(bAngle) * bLen, Math.sin(bAngle) * bLen, 0.0D);
                    List<Vec3d> branch = new ArrayList<>();
                    branch.add(elbow);
                    buildFractalSegments(elbow, bEnd, 0.18D * slashLife, seed + 103L + s * 17L, 2, t, branch);
                    out.add(new FlashBolt(branch, 0.85F * slashLife));
                }
            }
        }

        float outwardEase = (float) (1.0D - Math.pow(1.0D - progress, 1.8D));
        float sparkLife = (float) Math.pow(Math.max(0.0F, 1.0F - progress), 1.4D);

        int sparkCount = 28;
        for (int i = 0; i < sparkCount; i++) {
            long sparkSeed = seed ^ ((long) (i + 1) * 0x517CC1B727220A95L);
            double angleOffset = (pseudoRandom(sparkSeed) - 0.5D) * 0.35D;
            double baseAngle = (i * (Math.PI * 2.0D / sparkCount)) + angleOffset;
            double angle = baseAngle + Math.sin(t * 0.8D + i) * 0.12D;

            double maxSpread = 1.6D + pseudoRandom(sparkSeed + 31L) * 2.2D;
            double currentDist = outwardEase * maxSpread;

            double x = Math.cos(angle) * currentDist;
            double y = Math.sin(angle) * currentDist * 0.85D + (pseudoRandom(sparkSeed + 89L) - 0.5D) * 0.3D;
            Vec3d head = new Vec3d(x, y, 0.0D);

            double sparkLen = (0.24D + pseudoRandom(sparkSeed + 101L) * 0.28D) * (1.0D - progress * 0.6D);
            Vec3d dir = new Vec3d(Math.cos(angle), Math.sin(angle) * 0.85D, 0.0D).normalize();
            Vec3d tail = head.subtract(dir.multiply(sparkLen));

            List<Vec3d> sparkBolt = new ArrayList<>();
            sparkBolt.add(tail);
            buildFractalSegments(tail, head, 0.06D * (1.0D - progress * 0.5D), sparkSeed + 99L, 2, t, sparkBolt);
            float scale = (0.65F + (float) pseudoRandom(sparkSeed + 55L) * 0.45F) * sparkLife;
            out.add(new FlashBolt(sparkBolt, scale));
        }

        int burstCount = 10;
        for (int b = 0; b < burstCount; b++) {
            long burstSeed = seed ^ ((long) (b + 1) * 0x62E9BB386392E027L);
            double bAngle = (b * (Math.PI * 2.0D / burstCount)) + (pseudoRandom(burstSeed) - 0.5D) * 0.4D;
            double bMaxDist = 1.4D + pseudoRandom(burstSeed + 17L) * 1.8D;
            double bDist = outwardEase * bMaxDist;

            Vec3d bStart = new Vec3d(Math.cos(bAngle) * (bDist * 0.35D), Math.sin(bAngle) * (bDist * 0.35D), 0.0D);
            Vec3d bEnd = new Vec3d(Math.cos(bAngle) * bDist, Math.sin(bAngle) * bDist, 0.0D);

            List<Vec3d> burstBolt = new ArrayList<>();
            burstBolt.add(bStart);
            buildFractalSegments(bStart, bEnd, 0.10D * (1.0D - progress * 0.5D), burstSeed + 43L, 2, t, burstBolt);
            out.add(new FlashBolt(burstBolt, 0.70F * sparkLife));
        }
    }

    private void generateBlackFlashFractal(long seed, double h, float hurt, double t, List<FlashBolt> out) {
        double tMain = t * 0.65D;
        double sweepX1 = Math.sin(tMain * 1.1D) * 0.35D + Math.cos(tMain * 0.47D) * 0.12D;
        double sweepY1 = h * 0.42D + Math.cos(tMain * 0.73D) * (h * 0.10D);
        double sweepX2 = -Math.sin(tMain * 0.93D + 1.2D) * 0.35D - Math.cos(tMain * 0.55D) * 0.12D;
        double sweepY2 = -h * 0.42D + Math.sin(tMain * 0.61D) * (h * 0.10D);

        Vec3d slashStart = new Vec3d(sweepX1, sweepY1, 0.0D);
        Vec3d slashEnd = new Vec3d(sweepX2, sweepY2, 0.0D);

        List<Vec3d> mainBolt = new ArrayList<>();
        mainBolt.add(slashStart);
        buildFractalSegments(slashStart, slashEnd, 0.26D, seed + 11L, 3, t, mainBolt);
        out.add(new FlashBolt(mainBolt, 1.0F));

        int mainPts = mainBolt.size();
        if (mainPts >= 5) {
            Vec3d elbow1 = mainBolt.get(2);
            Vec3d d1 = mainBolt.get(3).subtract(mainBolt.get(1)).normalize();
            Vec3d perp1 = new Vec3d(-d1.y, d1.x, 0.0D);
            double branchAngle1 = Math.atan2(perp1.y, perp1.x) + Math.sin(t * 1.1D) * 0.4D;
            double branchLen1 = 0.36D + Math.sin(t * 0.8D) * 0.08D;
            Vec3d branchEnd1 = elbow1.add(Math.cos(branchAngle1) * branchLen1, Math.sin(branchAngle1) * branchLen1, 0.0D);
            List<Vec3d> branch1 = new ArrayList<>();
            branch1.add(elbow1);
            buildFractalSegments(elbow1, branchEnd1, 0.16D, seed + 31L, 2, t, branch1);
            out.add(new FlashBolt(branch1, 0.80F));

            Vec3d elbow2 = mainBolt.get(Math.min(mainPts - 3, 5));
            Vec3d d2 = mainBolt.get(Math.min(mainPts - 2, 6)).subtract(mainBolt.get(Math.min(mainPts - 4, 4))).normalize();
            Vec3d perp2 = new Vec3d(d2.y, -d2.x, 0.0D);
            double branchAngle2 = Math.atan2(perp2.y, perp2.x) + Math.cos(t * 1.2D) * 0.4D;
            double branchLen2 = 0.34D + Math.cos(t * 0.7D) * 0.08D;
            Vec3d branchEnd2 = elbow2.add(Math.cos(branchAngle2) * branchLen2, Math.sin(branchAngle2) * branchLen2, 0.0D);
            List<Vec3d> branch2 = new ArrayList<>();
            branch2.add(elbow2);
            buildFractalSegments(elbow2, branchEnd2, 0.15D, seed + 77L, 2, t, branch2);
            out.add(new FlashBolt(branch2, 0.75F));
        }

        double crossX1 = -Math.cos(tMain * 0.75D) * 0.40D;
        double crossY1 = Math.sin(tMain * 0.85D) * 0.16D + h * 0.05D;
        double crossX2 = Math.cos(tMain * 0.75D) * 0.40D;
        double crossY2 = -Math.sin(tMain * 0.85D) * 0.16D - h * 0.05D;
        Vec3d chestLeft = new Vec3d(crossX1, crossY1, 0.0D);
        Vec3d chestRight = new Vec3d(crossX2, crossY2, 0.0D);
        List<Vec3d> chestBolt = new ArrayList<>();
        chestBolt.add(chestLeft);
        buildFractalSegments(chestLeft, chestRight, 0.18D, seed + 51L, 2, t, chestBolt);
        out.add(new FlashBolt(chestBolt, 0.82F));

        int sparkCount = 7 + (int) (hurt * 4.0F);
        for (int i = 0; i < sparkCount; i++) {
            double phase = t * 1.2D + (i * 0.85D);
            long cycle = (long) Math.floor(phase / Math.PI);
            double u = (phase % Math.PI) / Math.PI;
            if (u < 0.0D) u += 1.0D;
            float intensity = (float) Math.sin(u * Math.PI);

            if (intensity > 0.12F) {
                long sparkSeed = seed ^ (cycle * 0x9E3779B97F4A7C15L) ^ ((long) (i + 1) * 0x517CC1B727220A95L);
                double rAngle = pseudoRandom(sparkSeed);
                double rLen = pseudoRandom(sparkSeed + 101L);
                double rY = pseudoRandom(sparkSeed + 211L);
                double rX = pseudoRandom(sparkSeed + 307L);

                double baseAngle = (i * 0.85D) + rAngle * (Math.PI * 2.0D);
                double angle = baseAngle + Math.sin(t * 0.9D + i) * 0.20D;

                double sparkLen = (0.22D + rLen * 0.28D) * (1.0D + hurt * 0.30D) * intensity;
                double origY = (rY * 2.0D - 1.0D) * h * 0.38D + Math.sin(t * 0.8D) * 0.08D;
                double origX = (rX * 2.0D - 1.0D) * 0.24D + Math.cos(t * 0.7D) * 0.12D;

                Vec3d sparkStart = new Vec3d(origX, origY, 0.0D);
                Vec3d sparkEnd = sparkStart.add(Math.cos(angle) * sparkLen, Math.sin(angle) * sparkLen * 0.85D, 0.0D);

                List<Vec3d> sparkBolt = new ArrayList<>();
                sparkBolt.add(sparkStart);
                int depth = sparkLen > 0.28D ? 2 : 1;
                buildFractalSegments(sparkStart, sparkEnd, 0.07D * intensity, sparkSeed + 99L, depth, t, sparkBolt);
                out.add(new FlashBolt(sparkBolt, 0.60F * intensity));
            }
        }

        if (hurt > 0.05F) {
            Vec3d center = new Vec3d(0.0D, h * 0.05D, 0.0D);
            double burstDist = 0.55D + hurt * 0.50D;
            long burstCycle = (long) Math.floor(t * 0.75D);
            int burstCount = 5;
            for (int b = 0; b < burstCount; b++) {
                long burstSeed = seed ^ (burstCycle * 0x6C62272E07BB0142L) ^ ((long) b * 0x62E9BB386392E027L);
                double bAngle = pseudoRandom(burstSeed) * Math.PI * 2.0D + Math.sin(t * 0.9D + b) * 0.20D;
                double bDist = burstDist * (0.70D + pseudoRandom(burstSeed + 17L) * 0.55D);
                Vec3d rayEnd = center.add(Math.cos(bAngle) * bDist, Math.sin(bAngle) * bDist * 0.85D, 0.0D);
                List<Vec3d> ray = new ArrayList<>();
                ray.add(center);
                buildFractalSegments(center, rayEnd, 0.14D, burstSeed, 2, t, ray);
                out.add(new FlashBolt(ray, 0.70F));
            }
        }
    }

    private void buildFractalSegments(Vec3d start, Vec3d end, double displacement, long seed, int depth, double t, List<Vec3d> points) {
        if (depth <= 0) {
            points.add(end);
            return;
        }

        Vec3d dir = end.subtract(start);
        double len = dir.length();
        if (len < 1.0E-4D) {
            points.add(end);
            return;
        }

        Vec3d perp = new Vec3d(-dir.y, dir.x, 0.0D);
        if (perp.lengthSquared() < 1.0E-6D) {
            perp = new Vec3d(1.0D, 0.0D, 0.0D);
        } else {
            perp = perp.normalize();
        }
        Vec3d along = dir.multiply(1.0D / len);

        double sVal = (seed % 1009L) * 0.043D;
        double w1 = Math.sin(t * 1.25D + sVal);
        double w2 = Math.cos(t * 2.15D + sVal * 1.618D + depth * 0.85D);
        double w3 = Math.sin(t * 0.65D + sVal * 2.718D);
        double bendFactor = w1 * 0.75D + w2 * 0.50D + w3 * 0.35D;

        double midFrac = 0.50D + Math.sin(t * 1.1D + sVal * 0.5D) * 0.14D;
        Vec3d baseMid = start.add(dir.multiply(midFrac));

        double perpAmount = displacement * bendFactor;
        double alongAmount = displacement * Math.cos(t * 1.5D + sVal) * 0.22D;

        Vec3d displacedMid = baseMid.add(perp.multiply(perpAmount)).add(along.multiply(alongAmount));

        buildFractalSegments(start, displacedMid, displacement * 0.58D, seed * 31L + 101L, depth - 1, t, points);
        buildFractalSegments(displacedMid, end, displacement * 0.58D, seed * 37L + 211L, depth - 1, t, points);
    }

    private void renderPathPngGlow(BufferBuilder builder, Matrix4f matrix, List<Vec3d> path, float glowSize, int color, double step) {
        int count = path.size();
        if (count < 2) return;

        for (int i = 0; i < count - 1; i++) {
            Vec3d p1 = path.get(i);
            Vec3d p2 = path.get(i + 1);
            double dist = p1.distanceTo(p2);
            int steps = Math.max(1, (int) Math.ceil(dist / step));

            for (int s = (i == 0 ? 0 : 1); s <= steps; s++) {
                double frac = (double) s / steps;
                Vec3d pt = p1.lerp(p2, frac);

                double pathProgress = ((double) i + frac) / (count - 1);
                float taper = (float) Math.sin(pathProgress * Math.PI);
                float sSize = glowSize * (0.65F + taper * 0.35F);

                emitBloomParticle(builder, matrix, pt.x, pt.y, pt.z, sSize, color);
            }
        }
    }

    private void emitBloomParticle(BufferBuilder builder, Matrix4f matrix, double px, double py, double pz, float size, int color) {
        float half = size * 0.5F;
        float x1 = (float) (px - half);
        float y1 = (float) (py - half);
        float x2 = (float) (px + half);
        float y2 = (float) (py + half);
        float z = (float) pz;

        builder.vertex(matrix, x1, y2, z).texture(0.0F, 1.0F).color(color);
        builder.vertex(matrix, x2, y2, z).texture(1.0F, 1.0F).color(color);
        builder.vertex(matrix, x2, y1, z).texture(1.0F, 0.0F).color(color);
        builder.vertex(matrix, x1, y1, z).texture(0.0F, 0.0F).color(color);
    }

    private void renderSolidRibbon(BufferBuilder buffer, Matrix4f matrix, List<Vec3d> path, float maxStrokeWidth, int color) {
        int count = path.size();
        if (count < 2) return;

        // Carry the shared edge forward. Each segment direction is normalized only once.
        Vec3d incoming = path.get(1).subtract(path.get(0)).normalize();
        float prevLeftX = 0, prevLeftY = 0, prevRightX = 0, prevRightY = 0, prevZ = 0;
        float firstWidth = 0, halfWidth = 0;
        for (int i = 0; i < count; i++) {
            Vec3d point = path.get(i);
            float t = (float) Math.sin(((double) i / (count - 1)) * Math.PI);
            halfWidth = maxStrokeWidth * (0.35F + t * 0.65F) * 0.5F;
            double nx = -incoming.y, ny = incoming.x;
            if (i > 0 && i < count - 1) {
                Vec3d outgoing = path.get(i + 1).subtract(point).normalize();
                Vec3d tangent = incoming.add(outgoing);
                if (tangent.lengthSquared() >= 1.0E-6D) {
                    tangent = tangent.normalize();
                    double dot = incoming.x * tangent.x + incoming.y * tangent.y;
                    double miter = Math.max(0.6D, Math.min(1.6D, 1.0D / Math.max(0.25D, dot)));
                    nx = -tangent.y * miter;
                    ny = tangent.x * miter;
                }
                incoming = outgoing;
            }
            float leftX = (float) (point.x - nx * halfWidth), leftY = (float) (point.y - ny * halfWidth);
            float rightX = (float) (point.x + nx * halfWidth), rightY = (float) (point.y + ny * halfWidth);
            float z = (float) point.z;
            if (i == 0) {
                firstWidth = halfWidth;
            } else {
                buffer.vertex(matrix, prevLeftX, prevLeftY, prevZ).color(color);
                buffer.vertex(matrix, prevRightX, prevRightY, prevZ).color(color);
                buffer.vertex(matrix, rightX, rightY, z).color(color);
                buffer.vertex(matrix, leftX, leftY, z).color(color);
            }
            prevLeftX = leftX;
            prevLeftY = leftY;
            prevRightX = rightX;
            prevRightY = rightY;
            prevZ = z;
        }

        emitJointDisc(buffer, matrix, path.get(0), firstWidth, color);
        emitJointDisc(buffer, matrix, path.get(count - 1), halfWidth, color);
    }

    private void emitJointDisc(BufferBuilder buffer, Matrix4f matrix, Vec3d p, float radius, int color) {
        float px = (float) p.x; float py = (float) p.y; float pz = (float) p.z;
        float r = radius * 0.5F;
        float d = r * 0.7071F;
        buffer.vertex(matrix, px - r, py, pz).color(color);
        buffer.vertex(matrix, px, py - r, pz).color(color);
        buffer.vertex(matrix, px + r, py, pz).color(color);
        buffer.vertex(matrix, px, py + r, pz).color(color);

        buffer.vertex(matrix, px - d, py - d, pz).color(color);
        buffer.vertex(matrix, px + d, py - d, pz).color(color);
        buffer.vertex(matrix, px + d, py + d, pz).color(color);
        buffer.vertex(matrix, px - d, py + d, pz).color(color);
    }

    private double smoothCircleSin(double input) {
        double sine = (Math.sin(input) + 1.0D) / 2.0D;
        double original = -(Math.cos(Math.PI * sine) - 1.0D) / 2.0D;
        return lerp(sine, original, 0.58D);
    }

    private double lerp(double start, double end, double delta) {
        return start + (end - start) * delta;
    }

    public void drawTexture(MatrixStack.Entry entry, Identifier id, float x, float y, float width, float height, Vector4i color, boolean depth) {
        Texture texture = new Texture(entry, id, x, y, width, height, color, needsAdditiveBlend(id));
        if (depth) TEXTURE_DEPTH.add(texture); else TEXTURE.add(texture);
    }

    public void drawTextureAlpha(MatrixStack.Entry entry, Identifier id, float x, float y, float width, float height, Vector4i color, boolean depth) {
        Texture texture = new Texture(entry, id, x, y, width, height, color, false);
        if (depth) TEXTURE_DEPTH.add(texture); else TEXTURE.add(texture);
    }

    public void drawTextureAdditive(MatrixStack.Entry entry, Identifier id, float x, float y, float width, float height, Vector4i color, boolean depth) {
        Texture texture = new Texture(entry, id, x, y, width, height, color, true);
        if (depth) TEXTURE_DEPTH.add(texture); else TEXTURE.add(texture);
    }

    private boolean needsAdditiveBlend(Identifier id) {
        Boolean cached = ADDITIVE_TEXTURES.get(id);
        if (cached != null) return cached;
        boolean additive = isAdditiveTexture(id);
        if (ADDITIVE_TEXTURES.size() < 256) ADDITIVE_TEXTURES.put(id, additive);
        return additive;
    }

    private boolean isAdditiveTexture(Identifier id) {
        String path = id.getPath();
        return path.equals("textures/capture.png")
                || path.equals("textures/bloom.png")
                || path.equals("textures/circle.png")
                || path.equals("textures/circle_bold.png")
                || path.equals("textures/circle_runes.png")
                || path.equals("textures/circle_sigil.png")
                || path.equals("textures/particles/firefly.png")
                || path.contains("/bloom/")
                || path.contains("firefly");
    }

    private double pseudoRandom(long s) {
        s = (s ^ (s >>> 30)) * 0xBF58476D1CE4E5B9L;
        s = (s ^ (s >>> 27)) * 0x94D049BB133111EBL;
        s ^= (s >>> 31);
        return (s & 0x7FFFFFFFL) / 2147483647.0D;
    }

    public record Texture(MatrixStack.Entry entry, Identifier id, float x, float y, float width, float height, Vector4i color, boolean additiveBlend) {}
    private static final class BoxBatch {
        private double[] coords = new double[64 * 6];
        private int[] colors = new int[64];
        private int count;

        boolean isEmpty() {
            return count == 0;
        }

        void clear() {
            count = 0;
        }

        void add(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int color) {
            int index = count;
            if (index == colors.length) {
                int next = colors.length * 2;
                coords = Arrays.copyOf(coords, next * 6);
                colors = Arrays.copyOf(colors, next);
            }
            int base = index * 6;
            coords[base] = minX;
            coords[base + 1] = minY;
            coords[base + 2] = minZ;
            coords[base + 3] = maxX;
            coords[base + 4] = maxY;
            coords[base + 5] = maxZ;
            colors[index] = color;
            count = index + 1;
        }

        void writeFills(MatrixStack.Entry entry, BufferBuilder buffer, Vec3d cam) {
            double camX = cam.x;
            double camY = cam.y;
            double camZ = cam.z;
            for (int i = 0; i < count; i++) {
                int b = i * 6;
                float x1 = (float) (coords[b] - camX);
                float y1 = (float) (coords[b + 1] - camY);
                float z1 = (float) (coords[b + 2] - camZ);
                float x2 = (float) (coords[b + 3] - camX);
                float y2 = (float) (coords[b + 4] - camY);
                float z2 = (float) (coords[b + 5] - camZ);
                int c = colors[i];
                quad(entry, buffer, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, c);
                quad(entry, buffer, x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, c);
                quad(entry, buffer, x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, c);
                quad(entry, buffer, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, c);
                quad(entry, buffer, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, c);
                quad(entry, buffer, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, c);
            }
        }

        void writeOutlines(MatrixStack.Entry entry, BufferBuilder buffer, Vec3d cam) {
            double camX = cam.x;
            double camY = cam.y;
            double camZ = cam.z;
            for (int i = 0; i < count; i++) {
                int b = i * 6;
                float x1 = (float) (coords[b] - camX);
                float y1 = (float) (coords[b + 1] - camY);
                float z1 = (float) (coords[b + 2] - camZ);
                float x2 = (float) (coords[b + 3] - camX);
                float y2 = (float) (coords[b + 4] - camY);
                float z2 = (float) (coords[b + 5] - camZ);
                int c = colors[i];
                edge(entry, buffer, x1, y1, z1, x2, y1, z1, c);
                edge(entry, buffer, x2, y1, z1, x2, y1, z2, c);
                edge(entry, buffer, x2, y1, z2, x1, y1, z2, c);
                edge(entry, buffer, x1, y1, z2, x1, y1, z1, c);
                edge(entry, buffer, x1, y1, z2, x1, y2, z2, c);
                edge(entry, buffer, x1, y1, z1, x1, y2, z1, c);
                edge(entry, buffer, x2, y1, z2, x2, y2, z2, c);
                edge(entry, buffer, x2, y1, z1, x2, y2, z1, c);
                edge(entry, buffer, x1, y2, z1, x2, y2, z1, c);
                edge(entry, buffer, x2, y2, z1, x2, y2, z2, c);
                edge(entry, buffer, x2, y2, z2, x1, y2, z2, c);
                edge(entry, buffer, x1, y2, z2, x1, y2, z1, c);
            }
        }

        private static void quad(MatrixStack.Entry entry, BufferBuilder buffer,
                                 float ax, float ay, float az, float bx, float by, float bz,
                                 float cx, float cy, float cz, float dx, float dy, float dz, int color) {
            buffer.vertex(entry, ax, ay, az).color(color);
            buffer.vertex(entry, bx, by, bz).color(color);
            buffer.vertex(entry, cx, cy, cz).color(color);
            buffer.vertex(entry, dx, dy, dz).color(color);
        }

        private static void edge(MatrixStack.Entry entry, BufferBuilder buffer,
                                 float x1, float y1, float z1, float x2, float y2, float z2, int color) {
            buffer.vertex(entry, x1, y1, z1).color(color);
            buffer.vertex(entry, x2, y2, z2).color(color);
        }
    }

    public record Line(MatrixStack.Entry entry, Vec3d start, Vec3d end, int colorStart, int colorEnd, float width) {}
    public record LightningSegment(Vec3d start, Vec3d end, int color, float width, float coreStrength) {}
    public record Quad(MatrixStack.Entry entry, Vec3d x, Vec3d y, Vec3d w, Vec3d z, int color) {}
    public record GradientQuad(MatrixStack.Entry entry, Vec3d x, Vec3d y, Vec3d w, Vec3d z, int colorX, int colorY, int colorW, int colorZ) {}
    private record FlashBolt(List<Vec3d> path, float scale) {}
}
