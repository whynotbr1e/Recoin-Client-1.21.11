package ru.recoin.api.mods.zakoopt.gl;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GlobalSettings;
import net.minecraft.client.gl.SimpleFramebuffer;
import ru.recoin.api.mods.zakoopt.feature.Features;
import ru.recoin.api.mods.zakoopt.hud.HudGpu;
import ru.recoin.mixins.zakoopt.gl.LevelRendererScaleAccessor;
import ru.recoin.mixins.zakoopt.gl.RenderTargetAccessor;

@Slf4j(topic = "zakoopt")
@UtilityClass
public class RenderScale {
	private SimpleFramebuffer low;
	private GlobalSettings lowGlobals;
	private GpuBuffer fullGlobals;
	private Globals globals;
	private boolean scaled;

	public interface Globals {
		void update(GlobalSettings uniform, int width, int height);
	}

	public void globals(Globals update) {
		globals = update;
	}

	public void begin(MinecraftClient mc) {
		boolean on = Features.RENDER_SCALE.on;
		if (on && !ScaleGpu.ready()) {
			Features.RENDER_SCALE.broken = true;
			log.error("Render scale shader did not compile; turned off until restart");
			on = false;
		}
		Framebuffer main = HudGpu.mainTarget(mc);
		int w = main.textureWidth, h = main.textureHeight;
		if (on) {
			w = Math.max(1, w * Features.RENDER_SCALE.percent / 100);
			h = Math.max(1, h * Features.RENDER_SCALE.percent / 100);
		}
		Framebuffer outline = ((LevelRendererScaleAccessor) mc.worldRenderer).zakoopt$entityOutlineTarget();
		if (outline != null) {
			fit(outline, w, h);
		}
		ScaleGpu.fitAlongside(mc, w, h);
		if (!on) {
			return;
		}
		if (low == null) {
			low = ScaleGpu.createTarget(w, h);
			lowGlobals = new GlobalSettings();
		} else {
			fit(low, w, h);
		}
		fullGlobals = RenderSystem.getGlobalSettingsUniform();
		if (globals != null) {
			globals.update(lowGlobals, w, h);
		}
		swap(main, low);
		scaled = true;
	}

	public void end(MinecraftClient mc) {
		if (!scaled) {
			return;
		}
		scaled = false;
		Framebuffer main = HudGpu.mainTarget(mc);
		swap(main, low);
		RenderSystem.setGlobalSettingsUniform(fullGlobals);
		ScaleGpu.upscale(low, main);
	}

	public void fit(Framebuffer target, int w, int h) {
		if (target.textureWidth != w || target.textureHeight != h) {
			target.resize(w, h);
		}
	}

	private void swap(Framebuffer a, Framebuffer b) {
		RenderTargetAccessor x = (RenderTargetAccessor) a, y = (RenderTargetAccessor) b;
		int w = a.textureWidth, h = a.textureHeight;
		a.textureWidth = b.textureWidth;
		a.textureHeight = b.textureHeight;
		b.textureWidth = w;
		b.textureHeight = h;
		var color = x.zakoopt$colorTexture();
		x.zakoopt$colorTexture(y.zakoopt$colorTexture());
		y.zakoopt$colorTexture(color);
		var colorView = x.zakoopt$colorTextureView();
		x.zakoopt$colorTextureView(y.zakoopt$colorTextureView());
		y.zakoopt$colorTextureView(colorView);
		var depth = x.zakoopt$depthTexture();
		x.zakoopt$depthTexture(y.zakoopt$depthTexture());
		y.zakoopt$depthTexture(depth);
		var depthView = x.zakoopt$depthTextureView();
		x.zakoopt$depthTextureView(y.zakoopt$depthTextureView());
		y.zakoopt$depthTextureView(depthView);
	}
}
