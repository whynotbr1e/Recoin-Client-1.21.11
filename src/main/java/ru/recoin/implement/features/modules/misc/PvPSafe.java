package ru.recoin.implement.features.modules.misc;

import net.minecraft.text.Text;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.chat.ChatCommandEvent;
import ru.recoin.implement.events.chat.ChatEvent;
import ru.recoin.implement.features.commands.CommandDispatcher;

import java.util.regex.Pattern;

public class PvPSafe extends Module {
    private static final Pattern HUB_COMMAND_PATTERN = Pattern.compile(
            "^(hub|lobby|quit|exit)(\\s.*)?$", Pattern.CASE_INSENSITIVE
    );
    private static final Pattern ANARCHY_COMMAND_PATTERN = Pattern.compile(
            "^an(archy)?(\\s*\\d+)(\\s.*)?$", Pattern.CASE_INSENSITIVE
    );

    private long lastWarning;

    public static PvPSafe getInstance() {
        return Instance.get(PvPSafe.class);
    }

    public PvPSafe() {
        super("PvPSafe", "PvP Safe", ModuleCategory.MISC);
    }

    @EventHandler(Priority.HIGH)
    public void onChat(ChatEvent event) {
        if (mc.player == null || !ServerUtil.inPvp()) return;

        String msg = event.getMessage() == null ? "" : event.getMessage().trim();
        String prefix = CommandDispatcher.prefix;
        if (msg.startsWith(prefix)) {
            String sub = msg.substring(prefix.length()).trim().toLowerCase();
            if (sub.equals("rct") || sub.startsWith("rct ")) {
                event.cancel();
                warnBlocked();
            }
        }
    }

    @EventHandler
    public void onChatCommand(ChatCommandEvent event) {
        if (mc.player == null || !ServerUtil.inPvp()) return;

        String command = event.getCommand() == null ? "" : event.getCommand().trim();
        if (isBlockedCommand(command)) {
            event.cancel();
            warnBlocked();
        }
    }

    private boolean isBlockedCommand(String command) {
        return HUB_COMMAND_PATTERN.matcher(command).matches()
                || ANARCHY_COMMAND_PATTERN.matcher(command).matches();
    }

    public boolean shouldDisableDisconnectButton() {
        return isState() && ServerUtil.inPvp();
    }

    public void warnBlocked() {
        long now = System.currentTimeMillis();
        if (now - lastWarning < 1000L) return;

        lastWarning = now;
        logDirect(Text.literal("Команда заблокирована до окончания PvP."));
    }
}
