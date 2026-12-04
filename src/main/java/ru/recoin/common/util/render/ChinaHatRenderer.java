package ru.recoin.common.util.render;

import ru.recoin.compat.render.BufferRenderer;

import com.mojang.blaze3d.vertex.VertexFormat;

import ru.recoin.compat.render.GlStateManager;
import lombok.experimental.UtilityClass;
import ru.recoin.compat.render.ShaderProgramKeys;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.*;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.ModelWithHead;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.implement.features.modules.render.ChinaHat;

@UtilityClass
public class ChinaHatRenderer implements QuickImports {
    private final int STEP = 9;
    private final float CENTER_Y = 0.22F;
    private final float BRIM_Y = 0.0F;
    private final float RADIUS = 0.65F;
    private final float CENTER_ALPHA = 1.0F;
    private final float EDGE_ALPHA = 0.4F;

    public final RenderLayer HAT_LAYER = BufferRenderer.translucentPositionColorLayer("china_hat", VertexFormat.DrawMode.TRIANGLES, 1536);
    public final RenderLayer HAT_OUTLINE_LAYER = BufferRenderer.translucentPositionColorLayer("china_hat_outline", VertexFormat.DrawMode.LINES, 512);

    public void render(LivingEntity entity, MatrixStack matrices, VertexConsumerProvider vertexConsumers, ModelWithHead modelWithHead) {
        ChinaHat module = ChinaHat.getInstance();
        if (!module.isState() || !(entity instanceof PlayerEntity player) || !player.isAlive() || player.isInvisible()) {
            return;
        }

        boolean shouldRender = player == mc.player || module.getFriends().isValue() && FriendUtils.isFriend(player);
        if (!shouldRender) {
            return;
        }

        if (player == mc.player && mc.options.getPerspective() == Perspective.FIRST_PERSON) {
            return;
        }

        matrices.push();

        ModelPart head = modelWithHead.getHead();
        ItemStack headItem = player.getEquippedStack(EquipmentSlot.HEAD);
        matrices.translate(0.0F, player.getHeight() + (headItem.isEmpty() ? 0.08F : 0.16F), 0.0F);
        applyHeadRotation(matrices, head);

        renderHatGeometry(matrices, vertexConsumers);

        matrices.pop();
    }

    public void renderHeadLayer(LivingEntity entity, MatrixStack matrices, OrderedRenderCommandQueue queue, ModelWithHead modelWithHead) {
        ChinaHat module = ChinaHat.getInstance();
        if (!module.isState() || !(entity instanceof PlayerEntity player) || !player.isAlive() || player.isInvisible()) {
            return;
        }

        boolean shouldRender = player == mc.player || module.getFriends().isValue() && FriendUtils.isFriend(player);
        if (!shouldRender) {
            return;
        }

        if (player == mc.player && mc.options.getPerspective() == Perspective.FIRST_PERSON) {
            return;
        }

        matrices.push();

        ModelPart head = modelWithHead.getHead();
        ItemStack headItem = player.getEquippedStack(EquipmentSlot.HEAD);
        matrices.translate(0.0F, player.getHeight() + (headItem.isEmpty() ? 0.08F : 0.16F), 0.0F);
        applyHeadRotation(matrices, head);

        MatrixStack hatMatrices = new MatrixStack();
        hatMatrices.peek().getPositionMatrix().set(matrices.peek().getPositionMatrix());
        hatMatrices.peek().getNormalMatrix().set(matrices.peek().getNormalMatrix());
        queue.submitCustom(hatMatrices, HAT_LAYER, (entry, vertexConsumer) -> renderHatGeometry(entry, vertexConsumer));
        queue.submitCustom(hatMatrices, HAT_OUTLINE_LAYER, (entry, vertexConsumer) -> renderHatOutline(entry, vertexConsumer));

        matrices.pop();
    }

    private static final int STEPS_COUNT = 360 / STEP;
    private static final float[] PRECOMPUTED_X = new float[STEPS_COUNT + 1];
    private static final float[] PRECOMPUTED_Z = new float[STEPS_COUNT + 1];

    static {
        for (int i = 0; i <= STEPS_COUNT; i++) {
            float angle = (i * STEP) * MathHelper.RADIANS_PER_DEGREE;
            PRECOMPUTED_X[i] = MathHelper.sin(angle) * RADIUS;
            PRECOMPUTED_Z[i] = -MathHelper.cos(angle) * RADIUS;
        }
    }

    private void renderHatGeometry(MatrixStack matrices, VertexConsumerProvider vertexConsumers) {
        renderHatGeometry(matrices.peek(), vertexConsumers.getBuffer(HAT_LAYER));
        renderHatOutline(matrices);
    }

