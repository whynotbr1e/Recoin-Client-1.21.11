package ru.recoin.api.mods.zakoopt.bench;

import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import ru.recoin.api.mods.zakoopt.Blocked;
import ru.recoin.api.mods.zakoopt.ConfirmPanel;
import ru.recoin.api.mods.zakoopt.ZakoOptConfig;
import ru.recoin.api.mods.zakoopt.ZakoOptions;
import ru.recoin.api.mods.zakoopt.feature.Features;
import ru.recoin.api.mods.zakoopt.update.UpdateUi;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

@Slf4j(topic = "zakoopt")
@UtilityClass
public class Bench {
	private final String WORLD = "zakoopt-benchmark";
	private final int SETTLE_MS = 500;
	private final int SEGMENT_MS = 1500;
	private final double MIN_GAIN = 0.03;
	private final long[] FRAME_NS = new long[1 << 16];
	private final long[] RECENT = new long[1 << 16];
	private volatile int frames;
	private long lastFrame;
	private volatile boolean running;
	private volatile boolean joined;
	private volatile boolean cancelled;
	private volatile Status status = new Status(Text.empty(), Text.empty(), 0);

	public record Status(Text stage, Text note, int percent) {
	}

	private static final class Aborted extends RuntimeException {
	}

	private record Test(String key, String view) {
	}

	private record Result(int level, double modGain, Map<String, Double> off, Map<String, Boolean> chosen, Map<String, Object> picks) {
	}

	public boolean running() {
		return running;
	}

	public Status status() {
		return status;
	}

	public void cancel() {
		cancelled = true;
	}

	public void frame(long now) {
		if (running) {
			MinecraftClient.getInstance().getInactivityFpsLimiter().onInput();
		}
		if ((running || ProgressScreen.open()) && lastFrame != 0) {
			FRAME_NS[frames & FRAME_NS.length - 1] = now - lastFrame;
			frames++;
			MemoryGraph.frame(now);
		}
		lastFrame = now;
	}

	public void resetFrames() {
		frames = 0;
	}

	public void confirm(Screen parent) {
		UpdateUi.setScreen(new ConfirmPanel(yes -> {
			if (yes) {
				start(parent);
			} else {
				UpdateUi.setScreen(parent);
			}
		}, Text.translatable("zakoopt.bench.title"), Text.translatable("zakoopt.bench.intro"),
				Text.translatable("zakoopt.bench.start"), Text.translatable("gui.cancel")));
	}

	public void welcome(Screen parent) {
		UpdateUi.setScreen(new ConfirmPanel(yes -> {
			if (yes) {
				start(parent);
			} else {
				UpdateUi.setScreen(parent);
			}
		}, Text.translatable("zakoopt.welcome.title"), Text.translatable("zakoopt.welcome"),
				Text.translatable("zakoopt.welcome.start"), Text.translatable("zakoopt.welcome.later")));
	}

	public void compare(Screen parent) {
		start(parent, true);
	}

	private void start(Screen parent) {
		start(parent, false);
	}

	private void start(Screen parent, boolean compareOnly) {
		running = true;
		joined = false;
		cancelled = false;
		status = new Status(Text.empty(), Text.empty(), 0);
		MemoryGraph.reset();
		MinecraftClient mc = MinecraftClient.getInstance();
		boolean pause = mc.options.pauseOnLostFocus;
		mc.options.pauseOnLostFocus = false;
		Map<String, Object> saved = Features.snapshot();
		boolean wasEnabled = ZakoOptConfig.enabled;
		Thread thread = new Thread(() -> {
			Result result = null;
			try {
				result = run(mc, parent, saved, compareOnly);
			} catch (Aborted e) {
				log.info("Benchmark cancelled");
			} catch (Exception e) {
				log.error("Benchmark failed", e);
			} finally {
				Result shown = result;
				main(mc, () -> {
					if (mc.world != null) {
						BenchWorld.leave(mc);
					}
					delete(mc);
					mc.options.pauseOnLostFocus = pause;
					Features.restore(saved);
					ZakoOptConfig.enabled = wasEnabled;
					UpdateUi.setScreen(shown == null ? parent : report(shown, parent));
					log.info("Benchmark finished");
					return null;
				});
				running = false;
			}
		}, "ZakoOpt benchmark");
		thread.setDaemon(true);
		thread.start();
	}

