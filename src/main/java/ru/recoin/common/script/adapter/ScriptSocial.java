package ru.recoin.common.script.adapter;

import hex.script.api.Party;
import hex.script.api.Waypoints;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import ru.recoin.api.repository.way.Way;
import ru.recoin.api.repository.way.WayRepository;
import ru.recoin.core.Main;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class ScriptSocial {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private final Waypoints waypoints = new Waypoints(this::add, this::remove, this::list);
    private final Party party = new Party(query -> false, () -> "", () -> new String[0]);
    private final Map<String, Long> expiry = new HashMap<>();

    public Waypoints waypoints() {
        return waypoints;
    }

    public Party party() {
        return party;
    }

    public void tick() {
        if (expiry.isEmpty()) return;
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, Long>> iterator = expiry.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Long> entry = iterator.next();
            if (entry.getValue() > now) continue;
            WayRepository repository = repository();
            if (repository != null) repository.deleteTemporaryWay(entry.getKey());
            iterator.remove();
        }
    }

    private WayRepository repository() {
        return Main.getInstance() == null ? null : Main.getInstance().getWayRepository();
    }

    private String server() {
        if (mc.getNetworkHandler() != null && mc.getNetworkHandler().getServerInfo() != null) return mc.getNetworkHandler().getServerInfo().address;
        return "";
    }

    private void add(String name, double x, double y, double z, long ticks) {
        WayRepository repository = repository();
        if (repository == null || name == null || name.isEmpty()) return;
        BlockPos pos = BlockPos.ofFloored(x, y, z);
        if (ticks > 0L) {
            repository.addTemporaryWay(name, pos, server());
            expiry.put(name, System.currentTimeMillis() + ticks * 50L);
        } else {
            repository.deleteWay(name);
            repository.addWay(name, pos, server());
        }
    }

    private int remove(String name) {
        WayRepository repository = repository();
        if (repository == null || name == null || name.isEmpty()) return 0;
        int before = repository.wayList.size();
        repository.deleteWay(name);
        expiry.remove(name);
        return before - repository.wayList.size();
    }

    private Object[] list() {
        WayRepository repository = repository();
        if (repository == null) return new Object[0];
        List<Object> result = new ArrayList<>();
        for (Way way : repository.wayList) {
            result.add(way.name());
            result.add((double) way.pos().getX());
            result.add((double) way.pos().getY());
            result.add((double) way.pos().getZ());
            result.add(!way.temporary());
        }
        return result.toArray();
    }
}
