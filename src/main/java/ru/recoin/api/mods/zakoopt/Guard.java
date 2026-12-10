package ru.recoin.api.mods.zakoopt;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.Features;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j(topic = "zakoopt")
@UtilityClass
public class Guard {
	private final boolean CRASH = FabricLoader.getInstance().isDevelopmentEnvironment() || Boolean.getBoolean("zakoopt.guard.crash");
	private final Set<String> FAILED = ConcurrentHashMap.newKeySet();
	private final List<Feature> UNTOLD = new CopyOnWriteArrayList<>();
	private volatile boolean untold;

	public void fail(Throwable t, String mixin, String method) {
		if (CRASH) {
			if (t instanceof RuntimeException r) {
				throw r;
			}
			throw (Error) t;
		}
		if (!FAILED.add(mixin + "#" + method)) {
			return;
		}
		String marker = mixin.contains(".mixins.") ? ".mixins." : ".mixin.";
		int at = mixin.indexOf(marker);
		String name = at >= 0 ? mixin.substring(at + marker.length()) : mixin;
		List<Feature> off = Features.all().stream().filter(f -> Arrays.asList(f.data().mixins()).contains(name)).toList();
		off.forEach(f -> f.broken = true);
		log.error("{}.{} failed; {}", name, method, off.isEmpty() ? "the call goes on without it" : "turned off until restart: "
				+ off.stream().map(Feature::key).toList(), t);
		off.stream().filter(f -> !UNTOLD.contains(f)).forEach(UNTOLD::add);
		untold = true;
	}

	public boolean hasUntold() {
		return untold;
	}

	public void tell() {
		if (!untold || !Chat.ready()) {
			return;
		}
		untold = false;
		List<Feature> off = List.copyOf(UNTOLD);
		UNTOLD.removeAll(off);
		MutableText names = Text.empty();
		for (int i = 0; i < off.size(); i++) {
			if (i > 0) {
				names.append(", ");
			}
			names.append(Text.translatable("zakoopt.option." + off.get(i).key()));
		}
		Chat.show(off.isEmpty() ? Text.translatable("zakoopt.guard.chat.other") : Text.translatable("zakoopt.guard.chat", names));
	}

	public List<String> lines() {
		List<String> broken = Features.all().stream().filter(f -> f.broken).map(Feature::key).toList();
		return broken.isEmpty() ? List.of() : List.of("ZakoOpt errors, off until restart: " + String.join(", ", broken));
	}
}