    private void renderHatGeometry(MatrixStack.Entry entry, VertexConsumer vertexConsumer) {
        Matrix4f matrix = entry.getPositionMatrix();
        int clientColor = ColorUtil.getClientColor();
        int edgeColor = withAlpha(clientColor, EDGE_ALPHA);
        int centerColor = withAlpha(clientColor, CENTER_ALPHA);

        for (int i = 0; i < STEPS_COUNT; i++) {
            float x1 = PRECOMPUTED_X[i];
            float z1 = PRECOMPUTED_Z[i];
            float x2 = PRECOMPUTED_X[i + 1];
            float z2 = PRECOMPUTED_Z[i + 1];

            vertexConsumer.vertex(matrix, 0.0F, CENTER_Y, 0.0F).color(centerColor);
            vertexConsumer.vertex(matrix, x1, BRIM_Y, z1).color(edgeColor);
            vertexConsumer.vertex(matrix, x2, BRIM_Y, z2).color(edgeColor);
        }

        int darkEdgeColor = withAlpha(ColorUtil.multDark(clientColor, 0.72F), EDGE_ALPHA);
        int darkCenterColor = withAlpha(ColorUtil.multDark(clientColor, 0.82F), CENTER_ALPHA);

        for (int i = 0; i < STEPS_COUNT; i++) {
            float x1 = PRECOMPUTED_X[i];
            float z1 = PRECOMPUTED_Z[i];
            float x2 = PRECOMPUTED_X[i + 1];
            float z2 = PRECOMPUTED_Z[i + 1];

            vertexConsumer.vertex(matrix, x2, BRIM_Y, z2).color(darkEdgeColor);
            vertexConsumer.vertex(matrix, x1, BRIM_Y, z1).color(darkEdgeColor);
            vertexConsumer.vertex(matrix, 0.0F, CENTER_Y, 0.0F).color(darkCenterColor);
        }
    }

    private void applyHeadRotation(MatrixStack matrices, ModelPart head) {
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation(head.yaw));
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(head.pitch));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(head.roll));
    }

    private void renderHatOutline(MatrixStack matrices) {
        if (mc.currentScreen instanceof CreativeInventoryScreen || mc.currentScreen instanceof InventoryScreen) {
            return;
        }

        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
        LegacyRenderSystem.setShader(ShaderProgramKeys.RENDERTYPE_LINES);
        LegacyRenderSystem.lineWidth(1.2F);

        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.LINES, VertexFormats.POSITION_COLOR);
        MatrixStack.Entry entry = matrices.peek();
        int color = ColorUtil.multDark(ColorUtil.getClientColor(), 0.9F) | 0xFF000000;

        for (int i = 0; i < STEPS_COUNT; i++) {
            float x1 = PRECOMPUTED_X[i];
            float z1 = PRECOMPUTED_Z[i];
            float x2 = PRECOMPUTED_X[i + 1];
            float z2 = PRECOMPUTED_Z[i + 1];

            Vector3f start = new Vector3f(x1, BRIM_Y, z1);
            Vector3f end = new Vector3f(x2, BRIM_Y, z2);

            Render3DUtil.vertexLine(entry, buffer, start, end, color, color);
        }

        BufferRenderer.drawWithGlobalProgram(buffer.end());

        LegacyRenderSystem.lineWidth(1.0F);
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.disableBlend();
    }

    private void renderHatOutline(MatrixStack.Entry entry, VertexConsumer vertexConsumer) {
        Matrix4f matrix = entry.getPositionMatrix();
        int color = ColorUtil.multDark(ColorUtil.getClientColor(), 0.9F) | 0xFF000000;
        for (int i = 0; i < STEPS_COUNT; i++) {
            float x1 = PRECOMPUTED_X[i];
            float z1 = PRECOMPUTED_Z[i];
            float x2 = PRECOMPUTED_X[i + 1];
            float z2 = PRECOMPUTED_Z[i + 1];

            vertexConsumer.vertex(matrix, x1, BRIM_Y + 0.002F, z1).color(color);
            vertexConsumer.vertex(matrix, x2, BRIM_Y + 0.002F, z2).color(color);
        }
    }

    private void renderHatDebugLines(MatrixStack.Entry entry, VertexConsumer vertexConsumer) {
        Matrix4f matrix = entry.getPositionMatrix();
        int color = 0xFFFF4040;
        for (int i = 0; i < 360; i += STEP * 2) {
            float x = MathHelper.sin(i * MathHelper.RADIANS_PER_DEGREE) * RADIUS;
            float z = -MathHelper.cos(i * MathHelper.RADIANS_PER_DEGREE) * RADIUS;
            vertexConsumer.vertex(matrix, 0.0F, CENTER_Y, 0.0F).color(color);
            vertexConsumer.vertex(matrix, x, BRIM_Y, z).color(color);
        }
        vertexConsumer.vertex(matrix, -RADIUS, BRIM_Y + 0.01F, 0.0F).color(color);
        vertexConsumer.vertex(matrix, RADIUS, BRIM_Y + 0.01F, 0.0F).color(color);
        vertexConsumer.vertex(matrix, 0.0F, BRIM_Y + 0.01F, -RADIUS).color(color);
        vertexConsumer.vertex(matrix, 0.0F, BRIM_Y + 0.01F, RADIUS).color(color);
    }

    private int withAlpha(int color, float alpha) {
        return (color & 0x00FFFFFF) | ((int) (MathHelper.clamp(alpha, 0.0F, 1.0F) * 255.0F) << 24);
    }
}


