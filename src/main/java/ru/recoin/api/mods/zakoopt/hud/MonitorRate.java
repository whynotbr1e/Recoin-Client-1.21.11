package ru.recoin.api.mods.zakoopt.hud;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Monitor;

@UtilityClass
@Slf4j(topic = "zakoopt")
public class MonitorRate {
	private long intervalNs = 1_000_000_000L / 144;
	private long nextCheck;

	public long intervalNs(long now) {
		if (now >= nextCheck) {
			Monitor monitor = MinecraftClient.getInstance().getWindow().getMonitor();
			int hz = monitor != null ? monitor.getCurrentVideoMode().getRefreshRate() : 144;
			long interval = 1_000_000_000L / Math.max(30, hz);
			if (interval != intervalNs) {
				log.info("Monitor refresh rate {} Hz", hz);
			}
			intervalNs = interval;
			nextCheck = now + 1_000_000_000L;
		}
		return intervalNs;
	}
}
