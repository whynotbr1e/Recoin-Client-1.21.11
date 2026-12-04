package ru.recoin.api.mods.zakoopt.hud;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import java.util.OptionalDouble;
import java.util.OptionalInt;

@UtilityClass
public class HudGpu {
	private final RenderPipeline COMPOSITE = RenderPipeline.builder()
			.withLocation(Identifier.of("zakoopt", "pipeline/hud_composite"))
			.withVertexShader("core/screenquad")
			.withFragmentShader("core/blit_screen")
			.withSampler("InSampler")
			.withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
			.withDepthWrite(false)
			.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
			.withColorWrite(true, false)
			.withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
			.build();

	public boolean noScreen(MinecraftClient mc) {
		return mc.currentScreen == null && mc.getOverlay() == null;
	}

	public Framebuffer mainTarget(MinecraftClient mc) {
		return mc.getFramebuffer();
	}

	public SimpleFramebuffer createTarget(int w, int h) {
		return new SimpleFramebuffer("zakoopt hud", w, h, true);
	}

	public void clear(SimpleFramebuffer target) {
		RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorAttachment(), 0, target.getDepthAttachment(), 1.0);
	}

	public void composite(SimpleFramebuffer hud, Framebuffer main) {
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
				.createRenderPass(() -> "zakoopt hud composite", main.getColorAttachmentView(), OptionalInt.empty(),
						main.useDepthAttachment ? main.getDepthAttachmentView() : null, OptionalDouble.empty())) {
			pass.setPipeline(COMPOSITE);
			RenderSystem.bindDefaultUniforms(pass);
			pass.bindTexture("InSampler", hud.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
			pass.draw(0, 3);
		}
	}
}
