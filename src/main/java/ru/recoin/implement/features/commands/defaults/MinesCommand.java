package ru.recoin.implement.features.commands.defaults;

import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.implement.screens.menu.TelegramEventsService;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class MinesCommand extends Command {
    private static final List<String> ACTIONS = List.of("status", "list");

    public MinesCommand() {
        super("mines");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        var service = TelegramEventsService.getInstance();
        service.ensureStarted();
        var feed = service.getMines();
        if (!feed.fresh()) {
            logDirect(!service.firstPollComplete() || service.isConnected() && feed.error().isEmpty() && feed.updatedAtMs() == 0
                    ? "Жду список шахт от моста…" : "Нет свежих данных шахт. Проверьте start.bat", Formatting.YELLOW);
            return;
        }
        if (args.hasAny() && "list".equalsIgnoreCase(args.getString())) {
            for (var mine : feed.mines()) {
                long left = Math.max(0, mine.leftMillis() / 1000);
                logDirect("Анархия " + mine.anarchy() + " — " + (mine.level() == null ? "?" : mine.level())
                        + ", через " + left / 60 + ":" + String.format("%02d", left % 60), Formatting.GRAY);
            }
        } else {
            logDirect("Шахт: " + feed.mines().size() + ", обновлено "
                    + (System.currentTimeMillis() - feed.updatedAtMs()) / 1000 + " с назад", Formatting.GRAY);
        }
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) throws CommandException {
        if (!args.hasAny()) return ACTIONS.stream();
        String prefix = args.getString().toLowerCase(Locale.ROOT);
        return args.hasAny() ? Stream.empty() : ACTIONS.stream().filter(action -> action.startsWith(prefix));
    }

    @Override
    public String getShortDesc() {
        return "Шахты SpookyTime из Telegram для AutoMine";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of(".mines list — шахты SpookyTime", ".mines status — состояние данных из start.bat");
    }
}
