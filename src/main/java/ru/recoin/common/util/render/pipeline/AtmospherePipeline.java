package ru.recoin.common.util.render.pipeline;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.buffers.GpuBuffer;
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
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.implement.features.modules.render.atmosphere.AtmosphereUniforms;
import ru.recoin.implement.features.modules.render.atmosphere.AtmosphereWorld;
import ru.recoin.implement.features.modules.render.atmosphere.SystemAtmosphereFrame;
import ru.recoin.implement.features.modules.render.atmosphere.SystemAtmosphereSettings;
import ru.recoin.common.util.logger.LoggerUtil;

import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public final class AtmospherePipeline implements AutoCloseable {
    private static final Map<String, Program> PROGRAMS = programs();
    private final Matrix4f inverseViewProjection = new Matrix4f();
    private final Matrix4f inverseProjection = new Matrix4f();
    private final SystemAtmosphereFrame frame = new SystemAtmosphereFrame();
    private final AtmosphereWorld world = new AtmosphereWorld();
    private final Target scene = new Target();
    private final Target sceneDepth = new Target();
    private final Target effect = new Target();
    private final Target lights = new Target();
    private final Target bokeh = new Target();
    private final Target glow = new Target();
    private final Target terrainDepth = new Target();
    private net.minecraft.client.world.ClientWorld terrainWorld;
    private boolean terrainCaptured;
    private AtmosphereUniforms uniforms;
    private GpuBuffer uniformBuffer;
    private GpuBuffer vertexBuffer;
    private final Set<String> invalidPrograms = new HashSet<>();

    private static Map<String, Program> programs() {
        Map<String, Program> result = new LinkedHashMap<>();
        try (var stream = AtmospherePipeline.class.getResourceAsStream("/assets/recoin/atmosphere/world/uniforms.json")) {
            if (stream == null) throw new IllegalStateException("Missing world atmosphere programs");
            JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var value : root.getAsJsonArray("programs")) {
                JsonObject entry = value.getAsJsonObject();
                String name = entry.get("name").getAsString();
                boolean geometry = name.equals("precip") || name.equals("prop");
                var builder = RenderPipeline.builder()
                        .withLocation(Identifier.of("recoin", "pipeline/system_atmosphere/" + name))
                        .withVertexShader(Identifier.of("recoin", "core/system_atmosphere/" + name))
                        .withFragmentShader(Identifier.of("recoin", "core/system_atmosphere/" + name))
                        .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                        .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                        .withDepthTestFunction(geometry ? DepthTestFunction.LEQUAL_DEPTH_TEST : DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(name.equals("prop")).withCull(false);
                if (name.equals("precip")) builder.withBlend(BlendFunction.TRANSLUCENT);
                List<String> samplers = new java.util.ArrayList<>();
                for (var sampler : entry.getAsJsonArray("samplers")) {
                    samplers.add(sampler.getAsString());
                    builder.withSampler(sampler.getAsString());
                }
                if (name.equals("mood_snow")) {
                    samplers.add("Sampler3");
                    builder.withSampler("Sampler3");
                }
                result.put(name, new Program(RenderPipelines.register(builder.build()), List.copyOf(samplers)));
            }
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to load world atmosphere pipelines", exception);
        }
        return Map.copyOf(result);
    }

    public void draw(SystemAtmosphereSettings settings, Matrix4f projection) {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer fb = client.getFramebuffer();
        if (!validProjection(projection) || fb == null || fb.getColorAttachment() == null || fb.getDepthAttachment() == null
                || fb.textureWidth <= 0 || fb.textureHeight <= 0 || client.world == null) return;
        ensure();
        if (settings.kind() >= 0 && settings.kind() != 8) world.update(client.gameRenderer.getCamera().getCameraPos());
        int width = fb.textureWidth, height = fb.textureHeight;
        frame.update(settings, world, uniforms, projection, client.gameRenderer.getCamera(), width, height);
        if (settings.kind() == 1 && (!terrainCaptured || terrainWorld != client.world
                || terrainDepth.texture == null || terrainDepth.texture.getWidth(0) != width
                || terrainDepth.texture.getHeight(0) != height)) uniforms.put("SnowCover", 0.0F);
        terrainCaptured = false;
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        boolean hasProps = frame.propVertices() > 0;
        boolean drawParticles = frame.particleVertices() > 0 && world.ready();
        boolean keepResult = !hasProps && drawParticles;
        // Only the offscreen composite can read the original color without feedback.
        GpuTextureView input = keepResult ? fb.getColorAttachmentView() : null;
        if (input == null || (fb.getColorAttachment().usage() & GpuTexture.USAGE_TEXTURE_BINDING) == 0
                || input.getWidth(0) != width || input.getHeight(0) != height) {
            scene.ensure(width, height, fb.getColorAttachment().getFormat(), false);
            copyScene(encoder, fb);
            input = scene.view;
        }
        GpuTextureView depth = sampleDepth(encoder, fb);
        GpuTextureView auxiliary = world.ready() ? world.view() : input;
        if (settings.kind() >= 0 && uniforms.get("Lights") > 0.001F) {
            int w = Math.max(1, width / 4), h = Math.max(1, height / 4);
            lights.ensure(w, h, TextureFormat.RGBA8, true);
            bokeh.ensure(w, h, TextureFormat.RGBA8, true);
            glow.ensure(w, h, TextureFormat.RGBA8, true);
            uniforms.put("OutSize", w, h);
            uniforms.put("Threshold", 0.65F);
            uniforms.put("Focus", 0.0F);
            if (!drawPass(encoder, "mood_lights", lights.view, null, input, depth, input, 3)) return;
            uniforms.put("MaxRadius", 5.0F);
            uniforms.put("Gain", 1.0F);
            if (!drawPass(encoder, "mood_bokeh", bokeh.view, null, lights.view, lights.view, lights.view, 3)) return;
            uniforms.put("Step", 1.0F);
            uniforms.put("Mix", 0.45F);
            uniforms.put("Tint", 1.0F, 1.0F, 1.0F);
            if (!drawPass(encoder, "mood_streak", glow.view, null, lights.view, bokeh.view, bokeh.view, 3)) return;
            auxiliary = glow.view;
        }
        uniforms.put("OutSize", width, height);
        String name = settings.kind() < 0 ? "dawn" : "mood_" + settings.mode();
        if (keepResult) effect.ensure(width, height, fb.getColorAttachment().getFormat(), true);
        if (!drawPass(encoder, name, keepResult ? effect.view : fb.getColorAttachmentView(),
                null, input, depth, auxiliary, 3)) return;
        if (keepResult) encoder.copyTextureToTexture(effect.texture, fb.getColorAttachment(), 0, 0, 0, 0, 0, width, height);
        if (hasProps) {
            // Geometry uses hardware depth testing. Neither program samples depth.
            drawPass(encoder, "prop", fb.getColorAttachmentView(), fb.getDepthAttachmentView(),
                    null, null, null, frame.propVertices());
        }
        if (drawParticles) {
            if (hasProps) copyScene(encoder, fb);
            drawPass(encoder, "precip", fb.getColorAttachmentView(), fb.getDepthAttachmentView(),
                    hasProps ? scene.view : effect.view, null, world.view(), frame.particleVertices());
        }
    }

    private void copyScene(CommandEncoder encoder, Framebuffer fb) {
        encoder.copyTextureToTexture(fb.getColorAttachment(), scene.texture, 0, 0, 0, 0, 0, fb.textureWidth, fb.textureHeight);
    }

    private GpuTextureView sampleDepth(CommandEncoder encoder, Framebuffer fb) {
        GpuTextureView direct = ScreenEffectResources.sampleableDepth(fb);
        if (direct != null) return direct;
        sceneDepth.ensure(fb.textureWidth, fb.textureHeight, fb.getDepthAttachment().getFormat(), false);
        encoder.copyTextureToTexture(fb.getDepthAttachment(), sceneDepth.texture,
                0, 0, 0, 0, 0, fb.textureWidth, fb.textureHeight);
        return sceneDepth.view;
    }

    private static boolean validProjection(Matrix4f projection) {
        return projection != null && projection.isFinite() && Math.abs(projection.determinant()) > 1.0E-12F;
    }

    public void captureTerrainDepth() {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer fb = client.getFramebuffer();
        terrainCaptured = false;
        if (client.world == null || fb == null || fb.getDepthAttachment() == null
                || fb.textureWidth <= 0 || fb.textureHeight <= 0) return;
        terrainDepth.ensure(fb.textureWidth, fb.textureHeight, fb.getDepthAttachment().getFormat(), false);
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(fb.getDepthAttachment(), terrainDepth.texture,
                0, 0, 0, 0, 0, fb.textureWidth, fb.textureHeight);
        terrainWorld = client.world;
        terrainCaptured = true;
    }

    public void drawFog(Matrix4f projection, Matrix4f rotation, Vector3f camera,
                        float time, float density, int color, float sunAngle) {
        Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
        if (!validProjection(projection) || !rotation.isFinite() || !camera.isFinite() || !Float.isFinite(density)
                || fb == null || fb.getColorAttachment() == null || fb.getDepthAttachment() == null
                || fb.textureWidth <= 0 || fb.textureHeight <= 0) return;
        ensure();
        scene.ensure(fb.textureWidth, fb.textureHeight, fb.getColorAttachment().getFormat(), false);
        uniforms.clear();
        uniforms.matrix("InvViewProj", inverseViewProjection.set(rotation).mul(inverseProjection.set(projection).invert()));
        uniforms.put("CamPos", camera.x, camera.y, camera.z);
        uniforms.put("Resolution", fb.textureWidth, fb.textureHeight);
        uniforms.put("Time", time);
        uniforms.put("FogDensity", density);
        uniforms.put("GroundY", 63.0F);
        uniforms.put("Tint", (color >>> 16 & 255) / 255.0F, (color >>> 8 & 255) / 255.0F, (color & 255) / 255.0F);
        uniforms.put("SunDir", -(float) Math.cos(sunAngle), (float) Math.sin(sunAngle), 0.0F);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        copyScene(encoder, fb);
        GpuTextureView depth = sampleDepth(encoder, fb);
        drawPass(encoder, "world_fog", fb.getColorAttachmentView(), null, scene.view, depth, scene.view, 3);
    }

    private boolean drawPass(CommandEncoder encoder, String name, GpuTextureView output, GpuTextureView depth,
                          GpuTextureView input, GpuTextureView inputDepth, GpuTextureView auxiliary, int vertices) {
        Program program = PROGRAMS.get(name);
        if (program == null) throw new IllegalStateException("Missing atmosphere program: " + name);
        if (!RenderSystem.getDevice().precompilePipeline(program.pipeline).isValid()) {
            if (invalidPrograms.add(name)) LoggerUtil.error("Atmosphere shader is invalid; preserving the scene: " + name);
            return false;
        }
        encoder.writeToBuffer(uniformBuffer.slice(), uniforms.data());
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:system_atmosphere/" + name,
                output, OptionalInt.empty(), depth, OptionalDouble.empty())) {
            pass.setPipeline(program.pipeline);
            pass.disableScissor();
            pass.setVertexBuffer(0, vertexBuffer);
            pass.setUniform("Uniforms", uniformBuffer);
            for (String sampler : program.samplers) {
                GpuTextureView texture = switch (sampler) {
                    case "Sampler1" -> inputDepth;
                    case "Sampler3" -> terrainDepth.view == null ? inputDepth : terrainDepth.view;
                    case "Sampler2", "Columns" -> auxiliary;
                    default -> input;
                };
                FilterMode filter = sampler.equals("Sampler1") || sampler.equals("Sampler3") || sampler.equals("Columns")
                        || sampler.equals("Sampler2") && texture == world.view() ? FilterMode.NEAREST : FilterMode.LINEAR;
                pass.bindTexture(sampler, texture, RenderSystem.getSamplerCache().get(filter));
            }
            pass.draw(0, vertices);
        }
        return true;
    }

    private void ensure() {
        if (uniforms == null) uniforms = new AtmosphereUniforms();
        if (uniformBuffer == null) {
            uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "recoin:system_atmosphere_uniforms",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, uniforms.data().capacity());
        }
        if (vertexBuffer == null) {
            vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "recoin:system_atmosphere_vertices",
                    GpuBuffer.USAGE_VERTEX, ByteBuffer.allocateDirect(4));
        }
    }

    public void reset() {
        frame.reset();
    }

    @Override
    public void close() {
        scene.close(); sceneDepth.close(); effect.close(); lights.close(); bokeh.close(); glow.close(); world.close(); terrainDepth.close();
        invalidPrograms.clear();
        terrainWorld = null;
        terrainCaptured = false;
        if (uniformBuffer != null) uniformBuffer.close();
        if (vertexBuffer != null) vertexBuffer.close();
        if (uniforms != null) uniforms.close();
        uniformBuffer = null;
        vertexBuffer = null;
        uniforms = null;
        frame.reset();
    }

    private record Program(RenderPipeline pipeline, List<String> samplers) {}

    private static final class Target implements AutoCloseable {
        GpuTexture texture;
        GpuTextureView view;

        void ensure(int width, int height, TextureFormat format, boolean render) {
            if (view != null && texture.getWidth(0) == width && texture.getHeight(0) == height && texture.getFormat() == format) return;
            close();
            int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
            if (render) usage |= GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_SRC;
            texture = RenderSystem.getDevice().createTexture(() -> "recoin:system_atmosphere_target", usage, format, width, height, 1, 1);
            view = RenderSystem.getDevice().createTextureView(texture);
        }

        @Override
        public void close() {
            if (view != null) view.close();
            if (texture != null) texture.close();
            view = null;
            texture = null;
        }
    }
}
