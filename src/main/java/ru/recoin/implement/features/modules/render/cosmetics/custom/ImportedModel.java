package ru.recoin.implement.features.modules.render.cosmetics.custom;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.model.json.Transformation;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.Identifier;
import ru.recoin.common.util.logger.LoggerUtil;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public final class ImportedModel {
    public static final int STRIDE = 23;
    private static final AtomicInteger SERIAL = new AtomicInteger();

    private final float[][] quads;
    private final List<byte[]> textures;
    private final Map<String, Transformation> display;
    private final int quadCount;
    public final float minX;
    public final float minY;
    public final float minZ;
    public final float maxX;
    public final float maxY;
    public final float maxZ;
    private Identifier[] textureIds;
    private RenderLayer[] layers;

    ImportedModel(float[][] quads, List<byte[]> textures, Map<String, Transformation> display) {
        this.quads = quads;
        this.textures = textures;
        this.display = display;
        int count = 0;
        float lowX = Float.MAX_VALUE, lowY = Float.MAX_VALUE, lowZ = Float.MAX_VALUE;
        float highX = -Float.MAX_VALUE, highY = -Float.MAX_VALUE, highZ = -Float.MAX_VALUE;
        for (float[] data : quads) {
            count += data.length / STRIDE;
            for (int quad = 0; quad < data.length; quad += STRIDE) {
                for (int vertex = 0; vertex < 4; vertex++) {
                    int offset = quad + vertex * 5;
                    lowX = Math.min(lowX, data[offset]);
                    lowY = Math.min(lowY, data[offset + 1]);
                    lowZ = Math.min(lowZ, data[offset + 2]);
                    highX = Math.max(highX, data[offset]);
                    highY = Math.max(highY, data[offset + 1]);
                    highZ = Math.max(highZ, data[offset + 2]);
                }
            }
        }
        this.quadCount = count;
        boolean empty = count == 0;
        this.minX = empty ? 0.0F : lowX;
        this.minY = empty ? 0.0F : lowY;
        this.minZ = empty ? 0.0F : lowZ;
        this.maxX = empty ? 0.0F : highX;
        this.maxY = empty ? 0.0F : highY;
        this.maxZ = empty ? 0.0F : highZ;
    }

    public boolean isEmpty() {
        return quadCount == 0;
    }

    public int quadCount() {
        return quadCount;
    }

    public int textureCount() {
        return textures.size();
    }

    public boolean hasDisplay() {
        return !display.isEmpty();
    }

    public Transformation display(ItemDisplayContext context, Transformation fallback) {
        if (context == null) return fallback;
        Transformation transform = display.get(context.asString());
        if (transform == null && context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
            transform = display.get(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND.asString());
        } else if (transform == null && context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
            transform = display.get(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND.asString());
        }
        return transform != null ? transform : fallback;
    }

    public RenderLayer[] layers() {
        if (layers != null) return layers;
        int size = Math.max(1, textures.size());
        Identifier[] ids = new Identifier[size];
        RenderLayer[] result = new RenderLayer[size];
        int serial = SERIAL.incrementAndGet();
        for (int index = 0; index < size; index++) {
            ids[index] = Identifier.of("recoin", "cosmetic/import/" + serial + "_" + index);
            NativeImage image = image(index < textures.size() ? textures.get(index) : null);
            MinecraftClient.getInstance().getTextureManager().registerTexture(ids[index],
                    new NativeImageBackedTexture(() -> "recoin imported cosmetic", image));
            result[index] = RenderLayers.entityTranslucent(ids[index]);
        }
        textureIds = ids;
        layers = result;
        return layers;
    }

    public void emit(MatrixStack.Entry entry, VertexConsumer consumer, int texture, int light, int overlay, int color) {
        if (texture >= quads.length) return;
        float[] data = quads[texture];
        for (int quad = 0; quad < data.length; quad += STRIDE) {
            float normalX = data[quad + 20];
            float normalY = data[quad + 21];
            float normalZ = data[quad + 22];
            for (int vertex = 0; vertex < 4; vertex++) {
                int offset = quad + vertex * 5;
                consumer.vertex(entry, data[offset], data[offset + 1], data[offset + 2]).color(color)
                        .texture(data[offset + 3], data[offset + 4]).overlay(overlay).light(light)
                        .normal(entry, normalX, normalY, normalZ);
            }
        }
    }

    public int layerQuads(int texture) {
        return texture < quads.length ? quads[texture].length / STRIDE : 0;
    }

    void release() {
        Identifier[] ids = textureIds;
        textureIds = null;
        layers = null;
        if (ids == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            for (Identifier id : ids) client.getTextureManager().destroyTexture(id);
        });
    }

    private static NativeImage image(byte[] bytes) {
        if (bytes != null) {
            try {
                return NativeImage.read(bytes);
            } catch (Exception exception) {
                LoggerUtil.error("Unable to read imported cosmetic texture", exception);
            }
        }
        NativeImage image = new NativeImage(4, 4, false);
        image.fillRect(0, 0, 4, 4, 0xFFFFFFFF);
        return image;
    }
}
