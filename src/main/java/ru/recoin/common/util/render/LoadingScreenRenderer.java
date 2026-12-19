package ru.recoin.common.util.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.slf4j.LoggerFactory;
import ru.recoin.api.system.font.FontAtlas;
import ru.recoin.api.system.font.FontPipeline;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.pipeline.LaunchIntroPipeline;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.core.Main;
import ru.recoin.mixins.DrawContextAccessor;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class LoadingScreenRenderer {
    private static final Identifier SHADER = Identifier.of("recoin", "core/recoin_loading");
    private static final Identifier LOGO_ATLAS_TEXTURE = Identifier.of("recoin", "loading/combined_icons_atlas");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/loading"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, VertexFormat.DrawMode.QUADS)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).build());
    private static final Identifier BACKGROUND_TEXTURE = Identifier.of("recoin", "loading/background");
    private static final Identifier TEXT_ATLAS_TEXTURE = Identifier.of("recoin", "loading/inter_semi_atlas");
    private static final Identifier TITLE_ATLAS_TEXTURE = Identifier.of("recoin", "loading/inter_bold_atlas");
    private static final String TITLE_LAYOUT = "Запускаем RecoinDLC...";
    private static final String[] LOADING_TITLES = {
            "Запускаем RecoinDLC.", "Запускаем RecoinDLC..", TITLE_LAYOUT
    };
    private static final String LOADING_CAPTION = "Настраиваем всё для вашей комфортной игры";
    private static final long START = System.nanoTime();
    private static String vertexSource;
    private static String fragmentSource;
    private static boolean shaderReady;
    private static boolean failed;
    private static FontAtlas logoAtlas;
    private static FontRenderer logoFont;
    private static FontAtlas textAtlas;
    private static FontRenderer textFont;
    private static FontAtlas titleAtlas;
    private static FontRenderer titleFont;
    private static boolean backgroundReady;
    private static boolean menuAssetsTried;
    private static boolean introReady;
    private static boolean introFailed;

    private LoadingScreenRenderer() {
    }

    public static boolean prepareIntro() {
        if (introReady || introFailed) return introReady;
        try {
            LaunchIntroPipeline.prepare();
            MinecraftClient.getInstance().getTextureManager().registerTexture(LaunchIntroPipeline.LOGO,
                    classpathTexture("/assets/recoin/textures/gui/launch_strokes.png", "recoin_intro_logo"));
            introReady = true;
        } catch (IOException | RuntimeException ex) {
            introFailed = true;
            LoggerFactory.getLogger(LoadingScreenRenderer.class).warn("Using standard loading screen", ex);
        }
        return introReady;
    }

    public static void drawIntro(DrawContext context, float seconds, float opacity, boolean reducedSamples) {
        int w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();
        if ((opacity <= 0 && seconds <= 10.5F) || w <= 0 || h <= 0) return;
        Hud hud = Main.getInstance() == null ? null : Hud.getInstance();
        int first = hud == null ? 0x6C9AFD : hud.themeGradientStart();
        int last = hud == null ? 0x8C7FFF : hud.themeGradientEnd();
        LaunchIntroPipeline.draw(context, w, h, seconds, opacity, first, last, reducedSamples);
        opacity *= 1F - Math.clamp((seconds - 10.5F) * 4F, 0F, 1F);
        if (opacity <= 0) return;

        float reveal = Math.clamp((seconds - 8.64F) / .72F, 0F, 1F);
        float show = reveal * reveal * (3F - 2F * reveal);
        if (show <= 0 || titleAtlas == null) return;
        DrawContext previous = Render2DUtil.getActiveContext();
        Render2DUtil.setActiveContext(context);
        try {
            if (titleFont == null) titleFont = new FontRenderer(titleAtlas, 32F, 64F);
            MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
            drawFitted(context, matrix, titleFont, "Recoin Client", w * .5F, h * (.635F - .016F * show),
                    h * .034F, false, Math.round(255 * show * opacity) << 24 | 0xFFFFFF);
            float caption = Math.clamp((seconds - 9.06F) / .62F, 0F, 1F);
            if (textAtlas != null && caption > 0) {
                if (textFont == null) textFont = new FontRenderer(textAtlas, 32F, 64F);
                drawFitted(context, matrix, textFont, "B U I L D    /    3.0", w * .5F, h * .67F,
                        h * .011F, false, Math.round(148 * caption * opacity) << 24 | 0xFFFFFF);
                var profile = Main.getInstance() == null ? null : Main.getInstance().getClientInfoProvider();
                String name = profile == null ? null : profile.userName();
                if (name == null || name.isBlank()) name = MinecraftClient.getInstance().getSession().getUsername();
                drawFitted(context, matrix, textFont, "Welcome back, " + name, w * .5F, h * .728F,
                        h * .016F, false, Math.round(222 * caption * opacity) << 24 | 0xFFFFFF);
            }
            FontRenderer.flushQueuedText(context);
        } finally {
            Render2DUtil.setActiveContext(previous);
        }
    }

    public static boolean prepare() {
        if (failed) return false;
        try {
            if (vertexSource == null) {
                vertexSource = readShader("vsh");
                fragmentSource = readShader("fsh");
            }
            if (!shaderReady) {
                if (!RenderSystem.getDevice().precompilePipeline(PIPELINE,
                        (id, type) -> type == ShaderType.VERTEX ? vertexSource : fragmentSource).isValid()) {
                    throw new IllegalStateException("Loading shader compilation failed");
                }
                shaderReady = true;
            }
            prepareLogoFont();
            prepareMenuAssets();
            return true;
        } catch (IOException | RuntimeException exception) {
            failed = true;
            LoggerFactory.getLogger(LoadingScreenRenderer.class).error("Cannot initialize loading screen", exception);
            return false;
        }
    }

    public static void drawBackground(DrawContext context, int width, int height) {
        if (context == null || width <= 0 || height <= 0) return;
        prepare();
        drawThemeBackground(context, width, height, currentThemeColor(), 1.0F);
    }

    public static void draw(DrawContext context, float opacity, float progress) {
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        float alpha = Math.clamp(opacity, 0.0F, 1.0F);
        if (alpha <= 0.0F || width <= 0 || height <= 0) return;
        drawWinterBackground(context, width, height, alpha);
        int accent = currentThemeColor();
        float k = height / 1080.0F;
        float centerX = width / 2.0F;
        float centerY = height / 2.0F;
        float pixel = 1.0F / Math.max(1.0F, (float) MinecraftClient.getInstance().getWindow().getScaleFactor());
        float radius = 96.0F * k;
        float thickness = Math.max(pixel * 2.0F, 3.0F * k);
        int alphaByte = Math.clamp(Math.round(alpha * 255.0F), 0, 255);
        MenuDraw.ring(context, centerX, centerY, radius, thickness, pixel, 0.0F, 1.0F,
                Math.round(alphaByte * 0.08F) << 24 | 0xFFFFFF);
        float shown = Math.clamp(progress, 0.0F, 1.0F);
        if (shown > 0.001F) {
            MenuDraw.ring(context, centerX, centerY, radius, thickness, pixel, 0.0F, shown, alphaByte << 24 | accent);
        }
        float spin = ((System.nanoTime() - START) % 1_400_000_000L) / 1_400_000_000.0F;
        MenuDraw.ring(context, centerX, centerY, radius, thickness, pixel, spin, spin + 0.06F,
                Math.round(alphaByte * 0.55F) << 24 | accent);
        context.createNewRootLayer();

        DrawContext previousContext = Render2DUtil.getActiveContext();
        Render2DUtil.setActiveContext(context);
        try {
            MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
            if (logoFont == null) logoFont = new FontRenderer(logoAtlas, 32.0F, 64.0F);
            drawFitted(context, matrix, logoFont, "\uE108", centerX, centerY - 10.0F * k, 86.0F * k, true,
                    alphaByte << 24 | accent);
            if (textFont == null && textAtlas != null) textFont = new FontRenderer(textAtlas, 32.0F, 64.0F);
            if (titleFont == null) {
                FontAtlas atlas = titleAtlas != null ? titleAtlas : textAtlas;
                if (atlas != null) titleFont = new FontRenderer(atlas, 32.0F, 64.0F);
            }
            if (titleFont != null) {
                int stage = (int) (((System.nanoTime() - START) / 400_000_000L) % LOADING_TITLES.length);
                drawFitted(context, matrix, titleFont, LOADING_TITLES[stage], TITLE_LAYOUT,
                        centerX, centerY + 34.0F * k, 12.0F * 0.727F * k, false,
                        Math.round(alphaByte * 0.9F) << 24 | 0xFFFFFF);
            }
            if (textFont != null) {
                drawFitted(context, matrix, textFont, LOADING_CAPTION, centerX, centerY + 128.0F * k,
                        12.0F * 0.727F * k, false, Math.round(alphaByte * 0.5F) << 24 | 0xFFFFFF);
            }
            FontRenderer.flushQueuedText(context);
        } finally {
            Render2DUtil.setActiveContext(previousContext);
        }
    }

    private static void drawFitted(DrawContext context, MatrixStack matrix, FontRenderer font, String text,
                                   float centerX, float centerY, float size, boolean byWidth, int color) {
        drawFitted(context, matrix, font, text, text, centerX, centerY, size, byWidth, color);
    }

    private static void drawFitted(DrawContext context, MatrixStack matrix, FontRenderer font, String text,
                                   String layoutText, float centerX, float centerY, float size, boolean byWidth, int color) {
        FontRenderer.TextBounds bounds = font.getStringBounds(layoutText);
        FontRenderer.TextBounds cap = byWidth ? bounds : font.getStringBounds("H");
        float measure = byWidth ? bounds.width() : cap.height();
        if (measure <= 0.0F) return;
        float scale = size / measure;
        context.getMatrices().pushMatrix();
        try {
            context.getMatrices().translate(centerX, centerY);
            context.getMatrices().scale(scale, scale);
            float x = -bounds.width() / 2.0F - bounds.x();
            float y = -cap.height() / 2.0F - cap.y() - Render2DUtil.getTextYOffset();
            font.drawString(matrix, text, x, y, color);
        } finally {
            context.getMatrices().popMatrix();
        }
    }

    private static void drawWinterBackground(DrawContext context, int width, int height, float alpha) {
        int alphaByte = Math.clamp(Math.round(alpha * 255.0F), 0, 255);
        if (backgroundReady) {
            float screenAspect = (float) width / height;
            float imageAspect = 1920.0F / 1080.0F;
            float u0 = 0.0F, v0 = 0.0F, u1 = 1.0F, v1 = 1.0F;
            if (screenAspect > imageAspect) {
                float visible = imageAspect / screenAspect;
                v0 = (1.0F - visible) / 2.0F;
                v1 = v0 + visible;
            } else {
                float visible = screenAspect / imageAspect;
                u0 = (1.0F - visible) / 2.0F;
                u1 = u0 + visible;
            }
            MenuDraw.texture(context, BACKGROUND_TEXTURE, 0.0F, 0.0F, width, height, u0, v0, u1, v1,
                    alphaByte << 24 | 0xFFFFFF);
            context.fill(0, 0, width, height, Math.round(alpha * 175.0F) << 24 | 0x080E19);
        } else {
            context.fill(0, 0, width, height, alphaByte << 24 | 0x121212);
        }
        context.createNewRootLayer();
    }

    private static NativeImageBackedTexture classpathTexture(String path, String name) throws IOException {
        try (InputStream stream = LoadingScreenRenderer.class.getResourceAsStream(path)) {
            if (stream == null) throw new IOException("Missing texture: " + path);
            NativeImage image = NativeImage.read(stream);
            try {
                return new NativeImageBackedTexture(() -> name, image);
            } catch (RuntimeException exception) {
                image.close();
                throw exception;
            }
        }
    }

    private static void prepareMenuAssets() {
        if (menuAssetsTried) return;
        menuAssetsTried = true;
        try {
            // The splash runs before the resource reload can supply the menu blur shaders.
            MinecraftClient.getInstance().getTextureManager().registerTexture(BACKGROUND_TEXTURE,
                    classpathTexture("/assets/recoin/textures/menu/winter_loading.png", "recoin_loading_background"));
            backgroundReady = true;
        } catch (IOException | RuntimeException exception) {
            LoggerFactory.getLogger(LoadingScreenRenderer.class).warn("Cannot load loading background", exception);
        }
        try {
            FontAtlas atlas = new FontAtlas(Identifier.of("recoin", "fonts/inter-semi.json"), TEXT_ATLAS_TEXTURE);
            atlas.forceLoad();
            if (atlas.getGlyphCount() == 0) throw new IOException("Loading text atlas has no glyphs");
            MinecraftClient.getInstance().getTextureManager().registerTexture(TEXT_ATLAS_TEXTURE,
                    classpathTexture("/assets/recoin/fonts/inter-semi.png", "recoin_loading_text_atlas"));
            textAtlas = atlas;
        } catch (IOException | RuntimeException exception) {
            LoggerFactory.getLogger(LoadingScreenRenderer.class).warn("Cannot load loading text font", exception);
        }
        try {
            FontAtlas atlas = new FontAtlas(Identifier.of("recoin", "fonts/inter-bold.json"), TITLE_ATLAS_TEXTURE);
            atlas.forceLoad();
            if (atlas.getGlyphCount() == 0) throw new IOException("Loading title atlas has no glyphs");
            MinecraftClient.getInstance().getTextureManager().registerTexture(TITLE_ATLAS_TEXTURE,
                    classpathTexture("/assets/recoin/fonts/inter-bold.png", "recoin_loading_title_atlas"));
            titleAtlas = atlas;
        } catch (IOException | RuntimeException exception) {
            LoggerFactory.getLogger(LoadingScreenRenderer.class).warn("Cannot load loading title font", exception);
        }
    }

    private static void prepareLogoFont() throws IOException {
        if (logoAtlas != null) return;
        FontPipeline.prepareLoadingGuiPipeline();
        FontAtlas atlas = new FontAtlas(Identifier.of("recoin", "fonts/combined-icons.json"), LOGO_ATLAS_TEXTURE);
        atlas.forceLoad();
        if (atlas.getGlyphCount() == 0) throw new IOException("Loading font atlas has no glyphs");
        try (InputStream stream = LoadingScreenRenderer.class.getResourceAsStream(
                "/assets/recoin/fonts/combined-icons.png")) {
            if (stream == null) throw new IOException("Missing loading font atlas texture");
            NativeImage image = NativeImage.read(stream);
            NativeImageBackedTexture texture;
            try {
                texture = new NativeImageBackedTexture(() -> "recoin_loading_font_atlas", image);
            } catch (RuntimeException exception) {
                image.close();
                throw exception;
            }
            try {
                MinecraftClient.getInstance().getTextureManager().registerTexture(LOGO_ATLAS_TEXTURE, texture);
            } catch (RuntimeException exception) {
                texture.close();
                throw exception;
            }
            logoAtlas = atlas;
        }
    }

    private static int currentThemeColor() {
        try {
            Hud hud = Hud.getInstance();
            return hud == null ? ColorUtil.getClientColor() & 0x00FFFFFF : hud.themeColor() & 0x00FFFFFF;
        } catch (RuntimeException exception) {
            return 0xB6A8E8;
        }
    }

    private static void drawThemeBackground(DrawContext context, int width, int height, int color, float opacity) {
        long cycle = 60_000_000_000L;
        int time = (int) (((System.nanoTime() - START) % cycle) * 65535L / cycle);
        Matrix3x2f pose = new Matrix3x2f(context.getMatrices());
        float ax = pose.m20(), ay = pose.m21();
        float bx = pose.m00() * width + pose.m20(), by = pose.m01() * width + pose.m21();
        float cx = pose.m00() * width + pose.m10() * height + pose.m20();
        float cy = pose.m01() * width + pose.m11() * height + pose.m21();
        float dx = pose.m10() * height + pose.m20(), dy = pose.m11() * height + pose.m21();
        int left = (int) Math.floor(Math.min(Math.min(ax, bx), Math.min(cx, dx)));
        int top = (int) Math.floor(Math.min(Math.min(ay, by), Math.min(cy, dy)));
        ScreenRect bounds = new ScreenRect(left, top,
                (int) Math.ceil(Math.max(Math.max(ax, bx), Math.max(cx, dx))) - left,
                (int) Math.ceil(Math.max(Math.max(ay, by), Math.max(cy, dy))) - top);
        ScreenRect scissor = Main.getInstance() == null ? null
                : Main.getInstance().getScissorManager().currentScreenRect();
        context.createNewRootLayer();
        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new LoadingBackgroundElement(
                ax, ay, bx, by, cx, cy, dx, dy, color & 0x00FFFFFF,
                Math.clamp(Math.round(opacity * 255.0F), 0, 255) << 24, time, bounds, scissor));
        context.createNewRootLayer();
    }

    private record LoadingBackgroundElement(float ax, float ay, float bx, float by, float cx, float cy,
                                            float dx, float dy, int color, int alpha, int time,
                                            ScreenRect bounds, ScreenRect scissorArea)
            implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertices) {
            int argb = alpha | color;
            vertices.vertex(ax, ay, 0).texture(0, 0).color(argb).light(time, 0);
            vertices.vertex(dx, dy, 0).texture(0, 1).color(argb).light(time, 0);
            vertices.vertex(cx, cy, 0).texture(1, 1).color(argb).light(time, 0);
            vertices.vertex(bx, by, 0).texture(1, 0).color(argb).light(time, 0);
        }

        @Override
        public RenderPipeline pipeline() { return PIPELINE; }

        @Override
        public TextureSetup textureSetup() { return TextureSetup.empty(); }
    }

    private static String readShader(String extension) throws IOException {
        String path = "/assets/recoin/shaders/core/recoin_loading." + extension;
        try (InputStream stream = LoadingScreenRenderer.class.getResourceAsStream(path)) {
            if (stream == null) throw new IOException("Missing shader: " + path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
