package ru.recoin.api.mods.zakoopt.bench;

import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import ru.recoin.api.mods.zakoopt.Canvas;
import ru.recoin.api.mods.zakoopt.DebugToggle;
import ru.recoin.api.mods.zakoopt.Panel;
import ru.recoin.api.mods.zakoopt.ZakoOptConfig;
import ru.recoin.api.mods.zakoopt.gl.GpuTimers;

public class ProgressScreen extends Panel {
	static final int WIDTH = 300;
	static final int FRAMES = 24, MEMORY = 16;
	static final int TRACK = 0xFFD2C4A6;
	static final float LEGEND = 0.75f;
	private static final long LOAD_NS = 500_000_000L;
	private static final int[] FRAME_COLORS = {FrameGraph.SMOOTH, FrameGraph.STUTTER, FrameGraph.BIG_STUTTER};
	private static final Text[] FRAME_LEGEND = {Text.translatable("zakoopt.bench.legend.smooth"),
			Text.translatable("zakoopt.bench.legend.stutter"), Text.translatable("zakoopt.bench.legend.big_stutter")};
	private static final int[] MEMORY_COLORS = {MemoryGraph.HEAP, MemoryGraph.GC, MemoryGraph.NATIVE};
	private static final Text[] MEMORY_LEGEND = {Text.translatable("zakoopt.bench.legend.heap"),
			Text.translatable("zakoopt.bench.legend.gc"), Text.translatable("zakoopt.bench.legend.native")};
	private static final Text CPU = Text.translatable("zakoopt.bench.cpu"), GPU = Text.translatable("zakoopt.bench.gpu");
	private static final Text MEMORY_TITLE = Text.translatable("zakoopt.bench.memory.title");
	private static final Text NONE = Text.literal("—");
	private static long lastLoad, painted;
	private static double cpu = -1, gpu = -1;
	private static Text cpuText = NONE, gpuText = NONE;

	public ProgressScreen() {
		super(Text.translatable("zakoopt.bench.title"));
	}

	public static boolean open() {
		return System.nanoTime() - painted < 200_000_000L;
	}

	protected Text stage() {
		return Bench.status().stage();
	}

	protected Text note() {
		return Bench.status().note();
	}

	protected int percent() {
		return Bench.status().percent();
	}

	protected Text hint() {
		return Text.translatable("zakoopt.bench.hands");
	}

	@Override
	protected boolean overScene() {
		return true;
	}

	@Override
	protected void paint(Canvas c) {
		painted = System.nanoTime();
		if (DebugToggle.visible()) {
			return;
		}
		load();
		int w = Math.min(WIDTH, width - 16), inner = w - 16;
		int frameRows = legendRows(FRAME_LEGEND, inner), memoryRows = legendRows(MEMORY_LEGEND, inner);
		int h = 113 + FRAMES + MEMORY + 8 * (frameRows + memoryRows);
		int x = 8, y = Math.max(8, Math.min(height / 2 - h / 2, height - 78 - h)), l = x + 8;
		frame(c, x, y, x + w, y + h);

		Text note = note();
		int noteWidth = textRenderer.getWidth(note);
		OrderedText stage = firstLine(stage(), noteWidth > 0 ? inner - noteWidth - 6 : inner);
		c.text(stage, l, y + 6, STRONG);
		if (noteWidth > 0) {
			c.text(note, l + textRenderer.getWidth(stage) + 6, y + 6, MUTED);
		}
		if (percent() >= 0) {
			c.fill(l, y + 18, l + inner, y + 22, OFF);
			c.fill(l, y + 18, l + inner * Math.min(percent(), 100) / 100, y + 22, ACCENT);
		}

		Text fps = FrameGraph.fps();
		c.text(fps, l, y + 26, STRONG, 2);
		c.text(FrameGraph.frame(), l + 2 * textRenderer.getWidth(fps) + 6, y + 33, MUTED);
		int row = y + 46 + FRAMES;
		FrameGraph.draw(c, l, row, inner, FRAMES);
		row = legend(c, l, row + 3, inner, FRAME_LEGEND, FRAME_COLORS) + 1;

		int half = (inner - 10) / 2;
		load(c, l, row, half, CPU, cpu, cpuText);
		load(c, l + inner - half, row, half, GPU, gpu, gpuText);
		row += 11;

		int titleWidth = textRenderer.getWidth(MEMORY_TITLE);
		c.text(MEMORY_TITLE, l, row, MUTED);
		c.fill(l + titleWidth + 4, row + 4, l + inner, row + 5, LINE);
		row += 12 + MEMORY;
		MemoryGraph.draw(c, l, row, inner, MEMORY);
		row = legend(c, l, row + 3, inner, MEMORY_LEGEND, MEMORY_COLORS) + 1;
		c.text(MemoryGraph.label(), l, row, TEXT);
		c.text(MemoryGraph.garbage(), l, row + 10, MUTED);
		c.text(firstLine(hint(), inner), l, row + 21, DIM);
	}

	private static void load() {
		long now = System.nanoTime();
		if (now - lastLoad < LOAD_NS) {
			return;
		}
		lastLoad = now;
		cpu = MemoryGraph.OS == null ? -1 : MemoryGraph.OS.getProcessCpuLoad() * 100;
		gpu = GpuTimers.utilization();
		cpuText = percentText(cpu);
		gpuText = percentText(gpu);
	}

	private static Text percentText(double value) {
		return value < 0 ? NONE : Text.literal(Math.round(Math.min(value, 100)) + "%");
	}

	private void load(Canvas c, int x, int y, int width, Text name, double value, Text text) {
		int bar = x + textRenderer.getWidth(name) + 4, end = x + width - textRenderer.getWidth("100%") - 4;
		c.text(name, x, y, TEXT);
		c.fill(bar, y + 1, end, y + 6, TRACK);
		if (value > 0) {
			c.fill(bar, y + 1, bar + (int) ((end - bar) * Math.min(value, 100) / 100), y + 6, ACCENT);
		}
		c.text(text, x + width - textRenderer.getWidth(text), y, TEXT);
	}

	private int legendRows(Text[] names, int width) {
		int rows = 1, at = 0;
		for (Text name : names) {
			int item = 6 + (int) Math.ceil(textRenderer.getWidth(name) * LEGEND);
			if (at > 0 && at + item > width) {
				rows++;
				at = 0;
			}
			at += item + 6;
		}
		return rows;
	}

	private int legend(Canvas c, int x, int y, int width, Text[] names, int[] colors) {
		int at = 0;
		for (int i = 0; i < names.length; i++) {
			int item = 6 + (int) Math.ceil(textRenderer.getWidth(names[i]) * LEGEND);
			if (at > 0 && at + item > width) {
				y += 8;
				at = 0;
			}
			c.fill(x + at, y + 1, x + at + 4, y + 5, colors[i]);
			c.text(names[i], x + at + 6, y, MUTED, LEGEND);
			at += item + 6;
		}
		return y + 8;
	}

	protected void modToggle(Canvas c, int x, int y, int width) {
		boolean on = ZakoOptConfig.enabled;
		Text toggle = Text.translatable(on ? "zakoopt.bench.compare.toggle.on" : "zakoopt.bench.compare.toggle.off");
		button(c, x, y, width, toggle, on ? ON : MASTER_OFF, on ? ACCENT : MASTER_OFF_FRAME, true, () -> ZakoOptConfig.enabled = !ZakoOptConfig.enabled);
	}

	protected void closed() {
		Bench.cancel();
	}

	@Override
	public void close() {
		closed();
		super.close();
	}
}