	private Result run(MinecraftClient mc, Screen parent, Map<String, Object> saved, boolean compareOnly) {
		main(mc, () -> {
			delete(mc);
			mc.createIntegratedServerLoader().createAndStart(WORLD, BenchWorld.settings(WORLD), new GeneratorOptions(7L, false, false),
					registries -> registries.getOrThrow(RegistryKeys.WORLD_PRESET).getOrThrow(WorldPresets.DEFAULT).value().createDimensionsRegistryHolder(), parent);
			return null;
		});
		long deadline = System.currentTimeMillis() + 120_000;
		while (mc.player == null || mc.getServer() == null) {
			if (System.currentTimeMillis() > deadline) {
				throw new IllegalStateException("benchmark world did not load");
			}
			sleep(200);
		}
		joined = true;
		main(mc, () -> {
			Scene.terrainAt(mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ());
			UpdateUi.setScreen(new ProgressScreen());
			return null;
		});
		List<Test> tests = Features.all().stream().filter(f -> f.data().bench() != BenchView.NONE && toggle(f.key()) != null)
				.sorted(Comparator.comparing(f -> f.data().bench())).map(f -> new Test(f.key(), f.data().bench().key())).toList();
		if (!compareOnly) {
			main(mc, () -> {
				Features.restore(Features.defaults());
				ZakoOptConfig.enabled = true;
				Features.IMMEDIATE_RING.force = true;
				return null;
			});
		}

		Scene.View o = Scene.OVERVIEW;
		server(mc, tp(o));
		sleep(3000);
		List<String> setup = new ArrayList<>(Scene.base());
		setup.addAll(tp(o));
		server(mc, setup);
		sleep(2000);

		settle(mc);
		double base = fps(mc, 3000);
		double target = Math.max(Math.min(base / 2, 144), 30);
		log.info("Benchmark: empty scene {} fps, target {}", Math.round(base), Math.round(target));
		double t0 = 1000 / base, targetMs = 1000 / target;
		int level = 0, next = 2, step = 0;
		double fps = base;
		while (true) {
			step++;
			progress(mc, Text.translatable("zakoopt.bench.ramp", step), Text.translatable("zakoopt.bench.target", Math.round(target)), step * 10 / (step + 1));
			List<String> add = new ArrayList<>();
			for (int lv = level; lv < next; lv++) {
				add.addAll(Scene.level(lv));
			}
			server(mc, add);
			level = next;
			sleep(1000);
			fps = fps(mc, 2000);
			log.info("Benchmark: level {} {} fps", level, Math.round(fps));
			double t = 1000 / fps;
			if (t >= targetMs * 0.85 || level == Scene.LEVELS) {
				break;
			}
			double k = Math.max((t - t0) / level, 1e-6);
			next = Math.min(Scene.LEVELS, Math.min(2 * level, Math.max(level + 1, (int) Math.round(0.8 * (targetMs - t0) / k))));
		}
		progress(mc, status.stage(), status.percent());
		if (compareOnly) {
			server(mc, tp(o));
			compare(mc);
			return null;
		}

		Map<String, Double> off = new LinkedHashMap<>();
		Map<String, Object> picks = new LinkedHashMap<>();
		String view = null;
		for (int i = 0; i < tests.size(); i++) {
			Test test = tests.get(i);
			ZakoOptions.Toggle toggle = toggle(test.key());
			if (test.key().equals("ring_zero_copy") && !Features.IMMEDIATE_RING.value) {
				continue;
			}
			if (!test.view().equals(view)) {
				view = test.view();
				Scene.View v = Scene.views().stream().filter(x -> x.key().equals(test.view())).findFirst().orElseThrow();
				server(mc, tp(v));
				sleep(2000);
				server(mc, tp(v));
				if (v.key().equals("terrain")) {
					settle(mc);
				}
				List<String> pick = switch (view) {
					case "crowd" -> Scene.MANNEQUIN ? List.of("entity_lod_distance", "player_lod_distance") : List.of("entity_lod_distance");
					case "items" -> List.of("item_single_copy");
					case "blocks" -> List.of("spawner_cull", "spawner_distance");
					default -> List.of();
				};
				Scene.View at = switch (view) {
					case "crowd" -> Scene.LOD;
					case "items" -> Scene.ITEMS_CLOSE;
					default -> Scene.SPAWNERS;
				};
				if (pick(mc, saved, pick, at, "zakoopt.bench." + at.key(), picks)) {
					server(mc, tp(v));
					sleep(2000);
				}
			}
			Text name = Text.translatable("zakoopt.option." + test.key());
			int percent = 10 + i * 85 / tests.size();
			boolean byDefault = toggle.get().get();
			double ratio = abba(mc, test, toggle, name, i, tests.size(), percent);
			if (byDefault ? ratio >= 1 + MIN_GAIN : ratio <= 1 / (1 + MIN_GAIN)) {
				double again = abba(mc, test, toggle, name, i, tests.size(), percent);
				ratio = byDefault ? Math.min(ratio, again) : Math.max(ratio, again);
			}
			boolean keep = byDefault ? ratio < 1 + MIN_GAIN : ratio <= 1 / (1 + MIN_GAIN);
			log.info("Benchmark: {} -> {}", test.key(), keep ? "on" : "off");
			if (byDefault && !keep) {
				off.put(test.key(), ratio - 1);
			}
			main(mc, () -> {
				toggle.set().accept(keep);
				return null;
			});
		}

		ZakoOptions.Toggle scale = toggle("render_scale");
		if (option("far_leaves") != null || scale != null) {
			Scene.View forest = Scene.FOREST;
			server(mc, Scene.forestLoaded(true));
			server(mc, tp(forest));
			waitForestLoaded(mc);
			server(mc, Scene.forest());
			sleep(3000);
			if (scale != null && option("render_scale_percent") instanceof ZakoOptions.Distance percent) {
				main(mc, () -> {
					percent.set().accept(50);
					return null;
				});
				double ratio = abba(mc, new Test(scale.key(), forest.key()), scale, Text.translatable("zakoopt.option.render_scale"), 0, 1, 96);
				log.info("Benchmark: render scale at 50% {}%", Math.round((1 / ratio - 1) * 100));
				main(mc, () -> {
					set(scale, saved.get(scale.key()));
					set(percent, saved.get(percent.key()));
					return null;
				});
				if (ratio <= 1 / (1 + MIN_GAIN)) {
					pick(mc, saved, List.of("render_scale", "render_scale_percent"), forest, "zakoopt.bench.render_scale", picks);
				}
			}
			if (option("far_leaves") != null) {
				pick(mc, saved, List.of("far_leaves", "far_leaves_distance"), forest, "zakoopt.bench.forest", picks);
			}
			server(mc, Scene.forestLoaded(false));
		}

		server(mc, tp(o));
		sleep(2000);
		server(mc, tp(o));
		progress(mc, Text.translatable("zakoopt.bench.final"), 97);
		Map<String, Boolean> chosen = new LinkedHashMap<>();
		tests.forEach(t -> chosen.put(t.key(), toggle(t.key()).get().get()));
		double with1 = master(mc, true), without1 = master(mc, false), without2 = master(mc, false), with2 = master(mc, true);
		double modGain = (with1 + with2) / (without1 + without2) - 1;
		log.info("Benchmark: level {}, mod {}%, off {}", level, Math.round(modGain * 100), off);

		compare(mc);
		return new Result(level, modGain, off, chosen, picks);
	}

