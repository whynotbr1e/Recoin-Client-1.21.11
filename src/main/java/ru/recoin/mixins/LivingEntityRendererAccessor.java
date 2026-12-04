package ru.recoin.mixins;

import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererAccessor {
    @Invoker("addFeature")
    boolean recoin$addFeature(FeatureRenderer<?, ?> feature);

    @Invoker("setupTransforms")
    void recoin$setupTransforms(LivingEntityRenderState state, MatrixStack matrices, float bodyYaw, float baseHeight);

    @Invoker("scale")
    void recoin$scale(LivingEntityRenderState state, MatrixStack matrices);
}
