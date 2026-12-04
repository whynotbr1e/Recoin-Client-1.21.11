package ru.recoin.common.script.adapter;

import hex.script.api.ClientInfo;
import hex.script.api.Effect;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.Registries;
import net.minecraft.world.tick.TickManager;
import ru.recoin.common.util.other.Instance;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.player.NameProtect;
import ru.recoin.implement.screens.menu.MenuScreen;

import java.util.Collection;

public final class ScriptClient {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final Effect[] NONE = new Effect[0];
    private final ClientInfo info = new ClientInfo(this::number, this::flag, this::text, this::effects, ScriptClient::protect,
            ScriptClient::screen, this::effect);

    public ClientInfo info() {
        return info;
    }

    public static void screen(hex.script.api.Screen target) {
        Screen screen = mc.currentScreen;
        if (screen == null) {
            target.set(0, "", "");
            return;
        }
        int kind;
        if (screen instanceof MenuScreen) kind = 4;
        else if (screen instanceof ChatScreen) kind = 1;
        else if (screen instanceof InventoryScreen) kind = 2;
        else if (screen instanceof HandledScreen<?>) kind = 3;
        else kind = 5;
        String title;
        try {
            title = screen.getTitle().getString();
        } catch (Throwable e) {
            title = "";
        }
        target.set(kind, kind == 4 ? "ClientScreen" : screen.getClass().getSimpleName(), title);
    }

    public static String protect(String text) {
        try {
            NameProtect module = Instance.get(NameProtect.class);
            return module == null ? text : module.protect(text);
        } catch (Throwable e) {
            return text;
        }
    }

    private TickManager ticks() {
        return mc.world == null ? null : mc.world.getTickManager();
    }

    private double number(int query) {
        return switch (query) {
            case 1 -> {
                if (mc.player == null || mc.getNetworkHandler() == null) yield 0;
                PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
                yield entry == null ? 0 : entry.getLatency();
            }
            case 2 -> {
                TickManager manager = ticks();
                yield manager == null ? 0.0 : manager.getTickRate();
            }
            default -> mc.getCurrentFps();
        };
    }

    private boolean flag(int query) {
        if (query == 1) return mc.isInSingleplayer();
        if (query == 2) return mc.getDebugHud().shouldShowDebugHud();
        TickManager manager = ticks();
        return manager != null && manager.isFrozen();
    }

    private String text(int query) {
        if (query == 1) {
            ServerInfo server = mc.getCurrentServerEntry();
            return server != null && server.address != null ? server.address : "";
        }
        if (query == 2) {
            try {
                String name = Main.getInstance().getClientInfoProvider().userName();
                return name == null ? "" : name;
            } catch (Throwable e) {
                return "";
            }
        }
        String name = mc.getSession() == null ? "" : mc.getSession().getUsername();
        return query == 3 ? protect(name) : name;
    }

    private Effect convert(StatusEffectInstance instance) {
        Effect effect = new Effect();
        StatusEffect type = instance.getEffectType().value();
        effect.set(String.valueOf(Registries.STATUS_EFFECT.getId(type)), type.getName().getString(), instance.getAmplifier(),
                instance.getDuration(), instance.isInfinite(), instance.isAmbient(), instance.shouldShowParticles(), type.getColor(),
                category(type.getCategory()));
        return effect;
    }

    private int category(StatusEffectCategory category) {
        return switch (category) {
            case BENEFICIAL -> 0;
            case HARMFUL -> 1;
            default -> 2;
        };
    }

    private Effect effect(String id) {
        if (mc.player == null) return null;
        for (StatusEffectInstance instance : mc.player.getStatusEffects()) {
            Effect effect = convert(instance);
            if (effect.is(id)) return effect;
        }
        return null;
    }

    private Effect[] effects() {
        if (mc.player == null) return NONE;
        Collection<StatusEffectInstance> active = mc.player.getStatusEffects();
        if (active.isEmpty()) return NONE;
        Effect[] result = new Effect[active.size()];
        int index = 0;
        for (StatusEffectInstance instance : active) result[index++] = convert(instance);
        return result;
    }
}
