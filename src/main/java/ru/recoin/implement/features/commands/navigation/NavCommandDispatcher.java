package ru.recoin.implement.features.commands.navigation;

import net.minecraft.text.Text;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.events.chat.ChatEvent;
import ru.recoin.implement.events.chat.TabCompleteEvent;
import ru.recoin.implement.features.modules.misc.SelfDestruct;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class NavCommandDispatcher implements QuickImports {
    public static final String PREFIX = "#";
    private static final List<NavChatCommand> COMMANDS = new ArrayList<>();

    public NavCommandDispatcher(EventManager eventManager) {
        if (COMMANDS.isEmpty()) {
            COMMANDS.add(new BaritoneCommand());
            COMMANDS.add(new GotoCommand());
            COMMANDS.add(new MineCommand());
            COMMANDS.add(new NukerCommand());
        }
        eventManager.register(this);
    }

    static NavChatCommand find(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (NavChatCommand command : COMMANDS) {
            if (command.getNames().contains(lower)) return command;
        }
        return null;
    }

    @EventHandler
    public void onChat(ChatEvent event) {
        if (event.isCancelled() || SelfDestruct.isLocked()) return;
        String msg = event.getMessage();
        if (!msg.startsWith(PREFIX)) return;
        event.cancel();
        String raw = msg.substring(PREFIX.length()).trim();
        if (raw.isEmpty()) {
            printHelp();
            return;
        }
        String[] parts = raw.split("\\s+");
        NavChatCommand command = find(parts[0]);
        if (command == null) {
            send("§9[Baritone] §cНеизвестная команда: §f" + parts[0]);
            printHelp();
            return;
        }
        command.run(Arrays.copyOfRange(parts, 1, parts.length));
    }

    @EventHandler
    public void onTabComplete(TabCompleteEvent event) {
        if (SelfDestruct.isLocked() || !event.prefix.startsWith(PREFIX)) return;
        String raw = event.prefix.substring(PREFIX.length()).stripLeading();
        List<String> parts = new ArrayList<>(List.of(raw.isEmpty() ? new String[0] : raw.split("\\s+")));
        if (raw.isEmpty() || Character.isWhitespace(raw.charAt(raw.length() - 1))) {
            parts.add("");
        }
        String last = parts.get(parts.size() - 1).toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        if (parts.size() == 1) {
            for (NavChatCommand command : COMMANDS) {
                for (String name : command.getNames()) {
                    if (name.startsWith(last)) result.add(PREFIX + name);
                }
            }
        } else {
            NavChatCommand command = find(parts.get(0));
            if (command != null) {
                String[] args = parts.subList(1, parts.size()).toArray(String[]::new);
                for (String value : command.complete(args)) {
                    if (value.toLowerCase(Locale.ROOT).startsWith(last)) result.add(value);
                }
            }
        }
        event.completions = result.toArray(String[]::new);
    }

    private void printHelp() {
        send("§9[Baritone] §fКоманды:");
        for (NavChatCommand command : COMMANDS) {
            send(" §b" + command.getUsage() + " §7— §f" + command.getDescription());
        }
    }

    private void send(String message) {
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal(message), false);
        }
    }
}