	private void compare(MinecraftClient mc) {
		CompletableFuture<Void> compared = new CompletableFuture<>();
		main(mc, () -> {
			UpdateUi.setScreen(new CompareScreen(compared));
			return null;
		});
		waitWhile(() -> !compared.isDone());
	}

	private boolean pick(MinecraftClient mc, Map<String, Object> saved, List<String> keys, Scene.View at, String hint, Map<String, Object> picks) {
		List<ZakoOptions.Option> options = keys.stream().map(Bench::option).filter(o -> o != null && Blocked.reason(o.key()) == null).toList();
		if (options.isEmpty()) {
			return false;
		}
		server(mc, tp(at));
		sleep(2000);
		server(mc, tp(at));
		if (at == Scene.LOD) {
			server(mc, Scene.ruler(Text.translatable("zakoopt.blocks", "%d").getString()));
		}
		if (at == Scene.SPAWNERS) {
			server(mc, Scene.spawnerLabels(Text.translatable("zakoopt.blocks", "%d").getString()));
		}
		if (at == Scene.SPAWNERS) {
			growSpawners(mc, (ZakoOptions.Toggle) options.getFirst());
		}
		if (at == Scene.ITEMS_CLOSE) {
			growPile(mc, (ZakoOptions.Toggle) options.getFirst());
		}
		CompletableFuture<Void> done = new CompletableFuture<>();
		main(mc, () -> {
			options.forEach(o -> set(o, saved.get(o.key())));
			UpdateUi.setScreen(new PickScreen(options, hint, done));
			return null;
		});
		waitWhile(() -> !done.isDone());
		List<String> clear = new ArrayList<>(List.of("tp @e[tag=" + Scene.RULER + "] -7 -300 0", "kill @e[tag=" + Scene.RULER + "]", "kill @e[tag=" + Scene.PILE + "]"));
		if (at == Scene.SPAWNERS) {
			clear.addAll(Scene.clearSpawnerField());
		}
		server(mc, clear);
		main(mc, () -> {
			UpdateUi.setScreen(new ProgressScreen());
			return null;
		});
		options.forEach(o -> picks.put(o.key(), value(o)));
		log.info("Benchmark: picked {}", picks);
		return true;
	}

