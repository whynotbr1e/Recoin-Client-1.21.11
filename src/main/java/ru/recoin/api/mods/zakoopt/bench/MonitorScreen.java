package ru.recoin.api.mods.zakoopt.bench;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import ru.recoin.api.mods.zakoopt.Canvas;
import ru.recoin.api.mods.zakoopt.ZakoKey;
import ru.recoin.api.mods.zakoopt.ZakoOptConfig;
import ru.recoin.api.mods.zakoopt.update.UpdateUi;

public class MonitorScreen extends ProgressScreen {
	public MonitorScreen() {
		Bench.resetFrames();
		MemoryGraph.reset();
	}

	public static void pollKey() {
		while (ZakoKey.MONITOR.wasPressed()) {
			if (MinecraftClient.getInstance().world != null && !Bench.running()) {
				UpdateUi.setScreen(new MonitorScreen());
			}
		}
	}

	@Override
	protected Text stage() {
		return Text.translatable(ZakoOptConfig.enabled ? "zakoopt.bench.compare.on" : "zakoopt.bench.compare.off");
	}

	@Override
	protected int percent() {
		return -1;
	}

	@Override
	protected Text hint() {
		return Text.translatable("zakoopt.monitor.hint");
	}

	@Override
	protected void paint(Canvas c) {
		super.paint(c);
		int w = 240, x0 = width / 2 - w / 2, y0 = height - 8 - 30;
		frame(c, x0, y0, x0 + w, y0 + 30);
		modToggle(c, x0 + 8, y0 + 8, w - 16);
	}

	@Override
	protected void closed() {
		ZakoOptConfig.save();
	}
}
