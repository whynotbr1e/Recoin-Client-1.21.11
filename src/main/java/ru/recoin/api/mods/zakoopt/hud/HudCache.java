package ru.recoin.api.mods.zakoopt.hud;

import ru.recoin.api.mods.zakoopt.feature.Features;
import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;

@UtilityClass
public class HudCache {
	private SimpleFramebuffer target;
	private Framebuffer main;
	private boolean active;
	private boolean refresh;
	private boolean drawing;
	private boolean extracted;
	private long lastRefresh;
	public boolean suppressLiveParts;

	public void beginFrame(boolean renderLevel) {
		MinecraftClient mc = MinecraftClient.getInstance();
		boolean was = active;
		long now = System.nanoTime();
		active = HudWorth.update(now, MonitorRate.intervalNs(now)) && Features.HUD_CACHE.on && !HudWorth.isMainSwapped() && renderLevel && mc.world != null && HudGpu.noScreen(mc);
		if (!active) {
			HudDelta.idle();
			return;
		}
		main = HudGpu.mainTarget(mc);
		int w = mc.getWindow().getFramebufferWidth(), h = mc.getWindow().getFramebufferHeight();
		refresh = !was || target == null || target.textureWidth != w || target.textureHeight != h || now - lastRefresh >= MonitorRate.intervalNs(now);
		HudDelta.frame(refresh, mc.getRenderTickCounter().getDynamicDeltaTicks());
		if (refresh) {
			lastRefresh = now;
			if (target == null) {
				target = HudGpu.createTarget(w, h);
			} else if (target.textureWidth != w || target.textureHeight != h) {
				target.resize(w, h);
			}
		}
	}

	public boolean active() {
		return active;
	}

	public boolean skipExtraction() {
		return active && !refresh;
	}

	public Framebuffer drawTarget(Framebuffer requested) {
		if (!drawing) {
			return null;
		}
		if (requested == main) {
			return target;
		}
		if (requested != target && requested.textureWidth == main.textureWidth && requested.textureHeight == main.textureHeight) {
			HudWorth.mainSwapped(requested);
		}
		return null;
	}

	public boolean pipPrepare;

	public Framebuffer redirect(Framebuffer requested) {
		return drawing && !pipPrepare && requested != target && requested == main ? target : null;
	}

	public void extractIntoTexture(Runnable extract) {
		HudGpu.clear(target);
		extracted = true;
		drawing = true;
		try {
			extract.run();
		} finally {
			drawing = false;
		}
	}

	public void drawIntoTexture(Runnable draw) {
		if (!extracted) {
			HudGpu.clear(target);
		}
		extracted = false;
		drawing = true;
		try {
			draw.run();
		} finally {
			drawing = false;
		}
	}

	public void composite() {
		Framebuffer main = HudGpu.mainTarget(MinecraftClient.getInstance());
		HudGpu.composite(target, main);
	}
}
