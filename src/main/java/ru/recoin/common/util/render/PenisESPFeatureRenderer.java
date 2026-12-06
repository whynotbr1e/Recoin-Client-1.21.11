package ru.recoin.common.util.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.render.PenisESP;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.screens.menu.MenuPlayerPreview;

public final class PenisESPFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final int SEGMENTS = 12;
    private static final int RINGS = 6;
    private static final int HEAD_COLOR = 0xFFF39AAA;
    private static final float[] SPHERE = createSphere(SEGMENTS, RINGS);
    private static final float[] HEAD = createSphere(24, 12);
    private static final RenderLayer LAYER = BufferRenderer.translucentPositionColorDepthLayer(
            "penis_esp", VertexFormat.DrawMode.QUADS, 32768);

    public PenisESPFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                       PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        MinecraftClient client = MinecraftClient.getInstance();
        MenuPlayerPreview.Avatar preview = state.getData(MenuPlayerPreview.AVATAR);
        if (preview != null) {
            if (preview.module() instanceof PenisESP module) drawFeature(matrices, queue, module);
            return;
        }
        if (client.player == null || state.id != client.player.getId() || client.player.isSpectator()
                || Main.getInstance() == null || Main.getInstance().getModuleProvider() == null) return;
        PenisESP module = Main.getInstance().getModuleProvider().get(PenisESP.class);
        if (module == null || !module.isState()) return;
        if (client.options.getPerspective().isFirstPerson()
                && !(client.currentScreen instanceof InventoryScreen)
                && !(client.currentScreen instanceof CreativeInventoryScreen)) return;
        drawFeature(matrices, queue, module);
    }

    private void drawFeature(MatrixStack matrices, OrderedRenderCommandQueue queue, PenisESP module) {
        float length = module.getLength().getValue();
        float radius = module.getRadius().getValue();
        int color = module.getColor().getColor();
        matrices.push();
        try {
            getContextModel().body.applyTransform(matrices);
            matrices.translate(0, 0.72F, -0.15F);
            queue.submitCustom(matrices, LAYER,
                    (entry, consumer) -> drawGeometry(entry, consumer, length, radius, color));
        } finally {
            matrices.pop();
        }
    }

    public static void renderFirstPerson(WorldRenderEvent event, PenisESP module) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.gameRenderer == null || !module.isState()) return;
        Vec3d relative = MathUtil.interpolate(client.player).subtract(client.gameRenderer.getCamera().getCameraPos());
        float yaw = MathHelper.lerpAngleDegrees(event.getPartialTicks(), client.player.lastBodyYaw, client.player.bodyYaw);
        MatrixStack matrices = event.getStack();
        matrices.push();
        try {
            matrices.translate(relative.x, relative.y + client.player.getHeight() * 0.43F, relative.z);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - yaw));
            matrices.scale(1, -1, 1);
            matrices.translate(0, 0, -0.15F);
            BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            drawGeometry(matrices.peek(), buffer, module.getLength().getValue(), module.getRadius().getValue(),
                    module.getColor().getColor());
            LAYER.draw(buffer.end());
        } finally {
            matrices.pop();
        }
    }

    private static void drawGeometry(MatrixStack.Entry entry, VertexConsumer consumer,
                                     float length, float radius, int color) {
        for (int segment = 0; segment < SEGMENTS; segment++) {
            double a = segment * Math.PI * 2 / SEGMENTS;
            double b = (segment + 1) * Math.PI * 2 / SEGMENTS;
            float ax = (float) Math.cos(a) * radius;
            float ay = (float) Math.sin(a) * radius;
            float bx = (float) Math.cos(b) * radius;
            float by = (float) Math.sin(b) * radius;
            int shade = ColorUtil.multBright(color, 0.78F + 0.18F * (float) ((Math.cos(a) + 1) / 2));
            vertex(entry, consumer, ax, ay, 0, shade);
            vertex(entry, consumer, bx, by, 0, shade);
            vertex(entry, consumer, bx, by, -length, shade);
            vertex(entry, consumer, ax, ay, -length, shade);
            vertex(entry, consumer, 0, 0, 0, shade);
            vertex(entry, consumer, ax, ay, 0, shade);
            vertex(entry, consumer, bx, by, 0, shade);
            vertex(entry, consumer, 0, 0, 0, shade);
        }
        ellipsoid(entry, consumer, HEAD, 0, 0, -length, radius * 1.18F, radius * 1.1F, radius * 0.95F,
                ColorUtil.replAlpha(HEAD_COLOR, ColorUtil.alpha(color)));
        sphere(entry, consumer, -radius * 0.85F, radius * 0.7F, -radius * 0.2F, radius * 1.05F, color);
        sphere(entry, consumer, radius * 0.85F, radius * 0.7F, -radius * 0.2F, radius * 1.05F, color);
    }

    private static void sphere(MatrixStack.Entry entry, VertexConsumer consumer,
                               float x, float y, float z, float radius, int color) {
        ellipsoid(entry, consumer, SPHERE, x, y, z, radius, radius, radius, color);
    }

    private static void ellipsoid(MatrixStack.Entry entry, VertexConsumer consumer, float[] mesh,
                                  float x, float y, float z, float radiusX, float radiusY, float radiusZ, int color) {
        for (int i = 0; i < mesh.length; i += 12) {
            for (int corner = 0; corner < 4; corner++) {
                int offset = i + corner * 3;
                int shade = ColorUtil.multBright(color, 0.87F - mesh[offset + 1] * 0.11F);
                vertex(entry, consumer, x + mesh[offset] * radiusX,
                        y + mesh[offset + 1] * radiusY, z + mesh[offset + 2] * radiusZ, shade);
            }
        }
    }

    private static void vertex(MatrixStack.Entry entry, VertexConsumer consumer, float x, float y, float z, int color) {
        consumer.vertex(entry.getPositionMatrix(), x, y, z).color(color);
    }

    private static float[] createSphere(int segments, int rings) {
        float[] vertices = new float[rings * segments * 12];
        int offset = 0;
        for (int ring = 0; ring < rings; ring++) {
            for (int segment = 0; segment < segments; segment++) {
                for (int corner = 0; corner < 4; corner++) {
                    double latitude = -Math.PI / 2 + Math.PI * (ring + (corner >= 2 ? 1 : 0)) / rings;
                    double longitude = Math.PI * 2 * (segment + (corner == 1 || corner == 2 ? 1 : 0)) / segments;
                    vertices[offset++] = (float) (Math.cos(latitude) * Math.cos(longitude));
                    vertices[offset++] = (float) (Math.cos(latitude) * Math.sin(longitude));
                    vertices[offset++] = (float) Math.sin(latitude);
                }
            }
        }
        return vertices;
    }
}
