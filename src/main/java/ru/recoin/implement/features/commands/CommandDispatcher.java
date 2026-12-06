
package ru.recoin.implement.features.commands;

import net.minecraft.util.Pair;
import ru.recoin.core.Main;
import ru.recoin.api.feature.command.argument.ICommandArgument;
import ru.recoin.api.feature.command.exception.CommandNotEnoughArgumentsException;
import ru.recoin.api.feature.command.exception.CommandNotFoundException;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;
import ru.recoin.api.feature.command.manager.ICommandManager;
import ru.recoin.api.event.EventManager;
import ru.recoin.api.event.EventHandler;
import ru.recoin.implement.events.chat.ChatEvent;
import ru.recoin.implement.events.chat.ChatCommandEvent;
import ru.recoin.implement.events.chat.TabCompleteEvent;
import ru.recoin.common.QuickLogger;
import ru.recoin.implement.features.modules.misc.SelfDestruct;
import ru.recoin.implement.features.commands.argument.ArgConsumer;
import ru.recoin.implement.features.commands.argument.CommandArguments;
import ru.recoin.implement.features.commands.manager.CommandRepository;
import java.util.List;
import java.util.stream.Stream;

import static ru.recoin.api.feature.command.IBaritoneChatControl.FORCE_COMMAND_PREFIX;

public class CommandDispatcher implements QuickLogger {
    private final ICommandManager manager;
    public static final String DEFAULT_PREFIX = ".";
    public static String prefix = DEFAULT_PREFIX;

    public CommandDispatcher(EventManager eventManager) {
        this.manager = Main.getInstance().getCommandRepository();
        eventManager.register(this);
    }

    @EventHandler
    public void onChat(ChatEvent event) {
        if (event.isCancelled() || SelfDestruct.isLocked()) {
            return;
        }

        String msg = event.getMessage();

        boolean forceRun = msg.startsWith(FORCE_COMMAND_PREFIX);
        String commandPrefix = msg.startsWith(prefix)
                ? prefix
                : (!DEFAULT_PREFIX.equals(prefix) && msg.startsWith(DEFAULT_PREFIX) ? DEFAULT_PREFIX : null);
        if (commandPrefix != null || forceRun) {
            event.cancel();
            String commandStr = msg.substring(forceRun ? FORCE_COMMAND_PREFIX.length() : commandPrefix.length());
            if (!runCommand(commandStr) && !commandStr.trim().isEmpty()) {
                new CommandNotFoundException(CommandRepository.expand(commandStr).getLeft()).handle(null, null);
            }
        }
    }

    public boolean runCommand(String msg) {
        if (SelfDestruct.isLocked()) return false;
        if (msg.isEmpty()) {
            return this.runCommand("help");
        }
        Pair<String, List<ICommandArgument>> pair = CommandRepository.expand(msg);
        String command = pair.getLeft();
        String rest = msg.substring(pair.getLeft().length());
        ArgConsumer argc = new ArgConsumer(this.manager, pair.getRight());

        return this.manager.execute(pair);
    }

    @EventHandler(ru.recoin.api.event.types.Priority.HIGHEST)
    public void onIrcTagClick(ChatCommandEvent event) {
        String command = event.getCommand();
        if (!command.startsWith("recoin:irc-tag ")) return;
        event.cancel();
        if (!SelfDestruct.isLocked()) runCommand("irc tags " + command.substring("recoin:irc-tag ".length()).strip());
    }

    @EventHandler
    public void onTabComplete(TabCompleteEvent event) {
        if (SelfDestruct.isLocked()) {
            event.cancel();
            event.completions = new String[0];
            return;
        }

        String eventPrefix = event.prefix;
        String commandPrefix = eventPrefix.startsWith(prefix)
                ? prefix
                : (!DEFAULT_PREFIX.equals(prefix) && eventPrefix.startsWith(DEFAULT_PREFIX) ? DEFAULT_PREFIX : null);
        if (commandPrefix == null) {
            return;
        }

        String msg = eventPrefix.substring(commandPrefix.length());
        List<ICommandArgument> args = CommandArguments.from(msg, true);
        Stream<String> stream = tabComplete(msg);
        if (args.size() == 1) {
            stream = stream.map(x -> commandPrefix + x);
        }
        event.completions = stream.toArray(String[]::new);
    }

    public Stream<String> tabComplete(String msg) {
        try {
            List<ICommandArgument> args = CommandArguments.from(msg, true);
            ArgConsumer argc = new ArgConsumer(this.manager, args);
            if (argc.hasAtMost(2)) {
                if (argc.hasExactly(1)) {
                    return new TabCompleteHelper()
                            .addCommands(this.manager)
                            .filterPrefix(argc.getString())
                            .stream();
                }

            }
            return this.manager.tabComplete(msg);
        } catch (CommandNotEnoughArgumentsException ignored) {
            return Stream.empty();
        }
    }
}
