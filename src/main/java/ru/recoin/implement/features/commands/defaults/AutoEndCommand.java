package ru.recoin.implement.features.commands.defaults;

import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.implement.features.modules.misc.AutoEnd;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class AutoEndCommand extends Command {
    public AutoEndCommand() {
        super("autoend");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        AutoEnd module = AutoEnd.getInstance();
        if (module == null) {
            logDirect("[AutoEnd] Модуль не загружен", Formatting.RED);
            return;
        }
        if (!args.hasAny()) {
            printUsage(module);
            return;
        }

        String action = args.getString().toLowerCase(Locale.ROOT);
        switch (action) {
            case "add" -> {
                args.requireMin(1);
                int first = parse(args.getString());
                if (args.hasAny()) {
                    int second = parse(args.getString());
                    args.requireExactly(0);
                    if (!module.configure(first, second)) {
                        logDirect("[AutoEnd] Нужны две разные анархии от 101 до 905", Formatting.RED);
                        return;
                    }
                    logDirect("[AutoEnd] Основная анархия: " + first + ", Энд-анархия: " + second,
                            Formatting.GREEN);
                    return;
                }
                int added = module.addAnarchy(first);
                if (added == 1) {
                    logDirect("[AutoEnd] Добавлена основная анархия: " + first, Formatting.GREEN);
                } else if (added == 2) {
                    logDirect("[AutoEnd] Добавлена Энд-анархия: " + first, Formatting.GREEN);
                } else {
                    logDirect("[AutoEnd] Номер должен быть 101–905; если обе анархии уже заданы, укажи их сразу двумя числами",
                            Formatting.RED);
                }
            }
            case "start" -> {
                args.requireExactly(0);
                module.setState(true);
                logDirect("[AutoEnd] Запущен: " + module.status(), Formatting.GREEN);
            }
            case "stop" -> {
                args.requireExactly(0);
                module.setState(false);
                logDirect("[AutoEnd] Остановлен", Formatting.YELLOW);
            }
            case "status" -> {
                args.requireExactly(0);
                logDirect("[AutoEnd] " + module.status()
                        + ", модуль=" + (module.isState() ? "включён" : "выключен"));
            }
            default -> printUsage(module);
        }
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) throws CommandException {
        if (!args.hasAny()) return Stream.of("add", "start", "stop", "status");
        String value = args.getString().toLowerCase(Locale.ROOT);
        if (!args.hasAny()) {
            return Stream.of("add", "start", "stop", "status")
                    .filter(action -> action.startsWith(value));
        }
        return Stream.empty();
    }

    private void printUsage(AutoEnd module) {
        logDirect("[AutoEnd] .autoend add <номер> или .autoend add <основная> <энд>");
        logDirect("[AutoEnd] .autoend start | stop | status");
        logDirect("[AutoEnd] Диапазон анархий: 101–905. Сейчас: " + module.status(), Formatting.GRAY);
    }

    private int parse(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    @Override
    public String getShortDesc() {
        return "Настраивает две анархии и управляет автоматическим лутом Энда";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of(
                "> autoend add <основная анархия> <энд-анархия>",
                "> autoend add <номер> — добавить сначала основную, затем Энд-анархию",
                "> autoend start — запустить цикл",
                "> autoend stop — остановить цикл",
                "> autoend status — показать состояние"
        );
    }
}
