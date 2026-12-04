package ru.recoin.api.mods.zakoopt.gl;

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
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import java.util.OptionalInt;

@UtilityClass
public class ScaleGpu {
	private final RenderPipeline UPSCALE = RenderPipeline.builder()
			.withLocation(Identifier.of("zakoopt", "pipeline/render_scale"))
			.withVertexShader(Identifier.of("minecraft", "core/render_scale"))
			.withFragmentShader(Identifier.of("minecraft", "core/render_scale"))
			.withUniform("Globals", UniformType.UNIFORM_BUFFER)
			.withSampler("InSampler")
			.withDepthWrite(false)
			.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
			.withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
			.build();

	public boolean ready() {
		return RenderSystem.getDevice().precompilePipeline(UPSCALE).isValid();
	}

	public SimpleFramebuffer createTarget(int w, int h) {
		return new SimpleFramebuffer("zakoopt render scale", w, h, true);
	}

	public void fitAlongside(MinecraftClient mc, int w, int h) {
	}

	public void upscale(SimpleFramebuffer low, Framebuffer main) {
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
				.createRenderPass(() -> "zakoopt render scale", main.getColorAttachmentView(), OptionalInt.empty())) {
			pass.setPipeline(UPSCALE);
			RenderSystem.bindDefaultUniforms(pass);
			pass.bindTexture("InSampler", low.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
			pass.draw(0, 3);
		}
	}
}
