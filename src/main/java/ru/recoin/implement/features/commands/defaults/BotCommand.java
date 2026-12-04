package ru.recoin.implement.features.commands.defaults;

import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;
import ru.recoin.common.util.bot.BotSession;
import ru.recoin.common.util.bot.BotSessions;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class BotCommand extends Command {
    private static final List<String> ACTIONS = List.of("connect", "switch", "remove", "say", "module", "list");

    public BotCommand() {
        super("bot");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        if (!args.hasAny()) {
            printUsage();
            return;
        }
        String action = args.getString().toLowerCase(Locale.ROOT);
        switch (action) {
            case "connect" -> {
                args.requireExactly(2);
                String name = args.getString();
                String address = args.getString();
                String error = BotSessions.connect(name, address);
                if (error != null) logDirect("[Bots] " + error, Formatting.RED);
                else logDirect("[Bots] Подключаю " + name + " к " + address);
            }
            case "switch" -> {
                args.requireExactly(1);
                BotSession session = session(args.getString());
                if (session == null) return;
                if (!BotSessions.switchTo(session)) logDirect("[Bots] Нельзя переключиться на " + session.getName(), Formatting.RED);
            }
            case "remove" -> {
                args.requireExactly(1);
                BotSession session = session(args.getString());
                if (session == null) return;
                ru.recoin.common.util.bot.BotPreferences.pauseReconnect(session.getName(), true);
                BotSessions.disconnect(session);
                logDirect("[Bots] " + session.getName() + " отключается");
            }
            case "say" -> {
                args.requireMin(2);
                BotSession session = session(args.getString());
                if (session == null) return;
                BotSessions.sendChat(session, args.rawRest());
            }
            case "module" -> {
                args.requireMin(2);
                args.requireMax(3);
                BotSession session = session(args.getString());
                if (session == null) return;
                String module = args.getString();
                if (!BotSessions.botModules().contains(module)) {
                    logDirect("[Bots] Можно: " + String.join(", ", BotSessions.botModules()), Formatting.RED);
                    return;
                }
                boolean enable = args.hasAny() ? args.getString().equalsIgnoreCase("on") : !BotSessions.isModuleEnabled(session, module);
                BotSessions.setModule(session, module, enable);
                logDirect("[Bots] " + module + (enable ? " включён" : " выключен") + " у " + session.getName());
            }
            case "list" -> {
                args.requireExactly(0);
                List<BotSession> sessions = BotSessions.sessions();
                if (sessions.isEmpty()) logDirect("[Bots] Аккаунтов нет");
                for (BotSession session : sessions) {
                    logDirect("[Bots] " + session.getName() + (session.isActive() ? " (управляешь)" : "") + " — "
                            + session.getAddress() + ", " + session.getState().name().toLowerCase(Locale.ROOT));
                }
            }
            default -> printUsage();
        }
    }

    private BotSession session(String name) {
        BotSession session = BotSessions.find(name);
        if (session == null) logDirect("[Bots] Нет аккаунта " + name, Formatting.RED);
        return session;
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) throws CommandException {
        if (!args.hasAny()) return ACTIONS.stream();
        String action = args.getString().toLowerCase(Locale.ROOT);
        if (!args.hasAny()) {
            return new TabCompleteHelper().append(ACTIONS.toArray(String[]::new)).filterPrefix(action).stream();
        }
        if (action.equals("connect")) return Stream.empty();
        String first = args.getString();
        if (!args.hasAny()) {
            return BotSessions.sessions().stream().map(BotSession::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(first.toLowerCase(Locale.ROOT)));
        }
        if (action.equals("module")) {
            String second = args.getString();
            if (!args.hasAny()) return BotSessions.botModules().stream().filter(name -> name.startsWith(second));
            return Stream.of("on", "off");
        }
        return Stream.empty();
    }

    private void printUsage() {
        logDirect("[Bots] connect <ник> <ip> | switch <ник> | remove <ник> | say <ник> <текст>");
        logDirect("[Bots] module <ник> <модуль> [on/off] | list");
    }

    @Override
    public String getShortDesc() {
        return "Дополнительные аккаунты: подключение, переключение, модули";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of(
                "Подключает ещё аккаунты к серверам и переключает управление между ними.",
                "> bot connect <ник> <ip>",
                "> bot switch <ник>",
                "> bot module <ник> AutoWarden on",
                "> bot say <ник> <сообщение>",
                "> bot list"
        );
    }
}
