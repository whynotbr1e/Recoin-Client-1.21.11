package ru.recoin.api.mods.zakoopt.bench;

import lombok.experimental.UtilityClass;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import ru.recoin.api.mods.zakoopt.Canvas;
import ru.recoin.api.mods.zakoopt.Panel;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.List;

@UtilityClass
public class MemoryGraph {
	private final long SAMPLE_NS = 250_000_000L;
	private final long LABEL_NS = 500_000_000L;
	private final long GARBAGE_NS = 1_000_000_000L;
	private final int HISTORY = 512;
	public final int HEAP = Panel.LINK, NATIVE = Panel.PIP, GC = 0xFFA89880;
	private final float[] used = new float[HISTORY];
	private final float[] committed = new float[HISTORY];
	private final float[] process = new float[HISTORY];
	private final boolean[] gc = new boolean[HISTORY];
	private final List<GarbageCollectorMXBean> GCS = ManagementFactory.getGarbageCollectorMXBeans();
	final com.sun.management.OperatingSystemMXBean OS =
			ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os ? os : null;
	private int samples;
	private long lastSample;
	private long lastLabel;
	private long lastGarbage;
	private long gcCount = -1;
	private long gcAtGarbage = -1;
	private long allocated = -1;
	private int garbageFrames;
	private final com.sun.management.ThreadMXBean THREADS =
			ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean t ? t : null;
	private Text label = Text.empty();
	private Text garbage = Text.empty();

	public void reset() {
		samples = 0;
		lastSample = 0;
		lastGarbage = 0;
		gcCount = -1;
		gcAtGarbage = -1;
		allocated = -1;
		garbageFrames = 0;
		label = Text.empty();
		garbage = Text.empty();
	}

	private long allocatedBytes() {
		try {
			return THREADS == null ? -1 : THREADS.getCurrentThreadAllocatedBytes();
		} catch (UnsupportedOperationException e) {
			return -1;
		}
	}

	public void frame(long now) {
		garbageFrames++;
		if (now - lastSample < SAMPLE_NS) {
			return;
		}
		lastSample = now;
		Runtime rt = Runtime.getRuntime();
		long count = 0;
		for (GarbageCollectorMXBean bean : GCS) {
			count += Math.max(0, bean.getCollectionCount());
		}
		int i = samples & HISTORY - 1;
		used[i] = (rt.totalMemory() - rt.freeMemory()) / 1048576f;
		committed[i] = rt.totalMemory() / 1048576f;
		process[i] = OS == null ? 0 : OS.getCommittedVirtualMemorySize() / 1048576f;
		gc[i] = gcCount >= 0 && count != gcCount;
		gcCount = count;
		samples++;
		if (now - lastLabel >= LABEL_NS) {
			lastLabel = now;
			label = Text.translatable("zakoopt.bench.memory",
					Text.literal(String.valueOf((int) used[i])).withColor(HEAP), String.valueOf(rt.maxMemory() >> 20),
					OS == null ? Text.literal("?") : size(Math.max(0, process[i] - committed[i])).withColor(NATIVE));
		}
		if (now - lastGarbage >= GARBAGE_NS) {
			long bytes = allocatedBytes();
			String rate = allocated < 0 || bytes < 0 || garbageFrames == 0 ? "—" : String.valueOf(Math.round((bytes - allocated) / 1024.0 / garbageFrames));
			Text gcs = gcAtGarbage < 0 ? Text.literal("—") : times(count - gcAtGarbage);
			allocated = bytes;
			garbageFrames = 0;
			gcAtGarbage = count;
			lastGarbage = now;
			garbage = Text.translatable("zakoopt.bench.garbage", rate, gcs);
		}
	}

	public Text label() {
		return label;
	}

	public Text garbage() {
		return garbage;
	}

	public void draw(Canvas c, int x, int bottom, int width, int height) {
		c.fill(x, bottom - height, x + width, bottom, Panel.LINE);
		int n = Math.min(samples, Math.min(width, HISTORY));
		float scale = 1;
		for (int k = samples - n; k < samples; k++) {
			int i = k & HISTORY - 1;
			scale = Math.max(scale, Math.max(committed[i], process[i] - committed[i]));
		}
		for (int k = samples - n; k < samples; k++) {
			int i = k & HISTORY - 1, cx = x + width - (samples - k);
			if (gc[i]) {
				c.fill(cx, bottom - height, cx + 1, bottom, GC);
			}
			c.fill(cx, y(bottom, height, used[i], scale), cx + 1, bottom, HEAP);
			if (OS != null) {
				int ny = y(bottom, height, process[i] - committed[i], scale);
				c.fill(cx, ny, cx + 1, ny + 1, NATIVE);
			}
		}
	}

	private int y(int bottom, int height, float mb, float scale) {
		return bottom - Math.max(1, Math.min(height, Math.round(mb / scale * height)));
	}

	private MutableText size(float mb) {
		long tenths = Math.round(mb / 102.4);
		return mb < 1024 ? Text.translatable("zakoopt.bench.mb", (int) mb) : Text.translatable("zakoopt.bench.gb", tenths / 10, tenths % 10);
	}

	private Text times(long n) {
		String form = n == 1 ? "once" : n % 10 == 1 && n % 100 != 11 ? "one" : n % 10 >= 2 && n % 10 <= 4 && (n % 100 < 12 || n % 100 > 14) ? "few" : "many";
		return Text.translatable("zakoopt.bench.times." + form, n);
	}
}
