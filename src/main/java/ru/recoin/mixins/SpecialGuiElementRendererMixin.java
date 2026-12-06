package ru.recoin.mixins;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.TexturedQuadGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.render.pipeline.MenuAvatarPipeline;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.implement.features.modules.render.PlayerGlass;
import ru.recoin.implement.features.modules.render.ShaderESP;
import ru.recoin.implement.features.modules.render.TargetESP;
import ru.recoin.implement.screens.menu.MenuPlayerPreview;

@Mixin(SpecialGuiElementRenderer.class)
public abstract class SpecialGuiElementRendererMixin {
    @Shadow private GpuTextureView textureView;
    @Unique private MenuAvatarPipeline recoin$avatarPipeline;

    @Inject(method = "render(Lnet/minecraft/client/gui/render/state/special/SpecialGuiElementRenderState;Lnet/minecraft/client/gui/render/state/GuiRenderState;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;draw()V", shift = At.Shift.AFTER))
    private void recoin$renderAvatarEffects(SpecialGuiElementRenderState state, GuiRenderState gui, int scale,
                                           CallbackInfo ci, @Local MatrixStack matrices) {
        if (!(state instanceof EntityGuiElementRenderState entity)) return;
        MenuPlayerPreview.Avatar avatar = entity.renderState().getData(MenuPlayerPreview.AVATAR);
        if (avatar == null || avatar.targetPreview() == null || !(avatar.module() instanceof TargetESP module)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        var camera = client.gameRenderer.getCamera();
        var relative = MathUtil.interpolate(client.player).subtract(camera.getCameraPos());
        matrices.push();
        try {
            matrices.scale(-1.0F, 1.0F, 1.0F);
            matrices.multiply(new Quaternionf(camera.getRotation()).conjugate());
            matrices.translate(-relative.x, -relative.y, -relative.z);
            BufferRenderer.drawPreviewEffects(() -> avatar.targetPreview().render(module, matrices, client.player,
                    client.getRenderTickCounter().getTickProgress(false)));
        } finally {
            matrices.pop();
        }
    }

    @Inject(method = "renderElement", at = @At("HEAD"), cancellable = true)
    private void recoin$renderAvatar(SpecialGuiElementRenderState state, GuiRenderState gui, CallbackInfo ci) {
        if (!(state instanceof EntityGuiElementRenderState entity)) return;
        MenuPlayerPreview.Avatar avatar = entity.renderState().getData(MenuPlayerPreview.AVATAR);
        if (avatar == null) return;

        GpuTextureView view = textureView;
        if (avatar.effect() != null) {
            if (recoin$avatarPipeline == null) recoin$avatarPipeline = new MenuAvatarPipeline();
            view = switch (avatar.effect()) {
                case PlayerGlass glass -> recoin$avatarPipeline.renderGlass(textureView, entity, glass);
                case ShaderESP glow -> recoin$avatarPipeline.renderGlow(textureView, glow);
                default -> textureView;
            };
        }
        if (avatar.hitPulse() > 0.0F) {
            if (recoin$avatarPipeline == null) recoin$avatarPipeline = new MenuAvatarPipeline();
            view = recoin$avatarPipeline.renderHitColor(textureView, avatar.hitColor(), avatar.hitPulse());
        }
        int channel = Math.round(avatar.alpha() * 255.0F);
        int color = channel * 0x01010101;
        gui.addSimpleElementToCurrentLayer(new TexturedQuadGuiElementRenderState(
                RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
                TextureSetup.of(view, RenderSystem.getSamplerCache().get(FilterMode.LINEAR)), state.pose(),
                state.x1(), state.y1(), state.x2(), state.y2(), 0.0F, 1.0F, 1.0F, 0.0F, color,
                state.scissorArea(), null));
        ci.cancel();
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void recoin$closeAvatarPipeline(CallbackInfo ci) {
        if (recoin$avatarPipeline != null) {
            recoin$avatarPipeline.close();
            recoin$avatarPipeline = null;
        }
    }
}
