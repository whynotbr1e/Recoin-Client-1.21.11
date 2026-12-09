
package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.*;
import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.platform.*;
import com.mojang.blaze3d.systems.*;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.*;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import ru.recoin.common.util.render.LegacyRenderSystem;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import org.lwjgl.system.MemoryStack;
import java.util.OptionalDouble;
import java.util.OptionalInt;


public final class StardustSkyPipeline {
    private static final Identifier SHADER = Identifier.of("recoin", "core/stardust_sky");
    private static final BlendFunction ADDITIVE = new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE);
    private static final int UBO_SIZE = new Std140SizeCalculator()
            .putVec4().putVec4().putVec4().putVec4().putVec4().putMat4f().putIVec4().get();
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/stardust_sky"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withUniform("StardustSky", UniformType.UNIFORM_BUFFER)
                    .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
                    .withCull(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withBlend(ADDITIVE).build());
    private static final long START = System.nanoTime();
    private static final Vector4f MODULATOR = new Vector4f();
    private static final Vector4f SECONDARY_COLOR = new Vector4f();
    private static final Vector3f OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE = new Matrix4f();
    private static final Matrix4f INVERSE_VIEW_PROJECTION = new Matrix4f();
    private static final Matrix4f COMBINED = new Matrix4f();
    private static final Vector3f CAMERA_DIRECTION = new Vector3f();
    private static final StardustSkyPipeline INSTANCE = new StardustSkyPipeline();

    private GpuBuffer dome;
    private int vertexCount;
    private boolean failed;

    public static StardustSkyPipeline getInstance() { return INSTANCE; }

    public void updateInverse(Matrix4f view, Matrix4f projection) {
        try {
            COMBINED.set(projection).mul(view);
            if (Math.abs(COMBINED.determinant()) > 1.0E-8F) INVERSE_VIEW_PROJECTION.set(COMBINED).invert();
            else INVERSE_VIEW_PROJECTION.identity();
        } catch (Throwable ignored) { INVERSE_VIEW_PROJECTION.identity(); }
    }

    public void draw(Camera camera, float tickDelta, int primary, int secondary, float intensity,
                     float density, float timeOfDay, int mode) {
        if (failed || intensity <= .001F || camera == null) return;
        try {
            ensureDome();
            updateInverse(RenderSystem.getModelViewMatrix(), LegacyRenderSystem.getProjectionMatrix());
            MinecraftClient client = MinecraftClient.getInstance();
            if (dome == null || client.getFramebuffer() == null) return;
            GpuTextureView color = client.getFramebuffer().getColorAttachmentView();
            GpuTextureView depth = client.getFramebuffer().getDepthAttachmentView();
            CAMERA_DIRECTION.set(0, 0, -1);
            camera.getRotation().transform(CAMERA_DIRECTION);
            CAMERA_DIRECTION.normalize();
            float rain = client.world == null ? 0.0F : client.world.getRainGradient(tickDelta);
            float time = (float)((System.nanoTime() - START) % 4_096_000_000_000L) / 1.0E9F;
            int width = Math.max(1, client.getWindow().getFramebufferWidth());
            int height = Math.max(1, client.getWindow().getFramebufferHeight());
            setColor(MODULATOR, primary, intensity);
            setColor(SECONDARY_COLOR, secondary, 1.0F);
            OFFSET.set(SECONDARY_COLOR.x, SECONDARY_COLOR.y, SECONDARY_COLOR.z);
            GpuBufferSlice skyUbo;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                var data = stack.malloc(UBO_SIZE);
                Std140Builder.intoBuffer(data).putVec4(MODULATOR).putVec4(SECONDARY_COLOR)
                        .putVec4(CAMERA_DIRECTION.x, CAMERA_DIRECTION.y, CAMERA_DIRECTION.z, rain)
                        .putVec4(width, height, time, timeOfDay).putVec4(intensity, density, tickDelta, 0)
                        .putMat4f(INVERSE_VIEW_PROJECTION).putIVec4(mode, 0, 0, 0);
                skyUbo = EffectUniforms.write(data.flip());
            }
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                    .write(RenderSystem.getModelViewMatrix(), MODULATOR, OFFSET, TEXTURE.identity());
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "Stardust Sky", color, OptionalInt.empty(), depth, OptionalDouble.empty())) {
                pass.setPipeline(PIPELINE);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.setUniform("StardustSky", skyUbo);
                pass.setVertexBuffer(0, dome);
                pass.draw(0, vertexCount);
            }
        } catch (Throwable throwable) {
            failed = true;
            System.err.println("[Stardust] original pipeline disabled: " + throwable.getMessage());
        }
    }

    public void close() {
        if (dome != null) {
            dome.close();
            dome = null;
        }
        failed = false;
    }

    private void ensureDome() {
        if (dome != null) return;
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION);
        for (int ring = 0; ring < 14; ring++) {
            float y0 = -.24F + 1.24F * ring / 14.0F;
            float y1 = -.24F + 1.24F * (ring + 1) / 14.0F;
            for (int segment = 0; segment < 48; segment++) {
                float x0 = segment / 48.0F;
                float x1 = (segment + 1) / 48.0F;
                vertex(builder, x0, y0); vertex(builder, x1, y0); vertex(builder, x1, y1);
                vertex(builder, x1, y1); vertex(builder, x0, y1); vertex(builder, x0, y0);
            }
        }
        try (BuiltBuffer built = builder.end()) {
            vertexCount = built.getDrawParameters().vertexCount();
            dome = RenderSystem.getDevice().createBuffer(() -> "Stardust Sky Dome", GpuBuffer.USAGE_VERTEX, built.getBuffer());
        }
    }

    private void vertex(BufferBuilder builder, float u, float y) {
        float angle = u * (float)(Math.PI * 2.0);
        float radius = (float)Math.sqrt(Math.max(0.0F, 1.0F - y * y));
        builder.vertex((float)Math.cos(angle) * radius * 128.0F, y * 128.0F,
                (float)Math.sin(angle) * radius * 128.0F);
    }

    private static void setColor(Vector4f target, int rgb, float alpha) {
        target.set((rgb >>> 16 & 255) / 255.0F, (rgb >>> 8 & 255) / 255.0F,
                (rgb & 255) / 255.0F, alpha);
    }
}
