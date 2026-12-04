package ru.recoin.mixins.zakoopt.gl;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gl.GlCommandEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.gl.TexBufferCache;

@Mixin(GlCommandEncoder.class)
public class GlCommandEncoderTexBufferMixin {
	@WrapOperation(method = "setupRenderPass", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11C;glBindTexture(II)V"))
	private void zakoopt$trackTbo(int target, int texture, Operation<Void> original) {
		TexBufferCache.boundTexture = texture;
		original.call(target, texture);
	}

	@WrapOperation(method = "setupRenderPass", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL31;glTexBuffer(III)V"))
	private void zakoopt$texBufferOnce(int target, int format, int buffer, Operation<Void> original) {
		if (Features.MICRO_OPTS.texBufferOnce && TexBufferCache.attached(format, buffer)) {
			return;
		}
		original.call(target, format, buffer);
		TexBufferCache.attach(format, buffer);
	}
}
