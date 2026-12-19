package ru.recoin.implement.features.modules.render;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector4i;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class TotemEffect extends Module {
    private static final Identifier GLOW = Identifier.of("recoin", "textures/neon_glow.png");
    private static final int MAX_GHOSTS = 8;

    private final ValueSetting duration = new ValueSetting("Длительность", "Сколько секунд летит призрак")
            .setValue(1.6F).range(0.6F, 4.0F).step(0.1F);
    private final ValueSetting height = new ValueSetting("Высота", "На сколько блоков поднимается призрак")
            .setValue(3.0F).range(1.0F, 8.0F).step(0.1F);
    private final BooleanSetting ownTotem = new BooleanSetting("Свой тотем", "Призрак вылетает и из тебя").setValue(false);

    private final Queue<EntityStatusS2CPacket> pendingTotems = new ConcurrentLinkedQueue<>();
    private final List<Ghost> ghosts = new ArrayList<>();
    private ClientWorld effectWorld;

    public TotemEffect() {
        super("TotemEffect", "Totem Effect", ModuleCategory.RENDER);
        setup(duration, height, ownTotem);
    }

    @Override
    public void clearWorldState() {
        effectWorld = null;
        ghosts.clear();
        pendingTotems.clear();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isReceive() && event.getPacket() instanceof EntityStatusS2CPacket status && status.getStatus() == 35) {
            pendingTotems.offer(status);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (effectWorld != mc.world) {
            clearWorldState();
            effectWorld = mc.world;
        }
        if (mc.world == null) return;
        EntityStatusS2CPacket status;
        while ((status = pendingTotems.poll()) != null) {
            Entity entity = status.getEntity(mc.world);
            if (!(entity instanceof PlayerEntity player) || player == mc.player && !ownTotem.isValue()) continue;
            Ghost ghost = capture(player);
            if (ghost == null) continue;
            if (ghosts.size() >= MAX_GHOSTS) ghosts.removeFirst();
            ghosts.add(ghost);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Ghost capture(PlayerEntity player) {
        EntityRenderer<?, ?> base = mc.getEntityRenderDispatcher().getRenderer(player);
        if (!(base instanceof LivingEntityRenderer renderer)) return null;
        float partial = mc.getRenderTickCounter().getTickProgress(false);
        LivingEntityRenderState state = (LivingEntityRenderState) renderer.createRenderState();
        renderer.updateRenderState(player, state, partial);
        return new Ghost((EntityModel<LivingEntityRenderState>) renderer.getModel(), state, renderer.getTexture(state),
                player.getLerpedPos(partial), MathHelper.lerpAngleDegrees(partial, player.lastBodyYaw, player.bodyYaw),
                System.nanoTime(), ColorUtil.getClientColor());
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (ghosts.isEmpty() || mc.gameRenderer == null) return;
        long now = System.nanoTime();
        long lifetime = (long) (duration.getValue() * 1.0E9);
        ghosts.removeIf(ghost -> now - ghost.started >= lifetime);
        Camera camera = mc.gameRenderer.getCamera();
        MatrixStack matrices = event.getStack();
        VertexConsumerProvider.Immediate buffers = mc.getBufferBuilders().getEntityVertexConsumers();
        float riseHeight = height.getValue();
        for (Ghost ghost : ghosts) {
            float t = MathHelper.clamp((now - ghost.started) / (float) lifetime, 0.0F, 1.0F);
            float rise = t * t * riseHeight + t * 0.35F;
            float fade = MathHelper.clamp(t / 0.08F, 0.0F, 1.0F) * (1.0F - t) * (1.0F - t);
            if (fade <= 0.01F) continue;
            Vec3d eye = camera.getCameraPos();
            double x = ghost.position.x - eye.x, y = ghost.position.y + rise - eye.y, z = ghost.position.z - eye.z;
            int tint = ColorUtil.overCol(0xFFFFFFFF, ghost.color, 0.55F);

            matrices.push();
            matrices.translate(x, y, z);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - ghost.bodyYaw + t * 40.0F));
            float scale = 0.9375F * (1.0F + t * 0.15F);
            matrices.scale(-scale, -scale, scale);
            matrices.translate(0.0F, -1.501F, 0.0F);
            ghost.model.setAngles(ghost.state);
            ghost.model.render(matrices, buffers.getBuffer(RenderLayers.entityTranslucent(ghost.texture)),
                    LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV,
                    ColorUtil.replAlpha(tint, 0.55F * fade));
            matrices.pop();
            buffers.draw();

            matrices.push();
            matrices.translate(x, y + 1.0D, z);
            matrices.multiply(camera.getRotation());
            Render3DUtil.drawTextureAdditive(matrices.peek().copy(), GLOW, -1.1F, -1.4F, 2.2F, 2.8F,
                    new Vector4i(ColorUtil.multAlpha(ghost.color, 0.45F * fade)), false);
            matrices.pop();
        }
    }

    private record Ghost(EntityModel<LivingEntityRenderState> model, LivingEntityRenderState state, Identifier texture,
                         Vec3d position, float bodyYaw, long started, int color) {}
}
