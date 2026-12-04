package ru.recoin.mixins.zakoopt.gl;

import ru.recoin.api.mods.zakoopt.feature.Features;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.gl.GlCommandEncoder;
import net.minecraft.client.texture.GlTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.gl.DepthFbos;

@Mixin(GlCommandEncoder.class)
public class GlCommandEncoderDepthClearMixin {
	@Inject(method = "clearDepthTexture", at = @At("HEAD"), cancellable = true)
	private void zakoopt$clearInPlace(GpuTexture depth, double value, CallbackInfo ci) {
		if (Features.FBO_SHARE.on && depth instanceof GlTexture gl && !gl.isClosed() && DepthFbos.clear(gl.getGlId(), value)) {
			ci.cancel();
		}
	}
}
