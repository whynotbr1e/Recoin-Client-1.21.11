package ru.recoin.mixins;

import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformFloat;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderOptions;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ShaderBindingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.render.Animations;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.shader.DefaultShaderInterface", remap = false)
public class ChunkRiseShaderInterfaceMixin {
    @Unique private GlUniformFloat recoin$riseDuration;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void recoin$bindRiseDuration(ShaderBindingContext context, ChunkShaderOptions options, CallbackInfo ci) {
        recoin$riseDuration = context.bindUniformOptional("u_RecoinRiseDuration", GlUniformFloat::new);
    }

    @Inject(method = "setupState", at = @At("TAIL"))
    private void recoin$updateRiseDuration(CallbackInfo ci) {
        if (recoin$riseDuration == null) return;
        Animations animations = Animations.getInstance();
        recoin$riseDuration.setFloat(animations != null && animations.chunksEnabled() ? animations.durationMs() : 0.0F);
    }
}
