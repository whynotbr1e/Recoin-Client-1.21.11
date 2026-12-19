package ru.recoin.api.mods.zakoopt;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import net.fabricmc.loader.api.FabricLoader;
import ru.recoin.api.mods.zakoopt.feature.Features;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

@UtilityClass
@Slf4j(topic = "zakoopt")
public class ZakoOptConfig {
	public final boolean IRIS = FabricLoader.getInstance().isModLoaded("iris");
	public final String FOREIGN_HUD_MOD = java.util.stream.Stream.of("axolotlclient", "exordium", "gnetum", "soupapi")
			.flatMap(id -> FabricLoader.getInstance().getModContainer(id).stream())
			.map(mod -> mod.getMetadata().getName()).findFirst().orElse(null);
	public final boolean FOREIGN_HUD = FOREIGN_HUD_MOD != null;
	private final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	public final boolean RING_PRESENT = ZakoOptConfig.class.getClassLoader().getResource("ru/recoin/api/mods/zakoopt/gl/ImmediateRing.class") != null && !MixinPlugin.VULKAN;
	private final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("zakoopt.json");
	public final int CORES = Runtime.getRuntime().availableProcessors();
	public boolean enabled = true;
	public boolean welcomed;

	static {
		load();
		refresh();
	}

	/** Trigger the class initializer on the client thread before the first world frame. */
	public void ensureLoaded() {
		// Loading here also on subsequent frames would overwrite live settings.
	}

	private void load() {
		if (Files.exists(FILE)) {
			try {
				JsonObject json = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
				Features.read(json);
				enabled = Features.jsonBoolean(json, "enabled", enabled);
				welcomed = Features.jsonBoolean(json, "welcomed", welcomed);
				return;
			} catch (Exception e) {
				log.warn("Can't read {}, starting from the defaults", FILE, e);
				moveAside();
				return;
			}
		}
		save();
	}

	private void moveAside() {
		Path aside = FILE.resolveSibling(FILE.getFileName() + ".broken");
		try {
			Files.move(FILE, aside, StandardCopyOption.REPLACE_EXISTING);
			log.warn("The old config is at {}", aside);
		} catch (IOException e) {
			log.error("Can't move {} aside", FILE, e);
		}
	}

	public void save() {
		refresh();
		JsonObject json = new JsonObject();
		Features.write(json);
		json.addProperty("enabled", enabled);
		json.addProperty("welcomed", welcomed);
		Path tmp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
		try {
			Files.writeString(tmp, GSON.toJson(json), StandardCharsets.UTF_8);
			try {
				Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			log.error("Can't save {}", FILE, e);
		}
	}

	public void refresh() {
		Features.refresh();
		Guard.tell();
	}
}
