package ru.recoin.mixins.zakoopt.gl;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.opengl.GlStateManager;
import net.minecraft.client.gl.GlCommandEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GlCommandEncoder.class)
public class GlCommandEncoderClearMixin {
	@WrapOperation(method = "clearColorAndDepthTextures", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/opengl/GlStateManager;_glBindFramebuffer(II)V"))
	private void zakoopt$keepBound(int target, int framebuffer, Operation<Void> original) {
		if (framebuffer != 0 || !Features.LAZY_CLEAR.on) {
			original.call(target, framebuffer);
		}
	}
}
