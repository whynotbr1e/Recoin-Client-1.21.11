package ru.recoin.implement.features.modules.render.atmosphere;

import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

public final class AtmosphereWorld implements AutoCloseable {
    public static final int SIZE = 64;
    private final float[] tops = new float[SIZE * SIZE];
    private final float[] grounds = new float[SIZE * SIZE];
    private final int[] types = new int[SIZE * SIZE];
    private final boolean[] valid = new boolean[SIZE * SIZE];
    private final BlockPos.Mutable probe = new BlockPos.Mutable();
    private NativeImageBackedTexture texture;
    private ClientWorld world;
    private int originX, originZ, baseY;
    private long updatedAt;

    public void update(Vec3d camera) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld current = client.world;
        if (current == null) return;
        int x = MathHelper.floor(camera.x) - SIZE / 2;
        int z = MathHelper.floor(camera.z) - SIZE / 2;
        long now = System.nanoTime();
        if (current == world && x == originX && z == originZ && now - updatedAt < 250_000_000L) return;
        world = current;
        originX = x;
        originZ = z;
        baseY = current.getBottomY();
        if (texture == null) texture = new NativeImageBackedTexture(() -> "recoin:system_atmosphere_columns", new NativeImage(SIZE, SIZE, true));
        NativeImage image = texture.getImage();
        if (image == null) return;
        for (int dz = 0; dz < SIZE; dz++) {
            for (int dx = 0; dx < SIZE; dx++) {
                int wx = x + dx, wz = z + dz, index = dz * SIZE + dx;
                valid[index] = current.getChunkManager().isChunkLoaded(wx >> 4, wz >> 4);
                if (!valid[index]) {
                    types[index] = 0;
                    image.setColorArgb(dx, dz, 0);
                    continue;
                }
                int top = current.getTopY(Heightmap.Type.MOTION_BLOCKING, wx, wz);
                int ground = current.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, wx, wz);
                BlockState surface = current.getBlockState(probe.set(wx, top - 1, wz));
                int type = surface.isIn(BlockTags.LEAVES) ? 3 : !surface.getFluidState().isEmpty() ? 2 : 1;
                tops[index] = top;
                grounds[index] = ground;
                types[index] = type;
                int t = MathHelper.clamp(Math.round((top - baseY) * 16.0F), 0, 8191);
                int g = MathHelper.clamp(Math.round((ground - baseY) * 16.0F), 0, 8191);
                int red = t & 255;
                int green = t >>> 8 | type << 5;
                int blue = g & 255;
                int alpha = g >>> 8 | 128;
                image.setColorArgb(dx, dz, alpha << 24 | red << 16 | green << 8 | blue);
            }
        }
        texture.upload();
        updatedAt = now;
    }

    public int originX() { return originX; }
    public int originZ() { return originZ; }
    public int baseY() { return baseY; }
    public boolean ready() { return texture != null && world == MinecraftClient.getInstance().world; }
    public GpuTextureView view() { return texture == null ? null : texture.getGlTextureView(); }

    public float ground(int x, int z) {
        int index = index(x, z);
        return index < 0 || !valid[index] ? Float.NaN : grounds[index];
    }

    public int type(int x, int z) {
        int index = index(x, z);
        return index < 0 || !valid[index] ? 0 : types[index];
    }

    private int index(int x, int z) {
        int dx = x - originX, dz = z - originZ;
        return dx < 0 || dz < 0 || dx >= SIZE || dz >= SIZE ? -1 : dz * SIZE + dx;
    }

    @Override
    public void close() {
        if (texture != null) texture.close();
        texture = null;
        world = null;
        updatedAt = 0L;
    }
}
