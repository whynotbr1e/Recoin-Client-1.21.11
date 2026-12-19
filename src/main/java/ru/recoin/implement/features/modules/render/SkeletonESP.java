package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.entity.EquipmentSlot;
import org.joml.Quaternionf;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.implement.events.render.WorldRenderEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SkeletonESP extends Module {
    MultiSelectSetting targets = new MultiSelectSetting("Targets", "Players to display")
            .value("Self", "Players", "Naked Player").selected("Players", "Naked Player");
    BooleanSetting customColor = new BooleanSetting("Свой цвет", "Использовать свой цвет вместо цвета темы").setValue(false);
    ColorSetting boneColor = new ColorSetting("Цвет", "Цвет костей скелета")
            .value(0xFFFFFFFF).visible(() -> customColor.isValue());
    ColorSetting friendColor = new ColorSetting("Цвет друзей", "Цвет костей друзей").value(0xFF40FF80);
    MatrixStack matrices = new MatrixStack();
    transient MatrixStack previewPose = new MatrixStack();
    transient Quaternionf rotation = new Quaternionf();
    Vector3f start = new Vector3f();
    Vector3f end = new Vector3f();

    public SkeletonESP() {
        super("SkeletonESP", "Skeleton ESP", ModuleCategory.RENDER);
        setup(targets, customColor, boneColor, friendColor);
    }

    public static SkeletonESP getInstance() {
        return Instance.get(SkeletonESP.class);
    }

    public void drawPlayerPreview(DrawContext context, PlayerEntityModel model, PlayerEntityRenderState state,
                                  float x, float y, float scale) {
        if (targets.getSelected().isEmpty()) return;
        int color = Render2DUtil.applyRenderAlpha(customColor.isValue() ? boneColor.getColor() : ColorUtil.getClientColor());
        model.setAngles(state);
        MatrixStack pose = previewPose;
        pose.loadIdentity();
        pose.translate(x, y, 0.0F);
        pose.scale(scale, scale, -scale);
        pose.multiply(rotation.rotationZ(180.0F * MathHelper.RADIANS_PER_DEGREE));
        pose.multiply(rotation.rotationY((180.0F - state.bodyYaw) * MathHelper.RADIANS_PER_DEGREE));
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.translate(0.0F, -1.501F, 0.0F);

        Matrix4f transform = pose.peek().getPositionMatrix();
        previewLine(context, transform.transformPosition(0.0F, 0.70F, 0.0F, start),
                transform.transformPosition(0.0F, 0.10F, 0.0F, end), color);
        previewLine(context, transform.transformPosition(-0.31F, 0.13F, 0.0F, start),
                transform.transformPosition(0.31F, 0.13F, 0.0F, end), color);
        previewLine(context, transform.transformPosition(-0.12F, 0.75F, 0.0F, start),
                transform.transformPosition(0.12F, 0.75F, 0.0F, end), color);
        previewLimb(context, pose, model.head, -0.29F, color);
        previewLimb(context, pose, model.rightLeg, 0.64F, color);
        previewLimb(context, pose, model.leftLeg, 0.64F, color);
        previewLimb(context, pose, model.rightArm, 0.55F, color);
        previewLimb(context, pose, model.leftArm, 0.55F, color);
    }

    private void previewLimb(DrawContext context, MatrixStack pose, ModelPart part, float length, int color) {
        pose.push();
        part.applyTransform(pose);
        Matrix4f transform = pose.peek().getPositionMatrix();
        previewLine(context, transform.transformPosition(0.0F, 0.0F, 0.0F, start),
                transform.transformPosition(0.0F, length, 0.0F, end), color);
        pose.pop();
    }

    private static void previewLine(DrawContext context, Vector3f start, Vector3f end, int color) {
        float dx = end.x - start.x;
        float dy = end.y - start.y;
        var gui = context.getMatrices();
        gui.pushMatrix();
        gui.translate(start.x, start.y);
        gui.rotate((float) Math.atan2(dy, dx));
        gui.scale(0.5F, 0.5F);
        int length = Math.round((float) Math.hypot(dx, dy) * 2.0F);
        context.fill(0, -2, length, 2, ColorUtil.multAlpha(color, 0.26F));
        context.fill(0, -1, length, 1, color);
        gui.popMatrix();
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null || mc.gameRenderer == null) return;
        boolean self = targets.isSelected("Self") && !mc.options.getPerspective().isFirstPerson();
        boolean players = targets.isSelected("Players"), nakedPlayers = targets.isSelected("Naked Player");
        if (!self && !players && !nakedPlayers) return;

        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        var frustum = Render3DUtil.getWorldFrustum();
        int normalColor = customColor.isValue() ? boneColor.getColor() : ColorUtil.getClientColor();
        int friendlyColor = friendColor.getColor();
        BufferBuilder buffer = null;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player.isRemoved() || player.isDead()) continue;
            if (player.squaredDistanceTo(camera) > 64.0D * 64.0D) continue;
            if (player == mc.player ? !self : !isRemoteTarget(player, players, nakedPlayers)) continue;
            if (frustum != null && !frustum.isVisible(player.getBoundingBox().expand(1.0D))) continue;
            if (buffer == null) buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            int color = normalColor != friendlyColor && FriendUtils.isFriend(player) ? friendlyColor : normalColor;
            drawSkeleton(event.getStack(), buffer, player, camera, event.getPartialTicks(), color);
        }
        if (buffer == null) return;
        BuiltBuffer built = buffer.endNullable();
        if (built == null) return;
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.disableCull();
        try {
            BufferRenderer.drawWithGlobalProgram(built);
        } finally {
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.defaultBlendFunc();
            LegacyRenderSystem.disableBlend();
        }
    }

    private boolean isRemoteTarget(PlayerEntity player, boolean players, boolean nakedPlayers) {
        if (players == nakedPlayers) return players;
        boolean naked = player.getEquippedStack(EquipmentSlot.FEET).isEmpty()
                && player.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
                && player.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
                && player.getEquippedStack(EquipmentSlot.HEAD).isEmpty();
        return naked ? nakedPlayers : players;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void drawSkeleton(MatrixStack worldMatrices, BufferBuilder buffer, PlayerEntity player, Vec3d camera, float tickDelta, int color) {
        EntityRenderer<? super PlayerEntity, ?> renderer = mc.getEntityRenderDispatcher().getRenderer(player);
        if (!(renderer instanceof LivingEntityRenderer living)
                || !(living.getModel() instanceof BipedEntityModel model)) return;
        if (!(renderer.getAndUpdateRenderState(player, tickDelta) instanceof BipedEntityRenderState state)) return;
        model.setAngles(state);

        boolean swimming = player.isInSwimmingPose();
        boolean gliding = player.isGliding();
        boolean sneaking = player.isSneaking() && !player.getAbilities().flying;
        float hips = sneaking ? 0.6F : 0.7F;
        float hipOffset = sneaking ? 0.23F : 0.0F;
        float neck = sneaking ? 1.05F : 1.4F;
        float shoulders = sneaking ? 1.05F : 1.35F;
        matrices.peek().copy(worldMatrices.peek());
        Vec3d position = player.getLerpedPos(tickDelta);
        matrices.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
        if (swimming) matrices.translate(0.0F, 0.35F, 0.0F);
        float yaw = MathHelper.lerp(tickDelta, player.lastBodyYaw, player.bodyYaw) + 180.0F;
        matrices.multiply(rotation.rotationY(-yaw * MathHelper.RADIANS_PER_DEGREE));
        if (swimming || gliding) {
            matrices.multiply(rotation.rotationX(-(90.0F + player.getPitch(tickDelta)) * MathHelper.RADIANS_PER_DEGREE));
        }
        if (swimming) matrices.translate(0.0F, -0.95F, 0.0F);

        int glow = ColorUtil.multAlpha(color, 0.3F);
        drawSegment(buffer, 0.0F, hips, hipOffset, 0.0F, neck, 0.0F, color, glow);
        drawSegment(buffer, -0.37F, shoulders, 0.0F, 0.37F, shoulders, 0.0F, color, glow);
        drawSegment(buffer, -0.15F, hips, hipOffset, 0.15F, hips, hipOffset, color, glow);
        drawLimb(buffer, model.head, 0.0F, neck, 0.0F, 0.15F, color, glow);
        drawLimb(buffer, model.rightLeg, 0.15F, hips, hipOffset, -0.6F, color, glow);
        drawLimb(buffer, model.leftLeg, -0.15F, hips, hipOffset, -0.6F, color, glow);
        drawLimb(buffer, model.rightArm, 0.37F, shoulders, 0.0F, -0.55F, color, glow);
        drawLimb(buffer, model.leftArm, -0.37F, shoulders, 0.0F, -0.55F, color, glow);
    }

    private void drawLimb(BufferBuilder buffer, ModelPart part, float x, float y, float z, float length, int color, int glow) {
        matrices.push();
        matrices.translate(x, y, z);
        if (part.roll != 0.0F) matrices.multiply(rotation.rotationZ(part.roll));
        if (part.yaw != 0.0F) matrices.multiply(rotation.rotationY(-part.yaw));
        if (part.pitch != 0.0F) matrices.multiply(rotation.rotationX(-part.pitch));
        drawSegment(buffer, 0.0F, 0.0F, 0.0F, 0.0F, length, 0.0F, color, glow);
        matrices.pop();
    }

    private void drawSegment(BufferBuilder buffer, float x1, float y1, float z1, float x2, float y2, float z2, int color, int glow) {
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        matrix.transformPosition(start.set(x1, y1, z1));
        matrix.transformPosition(end.set(x2, y2, z2));
        float dx = end.x - start.x;
        float dy = end.y - start.y;
        float dz = end.z - start.z;
        float cx = (start.x + end.x) * 0.5F;
        float cy = (start.y + end.y) * 0.5F;
        float cz = (start.z + end.z) * 0.5F;
        float nx = dy * cz - dz * cy;
        float ny = dz * cx - dx * cz;
        float nz = dx * cy - dy * cx;
        float normalLength = MathHelper.sqrt(nx * nx + ny * ny + nz * nz);
        if (normalLength < 1.0E-6F) return;
        float distance = MathHelper.sqrt(cx * cx + cy * cy + cz * cz);
        float width = Math.max(0.008F, distance * 0.0022F * MathHelper.clamp(1.35F - distance / 80.0F, 0.5F, 1.0F)) / normalLength;
        drawQuad(buffer, nx, ny, nz, width * 1.9F, glow);
        drawQuad(buffer, nx, ny, nz, width, color);
    }

    private void drawQuad(BufferBuilder buffer, float nx, float ny, float nz, float width, int color) {
        float x = nx * width;
        float y = ny * width;
        float z = nz * width;
        buffer.vertex(start.x - x, start.y - y, start.z - z).color(color);
        buffer.vertex(start.x + x, start.y + y, start.z + z).color(color);
        buffer.vertex(end.x + x, end.y + y, end.z + z).color(color);
        buffer.vertex(end.x - x, end.y - y, end.z - z).color(color);
    }
}
