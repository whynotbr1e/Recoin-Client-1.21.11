package ru.recoin.implement.features.commands.defaults;

import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.datatypes.TabPlayerDataType;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;
import ru.recoin.api.repository.staff.StaffRegistry;
import ru.recoin.api.file.exception.FileSaveException;
import ru.recoin.core.Main;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class StaffCommand extends Command {
    public StaffCommand() {
        super("staff");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        String action = args.hasAny() ? args.getString().toLowerCase(Locale.ROOT) : "list";
        switch (action) {
            case "add" -> {
                args.requireExactly(1);
                String name = args.getString().trim();
                if (!name.matches("[A-Za-z0-9_]{3,16}")) {
                    logDirect("Некорректный ник: " + name, Formatting.RED);
                } else if (StaffRegistry.add(name)) {
                    logDirect("Стафф добавлен: " + name);
                    saveStaff();
                } else {
                    logDirect(name + " уже есть в списке стаффа", Formatting.RED);
                }
            }
            case "remove" -> {
                args.requireExactly(1);
                String name = args.getString().trim();
                if (StaffRegistry.remove(name)) {
                    logDirect("Стафф удалён: " + name);
                    saveStaff();
                } else {
                    logDirect(name + " не найден в списке стаффа", Formatting.RED);
                }
            }
            case "clear" -> {
                args.requireExactly(0);
                StaffRegistry.clear();
                logDirect("Список стаффа очищен.");
                saveStaff();
            }
            case "list" -> {
                args.requireExactly(0);
                logDirect(StaffRegistry.names().isEmpty()
                        ? "Список стаффа пуст"
                        : "Стафф: " + String.join(", ", StaffRegistry.names()));
            }
            default -> logDirect("Использование: .staff add/remove <ник>, .staff list, .staff clear", Formatting.RED);
        }
    }

    private void saveStaff() {
        try {
            Main.getInstance().getFileController().saveClientFile("staff");
        } catch (FileSaveException e) {
            logDirect("Не удалось сохранить список стаффа: " + e.getMessage(), Formatting.RED);
        }
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) throws CommandException {
        if (!args.hasAny()) return Stream.of("add", "remove", "list", "clear");
        String action = args.getString();
        if (args.hasExactlyOne()) {
            if (action.equalsIgnoreCase("add")) {
                return args.tabCompleteDatatype(TabPlayerDataType.INSTANCE);
            }
            if (action.equalsIgnoreCase("remove")) {
                return new TabCompleteHelper()
                        .append(StaffRegistry.names().stream())
                        .filterPrefix(args.getString())
                        .sortAlphabetically()
                        .stream();
            }
        }
        if (args.hasAny()) return Stream.empty();
        return new TabCompleteHelper()
                .prepend("add", "remove", "list", "clear")
                .filterPrefix(action)
                .stream();
    }

    @Override
    public String getShortDesc() {
        return "Управление списком стаффа";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of(".staff add <ник> — добавить стаффа", ".staff remove <ник> — удалить стаффа",
                ".staff list — показать список", ".staff clear — очистить список");
    }
}
