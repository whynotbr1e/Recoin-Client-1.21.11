package ru.recoin.mixins;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.render.Camera;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FramePass;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.util.Handle;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.memory.ObjectAllocator;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.core.Main;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.misc.FreeCam;
import ru.recoin.implement.features.modules.render.NoRender;
import ru.recoin.implement.features.modules.render.WorldTweaks;
import ru.recoin.common.util.render.pipeline.SkyShaderPipeline;
import ru.recoin.common.util.render.pipeline.StardustSkyPipeline;
import ru.recoin.common.util.render.pipeline.NebulaSkyPipeline;
import ru.recoin.common.util.render.LegacyRenderSystem;
import com.mojang.blaze3d.systems.RenderSystem;
import ru.recoin.common.util.render.pipeline.PlayerGlassPipeline;
import ru.recoin.common.util.render.pipeline.ShaderEspGlowPipeline;
import ru.recoin.common.util.render.pipeline.ShaderEspOutlinePipeline;
import ru.recoin.implement.features.modules.render.PlayerGlass;
import ru.recoin.implement.features.modules.render.EntityESP;
import ru.recoin.implement.features.modules.render.OutlineTarget;
import ru.recoin.implement.features.modules.render.BlockOverlay;
import ru.recoin.implement.features.modules.render.ShaderESP;
import ru.recoin.implement.features.modules.render.ItemShader;
import ru.recoin.implement.features.modules.render.ScanWorld;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Shadow @Final private DefaultFramebufferSet framebufferSet;
    @Shadow private Framebuffer entityOutlineFramebuffer;
    private final ShaderEspGlowPipeline recoin$shaderEspGlow = new ShaderEspGlowPipeline();
    @Unique private boolean recoin$hasGlassModels;
    @Unique private boolean recoin$hasGlowModels;
    @Unique private boolean recoin$hasItemModels;

    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void recoin$captureWorldMatrices(ObjectAllocator allocator, RenderTickCounter tickCounter, boolean renderBlockOutline,
                                             Camera camera, Matrix4f positionMatrix, Matrix4f basicProjectionMatrix,
                                             Matrix4f projectionMatrix, GpuBufferSlice fogBuffer, Vector4f fogColor,
                                             boolean renderSky, CallbackInfo ci) {
        if (!ru.recoin.common.util.bot.BotViewRenderer.isRendering()) {
            Render3DUtil.setWorldMatrices(positionMatrix, basicProjectionMatrix);
            ScanWorld scanWorld = ScanWorld.getInstance();
            if (scanWorld != null && scanWorld.isState()) scanWorld.captureFrame(camera, positionMatrix, basicProjectionMatrix);
        }
        recoin$shaderEspGlow.beginFrame();
        recoin$hasGlassModels = false;
        recoin$hasGlowModels = false;
        recoin$hasItemModels = false;
        if (!ru.recoin.common.util.bot.BotViewRenderer.isRendering()) Render3DUtil.setWorldFrustum(null);
    }

    @Inject(method = "fillEntityRenderStates", at = @At("HEAD"))
    private void recoin$beginEntityPass(CallbackInfo ci) {
        OutlineTarget.beginPass();
        EntityESP esp = EntityESP.getInstance();
        if (esp != null) esp.beginServerTagPass();
    }

    @Inject(method = "fillEntityRenderStates", at = @At("TAIL"))
    private void recoin$collectRenderVisibility(Camera camera, Frustum frustum, RenderTickCounter tickCounter,
                                                WorldRenderState renderState, CallbackInfo ci) {
        EntityESP esp = EntityESP.getInstance();
        if (esp != null) esp.endServerTagPass();
        OutlineTarget.endPass();
        if (!ru.recoin.common.util.bot.BotViewRenderer.isRendering()) Render3DUtil.setWorldFrustum(frustum);
    }

    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "fillEntityRenderStates",
            at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"), index = 0)
    private Object recoin$noteVisibleOutline(Object value) {
        if (value instanceof net.minecraft.client.render.entity.state.EntityRenderState state) {
            int outline = state.outlineColor;
            if (ItemShader.isMarker(outline)) recoin$hasItemModels = true;
            if (outline == PlayerGlassPipeline.MARKER_COLOR) recoin$hasGlassModels = true;
            if (outline == ShaderEspOutlinePipeline.TEXTURE_MARKER || outline == ShaderEspOutlinePipeline.FRIEND_MARKER)
                recoin$hasGlowModels = true;
        }
        return value;
    }

    @Inject(method = {"reload()V", "setWorld"}, at = @At("HEAD"))
    private void recoin$syncTerrainFilters(CallbackInfo ci) {
        NoRender module = NoRender.getInstance();
        if (module != null && (Object) this == net.minecraft.client.MinecraftClient.getInstance().worldRenderer) {
            module.onTerrainReset();
        }
    }

    @Inject(method = {"reload()V", "setWorld", "close"}, at = @At("HEAD"))
    private void recoin$clearMovingBlockCache(CallbackInfo ci) {
        ru.recoin.api.mods.zakoopt.block.MovingBlockCache.clear();
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void recoin$closeShaderEspGlow(CallbackInfo ci) {
        recoin$shaderEspGlow.close();
        if (ru.recoin.common.util.bot.BotViewRenderer.isRendering()) return;
        PlayerGlassPipeline.getInstance().close();
        ru.recoin.implement.features.modules.render.Atmosphere.closeGraphics();
    }

    @Inject(
            method = "method_62214",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/command/RenderDispatcher;render()V"
            ),
            require = 0
    )
    private void recoin$capturePlayerGlassScene(CallbackInfo ci) {
        Framebuffer main = MinecraftClient.getInstance().getFramebuffer();
        ru.recoin.implement.features.modules.render.TargetESP targetEsp =
                ru.recoin.implement.features.modules.render.TargetESP.getInstance();
        if (targetEsp != null && targetEsp.isScanActive()) {
            ru.recoin.common.util.render.pipeline.TargetScanPipeline.captureTerrainDepth(main);
        }
        PlayerGlass glass = PlayerGlass.getInstance();
        if (!recoin$hasGlassModels || glass == null || !glass.isState() || entityOutlineFramebuffer == null) return;
        glass.capture(main);
    }

    @Inject(
            method = "method_62214",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/OutlineVertexConsumerProvider;draw()V",
                    shift = At.Shift.AFTER
            ),
            require = 0
    )
    private void recoin$drawPlayerGlass(CallbackInfo ci) {
        PlayerGlass glass = PlayerGlass.getInstance();
        if (entityOutlineFramebuffer == null) return;
        com.mojang.blaze3d.textures.GpuTextureView sharedMask = null;
        if (recoin$hasGlassModels && glass != null && glass.isState()) {
            Framebuffer target = MinecraftClient.getInstance().getFramebuffer();
            Framebuffer outline = entityOutlineFramebuffer;
            Main main = Main.getInstance();
            PlayerGlassPipeline pipeline = PlayerGlassPipeline.getInstance();
            long previousMask = pipeline.maskVersion();
            if (main == null) glass.draw(target, outline);
            else main.renderWorldOverlay(() -> glass.draw(target, outline));
            sharedMask = pipeline.maskSince(previousMask);
        }
        ShaderESP shader = ShaderESP.getInstance();
        boolean models = recoin$hasGlowModels && shader != null && shader.isState();
        if (models || recoin$hasItemModels) {
            recoin$shaderEspGlow.captureModels(entityOutlineFramebuffer, sharedMask, models ? shader.getGlowDivisor() : 2);
        }
    }

    @Inject(method = "drawBlockOutline", at = @At("HEAD"), cancellable = true, require = 0)
    private void recoin$cancelVanillaBlockOutline(CallbackInfo ci) {
        BlockOverlay overlay = BlockOverlay.getInstance();
        if (overlay != null && overlay.isState()) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "drawBlockOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private int recoin$blockOverlayColor(int original) {
        BlockOverlay overlay = BlockOverlay.getInstance();
        return overlay != null && overlay.isState() ? overlay.vanillaOutlineColor() : original;
    }

    @ModifyVariable(method = "drawBlockOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private float recoin$blockOverlayWidth(float original) {
        BlockOverlay overlay = BlockOverlay.getInstance();
        return overlay != null && overlay.isState() ? overlay.vanillaLineWidth() : original;
    }

    @ModifyArg(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/WorldRenderer;updateCamera(Lnet/minecraft/client/render/Camera;Lnet/minecraft/client/render/Frustum;Z)V"
            ),
            index = 2,
            require = 0
    )
    private boolean recoin$forceSpectatorChunkRendering(boolean spectator) {
        return spectator || FreeCam.getInstance().isState();
    }

    @Redirect(
            method = "fillEntityRenderStates",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/LivingEntity;isSleeping()Z"
            ),
            require = 0
    )
    private boolean recoin$renderRealPlayerInFreeCam(LivingEntity entity) {
        FreeCam freeCam = FreeCam.getInstance();
        if (freeCam != null
                && freeCam.isState()
                && entity == MinecraftClient.getInstance().player) {
            return true;
        }
        return entity.isSleeping();
    }

    @Inject(method = "renderWeather", at = @At("HEAD"), cancellable = true, require = 0)
    private void recoin$cancelWeather(FrameGraphBuilder frameGraphBuilder, GpuBufferSlice gpuBufferSlice, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if ((noRender != null && noRender.isState() && noRender.modeSetting.isSelected("Weather"))
                || ru.recoin.implement.features.modules.misc.FPSBooster.skipsWeather()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderSky", at = @At("HEAD"), cancellable = true, require = 0)
    private void recoin$renderCustomSky(FrameGraphBuilder graph, Camera camera, GpuBufferSlice transforms, CallbackInfo ci) {
        WorldTweaks tweaks = WorldTweaks.getInstance();
        if (tweaks != null && tweaks.usesStardustSky()) {
            FramePass pass = graph.createPass("recoin_stardust_sky");
            framebufferSet.mainFramebuffer = pass.transfer(framebufferSet.mainFramebuffer);
            pass.setRenderer(() -> {
                RenderSystem.setShaderFog(transforms);
                float tickDelta = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);
                StardustSkyPipeline.getInstance().draw(camera, tickDelta,
                        tweaks.stardustPrimaryColor(), tweaks.stardustSecondaryColor(), tweaks.stardustIntensity(),
                        tweaks.starDensity.getValue() / 3600.0F, tweaks.stardustTime(), tweaks.stardustPreset());
            });
            recoin$addLightningPass(graph, camera);
            ci.cancel();
            return;
        }
        if (tweaks == null || !tweaks.customSkyEnabled() || tweaks.usesNebulaSky()) return;

        FramePass pass = graph.createPass("recoin_custom_sky");
        framebufferSet.mainFramebuffer = pass.transfer(framebufferSet.mainFramebuffer);
        Handle<Framebuffer> target = framebufferSet.mainFramebuffer;
        int mode = tweaks.skyShaderMode();
        float yaw = camera.getYaw();
        float pitch = camera.getPitch();
        float fov = tweaks.skyProjectionFov();
        int fogColor = tweaks.fogColor();
        int shaderColor = tweaks.shaderColor();
        boolean fogEnabled = tweaks.customFogEnabled();
        pass.setRenderer(() -> SkyShaderPipeline.getInstance().draw(target.get(), mode, yaw, pitch, fov,
                fogColor, fogEnabled, shaderColor));
        recoin$addLightningPass(graph, camera);
        ci.cancel();
    }

    @Inject(method = "renderSky", at = @At("RETURN"))
    private void recoin$renderNebulaSky(FrameGraphBuilder graph, Camera camera, GpuBufferSlice transforms, CallbackInfo ci) {
        WorldTweaks tweaks = WorldTweaks.getInstance();
        if (tweaks == null || !tweaks.usesNebulaSky()) return;
        FramePass pass = graph.createPass("recoin_nebula_sky");
        framebufferSet.mainFramebuffer = pass.transfer(framebufferSet.mainFramebuffer);
        Handle<Framebuffer> target = framebufferSet.mainFramebuffer;
        float fov = LegacyRenderSystem.getLastFov();
        float skyFov = fov > 0.0F ? fov : tweaks.skyProjectionFov();
        pass.setRenderer(() -> NebulaSkyPipeline.getInstance().draw(target.get(), camera, skyFov,
                tweaks.shaderColor(), tweaks.stardustSecondaryColor()));
    }

    @Inject(method = "renderSky", at = @At("RETURN"))
    private void recoin$renderSkyLightning(FrameGraphBuilder graph, Camera camera, GpuBufferSlice transforms, CallbackInfo ci) {
        recoin$addLightningPass(graph, camera);
    }

    @Unique
    private void recoin$addLightningPass(FrameGraphBuilder graph, Camera camera) {
        WorldTweaks aurora = WorldTweaks.getInstance();
        if (aurora != null && aurora.auroraEnabled()) {
            FramePass auroraPass = graph.createPass("recoin_aurora_sky");
            framebufferSet.mainFramebuffer = auroraPass.transfer(framebufferSet.mainFramebuffer);
            Handle<Framebuffer> auroraTarget = framebufferSet.mainFramebuffer;
            auroraPass.setRenderer(() -> aurora.renderAurora(auroraTarget.get(), camera));
        }
    }

    @Inject(method = "renderLateDebug", at = @At("HEAD"))
    private void recoin$addWorldFeaturesPass(FrameGraphBuilder graph, CameraRenderState cameraRenderState,
                                             GpuBufferSlice fogBuffer, Matrix4f matrix, CallbackInfo ci) {
        FramePass pass = graph.createPass("recoin_world_features");
        framebufferSet.mainFramebuffer = pass.transfer(framebufferSet.mainFramebuffer);
        pass.setRenderer(() -> {
            Main main = Main.getInstance();
            if (main == null) return;
            main.renderWorldFeaturesInGraph(fogBuffer);
        });
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void recoin$drawShaderEspGlow(CallbackInfo ci) {
        if (!recoin$hasGlowModels && !recoin$hasItemModels) return;
        ShaderESP shader = recoin$hasGlowModels ? ShaderESP.getInstance() : null;
        ItemShader items = recoin$hasItemModels ? ItemShader.getInstance() : null;
        Framebuffer main = MinecraftClient.getInstance().getFramebuffer();
        if (main == null || entityOutlineFramebuffer == null) return;
        Main instance = Main.getInstance();
        if (instance == null) {
            recoin$shaderEspGlow.drawModels(main, shader, items);
        } else {
            instance.renderWorldOverlay(() -> recoin$shaderEspGlow.drawModels(main, shader, items));
        }
    }
}
