package ru.recoin.implement.features.commands.defaults;

import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.ICommand;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.exception.CommandNotFoundException;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;
import ru.recoin.core.Main;
import ru.recoin.implement.features.commands.manager.CommandRepository;

import java.util.List;
import java.util.stream.Stream;

import static ru.recoin.api.feature.command.IBaritoneChatControl.FORCE_COMMAND_PREFIX;

public class HelpCommand extends Command {
    private final Main main;

    protected HelpCommand(Main main) {
        super("help");
        this.main = main;
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        args.requireMax(1);
        CommandRepository repository = main.getCommandRepository();
        if (!args.hasAny()) {
            logDirect(Text.literal("Все команды клиента:").formatted(Formatting.WHITE));
            repository.getRegistry().descendingStream()
                    .filter(command -> !command.hiddenFromHelp())
                    .forEach(command -> logDirect(commandLine(label, command)));
            return;
        }

        String commandName = args.getString().toLowerCase();
        ICommand command = repository.getCommand(commandName);
        if (command == null) throw new CommandNotFoundException(commandName);
        logDirect(Text.literal(String.join("/", command.getNames())).formatted(Formatting.WHITE));
        command.getLongDesc().forEach(line -> logDirect(Text.literal(line).formatted(Formatting.GRAY)));
    }

    private MutableText commandLine(String label, ICommand command) {
        String names = String.join("/", command.getNames());
        MutableText hover = Text.literal(names + "\n" + command.getShortDesc()
                + "\n\nНажмите, чтобы открыть подробную справку.");
        MutableText line = Text.literal("." + names).formatted(Formatting.WHITE)
                .append(Text.literal(" — " + command.getShortDesc()).formatted(Formatting.GRAY));
        return line.styled(style -> style
                .withHoverEvent(new HoverEvent.ShowText(hover))
                .withClickEvent(new ClickEvent.RunCommand(
                        FORCE_COMMAND_PREFIX + label + " " + command.getNames().getFirst())));
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) throws CommandException {
        if (args.hasExactlyOne()) {
            return new TabCompleteHelper()
                    .addCommands(Main.getInstance().getCommandRepository())
                    .filterPrefix(args.getString())
                    .stream();
        }
        return Stream.empty();
    }

    @Override
    public String getShortDesc() {
        return "Показывает все команды клиента";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of(
                "Показывает список всех доступных команд.",
                ".help — показать все команды",
                ".help <команда> — подробная справка"
        );
    }
}