	private void growPile(MinecraftClient mc, ZakoOptions.Toggle singleCopy) {
		main(mc, () -> {
			singleCopy.set().accept(false);
			return null;
		});
		sleep(1000);
		double start = fps(mc, 1000);
		for (int batch = 0; batch < 10; batch++) {
			server(mc, Scene.pile(batch));
			sleep(SETTLE_MS);
			double now = fps(mc, 1000);
			log.info("Benchmark: item pile {} stacks {} fps", (batch + 1) * 200, Math.round(now));
			if (now < start * 0.7) {
				break;
			}
		}
	}

	private void growSpawners(MinecraftClient mc, ZakoOptions.Toggle cull) {
		main(mc, () -> {
			cull.set().accept(false);
			return null;
		});
		sleep(1000);
		double start = fps(mc, 1000);
		for (int strip = 0; strip < Scene.SPAWNER_STRIPS; strip++) {
			server(mc, Scene.spawnerStrip(strip));
			sleep(SETTLE_MS);
			double now = fps(mc, 1000);
			log.info("Benchmark: spawner field {} spawners {} fps", (strip + 1) * 100, Math.round(now));
			if (now < start * 0.7) {
				break;
			}
		}
	}

	private Object value(ZakoOptions.Option option) {
		return switch (option) {
			case ZakoOptions.Toggle t -> t.get().get();
			case ZakoOptions.Distance d -> d.get().get();
		};
	}

	private void set(ZakoOptions.Option option, Object value) {
		switch (option) {
			case ZakoOptions.Toggle t -> t.set().accept((Boolean) value);
			case ZakoOptions.Distance d -> d.set().accept((Integer) value);
		}
	}

	private double abba(MinecraftClient mc, Test test, ZakoOptions.Toggle toggle, Text name, int i, int n, int percent) {
		double on1 = measure(mc, toggle, true, name, i, n, percent);
		double off1 = measure(mc, toggle, false, name, i, n, percent);
		double off2 = measure(mc, toggle, false, name, i, n, percent);
		double on2 = measure(mc, toggle, true, name, i, n, percent);
		log.info("Benchmark: {} on {}/{} off {}/{}", test.key(), Math.round(on1), Math.round(on2), Math.round(off1), Math.round(off2));
		return off1 > on1 == off2 > on2 ? (off1 + off2) / (on1 + on2) : 1;
	}

	private double measure(MinecraftClient mc, ZakoOptions.Toggle toggle, boolean on, Text name, int i, int n, int percent) {
		main(mc, () -> {
			toggle.set().accept(on);
			return null;
		});
		progress(mc, Text.translatable("zakoopt.bench.test", name, i + 1, n), percent);
		sleep(SETTLE_MS);
		return fps(mc, SEGMENT_MS);
	}

	private double master(MinecraftClient mc, boolean on) {
		main(mc, () -> {
			ZakoOptConfig.enabled = on;
			return null;
		});
		sleep(SETTLE_MS);
		return fps(mc, 2000);
	}

	private Screen report(Result r, Screen parent) {
		List<String> changes = new ArrayList<>(r.chosen().entrySet().stream().filter(e -> e.getValue() != (boolean) toggle(e.getKey()).get().get()).map(Map.Entry::getKey).toList());
		r.picks().forEach((key, value) -> {
			if (!value.equals(value(option(key)))) {
				changes.add(key);
			}
		});
		Text gain = Text.translatable("zakoopt.bench.gain", "%+d%%".formatted(Math.round(r.modGain() * 100)));
		return new ResultScreen(parent, gain, r.chosen(), r.picks(), changes, () -> {
			changes.forEach(key -> set(option(key), r.picks().containsKey(key) ? r.picks().get(key) : r.chosen().get(key)));
			ZakoOptConfig.save();
		});
	}

	private ZakoOptions.Toggle toggle(String key) {
		return option(key) instanceof ZakoOptions.Toggle t && Blocked.reason(key) == null ? t : null;
	}

	private ZakoOptions.Option option(String key) {
		for (ZakoOptions.Group group : ZakoOptions.GROUPS) {
			for (ZakoOptions.Option option : group.available()) {
				if (option.key().equals(key)) {
					return option;
				}
			}
		}
		return null;
	}

