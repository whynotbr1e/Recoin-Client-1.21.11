package ru.recoin.implement.screens.menu;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4d;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.features.modules.render.ChinaHat;
import ru.recoin.implement.features.modules.render.EntityESP;
import ru.recoin.implement.features.modules.render.HitColor;
import ru.recoin.implement.features.modules.render.PenisESP;
import ru.recoin.implement.features.modules.render.PlayerGlass;
import ru.recoin.implement.features.modules.render.ShaderESP;
import ru.recoin.implement.features.modules.render.SkeletonESP;
import ru.recoin.implement.features.modules.render.TargetESP;

public final class MenuPlayerPreview implements QuickImports {
    public static final RenderStateDataKey<Avatar> AVATAR = RenderStateDataKey.create(() -> "recoin:menu_avatar");
    private static final float WIDTH = 246.0F;
    private static final float HEIGHT = 402.0F;
    private static final float GAP = 22.0F;
    private static final float MODEL_HEIGHT = 225.0F;
    private Module shownModule;
    private TargetESP.Preview targetPreview;
    private float progress;
    private float yaw;
    private float pitch;
    private long previousFrame;
    private long openedAt;

    public static boolean supports(Module module) {
        return module instanceof EntityESP || module instanceof PlayerGlass || module instanceof ShaderESP
                || module instanceof SkeletonESP || module instanceof HitColor || module instanceof ChinaHat
                || module instanceof PenisESP || module instanceof TargetESP;
    }

    float update(Module module) {
        long now = System.nanoTime();
        if (mc.player == null) {
            reset();
            return 0.0F;
        }
        float delta = previousFrame == 0L ? 0.0F : Math.min(0.05F, (now - previousFrame) / 1.0e9F);
        previousFrame = now;
        if (module != null && shownModule != module) {
            closeTargetPreview();
            shownModule = module;
            if (module instanceof TargetESP) targetPreview = new TargetESP.Preview();
            openedAt = now;
        }
        progress = Math.clamp(progress + (module == null ? -delta : delta) / 0.28F, 0.0F, 1.0F);
        if (module == null && progress == 0.0F) {
            closeTargetPreview();
            shownModule = null;
        }
        return (WIDTH + GAP) * 0.5F * visibleProgress();
    }

    void reset() {
        closeTargetPreview();
        progress = 0.0F;
        yaw = 0.0F;
        pitch = 0.0F;
        previousFrame = 0L;
        shownModule = null;
    }

    private void closeTargetPreview() {
        if (targetPreview != null) {
            targetPreview.close();
            targetPreview = null;
        }
    }

    private float visibleProgress() {
        return progress * progress * (3.0F - 2.0F * progress);
    }

    void render(DrawContext context, float menuRight, float menuCenterY, float scale, float menuAlpha,
                int mouseX, int mouseY) {
        ClientPlayerEntity player = mc.player;
        float transition = visibleProgress();
        float alpha = transition * menuAlpha;
        if (player == null || shownModule == null || alpha < 0.01F || scale <= 0.0F) return;
        if (!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerEntityRenderer<?> playerRenderer)) return;

        float left = menuRight + (GAP + 23.0F * (1.0F - transition)) * scale;
        float top = menuCenterY - HEIGHT * scale * 0.5F;
        float centerX = left + WIDTH * scale * 0.5F;
        float feetY = top + 320.0F * scale;
        float modelScale = MODEL_HEIGHT * scale / 1.8F;
        float time = (System.nanoTime() - openedAt) / 1.0e9F;
        float mouseYaw = Math.clamp((centerX - mouseX) / (WIDTH * scale), -0.65F, 0.65F);
        float mousePitch = Math.clamp((top + 175.0F * scale - mouseY) / (HEIGHT * scale), -0.45F, 0.45F);
        yaw = MathHelper.lerp(0.18F, yaw, 11.0F * MathHelper.sin(time * 1.05F) + 22.0F * mouseYaw);
        pitch = MathHelper.lerp(0.18F, pitch, -14.0F * mousePitch);

