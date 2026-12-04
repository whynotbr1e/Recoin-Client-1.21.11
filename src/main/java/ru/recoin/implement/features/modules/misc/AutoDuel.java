package ru.recoin.implement.features.modules.misc;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Formatting;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class AutoDuel extends Module {
    private static final Pattern PLAYER_NAME = Pattern.compile("^\\w{3,16}$");
    private final SelectSetting mode = new SelectSetting("Mode", "Duel kit")
            .value("Ball", "Shield", "Spikes", "Netherite", "CheatParadise", "Bow", "Classic", "Totems", "NoDebuff")
            .selected("Ball");
    private final BindSetting disableBind = new BindSetting("Disable Key", "Disable AutoDuel");
    private final transient List<String> challenged = new ArrayList<>();
    private final transient StopWatch timer = new StopWatch();
    private transient int nextPlayer;

    public AutoDuel() {
        super("AutoDuel", "Auto Duel", ModuleCategory.MISC);
        setup(mode, disableBind);
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isReceive() || !(event.getPacket() instanceof GameMessageS2CPacket packet)) return;
        String text = normalize(packet.content().getString());
        if (text.isEmpty() || text.contains("начало") && text.contains("через") && text.contains("секунд")) {
            mc.execute(() -> setState(false));
        }
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (disableBind.getKey() != -1 && event.isKeyDown(disableBind.getKey())) setState(false);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.getNetworkHandler() == null || mc.interactionManager == null) return;
        List<String> players = mc.getNetworkHandler().getPlayerList().stream()
                .map(entry -> entry.getProfile().name()).filter(name -> PLAYER_NAME.matcher(name).matches()).toList();
        if (timer.finished(800L * Math.max(1, players.size()))) {
            challenged.clear();
            nextPlayer = 0;
            timer.reset();
        }
        if (!players.isEmpty() && timer.finished(1000L)) {
            if (nextPlayer >= players.size()) nextPlayer = 0;
            String name = players.get(nextPlayer++);
            if (!challenged.contains(name) && !name.equals(mc.player.getGameProfile().name())) {
                mc.getNetworkHandler().sendChatCommand("duel " + name);
                challenged.add(name);
            }
            timer.reset();
        }
        if (mc.currentScreen instanceof HandledScreen<?> screen
                && screen.getScreenHandler() instanceof GenericContainerScreenHandler handler) {
            String title = normalize(screen.getTitle().getString());
            int slot = title.contains("выбор набора (1/1)") ? Kit.valueOf(mode.getSelected()).ordinal()
                    : title.contains("настройка поединка") ? 0 : -1;
            if (slot >= 0 && timer.finished(150L)) {
                mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
                timer.reset();
            }
        }
    }

    private static String normalize(String text) {
        if (text == null) return "";
        String stripped = Formatting.strip(text);
        return (stripped == null ? text : stripped).toLowerCase();
    }

    private enum Kit {
        Shield, Spikes, Bow, Totems, NoDebuff, Ball, Classic, CheatParadise, Netherite
    }
}
