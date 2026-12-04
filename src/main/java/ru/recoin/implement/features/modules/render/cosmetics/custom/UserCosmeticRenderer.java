package ru.recoin.implement.features.modules.render.cosmetics.custom;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.model.json.Transformation;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

public final class UserCosmeticRenderer {
    private static final Identifier WHITE_TEXTURE = Identifier.of("recoin", "cosmetic/user_white");
    private static final int FULL_BRIGHT = LightmapTextureManager.MAX_LIGHT_COORDINATE;
    private static final UserCosmeticMesh MESH = new UserCosmeticMesh();
    private static RenderLayer layer;

    private UserCosmeticRenderer() {
    }

    public static void renderItem(UserCosmetic cosmetic, Transformation transform, ItemDisplayContext context,
                                  MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay) {
        if (cosmetic.isImported()) {
            ImportedModel model = UserCosmeticRepository.getInstance().imported(cosmetic);
            if (model != null) renderImported(model, cosmetic.scale, transform, context, matrices, queue, light, overlay);
            return;
        }
        if (cosmetic.isVoxel()) {
            renderVoxels(cosmetic, cosmetic.voxelMesh(), transform, context, matrices, queue, light, overlay);
            return;
        }
        List<UserCube> cubes = cosmetic.cubes;
        if (cubes.isEmpty()) return;
        matrices.push();
        transform.apply(context != null && context.isLeftHand(), matrices.peek());
        matrices.translate(0.5F, 0.5F, 0.5F);
        if (cosmetic.type.isWeapon()) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-45.0F));
        }
        float scale = cosmetic.scale / 16.0F;
        matrices.scale(scale, scale, scale);
        matrices.translate(-8.0F, -8.0F, -8.0F);
        queue.submitCustom(matrices, layer(), (entry, consumer) -> emit(entry, consumer, cubes, null, light, overlay, -1));
        matrices.pop();
    }

    private static void renderImported(ImportedModel model, float scale, Transformation fallback, ItemDisplayContext context,
                                       MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay) {
        RenderLayer[] layers = model.layers();
        Transformation transform = model.display(context, fallback);
        matrices.push();
        if (context == ItemDisplayContext.GUI) {
            MatrixStack.Entry entry = new MatrixStack.Entry();
            transform.apply(false, entry);
            fitBounds(entry.getPositionMatrix().scale(scale), model.minX, model.minY, model.minZ,
                    model.maxX, model.maxY, model.maxZ, matrices);
        }
        transform.apply(context != null && context.isLeftHand(), matrices.peek());
        matrices.scale(scale, scale, scale);
        for (int texture = 0; texture < layers.length; texture++) {
            if (model.layerQuads(texture) == 0) continue;
            int index = texture;
            queue.submitCustom(matrices, layers[texture], (entry, consumer) -> model.emit(entry, consumer, index, light, overlay, -1));
        }
        matrices.pop();
    }

    private static void renderVoxels(UserCosmetic cosmetic, VoxelMesh mesh, Transformation transform, ItemDisplayContext context,
                                     MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay) {
        if (mesh.isEmpty()) return;
        boolean gui = context == ItemDisplayContext.GUI;
        matrices.push();
        if (gui) {
            MatrixStack local = new MatrixStack();
            applyVoxelTransform(cosmetic, mesh, local, true);
            fitBounds(local.peek().getPositionMatrix(), mesh.minX, mesh.minY, mesh.minZ, mesh.maxX, mesh.maxY, mesh.maxZ, matrices);
        } else {
            transform.apply(context != null && context.isLeftHand(), matrices.peek());
        }
        applyVoxelTransform(cosmetic, mesh, matrices, gui);
        queue.submitCustom(matrices, layer(), (entry, consumer) -> mesh.emit(entry, consumer, light, overlay));
        matrices.pop();
    }

    private static void applyVoxelTransform(UserCosmetic cosmetic, VoxelMesh mesh, MatrixStack matrices, boolean gui) {
        if (cosmetic.type.isWeapon()) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-45.0F));
            if (!gui) matrices.translate(0.0F, -0.44F, 0.0F);
        }
        float scale = (gui ? 1.0F : cosmetic.scale) / 16.0F;
        matrices.scale(scale, scale, scale);
        matrices.translate(-(mesh.gripX + 0.5F), -(mesh.gripY + 0.5F), -(mesh.gripZ + 0.5F));
    }

    private static void fitBounds(Matrix4f matrix, float lowX, float lowY, float lowZ, float highX, float highY, float highZ,
                                  MatrixStack matrices) {
        Vector3f corner = new Vector3f();
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (int index = 0; index < 8; index++) {
            corner.set((index & 1) != 0 ? highX : lowX, (index & 2) != 0 ? highY : lowY, (index & 4) != 0 ? highZ : lowZ);
            matrix.transformPosition(corner);
            minX = Math.min(minX, corner.x);
            minY = Math.min(minY, corner.y);
            minZ = Math.min(minZ, corner.z);
            maxX = Math.max(maxX, corner.x);
            maxY = Math.max(maxY, corner.y);
            maxZ = Math.max(maxZ, corner.z);
        }
        float factor = slotFactor(maxX - minX, maxY - minY, maxZ - minZ);
        if (factor <= 0.0F) return;
        matrices.scale(factor, factor, factor);
        matrices.translate(-(minX + maxX) * 0.5F, -(minY + maxY) * 0.5F, -(minZ + maxZ) * 0.5F);
    }

    public static float slotFactor(float width, float height, float depth) {
        float extent = Math.max(Math.max(width, height), depth * 0.5F);
        if (!Float.isFinite(extent) || extent < 1.0E-4F) return 0.0F;
        return Math.max(0.05F, Math.min(4.0F, 0.94F / extent));
    }

    public static void renderPlayer(UserCosmetic cosmetic, PlayerEntityModel model, MatrixStack matrices,
                                    OrderedRenderCommandQueue queue, int light, int overlay, int tint) {
        List<UserCube> cubes = cosmetic.cubes;
        if (cubes.isEmpty()) return;
        RenderLayer renderLayer = layer();
        for (UserBone bone : UserBone.values()) {
            if (!hasBone(cubes, bone)) continue;
            matrices.push();
            model.getRootPart().applyTransform(matrices);
            bone.part(model).applyTransform(matrices);
            matrices.scale(0.0625F, 0.0625F, 0.0625F);
            queue.submitCustom(matrices, renderLayer, (entry, consumer) -> emit(entry, consumer, cubes, bone, light, overlay, tint));
            matrices.pop();
        }
    }

    private static boolean hasBone(List<UserCube> cubes, UserBone bone) {
        for (int index = 0, size = cubes.size(); index < size; index++) {
            if (cubes.get(index).bone == bone) return true;
        }
        return false;
    }

    private static void emit(MatrixStack.Entry entry, VertexConsumer consumer, List<UserCube> cubes, UserBone bone,
                             int light, int overlay, int tint) {
        for (int index = 0, size = cubes.size(); index < size; index++) {
            UserCube cube = cubes.get(index);
            if (bone != null && cube.bone != bone) continue;
            MESH.build(cube);
            float[] corners = MESH.corners;
            float[] normals = MESH.normals;
            int color = tint == -1 ? cube.color : ColorHelper.mix(cube.color, tint);
            int cubeLight = cube.glow ? FULL_BRIGHT : light;
            for (int face = 0; face < 6; face++) {
                float normalX = normals[face * 3];
                float normalY = normals[face * 3 + 1];
                float normalZ = normals[face * 3 + 2];
                if (bone != null) {
                    normalX = -normalX;
                    normalY = -normalY;
                }
                for (int corner : UserCosmeticMesh.FACES[face]) {
                    float x = corners[corner * 3];
                    float y = corners[corner * 3 + 1];
                    float z = corners[corner * 3 + 2];
                    if (bone != null) {
                        x = -x - bone.pivotX;
                        y = 24.0F - y - bone.pivotY;
                        z -= bone.pivotZ;
                    }
                    consumer.vertex(entry, x, y, z).color(color).texture(0.5F, 0.5F).overlay(overlay)
                            .light(cubeLight).normal(entry, normalX, normalY, normalZ);
                }
            }
        }
    }

    private static RenderLayer layer() {
        if (layer == null) {
            NativeImage image = new NativeImage(4, 4, false);
            image.fillRect(0, 0, 4, 4, 0xFFFFFFFF);
            MinecraftClient.getInstance().getTextureManager().registerTexture(WHITE_TEXTURE,
                    new NativeImageBackedTexture(() -> "recoin user cosmetic", image));
            layer = RenderLayers.entityTranslucent(WHITE_TEXTURE);
        }
        return layer;
    }
}
