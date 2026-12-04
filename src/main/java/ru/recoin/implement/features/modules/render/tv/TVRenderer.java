package ru.recoin.implement.features.modules.render.tv;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.common.util.render.pipeline.TVGlassPipeline;

@UtilityClass
public class TVRenderer {
    private static final int PLATE_COLOR = 0xFF0E0E11;

    public boolean ensureBrowser(TVScreen screen, int resolution) {
        if (!TVRepository.isInstalled() || !TVBrowser.isReady()) return false;
        int width = screen.pixelWidth(resolution);
        int height = screen.pixelHeight(resolution);
        if (screen.getBrowser() == null) {
            screen.setBrowser(TVBrowser.create(screen.getUrl(), width, height));
        } else {
            screen.getBrowser().resize(width, height);
        }
        if (screen.getTexture() == null) {
            Identifier id = Identifier.of("recoin", "tv/screen_" + screen.getId() + "_" + System.identityHashCode(screen));
            TVTexture texture = new TVTexture();
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
            screen.setTexture(texture);
            screen.setTextureId(id);
        }
        return true;
    }

    public void release(TVScreen screen) {
        if (screen.getBrowser() != null) {
            String url = screen.getBrowser().url();
            if (!url.isEmpty()) screen.setUrl(url);
            screen.getBrowser().close();
            screen.setBrowser(null);
        }
        if (screen.getTextureId() != null) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(screen.getTextureId());
            screen.setTextureId(null);
            screen.setTexture(null);
        }
    }

    public void render(MatrixStack stack, TVScreen screen, TVGlassPipeline glass, float distortion, float frameWidth, int color) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Vec3d origin = screen.center().subtract(mc.gameRenderer.getCamera().getCameraPos());
        Vec3d right = screen.right();
        Vec3d up = screen.up();
        Vec3d normal = screen.normal();
        Matrix4f matrix = stack.peek().getPositionMatrix();

        Vec3d halfRight = right.multiply(screen.getWidth() / 2.0D);
        Vec3d halfUp = up.multiply(screen.getHeight() / 2.0D);
        VertexConsumerProvider.Immediate buffers = mc.getBufferBuilders().getEntityVertexConsumers();

        Vec3d back = origin.subtract(normal.multiply(0.01D));
        Vec3d[] plate = {back.subtract(halfRight).add(halfUp), back.subtract(halfRight).subtract(halfUp),
                back.add(halfRight).subtract(halfUp), back.add(halfRight).add(halfUp)};
        RenderLayer plateLayer = RenderLayers.textBackground();
        VertexConsumer plateConsumer = buffers.getBuffer(plateLayer);
        for (int i = 0; i < 4; i++) plateVertex(plateConsumer, matrix, plate[i]);
        for (int i = 3; i >= 0; i--) plateVertex(plateConsumer, matrix, plate[i]);
        buffers.draw(plateLayer);

        TVBrowser browser = screen.getBrowser();
        TVTexture texture = screen.getTexture();
        if (browser != null && texture != null && texture.update(browser.texture(), browser.textureView())) {
            RenderLayer layer = RenderLayers.text(screen.getTextureId());
            VertexConsumer consumer = buffers.getBuffer(layer);
            vertex(consumer, matrix, origin.subtract(halfRight).add(halfUp), 0.0F, 0.0F);
            vertex(consumer, matrix, origin.subtract(halfRight).subtract(halfUp), 0.0F, 1.0F);
            vertex(consumer, matrix, origin.add(halfRight).subtract(halfUp), 1.0F, 1.0F);
            vertex(consumer, matrix, origin.add(halfRight).add(halfUp), 1.0F, 0.0F);
            buffers.draw(layer);
        }

        if (distortion > 0.0F && frameWidth > 0.0F) {
            glass.draw(new Matrix4f(matrix), new TVGlassPipeline.Frame(
                    new Vector3f((float) origin.x, (float) origin.y, (float) origin.z),
                    new Vector3f((float) right.x, (float) right.y, (float) right.z),
                    new Vector3f((float) up.x, (float) up.y, (float) up.z),
                    new Vector3f((float) normal.x, (float) normal.y, (float) normal.z),
                    screen.getWidth() / 2.0F, screen.getHeight() / 2.0F, frameWidth, color), distortion);
        }
    }

    private void plateVertex(VertexConsumer consumer, Matrix4f matrix, Vec3d pos) {
        consumer.vertex(matrix, (float) pos.x, (float) pos.y, (float) pos.z)
                .color(PLATE_COLOR)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE);
    }

    private void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3d pos, float u, float v) {
        consumer.vertex(matrix, (float) pos.x, (float) pos.y, (float) pos.z)
                .color(0xFFFFFFFF)
                .texture(u, v)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE);
    }
}
