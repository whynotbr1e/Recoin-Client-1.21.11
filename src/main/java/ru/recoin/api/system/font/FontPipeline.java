package ru.recoin.api.system.font;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import ru.recoin.mixins.DrawContextAccessor;
import ru.recoin.api.mods.zakoopt.gl.RawVertices;
import ru.recoin.core.Main;
import ru.recoin.implement.screens.menu.MenuScreen;

public class FontPipeline {
    private static final Identifier PIPELINE_ID = Identifier.of("recoin", "pipeline/msdf");
    private static final Identifier SHADER_ID = Identifier.of("recoin", "core/msdf");
    private static final Identifier GUI_PIPELINE_ID = Identifier.of("recoin", "pipeline/msdf_gui");
    private static final Identifier GUI_SHADER_ID = Identifier.of("recoin", "core/msdf_gui");
    private static final float FIXED_GUI_SCALE = 2.0F;
    private static final int MAX_CHARS = 256;
    private static final int HEADER_BYTES = 64;
    private static final int BUFFER_SIZE = HEADER_BYTES + MAX_CHARS * 64;
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1F, 1F, 1F, 1F);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final int[] LEGACY_COLORS = new int[32];

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(SHADER_ID)
                    .withFragmentShader(SHADER_ID)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("FontData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());

    private static final RenderPipeline GUI_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(GUI_PIPELINE_ID)
                    .withVertexShader(GUI_SHADER_ID)
                    .withFragmentShader(GUI_SHADER_ID)
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, VertexFormat.DrawMode.QUADS)
                    .withSampler("Sampler0")
                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());

    private static final RenderPipeline GUI_GLOW_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/msdf_gui_glow"))
                    .withVertexShader(GUI_SHADER_ID)
                    .withFragmentShader(GUI_SHADER_ID)
                    .withShaderDefine("MSDF_GLOW")
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, VertexFormat.DrawMode.QUADS)
                    .withSampler("Sampler0")
                    .withBlend(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE))
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());

    static {
        for (int i = 0; i < 16; i++) {
            int shadow = (i >> 3 & 1) * 85;
            int r = (i >> 2 & 1) * 170 + shadow;
            int g = (i >> 1 & 1) * 170 + shadow;
            int b = (i & 1) * 170 + shadow;
            if (i == 6) r += 85;
            LEGACY_COLORS[i] = (255 << 24) | (r << 16) | (g << 8) | b;
            LEGACY_COLORS[i + 16] = ((r & 0xFCFCFC) >> 2 << 24) | (r << 16) | (g << 8) | b;
        }
    }

    private static boolean menuTextBatchActive = false;

    public static void prepareLoadingGuiPipeline() throws IOException {
        String transforms = readLoadingShader("include/dynamictransforms.glsl").replaceAll("(?m)^#version[^\\r\\n]*", "");
        String projection = readLoadingShader("include/projection.glsl").replaceAll("(?m)^#version[^\\r\\n]*", "");
        String vertex = readLoadingShader("core/msdf_gui.vsh")
                .replace("#moj_import <minecraft:dynamictransforms.glsl>", transforms)
                .replace("#moj_import <minecraft:projection.glsl>", projection);
        String fragment = readLoadingShader("core/msdf_gui.fsh")
                .replace("#moj_import <minecraft:dynamictransforms.glsl>", transforms);
        if (!RenderSystem.getDevice().precompilePipeline(GUI_PIPELINE,
                (id, type) -> type == ShaderType.VERTEX ? vertex : fragment).isValid()) {
            throw new IOException("Loading MSDF shader compilation failed");
        }
    }

    private static String readLoadingShader(String path) throws IOException {
        String namespace = path.startsWith("include/") ? "minecraft" : "recoin";
        try (InputStream stream = FontPipeline.class.getResourceAsStream("/assets/" + namespace + "/shaders/" + path)) {
            if (stream == null) throw new IOException("Missing loading font shader: " + path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public static void setMenuTextBatchActive(boolean active) {
        menuTextBatchActive = active;
    }

    public static boolean isMenuTextBatchActive() {
        return menuTextBatchActive;
    }

    private int charCountInBatch;
    private GpuBuffer uniformBuffer;
    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer dataBuffer;
    private FontAtlas currentAtlas;
    private float currentOutlineWidth;
    private int currentOutlineColor;
    private final List<GuiTextBatch> guiTextBatches = new ArrayList<>();
    private final List<GuiTextBatch> guiTextBatchPool = new ArrayList<>();
    private final GuiGlyphBuffer clipA = new GuiGlyphBuffer();
    private final GuiGlyphBuffer clipB = new GuiGlyphBuffer();
    private final GuiGlyphBuffer queuedCharScratch = new GuiGlyphBuffer();
    private final TextSlot[] textSlots = new TextSlot[512];
    private final TextSlot[] batchSlots = new TextSlot[1024];
    private final GuiGlyphRun.Cache movingLabels = new GuiGlyphRun.Cache();

    // Store only repeated, stationary labels. Never retain a pooled GUI snapshot:
    // clearing a layer allows its buffers to be overwritten by the next draw.
    private static final class TextSlot {
        FontAtlas atlas;
        String text;
        float x, y, size, sx, sy, tx, ty;
        int color;
        MsdfGuiElement element;
        GuiGlyphBuffer glyphs;
        float minX, minY, maxX, maxY;
        boolean ready;

        boolean matches(FontAtlas atlas, String text, float x, float y, float size, int color,
                        float sx, float sy, float tx, float ty) {
            if (this.atlas == atlas && this.x == x && this.y == y && this.size == size
                    && this.color == color && this.sx == sx && this.sy == sy && this.tx == tx
                    && this.ty == ty && text.equals(this.text)) return true;
            this.atlas = atlas;
            this.text = text;
            this.x = x;
            this.y = y;
            this.size = size;
            this.color = color;
            this.sx = sx;
            this.sy = sy;
            this.tx = tx;
            this.ty = ty;
            element = null;
            ready = false;
            return false;
        }
    }
    private final Vector2f queuedGlyphP0 = new Vector2f();
    private final Vector2f queuedGlyphP1 = new Vector2f();
    private final Vector2f queuedGlyphP2 = new Vector2f();
    private final Vector2f queuedGlyphP3 = new Vector2f();
    private final FormatResult formatScratch = new FormatResult();

    private static final class GuiTextBatch {
        private Identifier texture;
        private ScreenRect scissor;
        private final GuiGlyphBuffer chars = new GuiGlyphBuffer(256);
        private float minX = Float.MAX_VALUE;
        private float minY = Float.MAX_VALUE;
        private float maxX = -Float.MAX_VALUE;
        private float maxY = -Float.MAX_VALUE;

        private void reset(Identifier texture, ScreenRect scissor) {
            this.texture = texture;
            this.scissor = scissor;
            this.chars.clear();
            this.minX = Float.MAX_VALUE;
            this.minY = Float.MAX_VALUE;
            this.maxX = -Float.MAX_VALUE;
            this.maxY = -Float.MAX_VALUE;
        }

        private void release() {
            this.texture = null;
            this.scissor = null;
            this.chars.clear();
        }

        private void add(GuiGlyphBuffer newChars, float minX, float minY, float maxX, float maxY) {
            chars.addAll(newChars);
            this.minX = Math.min(this.minX, minX);
            this.minY = Math.min(this.minY, minY);
            this.maxX = Math.max(this.maxX, maxX);
            this.maxY = Math.max(this.maxY, maxY);
        }

        private ScreenRect bounds() {
            return new ScreenRect((int) Math.floor(minX), (int) Math.floor(minY),
                    Math.max(1, (int) Math.ceil(maxX) - (int) Math.floor(minX)),
                    Math.max(1, (int) Math.ceil(maxY) - (int) Math.floor(minY)));
        }
    }

    private record MsdfGuiElement(GuiGlyphBuffer chars, Identifier texture, ScreenRect bounds, ScreenRect scissor, boolean glow)
            implements SimpleGuiElementRenderState {
        private MsdfGuiElement(GuiGlyphBuffer chars, Identifier texture, ScreenRect bounds, ScreenRect scissor) {
            this(chars, texture, bounds, scissor, false);
        }

        @Override
        public void setupVertices(VertexConsumer vertexConsumer) {
            VertexFormat format = VertexFormats.POSITION_TEXTURE_COLOR_LIGHT;
            if (chars.size() >= 8 && format.getVertexSize() == GuiGlyphBuffer.VERTEX_BYTES
                    && java.nio.ByteOrder.nativeOrder() == java.nio.ByteOrder.LITTLE_ENDIAN
                    && RawVertices.accepts(vertexConsumer, format)) {
                for (int first = 0; first < chars.size(); first += 64) {
                    int count = Math.min(64, chars.size() - first);
                    try (MemoryStack stack = MemoryStack.stackPush()) {
                        ByteBuffer data = stack.malloc(count * 4 * GuiGlyphBuffer.VERTEX_BYTES);
                        chars.writeVertices(data, first, count);
                        RawVertices.push(vertexConsumer, stack, MemoryUtil.memAddress(data.flip()), count * 4, format);
                    }
                }
                return;
            }
            for (int i = 0; i < chars.size(); i++) {
                int packedRange = Math.round(chars.value(i, 13) * 100.0F);
                int color = chars.color(i);
                float u0 = chars.value(i, 8), v0 = chars.value(i, 9), u1 = chars.value(i, 10), v1 = chars.value(i, 11);
                vertexConsumer.vertex(chars.value(i, 0), chars.value(i, 1), 0.0F).texture(u0, v0).color(color).light(packedRange, 0);
                vertexConsumer.vertex(chars.value(i, 2), chars.value(i, 3), 0.0F).texture(u0, v1).color(color).light(packedRange, 2);
                vertexConsumer.vertex(chars.value(i, 4), chars.value(i, 5), 0.0F).texture(u1, v1).color(color).light(packedRange, 3);
                vertexConsumer.vertex(chars.value(i, 6), chars.value(i, 7), 0.0F).texture(u1, v0).color(color).light(packedRange, 1);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            if (glow) {
                ru.recoin.common.util.render.HudLayer.noteHudAdditive();
                return GUI_GLOW_PIPELINE;
            }
            return GUI_PIPELINE;
        }

        @Override
        public TextureSetup textureSetup() {
            AbstractTexture abstractTexture = MinecraftClient.getInstance().getTextureManager().getTexture(texture);
            return ru.recoin.common.util.render.GuiTextureCache.get(abstractTexture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
        }

        @Override
        public ScreenRect scissorArea() {
            return scissor;
        }
    }

    private int getFixedScaledWidth() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return 960;
        return client.getWindow().getScaledWidth();
    }

    private int getFixedScaledHeight() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return 540;
        return client.getWindow().getScaledHeight();
    }

    private float getFixedGuiScale() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return 2.0F;
        return (float) client.getWindow().getScaleFactor();
    }

    private void ensureInitialized() {
        if (dataBuffer == null) dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        if (dummyVertexBuffer == null) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                        () -> "recoin:font_dummy_vertex", GpuBuffer.USAGE_VERTEX, stack.calloc(4));
            }
        }
    }

    void close() {
        java.util.Arrays.fill(textSlots, null);
        java.util.Arrays.fill(batchSlots, null);
        movingLabels.clear();
        charCountInBatch = 0;
        guiTextBatches.clear();
        guiTextBatchPool.clear();
        currentAtlas = null;
        if (uniformBuffer != null) {
            uniformBuffer.close();
            uniformBuffer = null;
        }
        if (dummyVertexBuffer != null) {
            dummyVertexBuffer.close();
            dummyVertexBuffer = null;
        }
        if (dataBuffer != null) {
            MemoryUtil.memFree(dataBuffer);
            dataBuffer = null;
        }
    }

    public void drawText(FontAtlas atlas, String text, float x, float y, float size, int color) {
        drawText(atlas, text, x, y, size, color, 0, 0, 0);
    }

    public void drawTextQueued(DrawContext context, FontAtlas atlas, String text, float x, float y, float size, int color) {
        drawTextQueued(context, atlas, text, x, y, size, color, false);
    }

    public void drawTextGlowQueued(DrawContext context, FontAtlas atlas, String text, float x, float y, float size, int color) {
        drawTextQueued(context, atlas, text, x, y, size, color, true);
    }

    private void drawTextQueued(DrawContext context, FontAtlas atlas, String text, float x, float y, float size, int color, boolean glow) {
        if (context == null || text == null || text.isEmpty()) return;
        atlas.ensureLoaded();
        if (atlas.getGlyphCount() == 0) return;

        GuiGlyphBuffer chars = queuedCharScratch;
        chars.clear();
        float scale = size / atlas.getFontSize();
        float pxRange = atlas.getDistanceRange();
        float cursorX = x;
        float cursorY = y;
        int currentColor = color;
        int prevCodePoint = -1;
        var matrices = context.getMatrices();
        boolean affine = matrices.m01() == 0.0F && matrices.m10() == 0.0F;
        float m00 = matrices.m00(), m11 = matrices.m11(), m20 = matrices.m20(), m21 = matrices.m21();
        TextSlot repeated = null;
        if (affine && !glow && text.length() <= (menuTextBatchActive ? 32 : 64)) {
            TextSlot[] slots = menuTextBatchActive ? batchSlots : textSlots;
            int hash = 31 * (31 * text.hashCode() + Float.hashCode(x)) + Float.hashCode(y);
            int index = (hash ^ (hash >>> 16)) & (slots.length - 1);
            TextSlot slot = slots[index];
            if (slot == null) slots[index] = slot = new TextSlot();
            if (slot.matches(atlas, text, x, y, size, color, m00, m11, m20, m21)) {
                if (menuTextBatchActive && slot.ready) {
                    // Batch.add copies the glyphs. Clipping and layer order still use the current frame.
                    queueGuiText(atlas.getTextureId(), Main.getInstance().getScissorManager().currentScreenRect(),
                            slot.glyphs, slot.minX, slot.minY, slot.maxX, slot.maxY);
                    return;
                }
                if (slot.element != null && Objects.equals(slot.element.scissor(),
                        Main.getInstance().getScissorManager().currentScreenRect())) {
                    ((DrawContextAccessor) context).recoin$getState().addSimpleElement(slot.element);
                    return;
                }
                repeated = slot;
            }
        }
        GuiGlyphRun run = affine && menuTextBatchActive && !glow && repeated == null
                ? movingLabels.lookup(atlas, text, size, color) : null;
        if (run != null && run.ready) {
            run.emit(chars, x, y, m00, m11, m20, m21, pxRange);
            if (!chars.isEmpty()) {
                queueGuiText(atlas.getTextureId(), Main.getInstance().getScissorManager().currentScreenRect(),
                        chars, run.minX, run.minY, run.maxX, run.maxY);
            }
            return;
        }
        boolean hasFormatting = text.indexOf('\u00A7') >= 0 || text.indexOf('&') >= 0
                || text.indexOf('\uFFFD') >= 0 || text.indexOf('\u23CF') >= 0 || text.indexOf('\u0412') >= 0;
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;

        int len = text.length();
        for (int i = 0; i < len; ) {
            char ch = text.charAt(i);
            int codePoint;
            int charCount;
            if (!Character.isHighSurrogate(ch)) {
                codePoint = ch;
                charCount = 1;
            } else {
                codePoint = text.codePointAt(i);
                charCount = Character.charCount(codePoint);
            }
            if (hasFormatting) {
                FormatResult format = readFormat(text, i, charCount, color);
                if (format.consumed > 0) {
                    if (format.hasColor) currentColor = format.color;
                    i += format.consumed;
                    continue;
                }
            }

            if (codePoint == '\n') {
                cursorX = x;
                cursorY += atlas.getLineHeight() * scale;
                prevCodePoint = -1;
                i += charCount;
                continue;
            }

            boolean syntheticUnderscore = false;
            MsdfGlyph glyph = atlas.getGlyph(codePoint);
            if (glyph == null && codePoint == '_') {
                glyph = atlas.getGlyph('-');
                syntheticUnderscore = glyph != null;
            }
            if (glyph == null) glyph = atlas.getGlyph('?');
            if (glyph == null) {
                if (run != null) run.append(null, 0, size * 0.5F, scale, 0, currentColor);
                cursorX += size * 0.5F;
                i += charCount;
                continue;
            }

            float kerning = atlas.getKerning(prevCodePoint, codePoint) * scale;
            cursorX += kerning;
            prevCodePoint = codePoint;
            float yOffset = glyph.yOffset * scale + (syntheticUnderscore ? size * 0.35F : 0.0F);
            if (run != null) run.append(glyph, kerning, glyph.xAdvance * scale, scale, yOffset, currentColor);
            if (glyph.width > 0 && glyph.height > 0) {
                float gx0 = cursorX + glyph.xOffset * scale;
                float gy0 = cursorY + yOffset;
                float gx1 = gx0 + glyph.width * scale;
                float gy1 = gy0 + glyph.height * scale;
                if (affine) {
                    float ax = gx0 * m00 + m20;
                    float ay = gy0 * m11 + m21;
                    float bx = gx1 * m00 + m20;
                    float by = gy1 * m11 + m21;
                    chars.add(ax, ay, ax, by, bx, by, bx, ay,
                            glyph.u0, glyph.v0, glyph.u1, glyph.v1, currentColor, pxRange);
                    float loX = Math.min(ax, bx), hiX = Math.max(ax, bx);
                    float loY = Math.min(ay, by), hiY = Math.max(ay, by);
                    if (loX < minX) minX = loX;
                    if (loY < minY) minY = loY;
                    if (hiX > maxX) maxX = hiX;
                    if (hiY > maxY) maxY = hiY;
                } else {
                    Vector2f p0 = matrices.transformPosition(gx0, gy0, queuedGlyphP0);
                    Vector2f p1 = matrices.transformPosition(gx0, gy1, queuedGlyphP1);
                    Vector2f p2 = matrices.transformPosition(gx1, gy1, queuedGlyphP2);
                    Vector2f p3 = matrices.transformPosition(gx1, gy0, queuedGlyphP3);
                    chars.add(p0.x, p0.y, p1.x, p1.y, p2.x, p2.y, p3.x, p3.y,
                            glyph.u0, glyph.v0, glyph.u1, glyph.v1, currentColor, pxRange);
                    minX = Math.min(minX, Math.min(Math.min(p0.x, p1.x), Math.min(p2.x, p3.x)));
                    minY = Math.min(minY, Math.min(Math.min(p0.y, p1.y), Math.min(p2.y, p3.y)));
                    maxX = Math.max(maxX, Math.max(Math.max(p0.x, p1.x), Math.max(p2.x, p3.x)));
                    maxY = Math.max(maxY, Math.max(Math.max(p0.y, p1.y), Math.max(p2.y, p3.y)));
                }
            }
            cursorX += glyph.xAdvance * scale;
            i += charCount;
        }

        if (run != null) run.ready = true;
        if (!chars.isEmpty()) {
            ScreenRect scissor = Main.getInstance().getScissorManager().currentScreenRect();
            if (menuTextBatchActive && !glow) {
                if (repeated != null) {
                    if (repeated.glyphs == null) repeated.glyphs = new GuiGlyphBuffer(chars.size());
                    repeated.glyphs.clear();
                    repeated.glyphs.addAll(chars);
                    repeated.minX = minX;
                    repeated.minY = minY;
                    repeated.maxX = maxX;
                    repeated.maxY = maxY;
                    repeated.ready = true;
                }
                queueGuiText(atlas.getTextureId(), scissor, chars, minX, minY, maxX, maxY);
            } else {
                ScreenRect bounds = new ScreenRect((int) Math.floor(minX), (int) Math.floor(minY),
                        Math.max(1, (int) Math.ceil(maxX) - (int) Math.floor(minX)),
                        Math.max(1, (int) Math.ceil(maxY) - (int) Math.floor(minY)));
                var state = ((DrawContextAccessor) context).recoin$getState();
                GuiGlyphBuffer glyphs = repeated == null ? snapshotGlyphs(state, chars) : new GuiGlyphBuffer(chars);
                MsdfGuiElement element = new MsdfGuiElement(glyphs, atlas.getTextureId(), bounds, scissor, glow);
                if (repeated != null) repeated.element = element;
                state.addSimpleElement(element);
            }
        }
        chars.clear();
    }

    private static GuiGlyphBuffer snapshotGlyphs(Object state, GuiGlyphBuffer source) {
        return state instanceof GuiGlyphBuffer.SnapshotOwner owner
                ? owner.recoin$snapshotGlyphs(source) : new GuiGlyphBuffer(source);
    }

    public void flushQueuedText(DrawContext context) {
        flushQueuedText(context, List.of());
    }

    public void flushQueuedText(DrawContext context, List<FontRenderer.TextOcclusion> occlusions) {
        if (context == null || guiTextBatches.isEmpty()) {
            releaseQueuedBatches();
            return;
        }

        var state = ((DrawContextAccessor) context).recoin$getState();
        for (GuiTextBatch batch : guiTextBatches) {
            GuiGlyphBuffer visible = batch.chars;
            for (FontRenderer.TextOcclusion occlusion : occlusions) {
                if (occlusion.x() >= batch.maxX || occlusion.y() >= batch.maxY
                        || occlusion.x() + occlusion.width() <= batch.minX
                        || occlusion.y() + occlusion.height() <= batch.minY) continue;
                GuiGlyphBuffer clipped = visible == clipA ? clipB : clipA;
                clipped.clear();
                for (int i = 0; i < visible.size(); i++) {
                    clipped.addOutside(visible, i, occlusion.x(), occlusion.y(), occlusion.width(), occlusion.height());
                }
                visible = clipped;
                if (visible.isEmpty()) break;
            }
            // Neither scratch buffer can escape into deferred GUI commands.
            if (!visible.isEmpty()) {
                visible = snapshotGlyphs(state, visible);
                state.addSimpleElement(
                        new MsdfGuiElement(visible, batch.texture, batch.bounds(), batch.scissor));
            }
        }
        releaseQueuedBatches();
    }

    // A widget can reuse the previous widget's last atlas only for its first
    // batch. Later textures must keep their original first-use order.
    private int firstWidgetBatch;

    void nextWidget() {
        firstWidgetBatch = guiTextBatches.size();
    }

    private void releaseQueuedBatches() {
        firstWidgetBatch = 0;
        for (int i = 0; i < guiTextBatches.size(); i++) {
            GuiTextBatch batch = guiTextBatches.get(i);
            batch.release();
            if (guiTextBatchPool.size() < 64) guiTextBatchPool.add(batch);
        }
        guiTextBatches.clear();
    }

    private void queueGuiText(Identifier texture, ScreenRect scissor, GuiGlyphBuffer chars,
                              float minX, float minY, float maxX, float maxY) {
        int size = guiTextBatches.size();
        if (firstWidgetBatch == size && size != 0) {
            GuiTextBatch last = guiTextBatches.getLast();
            if (last.texture.equals(texture) && Objects.equals(last.scissor, scissor)) firstWidgetBatch--;
        }
        for (int i = firstWidgetBatch; i < size; i++) {
            GuiTextBatch batch = guiTextBatches.get(i);
            if (batch.texture.equals(texture) && Objects.equals(batch.scissor, scissor)) {
                batch.add(chars, minX, minY, maxX, maxY);
                return;
            }
        }

        GuiTextBatch batch = guiTextBatchPool.isEmpty()
                ? new GuiTextBatch()
                : guiTextBatchPool.remove(guiTextBatchPool.size() - 1);
        batch.reset(texture, scissor);
        batch.add(chars, minX, minY, maxX, maxY);
        guiTextBatches.add(batch);
    }

    public void drawText(FontAtlas atlas, String text, float x, float y, float size, int color,
                         float outlineWidth, int outlineColor, float rotation) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getFramebuffer() == null || text == null || text.isEmpty()) return;
        atlas.ensureLoaded();
        if (atlas.getGlyphCount() == 0) return;
        ensureInitialized();

        if (currentAtlas != null && (currentAtlas != atlas || currentOutlineWidth != outlineWidth || currentOutlineColor != outlineColor)) {
            flush();
        }

        currentAtlas = atlas;
        currentOutlineWidth = outlineWidth;
        currentOutlineColor = outlineColor;

        float scale = size / atlas.getFontSize();
        float cursorX = x;
        float cursorY = y;
        float pivotX = rotation == 0 ? x : x + getTextWidth(atlas, text, size) / 2F;
        float pivotY = rotation == 0 ? y : y + getTextHeight(atlas, text, size) / 2F;
        float rotationRad = (float) Math.toRadians(rotation);
        int currentColor = color;
        int prevCodePoint = -1;

        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            int charCount = Character.charCount(codePoint);

            FormatResult format = readFormat(text, i, charCount, color);
            if (format.consumed > 0) {
                if (format.hasColor) currentColor = format.color;
                i += format.consumed;
                continue;
            }

            if (codePoint == '\n') {
                cursorX = x;
                cursorY += atlas.getLineHeight() * scale;
                prevCodePoint = -1;
                i += charCount;
                continue;
            }

            boolean syntheticUnderscore = false;
            MsdfGlyph glyph = atlas.getGlyph(codePoint);
            if (glyph == null && codePoint == '_') {
                glyph = atlas.getGlyph('-');
                syntheticUnderscore = glyph != null;
            }
            if (glyph == null) glyph = atlas.getGlyph('?');
            if (glyph == null) {
                cursorX += size * 0.5F;
                i += charCount;
                continue;
            }

            cursorX += atlas.getKerning(prevCodePoint, codePoint) * scale;
            prevCodePoint = codePoint;
            float glyphX = cursorX + glyph.xOffset * scale;
            float glyphY = cursorY + glyph.yOffset * scale + (syntheticUnderscore ? size * 0.35F : 0.0F);
            float glyphW = glyph.width * scale;
            float glyphH = glyph.height * scale;

            if (glyph.width > 0 && glyph.height > 0) {
                // Reserve the std140 header until the final glyph count is known.
                if (charCountInBatch == 0) dataBuffer.clear().position(HEADER_BYTES);
                dataBuffer.putFloat(glyphX).putFloat(glyphY).putFloat(glyphW).putFloat(glyphH);
                dataBuffer.putFloat(glyph.u0).putFloat(glyph.v0).putFloat(glyph.u1).putFloat(glyph.v1);
                putColor(currentColor);
                dataBuffer.putFloat(rotationRad).putFloat(pivotX).putFloat(pivotY).putFloat(scale);
                charCountInBatch++;
            }
            cursorX += glyph.xAdvance * scale;

            if (charCountInBatch >= MAX_CHARS) {
                flush();
                currentAtlas = atlas;
                currentOutlineWidth = outlineWidth;
                currentOutlineColor = outlineColor;
            }
            i += charCount;
        }

        if (charCountInBatch != 0 && currentAtlas != null) flush();
    }

    public void flush() {
        try {
            if (charCountInBatch != 0 && currentAtlas != null) drawBatch();
        } finally {
            charCountInBatch = 0;
            currentAtlas = null;
        }
    }

    private void drawBatch() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() == null) return;

        AbstractTexture texture = client.getTextureManager().getTexture(currentAtlas.getTextureId());
        GpuTextureView textureView;
        try {
            textureView = texture.getGlTextureView();
        } catch (Exception exception) {
            return;
        }

        prepareUniformData(currentAtlas, currentOutlineWidth, currentOutlineColor);
        if (uniformBuffer == null) {
            uniformBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "recoin:font_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    BUFFER_SIZE);
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToBuffer(uniformBuffer.slice(), dataBuffer);
        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "recoin:font_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(),
                OptionalDouble.empty())) {
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, dummyVertexBuffer);
            renderPass.bindTexture("Sampler0", textureView, sampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("FontData", uniformBuffer);
            renderPass.draw(0, charCountInBatch * 6);
        }

    }

    private void prepareUniformData(FontAtlas atlas, float outlineWidth, int outlineColor) {
        dataBuffer.flip();
        dataBuffer.putFloat(getFixedScaledWidth());
        dataBuffer.putFloat(getFixedScaledHeight());
        dataBuffer.putFloat(getFixedGuiScale());
        dataBuffer.putFloat(outlineWidth);
        putColor(outlineColor);
        dataBuffer.putFloat(atlas.getAtlasWidth());
        dataBuffer.putFloat(atlas.getAtlasHeight());
        dataBuffer.putFloat(atlas.getDistanceRange());
        dataBuffer.putFloat(atlas.getFontSize());
        dataBuffer.putInt(charCountInBatch);
        dataBuffer.putInt(0);
        dataBuffer.putInt(0);
        dataBuffer.putInt(0);

        dataBuffer.rewind();
    }

    private void putColor(int color) {
        dataBuffer.putFloat(((color >> 16) & 0xFF) / 255.0F);
        dataBuffer.putFloat(((color >> 8) & 0xFF) / 255.0F);
        dataBuffer.putFloat((color & 0xFF) / 255.0F);
        dataBuffer.putFloat(((color >> 24) & 0xFF) / 255.0F);
    }

    public float getTextWidth(FontAtlas atlas, String text, float size) {
        atlas.ensureLoaded();
        float scale = size / atlas.getFontSize();
        float width = 0;
        float maxWidth = 0;
        int prevCodePoint = -1;

        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            int charCount = Character.charCount(codePoint);
            FormatResult format = readFormat(text, i, charCount, 0);
            if (format.consumed > 0) {
                i += format.consumed;
                continue;
            }
            if (codePoint == '\n') {
                maxWidth = Math.max(maxWidth, width);
                width = 0;
                prevCodePoint = -1;
                i += charCount;
                continue;
            }
            MsdfGlyph glyph = atlas.getGlyph(codePoint);
            if (glyph == null && codePoint == '_') glyph = atlas.getGlyph('-');
            if (glyph == null) glyph = atlas.getGlyph('?');
            if (glyph != null) {
                width += (atlas.getKerning(prevCodePoint, codePoint) + glyph.xAdvance) * scale;
                prevCodePoint = codePoint;
            } else {
                width += size * 0.5F;
                prevCodePoint = -1;
            }
            i += charCount;
        }

        return Math.max(maxWidth, width);
    }

    public FontRenderer.TextBounds getTextBounds(FontAtlas atlas, String text, float size) {
        atlas.ensureLoaded();
        float scale = size / atlas.getFontSize();
        float cursorX = 0.0F;
        float cursorY = 0.0F;
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        int prevCodePoint = -1;
        for (int i = 0; i < text.length();) {
            int codePoint = text.codePointAt(i);
            int charCount = Character.charCount(codePoint);
            FormatResult format = readFormat(text, i, charCount, 0);
            if (format.consumed > 0) {
                i += format.consumed;
                continue;
            }
            i += charCount;
            if (codePoint == '\n') {
                cursorX = 0.0F;
                cursorY += atlas.getLineHeight() * scale;
                prevCodePoint = -1;
                continue;
            }
            boolean syntheticUnderscore = false;
            MsdfGlyph glyph = atlas.getGlyph(codePoint);
            if (glyph == null && codePoint == '_') {
                glyph = atlas.getGlyph('-');
                syntheticUnderscore = glyph != null;
            }
            if (glyph == null) glyph = atlas.getGlyph('?');
            if (glyph == null) {
                cursorX += size * 0.5F;
                continue;
            }
            cursorX += atlas.getKerning(prevCodePoint, codePoint) * scale;
            prevCodePoint = codePoint;
            if (glyph.width > 0 && glyph.height > 0) {
                float x = cursorX + glyph.xOffset * scale;
                float y = cursorY + glyph.yOffset * scale + (syntheticUnderscore ? size * 0.35F : 0.0F);
                minX = Math.min(minX, x);
                minY = Math.min(minY, y);
                maxX = Math.max(maxX, x + glyph.width * scale);
                maxY = Math.max(maxY, y + glyph.height * scale);
            }
            cursorX += glyph.xAdvance * scale;
        }
        return Float.isFinite(minX) ? new FontRenderer.TextBounds(minX, minY, maxX - minX, maxY - minY)
                : new FontRenderer.TextBounds(0, 0, 0, 0);
    }

    public float getTextHeight(FontAtlas atlas, String text, float size) {
        atlas.ensureLoaded();
        float scale = size / atlas.getFontSize();
        int lines = 1;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') lines++;
        }
        return lines * atlas.getLineHeight() * scale;
    }

    private FormatResult readFormat(String text, int index, int charCount, int defaultColor) {
        int codePoint = text.codePointAt(index);
        if (codePoint != '\u00A7' && codePoint != '&' && codePoint != '\uFFFD' && codePoint != '\u23CF' && codePoint != '\u0412') {
            formatScratch.clear();
            return formatScratch;
        }

        if (codePoint == '\u0412' && index + charCount < text.length() && text.codePointAt(index + charCount) == '\u00A7') {
            charCount += Character.charCount('\u00A7');
            codePoint = '\u00A7';
        }

        if ((codePoint == '\u00A7' || codePoint == '&' || codePoint == '\uFFFD') && index + charCount < text.length()) {
            int next = text.codePointAt(index + charCount);
            if (next == '#' && index + charCount + 7 <= text.length()) {
                try {
                    int rgb = Integer.parseInt(text, index + charCount + 1, index + charCount + 7, 16);
                    formatScratch.set(charCount + 7, true, inheritAlpha((0xFF << 24) | rgb, defaultColor));
                    return formatScratch;
                } catch (Exception ignored) {
                }
            }
            int code = "0123456789abcdefklmnor".indexOf(Character.toLowerCase((char) next));
            if (code >= 0) {
                int consumed = charCount + Character.charCount(next);
                if (code < 16) {
                    formatScratch.set(consumed, true, inheritAlpha(LEGACY_COLORS[code], defaultColor));
                    return formatScratch;
                }
                if (code == 21) {
                    formatScratch.set(consumed, true, defaultColor);
                    return formatScratch;
                }
                formatScratch.set(consumed, false, 0);
                return formatScratch;
            }
        }

        if (codePoint == '\u23CF') {
            int end = text.indexOf('\u23CF', index + charCount);
            if (end > index) {
                try {
                    int argb = Integer.parseInt(text, index + charCount, end, 10);
                    formatScratch.set(end - index + 1, true, inheritAlpha(argb, defaultColor));
                    return formatScratch;
                } catch (NumberFormatException ignored) {
                    formatScratch.set(end - index + 1, false, 0);
                    return formatScratch;
                }
            }
        }

        formatScratch.clear();
        return formatScratch;
    }

    private int inheritAlpha(int color, int defaultColor) {
        int inheritedAlpha = (defaultColor >>> 24) & 0xFF;
        int colorAlpha = (color >>> 24) & 0xFF;
        int alpha = colorAlpha * inheritedAlpha / 255;
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private static final class FormatResult {
        int consumed;
        boolean hasColor;
        int color;

        void set(int consumed, boolean hasColor, int color) {
            this.consumed = consumed;
            this.hasColor = hasColor;
            this.color = color;
        }

        void clear() {
            this.consumed = 0;
            this.hasColor = false;
            this.color = 0;
        }
    }
}
