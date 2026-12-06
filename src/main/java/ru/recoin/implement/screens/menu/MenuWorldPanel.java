package ru.recoin.implement.screens.menu;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.ProjectionType;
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
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import ru.recoin.api.event.EventHandler;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.pipeline.EffectUniforms;
import ru.recoin.core.Main;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public final class MenuWorldPanel {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/recoin_menu_world");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/menu_world"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .withUniform("MenuWorldData", UniformType.UNIFORM_BUFFER)
                    .withSampler("MenuSampler")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).build());
    private static final MenuWorldPanel INSTANCE = new MenuWorldPanel();
    private static final Vector4f WHITE = new Vector4f(1.0F);
    private static final Vector3f OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final float DISTANCE = 1.0F;
    private static final float FADE_START_SECONDS = 4.5F;
    private static final float LIFETIME_SECONDS = 6.0F;
    private static final float FADE_NEAR = 7.0F;
    private static final float FADE_FAR = 11.0F;
    private static final int MAX_PANELS = 3;
    private final List<Panel> panels = new ArrayList<>();
    private final MatrixStack pendingMatrices = new MatrixStack();
    private final Matrix4f pendingModelView = new Matrix4f();
    private GpuBufferSlice pendingProjection;
    private ProjectionType pendingProjectionType;
    private boolean pendingFrame;
    private boolean registered;
    private ClientWorld world;

    private MenuWorldPanel() {
    }

    public static boolean spawn(float x, float y, float width, float height, float radius) {
        return INSTANCE.create(x, y, width, height, radius);
    }

    public static void renderAfterWorldEffects() {
        INSTANCE.renderPending();
    }

    private boolean create(float x, float y, float width, float height, float radius) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || client.gameRenderer == null) return false;
        Framebuffer framebuffer = client.getFramebuffer();
        if (framebuffer == null || framebuffer.getColorAttachment() == null) return false;
        Camera camera = client.gameRenderer.getCamera();
        if (camera == null || !camera.isReady()) return false;
        float screenWidth = client.getWindow().getScaledWidth();
        float screenHeight = client.getWindow().getScaledHeight();
        if (screenWidth <= 0.0F || screenHeight <= 0.0F) return false;
        float pixelX = framebuffer.textureWidth / screenWidth;
        float pixelY = framebuffer.textureHeight / screenHeight;
        int left = MathHelper.clamp(Math.round(x * pixelX), 0, framebuffer.textureWidth - 1);
        int top = MathHelper.clamp(Math.round(y * pixelY), 0, framebuffer.textureHeight - 1);
        int right = MathHelper.clamp(Math.round((x + width) * pixelX), left + 1, framebuffer.textureWidth);
        int bottom = MathHelper.clamp(Math.round((y + height) * pixelY), top + 1, framebuffer.textureHeight);
        int copyWidth = right - left;
        int copyHeight = bottom - top;
        if (copyWidth < 2 || copyHeight < 2) return false;

        Panel panel = new Panel();
        panel.texture = RenderSystem.getDevice().createTexture(() -> "recoin:menu_world_snapshot",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8, framebuffer.textureWidth, framebuffer.textureHeight, 1, 1);
        panel.textureView = RenderSystem.getDevice().createTextureView(panel.texture);
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                framebuffer.getColorAttachment(), panel.texture, 0, 0, 0, 0, 0,
                framebuffer.textureWidth, framebuffer.textureHeight);
        panel.u0 = left / (float) framebuffer.textureWidth;
        panel.u1 = right / (float) framebuffer.textureWidth;
        panel.v0 = 1.0F - top / (float) framebuffer.textureHeight;
        panel.v1 = 1.0F - bottom / (float) framebuffer.textureHeight;

        float fov = LegacyRenderSystem.getLastFov();
        if (fov <= 0.0F) fov = client.options.getFov().getValue().floatValue();
        float tanY = (float) Math.tan(Math.toRadians(fov) * 0.5D) * DISTANCE;
        float tanX = tanY * framebuffer.textureWidth / (float) framebuffer.textureHeight;
        float ndcLeft = left / (float) framebuffer.textureWidth * 2.0F - 1.0F;
        float ndcRight = right / (float) framebuffer.textureWidth * 2.0F - 1.0F;
        float ndcTop = 1.0F - top / (float) framebuffer.textureHeight * 2.0F;
        float ndcBottom = 1.0F - bottom / (float) framebuffer.textureHeight * 2.0F;
        panel.centerX = (ndcLeft + ndcRight) * 0.5F * tanX;
        panel.centerY = (ndcTop + ndcBottom) * 0.5F * tanY;
        panel.halfWidth = (ndcRight - ndcLeft) * 0.5F * tanX;
        panel.halfHeight = (ndcTop - ndcBottom) * 0.5F * tanY;
        panel.pixelWidth = copyWidth;
        panel.pixelHeight = copyHeight;
        panel.pixelRadius = radius * pixelX;
        panel.anchor = camera.getCameraPos();
        panel.rotation = new Quaternionf(camera.getRotation());
        panel.started = System.nanoTime();

        if (!registered) {
            Main.getInstance().getEventManager().register(this);
            registered = true;
        }
        if (world != client.world) clear();
        world = client.world;
        while (panels.size() >= MAX_PANELS) panels.removeFirst().close();
        panels.add(panel);
        return true;
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (panels.isEmpty()) {
            pendingFrame = false;
            pendingProjection = null;
            return;
        }
        pendingMatrices.peek().copy(event.getStack().peek());
        pendingModelView.set(RenderSystem.getModelViewMatrix());
        pendingProjection = RenderSystem.getProjectionMatrixBuffer();
        pendingProjectionType = RenderSystem.getProjectionType();
        pendingFrame = true;
    }

    private void renderPending() {
        if (!pendingFrame || pendingProjection == null || pendingProjectionType == null) {
            pendingFrame = false;
            pendingProjection = null;
            return;
        }
        GpuBufferSlice projection = pendingProjection;
        ProjectionType projectionType = pendingProjectionType;
        pendingFrame = false;
        pendingProjection = null;
        if (panels.isEmpty()) return;

        GpuBufferSlice previousProjection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType previousType = RenderSystem.getProjectionType();
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        try {
            modelView.set(pendingModelView);
            RenderSystem.setProjectionMatrix(projection, projectionType);
            renderPanels(pendingMatrices);
        } finally {
            RenderSystem.setProjectionMatrix(previousProjection, previousType);
            modelView.popMatrix();
        }
    }

    private void renderPanels(MatrixStack matrices) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.world != world || client.gameRenderer == null) {
            clear();
            return;
        }
        Framebuffer framebuffer = client.getFramebuffer();
        if (framebuffer == null || framebuffer.getColorAttachmentView() == null) return;
        Vec3d cameraPosition = client.gameRenderer.getCamera().getCameraPos();
        long now = System.nanoTime();
        int accent = ColorUtil.getClientColor();
        for (int i = panels.size() - 1; i >= 0; i--) {
            Panel panel = panels.get(i);
            float age = (now - panel.started) / 1_000_000_000.0F;
            Vec3d offset = panel.anchor.subtract(cameraPosition);
            float alpha = 1.0F - smoothStep(FADE_START_SECONDS, LIFETIME_SECONDS, age);
            Vector3f center = new Vector3f(panel.centerX, panel.centerY, -DISTANCE);
            Vector3f worldCenter = panel.rotation.transform(new Vector3f(center));
            double distance = offset.add(worldCenter.x, worldCenter.y, worldCenter.z).length();
            alpha *= 1.0F - smoothStep(FADE_NEAR, FADE_FAR, (float) distance);
            if (age >= LIFETIME_SECONDS || distance >= FADE_FAR) {
                panels.remove(i).close();
                continue;
            }
            if (alpha <= 0.002F) continue;
            BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            matrices.push();
            try {
                matrices.translate(offset.x, offset.y, offset.z);
                matrices.multiply(panel.rotation);
                matrices.translate(center.x, center.y, center.z);
                Matrix4f matrix = matrices.peek().getPositionMatrix();
                int color = (Math.round(alpha * 255.0F) << 24) | 0x00FFFFFF;
                buffer.vertex(matrix, -panel.halfWidth, panel.halfHeight, 0.0F).texture(0.0F, 0.0F).color(color);
                buffer.vertex(matrix, -panel.halfWidth, -panel.halfHeight, 0.0F).texture(0.0F, 1.0F).color(color);
                buffer.vertex(matrix, panel.halfWidth, -panel.halfHeight, 0.0F).texture(1.0F, 1.0F).color(color);
                buffer.vertex(matrix, panel.halfWidth, panel.halfHeight, 0.0F).texture(1.0F, 0.0F).color(color);
            } finally {
                matrices.pop();
            }
            BuiltBuffer built = buffer.endNullable();
            if (built != null) draw(built, panel, framebuffer, accent, 0.0F);
        }
    }

    private void draw(BuiltBuffer built, Panel panel, Framebuffer framebuffer, int accent, float rim) {
        try (built; MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.malloc(48);
            data.putFloat(panel.pixelWidth).putFloat(panel.pixelHeight).putFloat(panel.pixelRadius).putFloat(rim);
            data.putFloat(((accent >> 16) & 0xFF) / 255.0F).putFloat(((accent >> 8) & 0xFF) / 255.0F)
                    .putFloat((accent & 0xFF) / 255.0F).putFloat(0.0F);
            data.putFloat(panel.u0).putFloat(panel.v0).putFloat(panel.u1).putFloat(panel.v1).flip();
            GpuBufferSlice uniform = EffectUniforms.write(data);
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            BuiltBuffer.DrawParameters parameters = built.getDrawParameters();
            GpuBuffer vertices = parameters.format().uploadImmediateVertexBuffer(built.getBuffer());
            RenderSystem.ShapeIndexBuffer indices = RenderSystem.getSequentialBuffer(parameters.mode());
            GpuBuffer indexBuffer = indices.getIndexBuffer(parameters.indexCount());
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                    .write(RenderSystem.getModelViewMatrix(), WHITE, OFFSET, TEXTURE_MATRIX);
            try (RenderPass pass = encoder.createRenderPass(() -> "recoin:menu_world",
                    framebuffer.getColorAttachmentView(), OptionalInt.empty(),
                    framebuffer.useDepthAttachment ? framebuffer.getDepthAttachmentView() : null, OptionalDouble.empty())) {
                pass.setPipeline(PIPELINE);
                pass.disableScissor();
                pass.setVertexBuffer(0, vertices);
                pass.setIndexBuffer(indexBuffer, indices.getIndexType());
                pass.bindTexture("MenuSampler", panel.textureView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.setUniform("MenuWorldData", uniform);
                pass.drawIndexed(0, 0, parameters.indexCount(), 1);
            }
        }
    }

    private void clear() {
        panels.forEach(Panel::close);
        panels.clear();
        world = null;
        pendingFrame = false;
        pendingProjection = null;
    }

    private static float smoothStep(float start, float end, float value) {
        float t = MathHelper.clamp((value - start) / (end - start), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static final class Panel {
        private GpuTexture texture;
        private GpuTextureView textureView;
        private Vec3d anchor;
        private Quaternionf rotation;
        private float centerX, centerY, halfWidth, halfHeight;
        private float pixelWidth, pixelHeight, pixelRadius;
        private float u0, v0, u1, v1;
        private long started;

        private void close() {
            if (textureView != null) textureView.close();
            if (texture != null) texture.close();
            textureView = null;
            texture = null;
        }
    }
}
