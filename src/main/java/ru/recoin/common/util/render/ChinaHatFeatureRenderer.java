package ru.recoin.common.util.render;

import net.minecraft.client.MinecraftClient;
import ru.recoin.compat.render.BufferRenderer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.implement.features.modules.render.ChinaHat;
import ru.recoin.implement.features.modules.render.Hud;

import com.mojang.blaze3d.vertex.VertexFormat;

import java.util.ArrayList;
import java.util.List;

public class ChinaHatFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final int STEP = 3;
    private static final int SEGMENTS = 360 / STEP;
    private static final int RINGS = 6;
    private static final float CENTER_Y = 0.3F;
    private static final float BRIM_Y = 0.0F;
    private static final float DEFAULT_RADIUS = 0.6F;
    private static final float RIM_HALF_WIDTH = 0.007F;
    private static final float LIGHT_ANGLE = 0.8F;
    private static final float FILL_EDGE_ALPHA = 228.0F;
    private static final RenderLayer HAT_LAYER = BufferRenderer.translucentPositionColorDepthLayer("china_hat", VertexFormat.DrawMode.TRIANGLE_STRIP, 16384);
    private static final RenderLayer HAT_OUTLINE_LAYER = BufferRenderer.translucentPositionColorDepthReadLayer(
            "china_hat_outline", VertexFormat.DrawMode.TRIANGLE_STRIP, 16384);
    private static final List<PendingHat> PENDING_HATS = new ArrayList<>();

    public ChinaHatFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        MinecraftClient client = MinecraftClient.getInstance();
        ChinaHat chinaHat = ChinaHat.getInstance();
        var preview = state.getData(ru.recoin.implement.screens.menu.MenuPlayerPreview.AVATAR);
        if (chinaHat == null || client.player == null) return;
        if (preview == null ? !chinaHat.isState() || !shouldRender(state, client, chinaHat)
                : preview.module() != chinaHat) return;

        matrices.push();
        getContextModel().head.applyTransform(matrices);
        Entity trackedEntity = client.world == null ? null : client.world.getEntityById(state.id);
        PlayerEntity trackedPlayer = trackedEntity instanceof PlayerEntity player ? player : null;
        EquippableComponent headEquipment = trackedPlayer == null ? null
                : trackedPlayer.getEquippedStack(EquipmentSlot.HEAD).get(DataComponentTypes.EQUIPPABLE);
        boolean hasHelmet = headEquipment != null && headEquipment.assetId().isPresent();
        boolean hasHatLayer = state.hatVisible;
        float radius = trackedPlayer == null ? DEFAULT_RADIUS : (float) trackedPlayer.getBoundingBox().getLengthX();
        matrices.translate(0.0F, -0.38F - (hasHelmet ? 0.11F : 0.0F) - (hasHatLayer ? 0.025F : 0.0F), 0.0F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180.0F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0F));

        MatrixStack hatMatrices = new MatrixStack();
        hatMatrices.peek().getPositionMatrix().set(matrices.peek().getPositionMatrix());
        hatMatrices.peek().getNormalMatrix().set(matrices.peek().getNormalMatrix());

        if (preview != null || state.id == client.player.getId()
                && (client.currentScreen instanceof InventoryScreen
                || client.currentScreen instanceof CreativeInventoryScreen)) {
            queue.submitCustom(hatMatrices, HAT_LAYER, (entry, consumer) -> renderHatGeometry(entry, consumer, radius));
        } else {
            PENDING_HATS.add(new PendingHat(hatMatrices.peek().copy(), radius));
        }
        matrices.pop();
    }

    public static void renderPending() {
        try {
            for (PendingHat hat : PENDING_HATS) {
                BufferBuilder fill = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
                renderHatGeometry(hat.entry(), fill, hat.radius());
                HAT_LAYER.draw(fill.end());
            }
        } finally {
            PENDING_HATS.clear();
        }
    }

    private boolean shouldRender(PlayerEntityRenderState state, MinecraftClient client, ChinaHat chinaHat) {
        if (state.id == client.player.getId()) {
            return !client.options.getPerspective().isFirstPerson()
                    || client.currentScreen instanceof InventoryScreen
                    || client.currentScreen instanceof CreativeInventoryScreen;
        }
        if (!chinaHat.getFriends().isValue()) {
            return false;
        }
        Entity trackedEntity = client.world == null ? null : client.world.getEntityById(state.id);
        if (trackedEntity != null && FriendUtils.isFriend(trackedEntity)) {
            return true;
        }
        String playerName = state.playerName == null ? null : state.playerName.getString();
        return playerName != null && FriendUtils.isFriend(playerName);
    }

    private static void renderHatGeometry(MatrixStack.Entry entry, VertexConsumer consumer, float radius) {
        Strip strip = new Strip(consumer, entry.getPositionMatrix());
        for (int ring = 0; ring < RINGS; ring++) {
            float outer = ring / (float) RINGS;
            float inner = (ring + 1) / (float) RINGS;
            strip.restart();
            for (int segment = 0; segment <= SEGMENTS; segment++) {
                float angle = segment * STEP * MathHelper.RADIANS_PER_DEGREE;
                float sin = MathHelper.sin(angle);
                float cos = MathHelper.cos(angle);
                strip.vertex(sin * radius * (1.0F - outer), cone(outer), cos * radius * (1.0F - outer),
                        surfaceColor(segment, angle, outer));
                strip.vertex(sin * radius * (1.0F - inner), cone(inner), cos * radius * (1.0F - inner),
                        surfaceColor(segment, angle, inner));
            }
        }
    }

    private static float cone(float progress) {
        return BRIM_Y + (CENTER_Y - BRIM_Y) * progress;
    }

    private static int surfaceColor(int segment, float angle, float progress) {
        float light = 0.72F + 0.28F * MathHelper.cos(angle - LIGHT_ANGLE);
        float tip = 0.9F + 0.35F * progress * progress;
        int alpha = Math.round(MathHelper.lerp(progress, FILL_EDGE_ALPHA, 252.0F));
        return brighten(themeColor(segment * 720 / SEGMENTS, alpha), light * tip);
    }

    private static int brighten(int color, float factor) {
        int r = Math.min(255, Math.round((color >> 16 & 255) * factor));
        int g = Math.min(255, Math.round((color >> 8 & 255) * factor));
        int b = Math.min(255, Math.round((color & 255) * factor));
        return color & 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static final class Strip {
        private final VertexConsumer consumer;
        private final Matrix4f matrix;
        private boolean started;
        private boolean pendingBreak;
        private float lastX, lastY, lastZ;
        private int lastColor;

        private Strip(VertexConsumer consumer, Matrix4f matrix) {
            this.consumer = consumer;
            this.matrix = matrix;
        }

        private void restart() {
            pendingBreak = started;
        }

        private void vertex(float x, float y, float z, int color) {
            if (pendingBreak) {
                emit(lastX, lastY, lastZ, lastColor);
                emit(x, y, z, color);
                pendingBreak = false;
            }
            emit(x, y, z, color);
            started = true;
            lastX = x;
            lastY = y;
            lastZ = z;
            lastColor = color;
        }

        private void emit(float x, float y, float z, int color) {
            consumer.vertex(matrix, x, y, z).color(color);
        }
    }

    private static int themeColor(int offset, int alpha) {
        return ColorUtil.replAlpha(Hud.getInstance().themeFadeColor(7, offset), alpha);
    }

    private record PendingHat(MatrixStack.Entry entry, float radius) {
    }
}
