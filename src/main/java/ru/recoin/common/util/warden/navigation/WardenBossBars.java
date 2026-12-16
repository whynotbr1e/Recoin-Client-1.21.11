package ru.recoin.common.util.warden.navigation;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.network.packet.s2c.play.BossBarS2CPacket;
import net.minecraft.text.Text;
import ru.recoin.common.util.bot.BotSessions;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class WardenBossBars {
    private static final Map<ClientPlayNetworkHandler, Map<UUID, ClientBossBar>> SESSIONS = new WeakHashMap<>();

    private WardenBossBars() {}

    public static Map<UUID, ClientBossBar> current() {
        MinecraftClient mc = MinecraftClient.getInstance();
        Map<UUID, ClientBossBar> bars = SESSIONS.get(mc.getNetworkHandler());
        if (bars != null) return bars;
        return !BotSessions.isBackground() && mc.inGameHud != null ? mc.inGameHud.getBossBarHud().bossBars : Map.of();
    }

    public static void handle(BossBarS2CPacket packet) {
        ClientPlayNetworkHandler handler = MinecraftClient.getInstance().getNetworkHandler();
        if (handler == null) return;
        Map<UUID, ClientBossBar> bars = SESSIONS.computeIfAbsent(handler, key -> new LinkedHashMap<>());
        packet.accept(new BossBarS2CPacket.Consumer() {
            @Override
            public void add(UUID id, Text name, float progress, BossBar.Color color, BossBar.Style style,
                            boolean darkenSky, boolean dragonMusic, boolean thickenFog) {
                bars.put(id, new ClientBossBar(id, name, progress, color, style, darkenSky, dragonMusic, thickenFog));
            }

            @Override
            public void remove(UUID id) { bars.remove(id); }

            @Override
            public void updateProgress(UUID id, float progress) {
                ClientBossBar bar = bars.get(id);
                if (bar != null) bar.setPercent(progress);
            }

            @Override
            public void updateName(UUID id, Text name) {
                ClientBossBar bar = bars.get(id);
                if (bar != null) bar.setName(name);
            }

            @Override
            public void updateStyle(UUID id, BossBar.Color color, BossBar.Style style) {
                ClientBossBar bar = bars.get(id);
                if (bar != null) { bar.setColor(color); bar.setStyle(style); }
            }

            @Override
            public void updateProperties(UUID id, boolean darkenSky, boolean dragonMusic, boolean thickenFog) {
                ClientBossBar bar = bars.get(id);
                if (bar != null) { bar.setDarkenSky(darkenSky); bar.setDragonMusic(dragonMusic); bar.setThickenFog(thickenFog); }
            }
        });
    }
}