        float previousAlpha = Render2DUtil.getRenderAlpha();
        float previousOffset = Render2DUtil.getTextYOffset();
        Render2DUtil.setRenderAlpha(alpha);
        Render2DUtil.setTextYOffset(0.0F);
        try {
            drawStage(context, left, top, scale);
            PlayerEntityRenderState state = poseAvatar(playerRenderer, player, time, alpha);
            int leftEdge = (int) Math.floor(left + 9.0F * scale);
            int rightEdge = leftEdge + Math.max(2, Math.round((WIDTH - 18.0F) * scale));
            int topEdge = (int) Math.floor(top + 48.0F * scale);
            int bottomEdge = topEdge + Math.max(2, Math.round((HEIGHT - 80.0F) * scale));
            float translation = (feetY - (topEdge + bottomEdge) * 0.5F) / modelScale;
            context.createNewRootLayer();
            context.addEntity(state, modelScale, new Vector3f(0, translation, 0),
                    new Quaternionf().rotateZ(MathHelper.PI), new Quaternionf(),
                    leftEdge, topEdge, rightEdge, bottomEdge);
            flush(context);

            context.createNewRootLayer();
            context.enableScissor((int) left, (int) (top + 41 * scale),
                    (int) (left + WIDTH * scale), (int) (top + HEIGHT * scale));
            try {
                if (shownModule instanceof EntityESP esp) {
                    esp.drawPlayerPreview(context, player, new Vector4d(centerX - 44.0F * scale,
                            feetY - MODEL_HEIGHT * scale, centerX + 44.0F * scale, feetY + 2.0F * scale),
                            13.0F * scale);
                } else if (shownModule instanceof SkeletonESP skeleton) {
                    skeleton.drawPlayerPreview(context, playerRenderer.getModel(), state, centerX, feetY, modelScale);
                }
                flush(context);
            } finally {
                context.disableScissor();
            }
        } finally {
            Render2DUtil.setRenderAlpha(previousAlpha);
            Render2DUtil.setTextYOffset(previousOffset);
        }
    }

    @SuppressWarnings("unchecked")
    private PlayerEntityRenderState poseAvatar(PlayerEntityRenderer<?> renderer, ClientPlayerEntity player,
                                              float time, float alpha) {
        PlayerEntityRenderState state = renderer.createRenderState();
        ((PlayerEntityRenderer<ClientPlayerEntity>) renderer).updateRenderState(player, state, 1.0F);
        state.light = LightmapTextureManager.MAX_LIGHT_COORDINATE;
        state.outlineColor = 0;
        state.displayName = null;
        state.nameLabelPos = null;
        state.shadowPieces.clear();
        state.pose = EntityPose.STANDING;
        state.isInSneakingPose = false;
        state.isSwimming = false;
        state.isGliding = false;
        state.glidingTicks = 0.0F;
        state.hasVehicle = false;
        state.leaningPitch = 0.0F;
        state.invisible = false;
        state.invisibleToPlayer = false;
        state.onFire = false;
        state.spectator = false;
        state.hurt = false;
        state.deathTime = 0.0F;
        state.flipUpsideDown = false;
        state.baseScale = 1.0F;
        state.bodyYaw = 180.0F + yaw;
        state.relativeHeadYaw = yaw * 0.34F;
        state.pitch = pitch;
        state.age = time * 20.0F;
        state.limbSwingAnimationProgress = time * 5.2F;
        state.limbSwingAmplitude = 0.32F;
        state.handSwingProgress = 0.0F;
        float hitPulse = shownModule instanceof HitColor ? Math.max(0.0F, 1.0F - time % 2.0F * 4.0F) : 0.0F;
        int hitColor = shownModule instanceof HitColor hit ? hit.getColorValue() : 0;
        state.setData(AVATAR, new Avatar(shownModule, alpha, hitPulse, hitColor, targetPreview));
        return state;
    }

    private void drawStage(DrawContext context, float left, float top, float scale) {
        context.createNewRootLayer();
        int accent = MenuStyle.accent();
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(left, top);
            matrices.scale(scale, scale);
            var matrix = MatrixStackCompat.from(matrices);
            blur.renderBackdrop(ShapeProperties.create(matrix, 0.0F, 0.0F, WIDTH, HEIGHT)
                    .round(MenuStyle.FRAME_RADIUS).color(MenuStyle.frameTint()).build(), MenuStyle.FRAME_BLUR_SIGMA);
            MenuKit.leftCentered(matrix, MenuStyle.medium(13.0F), shownModule.getVisibleName(),
                    16.0F, 24.0F, MenuStyle.TEXT);
            MenuStyle.fill(matrix, 16.0F, 40.0F, WIDTH - 32.0F, 1.0F, 0.0F, 0x26FFFFFF);
            if (shownModule instanceof PlayerGlass) {
                for (int grid = 0; grid < 7; grid++) {
                    MenuStyle.fill(matrix, 29.0F, 75.0F + grid * 36.0F, WIDTH - 58.0F, 0.75F, 0.0F, 0x20FFFFFF);
                    MenuStyle.fill(matrix, 33.0F + grid * 30.0F, 75.0F, 0.75F, 216.0F, 0.0F, 0x20FFFFFF);
                }
            }
        } finally {
            matrices.popMatrix();
        }
        flush(context);
    }

    private static void flush(DrawContext context) {
        Render2DUtil.onRender(context);
        context.drawDeferredElements();
        FontRenderer.flushQueuedText(context);
        GuiRenderFlusher.flush();
    }

    public record Avatar(Module module, float alpha, float hitPulse, int hitColor, TargetESP.Preview targetPreview) {
        public Module effect() {
            return module instanceof PlayerGlass || module instanceof ShaderESP ? module : null;
        }
    }
}