	private List<String> tp(Scene.View v) {
		List<String> c = new ArrayList<>(Scene.zone(v));
		c.addAll(List.of("fill %d %d %d %d %d %d minecraft:barrier".formatted(v.x() - 1, v.y() - 1, v.z() - 1, v.x() + 1, v.y() - 1, v.z() + 1),
				"tp @a %d.5 %d %d.5 %d %d".formatted(v.x(), v.y(), v.z(), v.yaw(), v.pitch())));
		return c;
	}

	private void progress(MinecraftClient mc, Text what, int percent) {
		progress(mc, what, Text.empty(), percent);
	}

	private void progress(MinecraftClient mc, Text what, Text note, int percent) {
		status = new Status(what, note, percent);
	}

	public double recentFps() {
		int n = 0, last = frames;
		long sum = 0;
		long[] times = RECENT;
		int max = Math.min(last, FRAME_NS.length);
		while (n < max && sum < 1_000_000_000L) {
			times[n] = FRAME_NS[last - 1 - n & FRAME_NS.length - 1];
			sum += times[n++];
		}
		java.util.Arrays.sort(times, 0, n);
		return n == 0 ? 0 : 1e9 / times[n / 2];
	}

	private void settle(MinecraftClient mc) {
		long end = System.currentTimeMillis() + 30_000;
		double last = fps(mc, 1000);
		while (System.currentTimeMillis() < end) {
			double now = fps(mc, 1000);
			if (Math.abs(now - last) < last * 0.05) {
				return;
			}
			last = now;
		}
	}

	public int lastFrames(long[] out, int n) {
		int last = frames, count = Math.min(n, Math.min(last, FRAME_NS.length));
		for (int i = 0; i < count; i++) {
			out[i] = FRAME_NS[last - count + i & FRAME_NS.length - 1];
		}
		return count;
	}

	private double fps(MinecraftClient mc, int ms) {
		return fps(mc, ms, 5);
	}

	private double fps(MinecraftClient mc, int ms, int tries) {
		waitWhile(mc::isPaused);
		int start = frames;
		sleep(ms);
		if (mc.isPaused()) {
			return fps(mc, ms, tries);
		}
		int n = Math.min(frames - start, FRAME_NS.length);
		if (n < 3 && tries > 1) {
			return fps(mc, ms, tries - 1);
		}
		long[] times = new long[n];
		for (int i = 0; i < n; i++) {
			times[i] = FRAME_NS[frames - n + i & FRAME_NS.length - 1];
		}
		java.util.Arrays.sort(times);
		return n == 0 ? 0 : 1e9 / times[n / 2];
	}

	public void teleport(Scene.View view) {
		var server = MinecraftClient.getInstance().getServer();
		if (server != null) {
			server.execute(() -> tp(view).forEach(c -> server.getCommandManager().parseAndExecute(server.getCommandSource().withSilent(), c)));
		}
	}

	private void waitForestLoaded(MinecraftClient mc) {
		var server = mc.getServer();
		BlockPos from = new BlockPos(Scene.FOREST_X0, Scene.Y - 1, Scene.FOREST_Z0), to = new BlockPos(Scene.FOREST_X1, Scene.Y - 1, Scene.FOREST_Z1);
		for (int i = 0; i < 120 && server != null && !server.submit(() -> server.getOverworld().isRegionLoaded(from, to)).join(); i++) {
			sleep(250);
		}
		sleep(1000);
	}

	private void server(MinecraftClient mc, List<String> commands) {
		var server = mc.getServer();
		if (server == null) {
			throw new Aborted();
		}
		server.submit(() -> {
			var source = server.getCommandSource().withSilent();
			commands.forEach(c -> server.getCommandManager().parseAndExecute(source, c));
		}).join();
	}

	private <T> T main(MinecraftClient mc, Supplier<T> task) {
		return mc.submit(task).join();
	}

	private void delete(MinecraftClient mc) {
		if (!mc.getLevelStorage().levelExists(WORLD)) {
			return;
		}
		try (var access = mc.getLevelStorage().createSessionWithoutSymlinkCheck(WORLD)) {
			access.deleteSessionLock();
		} catch (Exception e) {
			log.warn("Could not delete the benchmark world", e);
		}
	}

	private void waitWhile(BooleanSupplier condition) {
		while (condition.getAsBoolean()) {
			sleep(200);
		}
	}

	@SneakyThrows(InterruptedException.class)
	private void sleep(long ms) {
		long end = System.currentTimeMillis() + ms;
		while (System.currentTimeMillis() < end) {
			Thread.sleep(Math.min(100, end - System.currentTimeMillis() + 1));
			if (cancelled || joined && MinecraftClient.getInstance().world == null) {
				throw new Aborted();
			}
		}
	}
}
