package ru.recoin.mixins;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.render.WaveyCapeRenderer;

@Mixin(CapeFeatureRenderer.class)
public class CapeFeatureRendererMixin {
    private static final Identifier RECOIN_CAPE = Identifier.of("minecraft", "capes/recoin");

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void recoin$renderWaveyCape(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                        PlayerEntityRenderState state, float limbAngle, float limbDistance,
                                        CallbackInfo ci) {
        if (state.invisible || !state.capeVisible || state.skinTextures == null
                || state.skinTextures.cape() == null
                || !RECOIN_CAPE.equals(state.skinTextures.cape().texturePath())) {
            return;
        }

        if (WaveyCapeRenderer.EXTERNAL_RENDERER) {
            return;
        }

        matrices.push();
        try {
            CapeFeatureRenderer renderer = (CapeFeatureRenderer) (Object) this;
            renderer.getContextModel().getRootPart().applyTransform(matrices);
            renderer.getContextModel().body.applyTransform(matrices);
            WaveyCapeRenderer.render(matrices, queue, light, state, RECOIN_CAPE);
        } finally {
            matrices.pop();
        }
        ci.cancel();
    }
}
