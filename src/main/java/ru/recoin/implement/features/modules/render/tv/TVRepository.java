package ru.recoin.implement.features.modules.render.tv;

import lombok.experimental.UtilityClass;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import ru.recoin.core.Main;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@UtilityClass
public class TVRepository {
    public final List<TVScreen> screens = new CopyOnWriteArrayList<>();

    public boolean isInstalled() {
        return FabricLoader.getInstance().isModLoaded("mcef-modern");
    }

    public String normalizeUrl(String input) {
        String url = input == null ? "" : input.trim();
        if (url.isEmpty()) return null;
        if (url.matches("^([a-zA-Z][a-zA-Z0-9+.-]*://|about:|data:).*")) return url;
        if (!url.contains(" ") && url.contains(".")) return "https://" + url;
        return "https://www.google.com/search?q=" + URLEncoder.encode(url, StandardCharsets.UTF_8);
    }

    public int nextId() {
        int id = 1;
        for (TVScreen screen : screens) id = Math.max(id, screen.getId() + 1);
        return id;
    }

    public TVScreen get(int id) {
        for (TVScreen screen : screens) if (screen.getId() == id) return screen;
        return null;
    }

    public void add(TVScreen screen) {
        screens.add(screen);
        save();
    }

    public void remove(TVScreen screen) {
        screens.remove(screen);
        TVRenderer.release(screen);
        save();
    }

    public void clear() {
        for (TVScreen screen : screens) TVRenderer.release(screen);
        screens.clear();
        save();
    }

    public void replace(List<TVScreen> loaded) {
        for (TVScreen screen : screens) TVRenderer.release(screen);
        screens.clear();
        screens.addAll(loaded);
    }

    public List<TVScreen> current() {
        List<TVScreen> result = new ArrayList<>();
        String server = currentServer();
        String dimension = currentDimension();
        for (TVScreen screen : screens) {
            if (server.equals(screen.getServer()) && dimension.equals(screen.getDimension())) result.add(screen);
        }
        return result;
    }

    public String currentServer() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null || mc.getNetworkHandler().getServerInfo() == null) return "vanilla";
        return mc.getNetworkHandler().getServerInfo().address;
    }

    public String currentDimension() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.world == null ? "" : mc.world.getRegistryKey().getValue().toString();
    }

    public void save() {
        try {
            Main.getInstance().getFileController().saveClientFile("tv");
        } catch (Exception ignored) {
        }
    }
}
