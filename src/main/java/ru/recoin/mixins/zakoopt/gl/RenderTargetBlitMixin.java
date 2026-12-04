package ru.recoin.mixins.zakoopt.gl;

import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.texture.GlTexture;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.feature.Features;
import ru.recoin.api.mods.zakoopt.gl.GpuTimers;

@Mixin(Framebuffer.class)
public class RenderTargetBlitMixin {
	@Unique
	private static int zakoopt$fbo;

	@Inject(method = "blitToScreen", at = @At("HEAD"), cancellable = true)
	private void zakoopt$blit(CallbackInfo ci) {
		GpuTimers.mark("blit to window");
		Framebuffer self = (Framebuffer) (Object) this;
		if (!Features.FAST_BLIT.on || !(self.getColorAttachment() instanceof GlTexture color)) {
			return;
		}
		int prevRead = GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING), prevDraw = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
		if (zakoopt$fbo == 0) {
			zakoopt$fbo = GL30C.glGenFramebuffers();
		}
		GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, zakoopt$fbo);
		GL30C.glFramebufferTexture2D(GL30C.GL_READ_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0, GL11C.GL_TEXTURE_2D, color.getGlId(), 0);
		boolean scissor = GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST);
		GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
		GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, 0);
		GL30C.glBlitFramebuffer(0, 0, self.textureWidth, self.textureHeight, 0, 0, self.textureWidth, self.textureHeight, GL11C.GL_COLOR_BUFFER_BIT, GL11C.GL_NEAREST);
		GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, prevRead);
		GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, prevDraw);
		if (scissor) {
			GL11C.glEnable(GL11C.GL_SCISSOR_TEST);
		}
		ci.cancel();
	}
}
