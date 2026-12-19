package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilderStorage;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.profiler.Profilers;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.common.recording.GameRecording;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.implement.events.render.AspectRatioEvent;
import ru.recoin.implement.events.render.FovEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RaytracingUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.misc.FreeCam;
import ru.recoin.implement.features.modules.player.KTLeave;
import ru.recoin.implement.features.modules.render.AspectRatio;
import ru.recoin.implement.features.modules.render.HandsShader;
import ru.recoin.implement.features.modules.render.MotionBlur;
import ru.recoin.implement.features.modules.render.JumpCircle;
import ru.recoin.implement.features.modules.render.TargetESP;
import ru.recoin.implement.features.modules.render.Saturation;
import ru.recoin.implement.features.modules.render.WetWorld;
import ru.recoin.common.util.render.pipeline.ScreenPassPair;
import ru.recoin.implement.features.modules.render.ScanWorld;
import ru.recoin.implement.features.modules.render.WorldTweaks;
import ru.recoin.implement.features.modules.render.Winter;
import ru.recoin.implement.features.modules.render.Atmosphere;
import ru.recoin.common.util.render.HudFinalPass;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.screens.menu.MenuScreen;
import ru.recoin.implement.screens.autobuy.AutoBuyScreen;
import ru.recoin.implement.screens.mainmenu.RecoinPostGuiScreen;
import ru.recoin.core.Main;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void recoin$ktLeaveSuppressHurtTilt(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
        if (KTLeave.isActive()) ci.cancel();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void recoin$captureRecordingFrame(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        GameRecording.INSTANCE.capture(MinecraftClient.getInstance());
    }

    @Unique
    private final Matrix4f recoin$effectViewMatrix = new Matrix4f();
    @Unique
    private final org.joml.Quaternionf recoin$effectRotation = new org.joml.Quaternionf();

    @Inject(method = "render", at = @At("HEAD"))
    private void recoin$beginEffectUniforms(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        ru.recoin.common.util.render.ChinaHatFeatureRenderer.clearPending();
        ru.recoin.common.util.render.GuiTextureCache.beginFrame();
        ru.recoin.api.system.shape.implement.Rectangle.beginFrame();
        ru.recoin.common.util.render.pipeline.EffectUniforms.beginFrame();
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void recoin$closeEffectUniforms(CallbackInfo ci) {
        if (!GuiRenderFlusher.unbind(this.guiRenderer)) return;
        ru.recoin.common.util.render.GuiTextureCache.beginFrame();
        ru.recoin.api.system.shape.implement.Rectangle.closePipeline();
        ru.recoin.api.system.font.FontRenderer.closePipeline();
        ru.recoin.common.util.render.pipeline.EffectUniforms.close();
        ru.recoin.common.util.render.pipeline.SaturationPipeline.close();
        ru.recoin.api.system.shape.implement.Blur.closePipelines();
        ru.recoin.implement.screens.wheel.WheelKit.closePipeline();
        ru.recoin.common.util.render.pipeline.DropShadowPipeline.INSTANCE.close();
    }

    @Final
    @Shadow
    private MinecraftClient client;

    @Shadow
    public abstract float getFarPlaneDistance();

    @Shadow
    public abstract Matrix4f getBasicProjectionMatrix(float fov);

    @com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getFov", at = @At("RETURN"), require = 0)
    private float recoin$musicPulseFov(float original, Camera camera, float tickProgress, boolean changingFov) {
        return changingFov ? original + ru.recoin.implement.features.modules.render.MusicPulse.fovOffset() : original;
    }

    @org.spongepowered.asm.mixin.gen.Invoker("getFov")
    protected abstract float recoin$getHandFov(Camera camera, float tickProgress, boolean changingFov);

    @Inject(method = "renderHand(FZLorg/joml/Matrix4f;)V", at = @At("HEAD"))
    private void recoin$beginHandDragFrame(float tickProgress, boolean sleeping, Matrix4f view, CallbackInfo ci) {
        ru.recoin.implement.features.modules.render.ViewModel viewModel = ru.recoin.implement.features.modules.render.ViewModel.getInstance();
        if (viewModel != null && viewModel.isState()) {
            float fov = recoin$getHandFov(client.gameRenderer.getCamera(), tickProgress, false);
            float aspect = (float) client.getWindow().getFramebufferWidth() / client.getWindow().getFramebufferHeight();
            viewModel.getHandGeometry().beginFrame(new Matrix4f().perspective((float) Math.toRadians(fov), aspect, 0.05F, getFarPlaneDistance()));
        }
    }

    @Final
    @Shadow
    private GuiRenderState guiState;

    @Final
    @Shadow
    private GuiRenderer guiRenderer;

    @Final
    @Shadow
    private FogRenderer fogRenderer;

    @Final
    @Shadow
    private RenderDispatcher entityRenderDispatcher;

    @Final
    @Shadow
    private BufferBuilderStorage buffers;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void recoin$init(CallbackInfo ci) {
        GuiRenderFlusher.bind(this.guiRenderer, this.guiState, this.fogRenderer);
    }

    @Inject(
            method = "renderWorld",
            at = @At("TAIL")
    )
    private void recoin$renderShaderCompatibleWorldFeatures(RenderTickCounter tickCounter, CallbackInfo ci) {
        if (ru.recoin.common.util.bot.BotViewRenderer.isRendering()) return;
        Main main = Main.getInstance();
        if (main != null) main.renderWorldFeaturesAfterShaderPack();
        JumpCircle.renderAfterWorldEffects();
        TargetESP.renderAfterWorldEffects();
    }

    @Inject(
            method = "updateCrosshairTarget",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;getCrosshairTarget(FLnet/minecraft/entity/Entity;)Lnet/minecraft/util/hit/HitResult;"
            ),
            cancellable = true,
            require = 0
    )
    private void onUpdateTargetedEntity(float tickDelta, CallbackInfo ci) {
        if (PlayerIntersectionUtil.nullCheck()) {
            return;
        }

        FreeCam freeCam = FreeCam.getInstance();

        if (freeCam.targetsFromCamera()) {
            Profilers.get().pop();
            client.crosshairTarget = RaytracingUtil.raycast(
                    freeCam.pos,
                    4.5,
                    AngleUtil.cameraAngle(),
                    false
            );
            ci.cancel();
            return;
        }

        RotationController rotations = RotationController.INSTANCE;
        if (rotations.hasActiveRotation()) {
            HitResult hit = RaytracingUtil.raycastCrosshair(
                    client.player,
                    client.player.getBlockInteractionRange(),
                    client.player.getEntityInteractionRange(),
                    tickDelta,
                    rotations.getServerAngle()
            );
            if (hit != null) {
                Profilers.get().pop();
                client.crosshairTarget = hit;
                client.targetedEntity = hit instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
                ci.cancel();
            }
        }
    }

    @ModifyArgs(
            method = "renderWorld",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/ProjectionMatrix3;set(IIF)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"),
            require = 0
    )
    private void recoin$stretchHands(Args args) {
        if (!EventManager.hasSubscribers(AspectRatioEvent.class)) return;
        AspectRatioEvent event = new AspectRatioEvent();
        EventManager.callEvent(event);
        if (!event.isCancelled()) return;
        int height = args.get(1);
        args.set(0, Math.max(1, Math.round(height * event.getRatio())));
    }

    @Inject(
            method = "getBasicProjectionMatrix",
            at = @At("TAIL"),
            cancellable = true,
            require = 0
    )
    public void getBasicProjectionMatrixHook(float fovDegrees, CallbackInfoReturnable<Matrix4f> cir) {
        if (!EventManager.hasSubscribers(AspectRatioEvent.class)) return;
        AspectRatioEvent aspectRatioEvent = new AspectRatioEvent();
        EventManager.callEvent(aspectRatioEvent);

        if (aspectRatioEvent.isCancelled()) {
            Matrix4f matrix4f = new Matrix4f();

            matrix4f.perspective(
                    fovDegrees * 0.01745329238474369F,
                    aspectRatioEvent.getRatio(),
                    0.05F,
                    getFarPlaneDistance()
            );

            cir.setReturnValue(matrix4f);
        }
    }

    @Inject(
            method = "renderWorld",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V"
            ),
            require = 0
    )
    private void recoin$renderWetWorldBeforeDepthClear(RenderTickCounter tickCounter, CallbackInfo ci) {
        Camera camera = client.gameRenderer.getCamera();
        if (camera != null) {
            WetWorld wetWorld = WetWorld.getInstance();
            Atmosphere atmosphere = Atmosphere.getInstance();
            Winter winter = Winter.getInstance();
            MotionBlur motionBlur = MotionBlur.getInstance();
            WorldTweaks worldTweaks = WorldTweaks.getInstance();
            boolean needsMatrices = wetWorld != null && wetWorld.isState()
                    || worldTweaks != null && worldTweaks.customFogEnabled()
                    || atmosphere != null && atmosphere.isState()
                    || winter != null && winter.isState()
                    || motionBlur != null && motionBlur.isState()
                    || ru.recoin.implement.features.modules.render.Ambience.getInstance() != null
                    && ru.recoin.implement.features.modules.render.Ambience.getInstance().isState();
            float fov = LegacyRenderSystem.getLastFov();
            if (fov <= 0.0F && client.options != null) {
                fov = client.options.getFov().getValue().floatValue();
            }
            Matrix4f proj = needsMatrices ? getBasicProjectionMatrix(fov) : null;
            Matrix4f viewMatrix = needsMatrices
                    ? recoin$effectViewMatrix.rotation(camera.getRotation().conjugate(recoin$effectRotation)) : null;
            WetWorld.updateMatrices(viewMatrix, proj, camera, fov);
            boolean showWinter = atmosphere == null || !atmosphere.isState();
            ScreenPassPair.begin(showWinter && winter != null && winter.isState() && wetWorld != null && wetWorld.isState());
            try {
                WetWorld.render();
                Winter.updateMatrices(viewMatrix, proj, camera, fov);
                if (showWinter) Winter.render();
            } finally {
                ScreenPassPair.end();
            }
            WorldTweaks.renderFog(proj);
            Atmosphere.render(proj);
            ScreenPassPair.begin(motionBlur != null && motionBlur.isState());
            try {
                ru.recoin.implement.features.modules.render.Ambience.renderPost(proj);
                MotionBlur.updateMatrices(viewMatrix, proj, camera);
                MotionBlur.render();
            } finally {
                ScreenPassPair.end();
            }
            ScanWorld scanWorld = ScanWorld.getInstance();
            if (scanWorld != null && scanWorld.isState() && !ru.recoin.common.util.bot.BotViewRenderer.isRendering()) {
                scanWorld.render();
            }
            Main main = Main.getInstance();
            if (main != null && !ru.recoin.common.util.bot.BotViewRenderer.isRendering()) {
                main.renderWorldOverlaysAfterWetWorld();
                main.renderDeferredWorldFeatures();
            }
            JumpCircle.renderAfterWorldEffects();
            TargetESP.renderAfterWorldEffects();
            ru.recoin.implement.screens.menu.MenuWorldPanel.renderAfterWorldEffects();
        }
    }

    @Inject(
            method = "renderHand",
            at = @At("TAIL"),
            require = 0
    )
    private void recoin$renderGlassHandsBeforeScreenOverlays(float tickProgress, boolean sleeping,
                                                             Matrix4f positionMatrix, CallbackInfo ci) {
        HandsShader handsShader = HandsShader.getInstance();
        if (handsShader != null && handsShader.isState()) {
            entityRenderDispatcher.render();
            buffers.getEntityVertexConsumers().draw();
            handsShader.renderGlassHandsPost();
        }
    }

    @ModifyExpressionValue(
            method = "getFov",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/lang/Integer;intValue()I",
                    remap = false
            ),
            require = 0
    )
    private int hookGetFov(int original) {
        if (!EventManager.hasSubscribers(FovEvent.class)) {
            ru.recoin.common.util.render.LegacyRenderSystem.setLastFov(original);
            return original;
        }
        FovEvent event = new FovEvent();
        event.setFov(original);
        EventManager.callEvent(event);

        if (event.isCancelled()) {
            ru.recoin.common.util.render.LegacyRenderSystem.setLastFov(event.getFov());
            return event.getFov();
        }

        ru.recoin.common.util.render.LegacyRenderSystem.setLastFov(original);
        return original;
    }

    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V",
                    shift = At.Shift.AFTER
            ),
            require = 0
    )
    private void recoin$renderHudAfterGui(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        if (client.getOverlay() == null && client.currentScreen instanceof RecoinPostGuiScreen overlay) {
            guiState.clear();
            int mouseX = (int) client.mouse.getScaledX(client.getWindow());
            int mouseY = (int) client.mouse.getScaledY(client.getWindow());
            DrawContext context = new DrawContext(client, guiState, mouseX, mouseY);
            Render2DUtil.setActiveContext(context);
            try {
                overlay.renderRecoinOverlay(context, mouseX, mouseY,
                        tickCounter.getTickProgress(false));
                Render2DUtil.onRender(context);
                context.drawDeferredElements();
            } finally {
                Render2DUtil.setActiveContext(null);
            }
            guiRenderer.render(fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
            return;
        }
        if (client.currentScreen instanceof MenuScreen) {
            return;
        }
        if (client.currentScreen instanceof AutoBuyScreen autoBuyScreen) {
            guiState.clear();
            int mouseX = (int) client.mouse.getScaledX(client.getWindow());
            int mouseY = (int) client.mouse.getScaledY(client.getWindow());
            DrawContext context = new DrawContext(client, guiState, mouseX, mouseY);
            Render2DUtil.setActiveContext(context);
            try {
                autoBuyScreen.renderOverlay(context, mouseX, mouseY,
                        tickCounter.getTickProgress(false));
                Render2DUtil.onRender(context);
                context.drawDeferredElements();
            } finally {
                Render2DUtil.setActiveContext(null);
            }
            guiRenderer.render(fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
            return;
        }
        if (client.world == null || client.player == null || client.getOverlay() != null
                || client.currentScreen != null) {
            return;
        }

        ru.recoin.common.util.render.HudLayer.Mode layerMode = ru.recoin.common.util.render.HudLayer.beginFrame(client);
        if (layerMode == ru.recoin.common.util.render.HudLayer.Mode.REUSE) {
            ru.recoin.common.util.render.HudLayer.composite(client);
            return;
        }
        boolean layered = layerMode == ru.recoin.common.util.render.HudLayer.Mode.REFRESH;
        if (!layered) {
            var hud = ru.recoin.implement.features.modules.render.Hud.getInstance();
            if (hud == null || !hud.isState()) return;
        }
        guiState.clear();
        int mouseX = (int) client.mouse.getScaledX(client.getWindow());
        int mouseY = (int) client.mouse.getScaledY(client.getWindow());
        DrawContext context = new DrawContext(client, guiState, mouseX, mouseY);
        if (layered) {
            ru.recoin.common.util.render.HudLayer.beginDraw(client);
        }
        try {
            HudFinalPass.render(context);
            ru.recoin.common.util.render.GuiRenderFlusher.flush();
        } finally {
            if (layered) {
                ru.recoin.common.util.render.HudLayer.endDraw();
            }
        }
        if (layered) {
            ru.recoin.common.util.render.HudLayer.composite(client);
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void recoin$renderSaturation(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        if (ru.recoin.implement.screens.wheel.WheelKit.hasOverlay()) {
            guiState.clear();
            int mouseX = (int) client.mouse.getScaledX(client.getWindow());
            int mouseY = (int) client.mouse.getScaledY(client.getWindow());
            DrawContext context = new DrawContext(client, guiState, mouseX, mouseY);
            ru.recoin.implement.screens.wheel.WheelKit.renderOverlay(context);
            guiRenderer.render(fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
        }
        Saturation.render();
    }

}
