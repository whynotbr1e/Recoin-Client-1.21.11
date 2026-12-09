package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class RoomGuiRenderer extends SpecialGuiElementRenderer<RoomRenderState> {
    private static final int LIGHT = LightmapTextureManager.MAX_LIGHT_COORDINATE;
    private static final Identifier FRAME = Identifier.ofVanilla("textures/block/item_frame.png");
    private static final Identifier FIRE = Identifier.ofVanilla("textures/block/fire_0.png");
    private static final Identifier WHITE = Identifier.ofVanilla("textures/block/white_concrete.png");
    private static final Identifier RAIN = Identifier.ofVanilla("textures/environment/rain.png");
    private static final Identifier SNOW = Identifier.ofVanilla("textures/environment/snow.png");
    private static final Identifier TV = Identifier.of("recoin", "textures/room/tv.png");
    private static final Identifier DOOR_TOP = Identifier.ofVanilla("textures/block/dark_oak_door_top.png");
    private static final Identifier DOOR_BOTTOM = Identifier.ofVanilla("textures/block/dark_oak_door_bottom.png");
    private static final float FRAME_MARGIN = 0.08F;
    private static final float ICON_MARGIN = 0.22F;
    private static final int HIGHLIGHT = 0x8887BDFF;
    private final Map<String, ItemRenderState> items = new HashMap<>();
    private final Map<String, Identifier> blockTextures = new HashMap<>();
    private static final Identifier[] OUTFITS = {
            Identifier.of("recoin", "textures/room/altukha_home.png"),
            Identifier.of("recoin", "textures/room/altukha_beach.png"),
            Identifier.of("recoin", "textures/room/altukha.png")
    };
    private PlayerEntityModel playerModel;
    private PlayerEntityModel slimModel;
    private ModelPart bust;
    private ModelPart backHair;

    public RoomGuiRenderer(VertexConsumerProvider.Immediate vertexConsumers) {
        super(vertexConsumers);
    }

    @Override
    public Class<RoomRenderState> getElementClass() {
        return RoomRenderState.class;
    }

    @Override
    protected String getName() {
        return "recoin_room";
    }

    @Override
    protected float getYOffset(int height, int scale) {
        return height / 2.0F;
    }

    @Override
    protected void render(RoomRenderState state, MatrixStack matrices) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.gameRenderer.getDiffuseLighting().setShaderLights(DiffuseLighting.Type.ENTITY_IN_UI);
        RoomView view = state.view();

        matrices.push();
        matrices.scale(1.0F, 1.0F, 0.1F);
        matrices.translate((view.centerX + view.panX - (state.x1() + state.x2()) / 2.0F) / view.zoom,
                (view.centerY + view.panY - (state.y1() + state.y2()) / 2.0F) / view.zoom, 0.0F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180.0F));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(view.pitch));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(view.yaw));
        matrices.translate(-view.worldX, -view.worldY, -RoomView.DEPTH / 2.0F);

        drawGrounds(view, matrices);
        drawStairs(view, matrices);
        drawRoof(view, matrices);
        for (RoomView.Site site : view.sites) {
            matrices.push();
            matrices.translate(site.ox(), site.oy(), site.oz());
            drawShell(view, site, matrices);
            drawDecor(view, site.room(), matrices);
            drawPets(view, site.room(), matrices);
            matrices.pop();
        }
        for (RoomView.Resident resident : view.residents) drawResident(view, resident, matrices);
        drawParticles(view, matrices);
        this.vertexConsumers.draw();

        RenderDispatcher dispatcher = client.gameRenderer.getEntityRenderDispatcher();
        for (RoomView.Site site : view.sites) {
            matrices.push();
            matrices.translate(site.ox(), site.oy(), site.oz());
            drawFurniture(view, site.room(), matrices, dispatcher);
            drawFrameItems(view, site, matrices, dispatcher);
            matrices.pop();
        }
        drawHeldItem(view, matrices, dispatcher);
        dispatcher.render();
        matrices.pop();
    }

    private VertexConsumer block(String path) {
        return this.vertexConsumers.getBuffer(RenderLayers.entityCutoutNoCull(blockTexture(path)));
    }

    private void drawGrounds(RoomView view, MatrixStack matrices) {
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer grass = block("grass_block_top");
        int start = -6;
        int end = (int) view.houseWidth + 6;
        for (int x = start; x < end; x++) {
            for (int z = -5; z < RoomView.DEPTH + 7; z++) {
                quad(grass, entry, x, -0.32F, z, x + 1, -0.32F, z, x + 1, -0.32F, z + 1, x, -0.32F, z + 1, 0.0F, 1.0F, 0.0F, 0xFF79C05A);
            }
        }
        box(block("cobblestone"), entry, -0.15F, -0.32F, -0.15F, view.houseWidth + 0.15F, -0.02F, RoomView.DEPTH + 0.1F, 0xFFFFFFFF);
    }

    private void drawStairs(RoomView view, MatrixStack matrices) {
        MatrixStack.Entry entry = matrices.peek();
        for (int floor = 0; floor < view.floors; floor++) {
            float y = floor * RoomView.FLOOR_GAP;
            VertexConsumer oak = block("oak_planks");
            box(oak, entry, 0.0F, y - 0.2F, 0.0F, 0.3F, y, RoomView.DEPTH, 0xFFFFFFFF);
            box(oak, entry, 1.5F, y - 0.2F, 0.0F, RoomView.STAIR_WIDTH, y, RoomView.DEPTH, 0xFFFFFFFF);
            box(oak, entry, 0.3F, y - 0.2F, 5.2F, 1.5F, y, RoomView.DEPTH, 0xFFFFFFFF);
            if (floor == 0) box(oak, entry, 0.3F, y - 0.2F, 0.0F, 1.5F, y, 5.2F, 0xFFFFFFFF);
            int steps = 12;
            if (floor < view.floors - 1) {
                for (int i = 0; i < steps; i++) {
                    float z0 = 5.2F - (i + 1) * (4.4F / steps);
                    float z1 = 5.2F - i * (4.4F / steps);
                    float top = y + (i + 1) * (RoomView.FLOOR_GAP / steps);
                    box(oak, entry, 0.3F, top - 0.14F, z0, 1.5F, top, z1, 0xFFFFFFFF);
                }
            }
            VertexConsumer stone = block("stone_bricks");
            for (int along = 0; along < RoomView.DEPTH; along++) {
                for (int row = 0; row < RoomView.WALL_ROWS; row++) {
                    float by = y + row;
                    quad(stone, entry, 0.0F, by + 1, along, 0.0F, by + 1, along + 1, 0.0F, by, along + 1, 0.0F, by, along, 1.0F, 0.0F, 0.0F, 0xFFFFFFFF);
                }
            }
            for (int along = 0; along < RoomView.STAIR_WIDTH; along++) {
                for (int row = 0; row < RoomView.WALL_ROWS; row++) {
                    float by = y + row;
                    quad(stone, entry, along + 1, by + 1, 0.0F, along, by + 1, 0.0F, along, by, 0.0F, along + 1, by, 0.0F, 0.0F, 0.0F, 1.0F, 0xFFFFFFFF);
                }
            }
            if (floor >= view.floors - 1) continue;
            VertexConsumer dark = block("dark_oak_planks");
            for (int i = 0; i < steps; i++) {
                float z0 = 5.2F - (i + 1) * (4.4F / steps);
                float top = y + (i + 1) * (RoomView.FLOOR_GAP / steps);
                box(dark, entry, 1.5F, top, z0 + 0.08F, 1.57F, top + 0.85F, z0 + 0.15F, 0xFFFFFFFF);
            }
            box(dark, entry, 1.48F, y + 0.85F + RoomView.FLOOR_GAP / 2.0F, 2.8F, 1.59F, y + 0.95F + RoomView.FLOOR_GAP / 2.0F, 3.2F, 0xFFFFFFFF);
        }
    }

    private void drawRoof(RoomView view, MatrixStack matrices) {
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer roof = block("dark_oak_planks");
        for (int floor = 0; floor < view.floors; floor++) {
            float width = view.floorWidths[floor];
            float upper = floor + 1 < view.floors ? view.floorWidths[floor + 1] : 0.0F;
            float top = (floor + 1) * RoomView.FLOOR_GAP - 0.2F;
            if (width > upper) box(roof, entry, upper - (upper > 0.0F ? 0.0F : 0.4F), top, -0.3F, width + 0.4F, top + 0.2F, RoomView.DEPTH + 0.3F, 0xFFFFFFFF);
        }
        float width = view.floorWidths[view.floors - 1];
        float bottom = view.houseHeight;
        int layers = 6;
        for (int i = 0; i < layers; i++) {
            float inset = i * (width / 2.0F / layers);
            float y0 = bottom + i * 0.55F;
            box(roof, entry, inset, y0, 0.0F, width - inset, y0 + 0.55F, RoomView.DEPTH, i % 2 == 0 ? 0xFFFFFFFF : 0xFFD8D8D8);
        }
        box(block("bricks"), entry, width * 0.78F, bottom, 2.2F, width * 0.78F + 1.0F, bottom + 3.6F, 3.2F, 0xFFFFFFFF);
    }

    private void drawShell(RoomView view, RoomView.Site site, MatrixStack matrices) {
        RoomStore.Room room = site.room();
        int size = room.size;
        int depth = RoomView.DEPTH;
        MatrixStack.Entry entry = matrices.peek();
        Identifier floor = blockTexture(room.floorTexture);
        Identifier wall = blockTexture(room.wallTexture);
        VertexConsumer floorLayer = this.vertexConsumers.getBuffer(RenderLayers.entityCutoutNoCull(floor));
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < depth; z++) {
                int shade = (x + z) % 2 == 0 ? 0xFFFFFFFF : 0xFFEDEDED;
                quad(floorLayer, entry, x, 0, z, x + 1, 0, z, x + 1, 0, z + 1, x, 0, z + 1, 0.0F, 1.0F, 0.0F, shade);
            }
            quad(floorLayer, entry, x, 0, depth, x + 1, 0, depth, x + 1, -0.2F, depth, x, -0.2F, depth, 0.0F, 0.0F, 1.0F, 0xFF7C7C7C);
        }

        VertexConsumer wallLayer = this.vertexConsumers.getBuffer(RenderLayers.entityCutoutNoCull(wall));
        for (int side = 0; side < 3; side++) {
            if (site.wallRows(side) == 0) continue;
            int span = side == 1 ? size : depth;
            for (int along = 0; along < span; along++) {
                for (int row = 0; row < RoomView.WALL_ROWS; row++) {
                    if (side == 0 && along == RoomView.DOOR_Z && row < RoomView.DOOR_ROWS) continue;
                    wallQuad(wallLayer, entry, side, size, along, row, 0.0F, 0.0F, 0xFFFFFFFF);
                }
            }
        }
        float doorZ = RoomView.DOOR_Z;
        quad(this.vertexConsumers.getBuffer(RenderLayers.entityCutoutNoCull(DOOR_BOTTOM)), entry, 0.02F, 1, doorZ, 0.95F, 1, doorZ, 0.95F, 0, doorZ, 0.02F, 0, doorZ, 0.0F, 0.0F, 1.0F, 0xFFFFFFFF);
        quad(this.vertexConsumers.getBuffer(RenderLayers.entityCutoutNoCull(DOOR_TOP)), entry, 0.02F, 2, doorZ, 0.95F, 2, doorZ, 0.95F, 1, doorZ, 0.02F, 1, doorZ, 0.0F, 0.0F, 1.0F, 0xFFFFFFFF);

        for (RoomStore.Framed frame : room.frames) {
            if (!frameShown(site, frame)) continue;
            if (frame.id.startsWith(RoomDecor.WINDOW_PREFIX)) {
                drawWindow(view, entry, size, frame);
                continue;
            }
            wallQuad(this.vertexConsumers.getBuffer(RenderLayers.entityCutoutNoCull(FRAME)), entry, frame.side, size, frame.along, frame.row, FRAME_MARGIN, 0.03F, 0xFFFFFFFF);
            Identifier icon = view.frameIcon.apply(frame.id);
            if (icon != null) {
                wallQuad(this.vertexConsumers.getBuffer(RenderLayers.entityCutoutNoCull(icon)), entry, frame.side, size, frame.along, frame.row, ICON_MARGIN, 0.05F, 0xFFFFFFFF);
            }
        }

        if (room == view.active) {
            VertexConsumer glow = this.vertexConsumers.getBuffer(RenderLayers.entityTranslucent(WHITE));
            float y = 0.015F;
            float w = 0.06F;
            quad(glow, entry, 0, y, depth - w, size, y, depth - w, size, y, depth, 0, y, depth, 0.0F, 1.0F, 0.0F, HIGHLIGHT);
        }

        RoomView.Hit hover = view.hover;
        if (hover != null && hover.site().room() == room) {
            VertexConsumer glow = this.vertexConsumers.getBuffer(RenderLayers.entityTranslucent(WHITE));
            if (hover.isWall()) {
                wallQuad(glow, entry, hover.side(), size, hover.along(), hover.row(), 0.0F, 0.02F, HIGHLIGHT);
            } else {
                float y = hover.level() + 0.06F;
                int x = hover.x();
                int z = hover.y();
                quad(glow, entry, x, y, z, x + 1, y, z, x + 1, y, z + 1, x, y, z + 1, 0.0F, 1.0F, 0.0F, HIGHLIGHT);
            }
        }
    }

    private void drawWindow(RoomView view, MatrixStack.Entry entry, int size, RoomStore.Framed frame) {
        RoomDecor.Scene scene = RoomDecor.WINDOWS.get(frame.id);
        if (scene == null) return;
        if (scene.painting()) {
            wallQuad(block("dark_oak_planks"), entry, frame.side, size, frame.along, frame.row, 0.04F, 0.02F, 0xFFFFFFFF);
            wallQuad(this.vertexConsumers.getBuffer(RenderLayers.entityCutoutNoCull(Identifier.ofVanilla("textures/painting/" + scene.texture() + ".png"))),
                    entry, frame.side, size, frame.along, frame.row, 0.1F, 0.035F, 0xFFFFFFFF);
            return;
        }
        wallQuad(block("oak_planks"), entry, frame.side, size, frame.along, frame.row, 0.02F, 0.02F, 0xFFFFFFFF);
        float shade = 1.0F - view.night * (scene.id().endsWith("space") || scene.id().endsWith("night") ? 0.0F : 0.65F);
        int value = (int) (255 * shade);
        int color = 0xFF000000 | value << 16 | value << 8 | Math.min(255, value + 26);
        Identifier texture = Identifier.of("recoin", "textures/room/" + scene.texture() + ".png");
        wallQuad(this.vertexConsumers.getBuffer(RenderLayers.entityCutoutNoCull(texture)), entry, frame.side, size, frame.along, frame.row, 0.1F, 0.035F, color);
        float time = System.nanoTime() / 1.0E9F;
        if (scene.rain() || scene.snow()) {
            float scroll = (time * (scene.rain() ? 1.3F : 0.18F)) % 0.5F;
            VertexConsumer weather = this.vertexConsumers.getBuffer(RenderLayers.entityTranslucent(scene.rain() ? RAIN : SNOW));
            wallQuadUv(weather, entry, frame.side, size, frame.along, frame.row, 0.1F, 0.04F, 0.0F, 0.5F - scroll, 0.25F, 0.75F - scroll, 0xCCFFFFFF);
        }
        wallQuad(block("glass"), entry, frame.side, size, frame.along, frame.row, 0.1F, 0.045F, 0xFFFFFFFF);
        VertexConsumer curtain = block("purple_wool");
        float cover = frame.closed ? 0.5F : 0.13F;
        wallSpan(curtain, entry, frame.side, size, frame.along, frame.row, 0.02F, 0.02F + cover, 0.05F);
        wallSpan(curtain, entry, frame.side, size, frame.along, frame.row, 0.98F - cover, 0.98F, 0.05F);
    }

    private static boolean frameShown(RoomView.Site site, RoomStore.Framed frame) {
        return frame.row < site.wallRows(frame.side) && frame.side != 3;
    }

    private static void wallSpan(VertexConsumer consumer, MatrixStack.Entry entry, int side, int size, int along, int row, float from, float to, float inset) {
        float a0 = along + from;
        float a1 = along + to;
        float y0 = row + 0.02F;
        float y1 = row + 0.98F;
        wallCorners(consumer, entry, side, size, a0, a1, y0, y1, inset, 0.0F, 0.0F, to - from, 1.0F, 0xFFFFFFFF);
    }

    private static void wallQuad(VertexConsumer consumer, MatrixStack.Entry entry, int side, int size, int along, int row,
                                 float margin, float inset, int color) {
        wallCorners(consumer, entry, side, size, along + margin, along + 1.0F - margin, row + margin, row + 1.0F - margin, inset, 0.0F, 0.0F, 1.0F, 1.0F, color);
    }

    private static void wallQuadUv(VertexConsumer consumer, MatrixStack.Entry entry, int side, int size, int along, int row,
                                   float margin, float inset, float u0, float v0, float u1, float v1, int color) {
        wallCorners(consumer, entry, side, size, along + margin, along + 1.0F - margin, row + margin, row + 1.0F - margin, inset, u0, v0, u1, v1, color);
    }

    private static void wallCorners(VertexConsumer c, MatrixStack.Entry e, int side, int size, float a0, float a1, float y0, float y1, float inset,
                                    float u0, float v0, float u1, float v1, int color) {
        switch (side) {
            case 0 -> quadUv(c, e, inset, y1, a0, inset, y1, a1, inset, y0, a1, inset, y0, a0, 1.0F, 0.0F, 0.0F, u0, v0, u1, v1, color);
            case 1 -> quadUv(c, e, a1, y1, inset, a0, y1, inset, a0, y0, inset, a1, y0, inset, 0.0F, 0.0F, 1.0F, u0, v0, u1, v1, color);
            case 2 -> quadUv(c, e, size - inset, y1, a1, size - inset, y1, a0, size - inset, y0, a0, size - inset, y0, a1, -1.0F, 0.0F, 0.0F, u0, v0, u1, v1, color);
            default -> { }
        }
    }

    private static void quad(VertexConsumer consumer, MatrixStack.Entry entry,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             float nx, float ny, float nz, int color) {
        quadUv(consumer, entry, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, nx, ny, nz, 0.0F, 0.0F, 1.0F, 1.0F, color);
    }

    private static void quadUv(VertexConsumer consumer, MatrixStack.Entry entry,
                               float x0, float y0, float z0, float x1, float y1, float z1,
                               float x2, float y2, float z2, float x3, float y3, float z3,
                               float nx, float ny, float nz, float u0, float v0, float u1, float v1, int color) {
        vertex(consumer, entry, x0, y0, z0, u0, v0, nx, ny, nz, color);
        vertex(consumer, entry, x1, y1, z1, u1, v0, nx, ny, nz, color);
        vertex(consumer, entry, x2, y2, z2, u1, v1, nx, ny, nz, color);
        vertex(consumer, entry, x3, y3, z3, u0, v1, nx, ny, nz, color);
    }

    private static void vertex(VertexConsumer consumer, MatrixStack.Entry entry, float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int color) {
        consumer.vertex(entry, x, y, z).color(color).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(LIGHT).normal(entry, nx, ny, nz);
    }

    private static void box(VertexConsumer c, MatrixStack.Entry e, float x0, float y0, float z0, float x1, float y1, float z1, int color) {
        float w = x1 - x0;
        float h = y1 - y0;
        float d = z1 - z0;
        quadUv(c, e, x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, w, h, color);
        quadUv(c, e, x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0, 0.0F, 0.0F, -1.0F, 0.0F, 0.0F, w, h, color);
        quadUv(c, e, x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, d, h, color);
        quadUv(c, e, x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0, -1.0F, 0.0F, 0.0F, 0.0F, 0.0F, d, h, color);
        quadUv(c, e, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, w, d, color);
        quadUv(c, e, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0.0F, -1.0F, 0.0F, 0.0F, 0.0F, w, d, color);
    }

    private void drawDecor(RoomView view, RoomStore.Room room, MatrixStack matrices) {
        float time = System.nanoTime() / 1.0E9F;
        long now = System.currentTimeMillis();
        for (RoomStore.Placed item : room.placed) {
            RoomDecor.Def def = RoomDecor.of(item.id);
            if (def == null) continue;
            if (def.kind() == RoomDecor.Kind.RUG) {
                drawRug(room, def, matrices);
                continue;
            }
            float drop = Math.max(0.0F, 1.0F - (now - item.placedAt) / 220.0F);
            matrices.push();
            matrices.translate(item.x + 0.5F, item.z + drop * drop * 1.5F, item.y + 0.5F);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(item.rot * 90.0F));
            matrices.translate(-0.5F, 0.0F, -0.5F);
            MatrixStack.Entry entry = matrices.peek();
            for (RoomDecor.Box part : def.boxes()) {
                box(block(part.texture()), entry, part.x0(), part.y0(), part.z0(), part.x1(), part.y1(), part.z1(), part.color());
            }
            if (def.kind() == RoomDecor.Kind.FIREPLACE && !item.off) {
                int frame = (int) (time * 18.0F) % 32;
                float v0 = frame / 32.0F;
                float v1 = (frame + 1) / 32.0F;
                VertexConsumer fire = this.vertexConsumers.getBuffer(RenderLayers.entityCutoutNoCull(FIRE));
                quadUv(fire, entry, 0.22F, 0.95F, 0.45F, 0.78F, 0.95F, 0.68F, 0.78F, 0.1F, 0.68F, 0.22F, 0.1F, 0.45F, 0.0F, 0.0F, 1.0F, 0.0F, v0, 1.0F, v1, 0xFFFFFFFF);
                quadUv(fire, entry, 0.22F, 0.95F, 0.68F, 0.78F, 0.95F, 0.45F, 0.78F, 0.1F, 0.45F, 0.22F, 0.1F, 0.68F, 0.0F, 0.0F, 1.0F, 0.0F, v0, 1.0F, v1, 0xFFFFFFFF);
            }
            if (def.kind() == RoomDecor.Kind.TV) {
                VertexConsumer screen = this.vertexConsumers.getBuffer(RenderLayers.entityCutoutNoCull(item.off ? blockTexture("black_concrete") : TV));
                int frame = (int) (time * 6.0F) % 8;
                float v0 = item.off ? 0.0F : frame / 8.0F;
                float v1 = item.off ? 1.0F : (frame + 1) / 8.0F;
                quadUv(screen, entry, 0.07F, 1.0F, 0.545F, 0.93F, 1.0F, 0.545F, 0.93F, 0.5F, 0.545F, 0.07F, 0.5F, 0.545F, 0.0F, 0.0F, 1.0F, 0.0F, v0, 1.0F, v1, 0xFFFFFFFF);
            }
            if (def.kind() == RoomDecor.Kind.BOWL && item.fill > 0) {
                box(block("brown_terracotta"), entry, 0.33F, 0.12F, 0.33F, 0.67F, 0.16F, 0.67F, 0xFFFFFFFF);
            }
            matrices.pop();
        }
    }

    private void drawRug(RoomStore.Room room, RoomDecor.Def def, MatrixStack matrices) {
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer layer = block(def.boxes().getFirst().texture());
        float y = 0.03F;
        int size = room.size;
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < RoomView.DEPTH; z++) {
                boolean edge = x == 0 || z == 0 || x == size - 1 || z == RoomView.DEPTH - 1;
                quad(layer, entry, x, y, z, x + 1, y, z, x + 1, y, z + 1, x, y, z + 1, 0.0F, 1.0F, 0.0F, edge ? 0xFFBEBEBE : 0xFFFFFFFF);
            }
        }
    }

    private void drawPets(RoomView view, RoomStore.Room room, MatrixStack matrices) {
        List<RoomView.Pet> pets = view.pets.get(room);
        if (pets == null) return;
        float time = System.nanoTime() / 1.0E9F;
        for (RoomView.Pet pet : pets) {
            pet.model.samplePose(pet.clip(), time, pet.pose);
            float scale = pet.model.scale;
            float lift = pet.busy() ? pet.lift : pet.airborne() ? 0.75F + (float) Math.sin(time * 2.2F) * 0.07F : 0.0F;
            matrices.push();
            matrices.translate(pet.x, pet.model.feet * scale + lift + pet.hop, pet.z);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-pet.yaw));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180.0F));
            matrices.scale(scale, scale, scale);
            pet.model.render(matrices, this.vertexConsumers.getBuffer(RenderLayers.entityTranslucent(pet.model.texture)), pet.pose, LIGHT);
            matrices.pop();
        }
    }

    private void applyResident(RoomView.Resident resident, MatrixStack matrices) {
        matrices.translate(resident.x, resident.y + (resident.sitting ? -0.32F : 0.0F) + (resident.sleeping ? 0.62F : 0.0F), resident.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - resident.yaw));
        if (resident.sleeping) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F));
        matrices.scale(-0.9375F, -0.9375F, 0.9375F);
        matrices.translate(0.0F, -1.501F, 0.0F);
    }

    private void createModels(MinecraftClient client) {
        playerModel = new PlayerEntityModel(client.getLoadedEntityModels().getModelPart(EntityModelLayers.PLAYER), false);
        slimModel = new PlayerEntityModel(client.getLoadedEntityModels().getModelPart(new net.minecraft.client.render.entity.model.EntityModelLayer(Identifier.ofVanilla("player_slim"), "main")), true);
        slimModel.leftSleeve.visible = false;
        slimModel.rightSleeve.visible = false;
        slimModel.leftPants.visible = false;
        slimModel.rightPants.visible = false;
        slimModel.jacket.visible = false;
        ModelData data = new ModelData();
        data.getRoot().addChild("bust", ModelPartBuilder.create().uv(0, 32).cuboid(-3.0F, 2.0F, -2.8F, 6.0F, 3.0F, 0.9F).uv(0, 38).cuboid(-2.6F, 2.5F, -3.3F, 5.2F, 2.0F, 0.6F), ModelTransform.NONE);
        data.getRoot().addChild("back_hair", ModelPartBuilder.create().uv(16, 32).cuboid(-4.0F, -8.0F, 3.0F, 8.0F, 11.0F, 2.0F, new Dilation(0.1F)), ModelTransform.NONE);
        ModelPart root = TexturedModelData.of(data, 64, 64).createModel();
        bust = root.getChild("bust");
        backHair = root.getChild("back_hair");
    }

    private void drawResident(RoomView view, RoomView.Resident resident, MatrixStack matrices) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (playerModel == null) createModels(client);
        PlayerEntityModel model = resident.slim ? slimModel : playerModel;
        model.resetTransforms();
        float swing = resident.moving ? MathHelper.sin(resident.walk * 8.0F) * 0.9F : 0.0F;
        model.rightLeg.pitch = swing;
        model.leftLeg.pitch = -swing;
        model.rightArm.pitch = -swing * 0.8F;
        model.leftArm.pitch = swing * 0.8F;
        if (resident.sitting) {
            model.rightLeg.pitch = -1.45F;
            model.leftLeg.pitch = -1.45F;
            model.rightArm.pitch = -0.4F;
            model.leftArm.pitch = -0.4F;
        }
        if (resident.petting > 0.0F) {
            model.rightArm.pitch = -1.2F + MathHelper.sin(resident.petting * 12.0F) * 0.25F;
        }
        if (resident.hug > 0.0F) {
            model.rightArm.pitch = -1.5F;
            model.leftArm.pitch = -1.5F;
            model.rightArm.yaw = 0.35F;
            model.leftArm.yaw = -0.35F;
        }
        if (resident.kiss > 0.0F) {
            model.head.pitch = 0.22F;
            model.head.yaw = resident.slim ? -0.1F : 0.1F;
        }
        if (resident.dance > 0.0F) {
            float beat = MathHelper.sin(System.nanoTime() / 1.0E9F * 7.0F);
            model.rightArm.pitch = -2.6F + beat * 0.4F;
            model.leftArm.pitch = -2.6F - beat * 0.4F;
            model.head.roll = beat * 0.12F;
        }
        Identifier skin = resident.slim ? OUTFITS[Math.floorMod(view.outfit, OUTFITS.length)] : DefaultSkinHelper.getSkinTextures(MenuKit.offlineUuid(client.getSession().getUsername())).body().texturePath();
        if (resident == view.controlled) drawSelection(resident, matrices);
        matrices.push();
        applyResident(resident, matrices);
        VertexConsumer layer = this.vertexConsumers.getBuffer(RenderLayers.entityTranslucent(skin));
        model.render(matrices, layer, LIGHT, OverlayTexture.DEFAULT_UV);
        if (resident.slim) {
            matrices.push();
            model.body.applyTransform(matrices);
            bust.render(matrices, layer, LIGHT, OverlayTexture.DEFAULT_UV);
            matrices.pop();
            matrices.push();
            model.head.applyTransform(matrices);
            backHair.render(matrices, layer, LIGHT, OverlayTexture.DEFAULT_UV);
            matrices.pop();
        }
        matrices.pop();
    }

    private void drawSelection(RoomView.Resident resident, MatrixStack matrices) {
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer glow = this.vertexConsumers.getBuffer(RenderLayers.entityTranslucent(WHITE));
        float y = resident.y + 0.05F;
        float r = 0.42F;
        float w = 0.05F;
        float x = resident.x;
        float z = resident.z;
        int color = 0xCC7BE07B;
        quad(glow, entry, x - r, y, z - r, x + r, y, z - r, x + r, y, z - r + w, x - r, y, z - r + w, 0.0F, 1.0F, 0.0F, color);
        quad(glow, entry, x - r, y, z + r - w, x + r, y, z + r - w, x + r, y, z + r, x - r, y, z + r, 0.0F, 1.0F, 0.0F, color);
        quad(glow, entry, x - r, y, z - r, x - r + w, y, z - r, x - r + w, y, z + r, x - r, y, z + r, 0.0F, 1.0F, 0.0F, color);
        quad(glow, entry, x + r - w, y, z - r, x + r, y, z - r, x + r, y, z + r, x + r - w, y, z + r, 0.0F, 1.0F, 0.0F, color);
    }

    private void drawHeldItem(RoomView view, MatrixStack matrices, RenderDispatcher dispatcher) {
        if (playerModel == null) return;
        ItemRenderState state = itemState(view, view.heldId, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND);
        if (state == null) return;
        matrices.push();
        applyResident(view.player, matrices);
        playerModel.rightArm.applyTransform(matrices);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
        matrices.translate(1.0F / 16.0F, 0.125F, -0.625F);
        state.render(matrices, dispatcher.getQueue(), LIGHT, OverlayTexture.DEFAULT_UV, 0);
        matrices.pop();
    }

    private void drawParticles(RoomView view, MatrixStack matrices) {
        if (view.particles.isEmpty()) return;
        Vector3f right = view.right();
        Vector3f up = view.up();
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer layer = this.vertexConsumers.getBuffer(RenderLayers.entityTranslucent(WHITE));
        for (RoomView.Particle p : view.particles) {
            float s = p.size;
            float alpha = Math.min(1.0F, p.life / p.maxLife * 2.0F);
            int color = ((int) (alpha * ((p.color >>> 24) & 255)) << 24) | (p.color & 0xFFFFFF);
            float rx = right.x * s;
            float ry = right.y * s;
            float rz = right.z * s;
            float ux = up.x * s;
            float uy = up.y * s;
            float uz = up.z * s;
            quad(layer, entry, p.x - rx + ux, p.y - ry + uy, p.z - rz + uz, p.x + rx + ux, p.y + ry + uy, p.z + rz + uz,
                    p.x + rx - ux, p.y + ry - uy, p.z + rz - uz, p.x - rx - ux, p.y - ry - uy, p.z - rz - uz, 0.0F, 0.0F, 1.0F, color);
        }
    }

    private void drawFurniture(RoomView view, RoomStore.Room room, MatrixStack matrices, RenderDispatcher dispatcher) {
        long now = System.currentTimeMillis();
        for (RoomStore.Placed item : room.placed) {
            RoomDecor.Def def = RoomDecor.of(item.id);
            if (def != null) {
                if (def.kind() == RoomDecor.Kind.WARDROBE) drawWardrobeItem(view, item, matrices, dispatcher);
                continue;
            }
            ItemRenderState state = itemState(view, item.id, ItemDisplayContext.NONE);
            if (state == null) continue;
            float drop = Math.max(0.0F, 1.0F - (now - item.placedAt) / 220.0F);
            matrices.push();
            matrices.translate(item.x + 0.5F, item.z + 0.5F + drop * drop * 1.5F, item.y + 0.5F);
            state.render(matrices, dispatcher.getQueue(), LIGHT, OverlayTexture.DEFAULT_UV, 0);
            matrices.pop();
        }
    }

    private void drawWardrobeItem(RoomView view, RoomStore.Placed item, MatrixStack matrices, RenderDispatcher dispatcher) {
        ItemRenderState state = itemState(view, view.heldId, ItemDisplayContext.FIXED);
        if (state == null) return;
        matrices.push();
        matrices.translate(item.x + 0.5F, item.z + 1.15F, item.y + 0.5F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(item.rot * 90.0F + 180.0F));
        matrices.scale(1.5F, 1.5F, 1.5F);
        state.render(matrices, dispatcher.getQueue(), LIGHT, OverlayTexture.DEFAULT_UV, 0);
        matrices.pop();
    }

    private void drawFrameItems(RoomView view, RoomView.Site site, MatrixStack matrices, RenderDispatcher dispatcher) {
        RoomStore.Room room = site.room();
        for (RoomStore.Framed frame : room.frames) {
            if (!frameShown(site, frame) || frame.id.startsWith(RoomDecor.WINDOW_PREFIX) || view.frameIcon.apply(frame.id) != null) continue;
            ItemRenderState state = itemState(view, frame.id, ItemDisplayContext.FIXED);
            if (state == null) continue;
            float along = frame.along + 0.5F;
            float y = frame.row + 0.5F;
            float inset = 0.09F;
            float size = room.size;
            matrices.push();
            switch (frame.side) {
                case 0 -> {
                    matrices.translate(inset, y, along);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0F));
                }
                case 1 -> matrices.translate(along, y, inset);
                default -> {
                    matrices.translate(size - inset, y, along);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-90.0F));
                }
            }
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
            matrices.scale(1.35F, 1.35F, 1.35F);
            state.render(matrices, dispatcher.getQueue(), LIGHT, OverlayTexture.DEFAULT_UV, 0);
            matrices.pop();
        }
    }

    private ItemRenderState itemState(RoomView view, String id, ItemDisplayContext context) {
        if (id == null) return null;
        ItemStack stack = view.stacks.get(id);
        if (stack == null || stack.isEmpty()) return null;
        String key = id + "|" + context.ordinal();
        ItemRenderState state = items.get(key);
        boolean fresh = state == null;
        if (fresh) {
            state = new ItemRenderState();
            items.put(key, state);
        }
        if (fresh || state.isAnimated()) {
            MinecraftClient.getInstance().getItemModelManager().clearAndUpdate(state, stack, context, null, null, 0);
        }
        return state;
    }

    private Identifier blockTexture(String path) {
        return blockTextures.computeIfAbsent(path, value -> Identifier.ofVanilla("textures/block/" + value + ".png"));
    }
}
