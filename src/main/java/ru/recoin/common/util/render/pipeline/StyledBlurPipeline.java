package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import ru.recoin.compat.handglass.pipeline.KawaseBlurPipeline;
import ru.recoin.core.Main;
import ru.recoin.common.util.render.HudLayer;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.features.modules.render.Hud;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.BitSet;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.IntToDoubleFunction;

public class StyledBlurPipeline {
    private static final Identifier PIPELINE_ID = Identifier.of("recoin", "pipeline/styled_blur");
    private static final Identifier SHADER = Identifier.of("recoin", "core/recoin_styled_blur");
    private static final int BUFFER_SIZE = 128;
    private static final float BLUR_BUFFER_SCALE = 0.35F;
    private static final int BLUR_TILE_SIZE = 16;
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1F, 1F, 1F, 1F);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    static final RenderPipeline PIPELINE = createBlurPipeline(PIPELINE_ID, SHADER, true);
    // Both Gaussian passes always output alpha 1. Only the final composite needs blending.
    static final RenderPipeline GAUSSIAN_PIPELINE = createBlurPipeline(
            Identifier.of("recoin", "pipeline/styled_blur_gaussian"), SHADER, false);
    static final RenderPipeline HUD_PIPELINE = createBlurPipeline(
            Identifier.of("recoin", "pipeline/blurred_round_rectangle"),
            Identifier.of("recoin", "core/blurred_round_rectangle"), true);

    private static RenderPipeline createBlurPipeline(Identifier location, Identifier fragment, boolean blend) {
        var builder = RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(location)
                    .withVertexShader(SHADER)
                    .withFragmentShader(fragment)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("BlurData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false);
        if (blend) builder.withBlend(BlendFunction.TRANSLUCENT);
        else builder.withoutBlend();
        return RenderPipelines.register(builder.build());
    }

    private static final Identifier GLASS_SHADER = Identifier.of("recoin", "core/recoin_liquid_glass_hud");
    private static final RenderPipeline GLASS_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/liquid_glass_hud"))
                    .withVertexShader(GLASS_SHADER)
                    .withFragmentShader(GLASS_SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("GlassData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withSampler("Sampler1")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private final KawaseBlurPipeline hudBlur = new KawaseBlurPipeline();
    private HudBackdrop hudBackdrop;
    private GpuBufferSlice[] hudRows = new GpuBufferSlice[16];
    private final float[] hudRowRadii = new float[4];

    private record HudBackdrop(Framebuffer source, CommandEncoder encoder, GpuBufferSlice transforms, GpuSampler sampler,
                               GpuTextureView texture, float offset, int width, int height,
                               float screenWidth, float screenHeight, float guiScale) {
    }
    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer dataBuffer;
    private ByteBuffer glassBuffer;
    private CommandEncoder preparedEncoder;
    private GpuBufferSlice preparedTransforms;
    private GpuSampler preparedSampler;
    private float preparedScreenWidth;
    private float preparedScreenHeight;
    private float preparedGuiScale;
    private int preparedFbWidth;
    private int preparedFbHeight;
    private final BlurBackdrop backdrop = new BlurBackdrop("recoin:styled_blur_copy");
    private GpuTexture tempTexture;
    private GpuTextureView tempTextureView;
    private GpuTexture preparedTexture;
    private GpuTextureView preparedTextureView;
    private int lastWidth;
    private float lastBufferScale = BLUR_BUFFER_SCALE;
    private int lastHeight;
    private int lastBlurWidth;
    private int lastBlurHeight;
    private final int[] scissorBounds = new int[4];
    private final float[] fullFrameRadii = new float[4];
    private boolean scissorActive;

    private GpuTextureView snapshot;
    private float lastScreenWidth = -1.0F;
    private float lastScreenHeight = -1.0F;
    private float lastGuiScale = -1.0F;
    private boolean preparedBlurValid;
    // Four pixel bounds per missing rectangle, reused across calls.
    private int[] blurRects = new int[32];
    private final BitSet preparedTiles = new BitSet();
    // Keep only tile coordinates. All pixels still come from the current frame.
    private final int[] hudRequests = new int[4 * 64];
    private int hudRequestSize;
    private long hudRequestFrame = -2;
    private float hudRequestRadius;
    private int hudRequestWidth, hudRequestHeight;
    private int haloLeft, haloRight, haloBottom, haloTop;
    private float preparedBlurRadius = -1.0F;
    private GpuBufferSlice horizontalData, verticalData;
    private long uniformFrame;
    private boolean liveMode;

    public void beginFrame() {
        horizontalData = verticalData = null;
        hudBackdrop = null;
        preparedEncoder = null;
        preparedTransforms = null;
        preparedSampler = null;
        snapshot = null;
        preparedBlurValid = false;
        preparedTiles.clear();
    }

    public void setLiveMode(boolean liveMode) {
        this.liveMode = liveMode;
    }

    public void drawBlur(float x, float y, float width, float height, float radius, float[] radii, int color) {
        drawBlur(x, y, width, height, radius, radii, color, 0.58F,
                Math.min(1.0F, ((color >>> 24) & 0xFF) / (255.0F * 0.58F)));
    }

    public void drawBlur(float x, float y, float width, float height, float radius, float[] radii, int color,
                         float tintStrength, float opacity) {
        drawBlur(x, y, width, height, radius, radii, color, tintStrength, opacity, false);
    }

    public void drawHudBlur(float x, float y, float width, float height, float offset, float[] radii, int color,
                            float tintStrength, float opacity) {
        drawBlur(x, y, width, height, offset, radii, color, tintStrength, opacity, true);
    }

    private void drawBlur(float x, float y, float width, float height, float radius, float[] radii, int color,
                          float tintStrength, float opacity, boolean classicHud) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getFramebuffer() == null || client.getFramebuffer().getColorAttachment() == null) {
            return;
        }

        if (!updateVisibleScissor(x, y, width, height)) return;
        if (classicHud) {
            if (!prepareHudFrame(client, radius)) return;
        } else if (!prepareFrame(x, y, width, height, radius)) return;
        CommandEncoder encoder = preparedEncoder;
        GpuBufferSlice dynamicTransforms = preparedTransforms;
        GpuSampler sampler = preparedSampler;

        prepareUniformData(x, y, width, height, preparedScreenWidth, preparedScreenHeight,
                preparedFbWidth, preparedFbHeight, preparedGuiScale, radius, radii, color, 0.0F, 0.0F,
                tintStrength, opacity);
        GpuBufferSlice effectUniform1 = EffectUniforms.writePanel(dataBuffer);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "recoin:styled_blur_mask_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(),
                OptionalDouble.empty())) {
            renderPass.setPipeline(classicHud ? HUD_PIPELINE : PIPELINE);
            renderPass.setVertexBuffer(0, dummyVertexBuffer);
            renderPass.bindTexture("Sampler0", classicHud ? hudBackdrop.texture() : preparedTextureView, sampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("BlurData", effectUniform1);
            applyScissor(renderPass, client);
            renderPass.draw(0, 6);
        }
    }

    public void drawHudBlurRows(float x, float y, float width, float headerHeight, float rowOffset,
                                float rowHeight, float rowStep, float offset, float[] headerRadii, float rowRadius,
                                int tint, float tintStrength, float opacity, int rowCount, IntToDoubleFunction rowAlpha) {
        MinecraftClient client = MinecraftClient.getInstance();
        float height = rowCount == 0 ? headerHeight : rowOffset + (rowCount - 1) * rowStep + rowHeight;
        if (client.getFramebuffer() == null || !updateVisibleScissor(x, y, width, height)
                || !prepareHudFrame(client, offset)) return;

        if (hudRows.length <= rowCount) {
            hudRows = Arrays.copyOf(hudRows, Math.max(hudRows.length * 2, rowCount + 1));
        }
        int count = 0;
        try {
            hudRows[count++] = writeHudMask(x, y, width, headerHeight, headerRadii, tint, tintStrength, opacity);
            Arrays.fill(hudRowRadii, rowRadius);
            float top = y + rowOffset;
            for (int i = 0; i < rowCount; i++) {
                float progress = Math.clamp((float) rowAlpha.applyAsDouble(i), 0.0F, 1.0F);
                if (progress <= 0.0F) continue;
                hudRows[count++] = writeHudMask(x, top, width, rowHeight * progress,
                        hudRowRadii, tint, tintStrength, progress * opacity);
                top += rowStep * progress;
            }

            try (RenderPass pass = preparedEncoder.createRenderPass(
                    () -> "recoin:classic_hud_rows", client.getFramebuffer().getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(HUD_PIPELINE);
                pass.setVertexBuffer(0, dummyVertexBuffer);
                pass.bindTexture("Sampler0", hudBackdrop.texture(), preparedSampler);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", preparedTransforms);
                applyScissor(pass, client);
                for (int i = 0; i < count; i++) {
                    pass.setUniform("BlurData", hudRows[i]);
                    pass.draw(0, 6);
                }
            }
        } finally {
            Arrays.fill(hudRows, 0, count, null);
        }
    }

    private GpuBufferSlice writeHudMask(float x, float y, float width, float height, float[] radii,
                                        int tint, float tintStrength, float opacity) {
        prepareUniformData(x, y, width, height, preparedScreenWidth, preparedScreenHeight, preparedFbWidth,
                preparedFbHeight, preparedGuiScale, 0.0F, radii, tint, 0.0F, 0.0F, tintStrength, opacity);
        return EffectUniforms.writePanel(dataBuffer);
    }

    public void drawLiquidGlass(float x, float y, float width, float height, float blurRadius, float[] radii,
                                int tint, float tintStrength, float opacity,
                                float refraction, float chromatic, float specular, float frost) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getFramebuffer() == null || client.getFramebuffer().getColorAttachment() == null) {
            return;
        }
        if (opacity <= 0.0F) return;

        float margin = 9.0F;
        float reach = 15.0F * Math.max(0.0F, refraction) + 3.0F;
        if (!updateVisibleScissor(x - margin, y - margin, width + margin * 2.0F, height + margin * 2.0F)) return;
        if (!prepareFrame(x - reach, y - reach, width + reach * 2.0F, height + reach * 2.0F, blurRadius)) return;

        if (glassBuffer == null) glassBuffer = MemoryUtil.memAlloc(256);
        writeGlassData(x, y, width, height, margin, radii, tint, tintStrength, opacity,
                refraction, chromatic, specular, frost);
        GpuBufferSlice glassUniform = EffectUniforms.write(glassBuffer);

        try (RenderPass renderPass = preparedEncoder.createRenderPass(
                () -> "recoin:liquid_glass_hud_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(),
                OptionalDouble.empty())) {
            renderPass.setPipeline(GLASS_PIPELINE);
            renderPass.setVertexBuffer(0, dummyVertexBuffer);
            renderPass.bindTexture("Sampler0", preparedTextureView, preparedSampler);
            renderPass.bindTexture("Sampler1", snapshot, preparedSampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", preparedTransforms);
            renderPass.setUniform("GlassData", glassUniform);
            applyScissor(renderPass, client);
            renderPass.draw(0, 6);
        }
    }

    private void applyScissor(RenderPass renderPass, MinecraftClient client) {
        if (!scissorActive) return;
        int scale = (int) client.getWindow().getScaleFactor();
        renderPass.enableScissor(
                scissorBounds[0] * scale,
                client.getWindow().getHeight() - (scissorBounds[1] + scissorBounds[3]) * scale,
                scissorBounds[2] * scale,
                scissorBounds[3] * scale
        );
    }

    private void writeGlassData(float x, float y, float width, float height, float margin, float[] radii,
                                int tint, float tintStrength, float opacity,
                                float refraction, float chromatic, float specular, float frost) {
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000.0F;
        ByteBuffer b = glassBuffer;
        b.clear();
        putVec4(b, x, y, width, height);
        putVec4(b, preparedScreenWidth, preparedScreenHeight, preparedGuiScale, time);
        putVec4(b, preparedFbWidth, preparedFbHeight, margin, 0.0F);
        putVec4(b, radii[0], radii[1], radii[2], radii[3]);
        putVec4(b, ((tint >> 16) & 0xFF) / 255.0F, ((tint >> 8) & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, tintStrength);
        putVec4(b, refraction, chromatic, specular, 0.0F);
        putVec4(b, frost, opacity, 13.0F, 0.0F);
        b.flip();
    }

    private static void putVec4(ByteBuffer b, float x, float y, float z, float w) {
        b.putFloat(x).putFloat(y).putFloat(z).putFloat(w);
    }

    private boolean prepareHudFrame(MinecraftClient client, float offset) {
        Framebuffer source = HudLayer.source(client.getFramebuffer());
        if (source == null || source.getColorAttachmentView() == null) return false;
        int width = source.textureWidth;
        int height = source.textureHeight;
        float screenWidth = client.getWindow().getScaledWidth();
        float screenHeight = client.getWindow().getScaledHeight();
        float guiScale = getGuiScale(client);
        HudBackdrop backdrop = hudBackdrop;
        if (backdrop == null || backdrop.source() != source || backdrop.width() != width || backdrop.height() != height
                || backdrop.offset() != offset || backdrop.screenWidth() != screenWidth
                || backdrop.screenHeight() != screenHeight || backdrop.guiScale() != guiScale) {
            ensureInitialized();
            GpuTextureView view = hudBlur.blurHud(source.getColorAttachment(), source.getColorAttachmentView(), width, height, offset);
            if (view == null) return false;
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                    .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
            backdrop = new HudBackdrop(source, RenderSystem.getDevice().createCommandEncoder(), transforms,
                    RenderSystem.getSamplerCache().get(FilterMode.LINEAR), view, offset, width, height,
                    screenWidth, screenHeight, guiScale);
            hudBackdrop = backdrop;
        }

        preparedEncoder = backdrop.encoder();
        preparedTransforms = backdrop.transforms();
        preparedSampler = backdrop.sampler();
        preparedScreenWidth = backdrop.screenWidth();
        preparedScreenHeight = backdrop.screenHeight();
        preparedGuiScale = backdrop.guiScale();
        preparedFbWidth = backdrop.width();
        preparedFbHeight = backdrop.height();
        return true;
    }

    private boolean prepareFrame(float x, float y, float width, float height, float radius) {
        MinecraftClient client = MinecraftClient.getInstance();
        ensureInitialized();

        int fbWidth = client.getFramebuffer().textureWidth;
        int fbHeight = client.getFramebuffer().textureHeight;
        boolean recreated = ensureTextures(fbWidth, fbHeight);

        float screenWidth = client.getWindow().getScaledWidth();
        float screenHeight = client.getWindow().getScaledHeight();
        float guiScale = getGuiScale(client);

        if (screenWidth != lastScreenWidth || screenHeight != lastScreenHeight || guiScale != lastGuiScale) {
            snapshot = null;
            preparedBlurValid = false;
            lastScreenWidth = screenWidth;
            lastScreenHeight = screenHeight;
            lastGuiScale = guiScale;
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuTextureView input = backdrop.prepare(encoder, client.getFramebuffer(), recreated ? null : snapshot);
        if (recreated || snapshot != input) {
            snapshot = input;
            preparedBlurValid = false;
        }

        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

        prepareGaussian(x, y, width, height, radius, encoder, dynamicTransforms, sampler,
                screenWidth, screenHeight, fbWidth, fbHeight, guiScale);

        preparedEncoder = encoder;
        preparedTransforms = dynamicTransforms;
        preparedSampler = sampler;
        preparedScreenWidth = screenWidth;
        preparedScreenHeight = screenHeight;
        preparedGuiScale = guiScale;
        preparedFbWidth = fbWidth;
        preparedFbHeight = fbHeight;
        return true;
    }

    private void prepareGaussian(float x, float y, float width, float height, float radius, CommandEncoder encoder,
                                 GpuBufferSlice dynamicTransforms, GpuSampler sampler, float screenWidth,
                                 float screenHeight, int fbWidth, int fbHeight, float guiScale) {
        if (!preparedBlurValid || Math.abs(preparedBlurRadius - radius) > 0.05F) {
            preparedTiles.clear();
            haloLeft = haloRight = 0;
            horizontalData = verticalData = null;
            preparedBlurRadius = radius;
        }
        int columns = (lastBlurWidth + BLUR_TILE_SIZE - 1) / BLUR_TILE_SIZE;
        int rows = (lastBlurHeight + BLUR_TILE_SIZE - 1) / BLUR_TILE_SIZE;
        int firstColumn = 0;
        int endColumn = columns;
        int firstRow = 0;
        int endRow = rows;
        if (Render2DUtil.isHudDecorationActive() || Render2DUtil.isGuiDecorationActive()) {
            double lower = (1.0 - (y + height) * (double) guiScale / fbHeight) * lastBlurHeight;
            double upper = (1.0 - y * (double) guiScale / fbHeight) * lastBlurHeight;
            firstRow = Math.max(0, Math.min(rows, (int) Math.floor((lower - 2.0) / BLUR_TILE_SIZE)));
            endRow = Math.max(0, Math.min(rows, (int) Math.ceil((upper + 2.0) / BLUR_TILE_SIZE)));
            if (lastBlurWidth >= BLUR_TILE_SIZE * 8) {
                double left = x * (double) guiScale / fbWidth * lastBlurWidth;
                double right = (x + width) * (double) guiScale / fbWidth * lastBlurWidth;
                firstColumn = Math.max(0, Math.min(columns, (int) Math.floor((left - 2.0) / BLUR_TILE_SIZE)));
                endColumn = Math.max(0, Math.min(columns, (int) Math.ceil((right + 2.0) / BLUR_TILE_SIZE)));
            }
        }
        int used = 0;
        if (Render2DUtil.isHudDecorationActive()
                && MinecraftClient.getInstance().currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen) {
            long frame = EffectUniforms.frame();
            if (frame != hudRequestFrame) {
                // Stable HUD panels can share a single horizontal/vertical pass pair.
                // A moved or newly visible panel falls through to the normal missing-tile path.
                if (frame == hudRequestFrame + 1 && hudRequestRadius == preparedBlurRadius
                        && hudRequestWidth == lastBlurWidth && hudRequestHeight == lastBlurHeight) {
                    for (int i = 0; i < hudRequestSize; i += 4) {
                        used = collectMissingTiles(columns, hudRequests[i], hudRequests[i + 1],
                                hudRequests[i + 2], hudRequests[i + 3], used);
                    }
                }
                hudRequestFrame = frame;
                hudRequestSize = 0;
                hudRequestRadius = preparedBlurRadius;
                hudRequestWidth = lastBlurWidth;
                hudRequestHeight = lastBlurHeight;
            }
            if (hudRequestRadius == preparedBlurRadius && hudRequestSize < hudRequests.length
                    && hudRequestWidth == lastBlurWidth && hudRequestHeight == lastBlurHeight) {
                hudRequests[hudRequestSize++] = firstColumn;
                hudRequests[hudRequestSize++] = endColumn;
                hudRequests[hudRequestSize++] = firstRow;
                hudRequests[hudRequestSize++] = endRow;
            }
        }
        used = collectMissingTiles(columns, firstColumn, endColumn, firstRow, endRow, used);
        if (used == 0) return;

        preparedBlurValid = false;
        drawBlurRects(encoder, dynamicTransforms, sampler, screenWidth, screenHeight,
                fbWidth, fbHeight, guiScale, preparedBlurRadius, used);
        preparedBlurValid = true;
    }

    private int collectMissingTiles(int columns, int firstColumn, int endColumn, int firstRow, int endRow, int used) {
        for (int row = firstRow; row < endRow; row++) {
            int rowOffset = row * columns;
            int missing = preparedTiles.nextClearBit(rowOffset + firstColumn);
            while (missing < rowOffset + endColumn) {
                int nextPrepared = preparedTiles.nextSetBit(missing);
                int gapEnd = nextPrepared < 0 ? rowOffset + endColumn
                        : Math.min(rowOffset + endColumn, nextPrepared);
                int firstMissingColumn = missing - rowOffset;
                int missingEndColumn = gapEnd - rowOffset;
                int rectangleEndRow = row + 1;
                while (rectangleEndRow < endRow) {
                    int nextOffset = rectangleEndRow * columns;
                    int nextSet = preparedTiles.nextSetBit(nextOffset + firstMissingColumn);
                    if (nextSet >= 0 && nextSet < nextOffset + missingEndColumn) break;
                    rectangleEndRow++;
                }
                if (used == blurRects.length) blurRects = java.util.Arrays.copyOf(blurRects, used * 2);
                blurRects[used++] = firstMissingColumn * BLUR_TILE_SIZE;
                blurRects[used++] = row * BLUR_TILE_SIZE;
                blurRects[used++] = Math.min(lastBlurWidth, missingEndColumn * BLUR_TILE_SIZE);
                blurRects[used++] = Math.min(lastBlurHeight, rectangleEndRow * BLUR_TILE_SIZE);
                for (int preparedRow = row; preparedRow < rectangleEndRow; preparedRow++) {
                    preparedTiles.set(preparedRow * columns + firstMissingColumn,
                            preparedRow * columns + missingEndColumn);
                }
                missing = preparedTiles.nextClearBit(gapEnd);
            }
        }
        return used;
    }

    private void drawHorizontalRect(RenderPass renderPass, float screenWidth, float screenHeight,
                                    int fbWidth, int fbHeight, float guiScale, float radius, int offset) {
        int firstColumn = blurRects[offset], firstRow = blurRects[offset + 1];
        int endColumn = blurRects[offset + 2], endRow = blurRects[offset + 3];
        double ratio = screenHeight * (double) guiScale / fbHeight;
        // The vertical shader offsets 12 taps by radius / 8.4 in framebuffer
        // pixels. The row bounds below already include the linear-filter guard.
        double reach = 12.0 * Math.max(0.0, radius) / 8.4 / fbHeight;
        double lower = Math.max(0.001, Math.min(0.999, 1.0 - ratio + ratio * (firstRow + 0.5) / lastBlurHeight - reach));
        double upper = Math.max(0.001, Math.min(0.999, 1.0 - ratio + ratio * (endRow - 0.5) / lastBlurHeight + reach));
        int tempFirstRow = Math.max(0, (int) Math.floor(lower * lastBlurHeight - 0.5) - 1);
        int tempEndRow = Math.min(lastBlurHeight, (int) Math.ceil(upper * lastBlurHeight + 0.5) + 1);
        double horizontalRatio = screenWidth * (double) guiScale / fbWidth;
        double left = Math.max(0.001, Math.min(0.999,
                horizontalRatio * (firstColumn + 0.5) / lastBlurWidth));
        double right = Math.max(0.001, Math.min(0.999,
                horizontalRatio * (endColumn - 0.5) / lastBlurWidth));
        int tempFirstColumn = Math.max(0, (int) Math.floor(left * lastBlurWidth - 0.5) - 1);
        int tempEndColumn = Math.min(lastBlurWidth, (int) Math.ceil(right * lastBlurWidth + 0.5) + 1);
        // Adjacent panels often read overlapping rows of the horizontal pass.
        // Reuse only full-width intersections from this snapshot and radius.
        int bottom = tempFirstRow, top = tempEndRow;
        if (haloLeft <= tempFirstColumn && haloRight >= tempEndColumn
                && haloBottom <= top && haloTop >= bottom) {
            if (haloBottom <= bottom) {
                tempFirstRow = haloTop;
                if (tempFirstRow >= tempEndRow) return;
                bottom = haloBottom;
            } else if (haloTop >= top) {
                tempEndRow = haloBottom;
                top = haloTop;
            }
        }
        renderPass.enableScissor(tempFirstColumn, tempFirstRow,
                tempEndColumn - tempFirstColumn, tempEndRow - tempFirstRow);
        renderPass.draw(0, 6);
        haloLeft = tempFirstColumn;
        haloRight = tempEndColumn;
        haloBottom = bottom;
        haloTop = top;
    }

    private void drawBlurRects(CommandEncoder encoder, GpuBufferSlice dynamicTransforms, GpuSampler sampler,
                               float screenWidth, float screenHeight, int fbWidth, int fbHeight,
                               float guiScale, float radius, int used) {
        // Only the scissors change between tiles of the same Gaussian pass.
        if (horizontalData == null || uniformFrame != EffectUniforms.frame()) {
            prepareUniformData(0.0F, 0.0F, screenWidth, screenHeight, screenWidth, screenHeight, fbWidth, fbHeight,
                    guiScale, radius, fullFrameRadii, 0xFFFFFFFF, 1.0F, 0.0F, 0.0F, 1.0F);
            horizontalData = EffectUniforms.write(dataBuffer);
            prepareUniformData(0.0F, 0.0F, screenWidth, screenHeight, screenWidth, screenHeight, fbWidth, fbHeight,
                    guiScale, radius, fullFrameRadii, 0xFFFFFFFF, 0.0F, 1.0F, 0.0F, 1.0F);
            verticalData = EffectUniforms.write(dataBuffer);
            uniformFrame = EffectUniforms.frame();
        }

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "recoin:styled_blur_horizontal_pass",
                tempTextureView,
                OptionalInt.empty())) {
            renderPass.setPipeline(GAUSSIAN_PIPELINE);
            renderPass.setVertexBuffer(0, dummyVertexBuffer);
            renderPass.bindTexture("Sampler0", snapshot, sampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("BlurData", horizontalData);
            for (int i = 0; i < used; i += 4) {
                drawHorizontalRect(renderPass, screenWidth, screenHeight, fbWidth, fbHeight, guiScale, radius, i);
            }
        }

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "recoin:styled_blur_vertical_pass",
                preparedTextureView,
                OptionalInt.empty())) {
            renderPass.setPipeline(GAUSSIAN_PIPELINE);
            renderPass.setVertexBuffer(0, dummyVertexBuffer);
            renderPass.bindTexture("Sampler0", tempTextureView, sampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("BlurData", verticalData);
            for (int i = 0; i < used; i += 4) {
                int left = blurRects[i], bottom = blurRects[i + 1];
                renderPass.enableScissor(left, bottom, blurRects[i + 2] - left, blurRects[i + 3] - bottom);
                renderPass.draw(0, 6);
            }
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

        scissorBounds[0] = clippedLeft;
        scissorBounds[1] = clippedTop;
        scissorBounds[2] = clippedRight - clippedLeft;
        scissorBounds[3] = clippedBottom - clippedTop;
        scissorActive = true;
        return true;
    }

    private void ensureInitialized() {
        if (dataBuffer != null) return;

        dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "recoin:styled_blur_dummy_vertex", GpuBuffer.USAGE_VERTEX,
                    stack.malloc(4).putInt(0).flip());
        } catch (RuntimeException | Error failure) {
            close();
            throw failure;
        }
    }

    private boolean ensureTextures(int width, int height) {
        Hud hud = Hud.getInstance();
        float bufferScale = hud != null ? hud.getBlurBufferScale() : BLUR_BUFFER_SCALE;
        if (preparedTextureView != null && lastWidth == width && lastHeight == height && lastBufferScale == bufferScale) {
            return false;
        }
        releaseTextures();
        try {
            createTextures(width, height, bufferScale);
        } catch (RuntimeException | Error failure) {
            releaseTextures();
            throw failure;
        }
        return true;
    }

    public void close() {
        beginFrame();
        Arrays.fill(hudRows, null);
        hudBlur.close();
        releaseTextures();
        if (dummyVertexBuffer != null) {
            dummyVertexBuffer.close();
            dummyVertexBuffer = null;
        }
        if (dataBuffer != null) {
            MemoryUtil.memFree(dataBuffer);
            dataBuffer = null;
        }
        if (glassBuffer != null) {
            MemoryUtil.memFree(glassBuffer);
            glassBuffer = null;
        }
    }

    private void releaseTextures() {
        snapshot = null;
        backdrop.close();
        if (tempTextureView != null) {
            tempTextureView.close();
            tempTextureView = null;
        }
        if (tempTexture != null) {
            tempTexture.close();
            tempTexture = null;
        }
        if (preparedTextureView != null) {
            preparedTextureView.close();
            preparedTextureView = null;
        }
        if (preparedTexture != null) {
            preparedTexture.close();
            preparedTexture = null;
        }
    }

    private void createTextures(int width, int height, float bufferScale) {
        int blurWidth = Math.max(1, Math.round(width * bufferScale));
        int blurHeight = Math.max(1, Math.round(height * bufferScale));
        lastBufferScale = bufferScale;
        snapshot = null;
        tempTexture = RenderSystem.getDevice().createTexture(
                () -> "recoin:styled_blur_temp",
                GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8,
                blurWidth, blurHeight, 1, 1
        );
        tempTextureView = RenderSystem.getDevice().createTextureView(tempTexture);
        preparedTexture = RenderSystem.getDevice().createTexture(
                () -> "recoin:styled_blur_prepared",
                GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8,
                blurWidth, blurHeight, 1, 1
        );
        preparedTextureView = RenderSystem.getDevice().createTextureView(preparedTexture);
        lastWidth = width;
        lastHeight = height;
        lastBlurWidth = blurWidth;
        lastBlurHeight = blurHeight;
        preparedBlurValid = false;
    }

    private void prepareUniformData(float x, float y, float width, float height,
                                    float screenWidth, float screenHeight,
                                    int fbWidth, int fbHeight, float guiScale,
                                    float blurRadius, float[] radii, int color,
                                    float directionX, float directionY, float tintStrength, float opacity) {
        dataBuffer.clear();
        dataBuffer.putFloat(x);
        dataBuffer.putFloat(y);
        dataBuffer.putFloat(width);
        dataBuffer.putFloat(height);
        dataBuffer.putFloat(screenWidth);
        dataBuffer.putFloat(screenHeight);
        dataBuffer.putFloat(guiScale);
        dataBuffer.putFloat(blurRadius);
        dataBuffer.putFloat(fbWidth);
        dataBuffer.putFloat(fbHeight);
        dataBuffer.putFloat(directionX);
        dataBuffer.putFloat(directionY);
        dataBuffer.putFloat(radii[0]);
        dataBuffer.putFloat(radii[1]);
        dataBuffer.putFloat(radii[2]);
        dataBuffer.putFloat(radii[3]);
        dataBuffer.putFloat(((color >> 16) & 0xFF) / 255.0F);
        dataBuffer.putFloat(((color >> 8) & 0xFF) / 255.0F);
        dataBuffer.putFloat((color & 0xFF) / 255.0F);
        dataBuffer.putFloat(((color >> 24) & 0xFF) / 255.0F);
        dataBuffer.putFloat(tintStrength);
        dataBuffer.putFloat(opacity);
        dataBuffer.putFloat(0.0F);
        dataBuffer.putFloat(0.0F);
        dataBuffer.flip();

    }

    private float getGuiScale(MinecraftClient client) {
        int scaledWidth = Math.max(1, client.getWindow().getScaledWidth());
        return (float) client.getWindow().getFramebufferWidth() / (float) scaledWidth;
    }
}
