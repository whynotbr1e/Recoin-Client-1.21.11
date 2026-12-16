package ru.recoin.mixins;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.render.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import ru.recoin.common.util.render.pipeline.ShaderEspOutlinePipeline;
import ru.recoin.implement.features.modules.render.ShaderESP;
import ru.recoin.implement.features.modules.render.ItemShader;

@Mixin(RenderLayer.class)
public abstract class ShaderEspRenderLayerMixin {
    @ModifyArg(method = "draw", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V"), index = 0)
    private RenderPipeline recoin$textureOutline(RenderPipeline pipeline) {
        ShaderESP shader = ShaderESP.getInstance();
        ItemShader items = ItemShader.getInstance();
        return (shader != null && shader.isState()) || (items != null && items.isState())
                ? ShaderEspOutlinePipeline.replace(pipeline) : pipeline;
    }
}
