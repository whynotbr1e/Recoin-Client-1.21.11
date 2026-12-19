package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.MemoryStack;
import ru.recoin.common.util.render.RectBatchGate;
import ru.recoin.core.Main;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public class DirectRectPipeline {
    private static final Identifier PIPELINE_ID = Identifier.of("recoin", "pipeline/direct_rect");
    private static final Identifier SHADER = Identifier.of("recoin", "core/recoin_direct_rect");
    private static final int BUFFER_SIZE = 256;
    private static final int RECT_BYTES = 12 * 4 * Float.BYTES;
    private static final int SMALL_BATCH_SIZE = 8;
    private static final int BATCH_SIZE = 64;
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1F, 1F, 1F, 1F);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    static final RenderPipeline PIPELINE = pipeline(PIPELINE_ID, 1);
    static final RenderPipeline SMALL_PIPELINE = pipeline(Identifier.of("recoin", "pipeline/direct_rect_small"), SMALL_BATCH_SIZE);
    static final RenderPipeline BATCH_PIPELINE = pipeline(Identifier.of("recoin", "pipeline/direct_rect_batch"), BATCH_SIZE);

    private static RenderPipeline pipeline(Identifier location, int capacity) {
        var builder = RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(location)
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("RectData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false);
        if (capacity > 1) builder.withShaderDefine("RECOIN_RECT_BATCH_SIZE", capacity);
        return RenderPipelines.register(builder.build());
    }

    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer dataBuffer;
    private final int[] nineColors = new int[9];
    private final int[] scissorBounds = new int[4];
    private boolean scissorActive;
    private boolean batching;
    private int batchCount;
    private final StableUniformCache singleRects = new StableUniformCache(48, RECT_BYTES);
    private final StableUniformCache smallRects = new StableUniformCache(12, SMALL_BATCH_SIZE * RECT_BYTES);
    private ByteBuffer batchData;
    private DynamicUniformStorage<BatchUpload> smallUniforms;
    private DynamicUniformStorage<BatchUpload> batchUniforms;
    private final boolean[] batchScissorActive = new boolean[BATCH_SIZE];
    private final int[] batchScissors = new int[BATCH_SIZE * 4];
    private final Runnable batchFlush = this::flushBatch;

    public void beginBatch() {
        flushBatch();
        batching = true;
    }

    public void endBatch() {
        batching = false;
        flushBatch();
    }

    public void beginFrame() {
        singleRects.beginFrame();
        smallRects.beginFrame();
        RectBatchGate.clear();
        batching = false;
        batchCount = 0;
        if (smallUniforms != null) smallUniforms.clear();
        if (batchUniforms != null) batchUniforms.clear();
    }

    public void close() {
        singleRects.close();
        smallRects.close();
        RectBatchGate.clear();
        batching = false;
        batchCount = 0;
        if (smallUniforms != null) {
            smallUniforms.close();
            smallUniforms = null;
        }
        if (batchUniforms != null) {
            batchUniforms.close();
            batchUniforms = null;
        }
        if (dummyVertexBuffer != null) {
            dummyVertexBuffer.close();
            dummyVertexBuffer = null;
        }
        MemoryUtil.memFree(batchData);
        MemoryUtil.memFree(dataBuffer);
        batchData = null;
        dataBuffer = null;
    }

    public void drawRect(float x, float y, float width, float height, int[] colors, float[] radii, float innerBlur) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getFramebuffer() == null) return;

        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();
        float guiScale = getGuiScale(client);
        float aaPadding = innerBlur < 0.0F ? 2.0F / Math.max(guiScale, 0.001F) : 0.0F;
        float screenPadding = Math.max(aaPadding, 1.0F / Math.max(guiScale, 0.001F));
        if (x + width + screenPadding <= 0.0F || y + height + screenPadding <= 0.0F
                || x - screenPadding >= screenWidth || y - screenPadding >= screenHeight) return;
        if (!updateVisibleScissor(x - aaPadding, y - aaPadding,
                width + aaPadding * 2.0F, height + aaPadding * 2.0F)) return;
        if (allTransparent(colors)) return;

        ensureInitialized();

        if (batching) {
            if (batchData == null) batchData = MemoryUtil.memAlloc(BATCH_SIZE * RECT_BYTES);
            if (batchCount == BATCH_SIZE) flushBatch();
            batchData.clear().position(batchCount * RECT_BYTES);
            writeRect(batchData, x, y, width, height, screenWidth, screenHeight, guiScale, innerBlur, colors, radii);
            queueBatch(client);
            return;
        }

        writeRect(dataBuffer.clear(), x, y, width, height, screenWidth, screenHeight, guiScale, innerBlur, colors, radii);
        GpuBufferSlice effectUniform1 = EffectUniforms.write(dataBuffer.flip());
        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "recoin:direct_rect_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(),
                OptionalDouble.empty())) {
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, dummyVertexBuffer);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("RectData", effectUniform1);
            if (scissorActive) {
                int scale = (int) client.getWindow().getScaleFactor();
                renderPass.enableScissor(
                        scissorBounds[0] * scale,
                        client.getWindow().getHeight() - (scissorBounds[1] + scissorBounds[3]) * scale,
                        scissorBounds[2] * scale,
                        scissorBounds[3] * scale
                );
            }
            renderPass.draw(0, 6);
        }
    }

    private void queueBatch(MinecraftClient client) {
        RectBatchGate.mark(batchFlush);
        int index = batchCount++;
        batchScissorActive[index] = scissorActive;
        if (scissorActive) {
            int scale = (int) client.getWindow().getScaleFactor();
            int offset = index * 4;
            batchScissors[offset] = scissorBounds[0] * scale;
            batchScissors[offset + 1] = client.getWindow().getHeight() - (scissorBounds[1] + scissorBounds[3]) * scale;
            batchScissors[offset + 2] = scissorBounds[2] * scale;
            batchScissors[offset + 3] = scissorBounds[3] * scale;
        }
    }

    private void flushBatch() {
        RectBatchGate.clear();
        int count = batchCount;
        if (count == 0) return;
        batchCount = 0;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getFramebuffer() == null) return;
        ByteBuffer bytes = batchData.clear().limit(count * RECT_BYTES);
        GpuBufferSlice rectData;
        RenderPipeline pipeline;
        if (count == 1) {
            // The first batch entry has the same std140 layout as a standalone RectData.
            pipeline = PIPELINE;
            rectData = singleRects.lookup(bytes);
            if (rectData == null) rectData = EffectUniforms.write(bytes);
        } else if (count <= SMALL_BATCH_SIZE) {
            pipeline = SMALL_PIPELINE;
            rectData = smallRects.lookup(bytes);
            if (rectData == null) {
                if (smallUniforms == null) {
                    smallUniforms = new DynamicUniformStorage<>("recoin:direct_rect_small", SMALL_BATCH_SIZE * RECT_BYTES, 8);
                }
                rectData = smallUniforms.write(new BatchUpload(bytes));
            }
        } else {
            pipeline = BATCH_PIPELINE;
            if (batchUniforms == null) {
                batchUniforms = new DynamicUniformStorage<>("recoin:direct_rect_batch", BATCH_SIZE * RECT_BYTES, 4);
            }
            rectData = batchUniforms.write(new BatchUpload(bytes));
        }
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "recoin:direct_rect_batch",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(),
                OptionalDouble.empty())) {
            renderPass.setPipeline(pipeline);
            renderPass.setVertexBuffer(0, dummyVertexBuffer);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", transforms);
            renderPass.setUniform("RectData", rectData);
            for (int first = 0; first < count; ) {
                int end = first + 1;
                while (end < count && sameScissor(first, end)) end++;
                if (batchScissorActive[first]) {
                    int offset = first * 4;
                    renderPass.enableScissor(batchScissors[offset], batchScissors[offset + 1],
                            batchScissors[offset + 2], batchScissors[offset + 3]);
                } else {
                    renderPass.disableScissor();
                }
                renderPass.draw(first * 6, (end - first) * 6);
                first = end;
            }
        }
    }

    private boolean sameScissor(int left, int right) {
        if (batchScissorActive[left] != batchScissorActive[right]) return false;
        return !batchScissorActive[left] || Arrays.equals(batchScissors, left * 4, left * 4 + 4,
                batchScissors, right * 4, right * 4 + 4);
    }

    private static final class BatchUpload implements DynamicUniformStorage.Uploadable {
        private final ByteBuffer data;

        private BatchUpload(ByteBuffer data) {
            this.data = data;
        }

        @Override
        public void write(ByteBuffer target) {
            target.put(data);
        }
    }

    private boolean updateVisibleScissor(float x, float y, float width, float height) {
        scissorActive = false;
        Main main = Main.getInstance();
        if (main == null || main.getScissorManager() == null) return true;

        if (!main.getScissorManager().copyCurrentBounds(scissorBounds)) return true;

        int left = (int) Math.floor(x);
        int top = (int) Math.floor(y);
        int right = (int) Math.ceil(x + width);
        int bottom = (int) Math.ceil(y + height);
        int clippedLeft = Math.max(left, scissorBounds[0]);
        int clippedTop = Math.max(top, scissorBounds[1]);
        int clippedRight = Math.min(right, scissorBounds[0] + scissorBounds[2]);
        int clippedBottom = Math.min(bottom, scissorBounds[1] + scissorBounds[3]);

        if (clippedRight <= clippedLeft || clippedBottom <= clippedTop) return false;

        scissorActive = true;
        return true;
    }

    private boolean allTransparent(int[] colors) {
        for (int color : colors) {
            if (((color >>> 24) & 0xFF) != 0) return false;
        }
        return true;
    }

    private void ensureInitialized() {
        if (dataBuffer != null) return;
        dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer dummyData = stack.malloc(4).putInt(0).flip();
            dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "recoin:direct_rect_dummy_vertex", GpuBuffer.USAGE_VERTEX, dummyData);
        } catch (RuntimeException | Error failure) {
            MemoryUtil.memFree(dataBuffer);
            dataBuffer = null;
            throw failure;
        }
    }

    private void writeRect(ByteBuffer target, float x, float y, float width, float height,
                           float screenWidth, float screenHeight, float guiScale,
                           float innerBlur, int[] colors, float[] radii) {
        target.putFloat(x).putFloat(y).putFloat(width).putFloat(height);
        target.putFloat(screenWidth).putFloat(screenHeight).putFloat(guiScale).putFloat(innerBlur);
        target.putFloat(radii[0]).putFloat(radii[1]).putFloat(radii[2]).putFloat(radii[3]);
        if (colors.length == 1 || colors.length == 4 && colors[0] == colors[1]
                && colors[0] == colors[2] && colors[0] == colors[3]) {
            int color = colors[0];
            float r = ((color >> 16) & 255) / 255.0F;
            float g = ((color >> 8) & 255) / 255.0F;
            float b = (color & 255) / 255.0F;
            float a = (color >>> 24) / 255.0F;
            for (int i = 0; i < 9; i++) target.putFloat(r).putFloat(g).putFloat(b).putFloat(a);
            return;
        }
        for (int color : to9Colors(colors)) {
            target.putFloat(((color >> 16) & 255) / 255.0F);
            target.putFloat(((color >> 8) & 255) / 255.0F);
            target.putFloat((color & 255) / 255.0F);
            target.putFloat((color >>> 24) / 255.0F);
        }
    }

    private int[] to9Colors(int[] colors) {
        if (colors.length == 4) {
            nineColors[0] = colors[0];
            nineColors[1] = blend(colors[0], colors[1]);
            nineColors[2] = colors[1];
            nineColors[3] = blend(colors[0], colors[3]);
            nineColors[4] = blend(colors[0], colors[1], colors[2], colors[3]);
            nineColors[5] = blend(colors[1], colors[2]);
            nineColors[6] = colors[3];
            nineColors[7] = blend(colors[3], colors[2]);
            nineColors[8] = colors[2];
        } else {
            for (int i = 0; i < 9; i++) nineColors[i] = colors[i % colors.length];
        }
        return nineColors;
    }

    private int blend(int first, int second) {
        int a = ((first >>> 24) & 0xFF) + ((second >>> 24) & 0xFF);
        int r = ((first >>> 16) & 0xFF) + ((second >>> 16) & 0xFF);
        int g = ((first >>> 8) & 0xFF) + ((second >>> 8) & 0xFF);
        int b = (first & 0xFF) + (second & 0xFF);
        return ((a / 2) << 24) | ((r / 2) << 16) | ((g / 2) << 8) | (b / 2);
    }

    private int blend(int first, int second, int third, int fourth) {
        int a = ((first >>> 24) & 0xFF) + ((second >>> 24) & 0xFF) + ((third >>> 24) & 0xFF) + ((fourth >>> 24) & 0xFF);
        int r = ((first >>> 16) & 0xFF) + ((second >>> 16) & 0xFF) + ((third >>> 16) & 0xFF) + ((fourth >>> 16) & 0xFF);
        int g = ((first >>> 8) & 0xFF) + ((second >>> 8) & 0xFF) + ((third >>> 8) & 0xFF) + ((fourth >>> 8) & 0xFF);
        int b = (first & 0xFF) + (second & 0xFF) + (third & 0xFF) + (fourth & 0xFF);
        return ((a / 4) << 24) | ((r / 4) << 16) | ((g / 4) << 8) | (b / 4);
    }

    private float getGuiScale(MinecraftClient client) {
        int scaledWidth = Math.max(1, client.getWindow().getScaledWidth());
        return (float) client.getWindow().getFramebufferWidth() / (float) scaledWidth;
    }
}
