package ru.recoin.implement.features.commands.defaults;

import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.implement.features.modules.misc.AutoWarden;
import ru.recoin.implement.features.modules.misc.WardenFarmBase;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.stream.Stream;

public final class WardenCommand extends Command {
    private final String label;
    private final String moduleName;
    private final Supplier<? extends WardenFarmBase> module;

    public WardenCommand() { this("warden", "AutoWarden", AutoWarden::getInstance); }

    public WardenCommand(String label, String moduleName, Supplier<? extends WardenFarmBase> module) {
        super(label);
        this.label = label;
        this.moduleName = moduleName;
        this.module = module;
    }

    private boolean orderedRoute() { return moduleName.equals("AutoWarden"); }

    private List<String> actions() {
        return orderedRoute() ? List.of("add", "remove", "list", "clear", "supply", "loot", "chests", "forget") :List.of("base", "add", "remove", "list", "clear");
    }

    @Override
    public void execute(String command, IArgConsumer args) throws CommandException {
        WardenFarmBase target = module.get();
        if (target == null) { logDirect("[" + moduleName + "] Модуль не загружен.", Formatting.RED); return; }
        if (!args.hasAny()) { usage(); return; }
        String action = args.getString().toLowerCase(Locale.ROOT);
        if (!actions().contains(action)) { usage(); return; }
        switch (action) {
            case "add" -> {
                args.requireExactly(1);
                int anarchy = number(args.getString());
                List<Integer> current = target.getAnarchies();
                if (anarchy < 1 || anarchy > 999) logDirect("Анархия должна быть от 1 до 999.", Formatting.RED);
                else if (current.contains(anarchy)) logDirect("Анархия " + anarchy + " уже добавлена.", Formatting.YELLOW);
                else if (current.size() >= (orderedRoute() ? 2 : 10)) {
                    logDirect(orderedRoute() ? "База и фарм уже заданы. Измени список через .warden remove или .warden clear." : "Можно добавить максимум 10 анархий.", Formatting.RED);
                } else if (target.addAnarchy(anarchy)) {
                    String role = orderedRoute() ? (target.getAnarchies().size() == 1 ? "База: " : "Фарм: ") : "Добавлена анархия ";
                    logDirect(role + anarchy + ".", Formatting.GREEN);
                }
            }
            case "remove" -> {
                args.requireExactly(1);
                int anarchy = number(args.getString());
                if (target.removeAnarchy(anarchy)) logDirect("Анархия " + anarchy + " удалена.", Formatting.GREEN);
                else logDirect("Анархия не найдена.", Formatting.RED);
            }
            case "clear" -> {
                args.requireExactly(0);
                target.clearAnarchies();
                logDirect("Список анархий очищен.", Formatting.GREEN);
            }
            case "list" -> {
                args.requireExactly(0);
                List<Integer> values = target.getAnarchies();
                if (values.isEmpty()) logDirect("Список анархий пуст.");
                else if (orderedRoute()) {
                    logDirect("База: " + values.getFirst());
                    logDirect(values.size() > 1 ? "Фарм: " + values.get(1) : "Фарм не задан: .warden add <анархия>");
                } else logDirect("Анархии: " + values);
            }
            case "supply", "loot" -> {
                args.requireExactly(0);
                if (target instanceof AutoWarden warden) logDirect(warden.markChest(action.equals("supply")));
            }
            case "chests" -> {
                args.requireExactly(0);
                if (target instanceof AutoWarden warden) logDirect(warden.chestMemoryInfo());
            }
            case "forget" -> {
                args.requireExactly(0);
                if (target instanceof AutoWarden warden) {
                    warden.forgetChests();
                    logDirect("Сундуки забыты.", Formatting.GREEN);
                }
            }
            case "base" -> {
                args.requireExactly(1);
                int anarchy = number(args.getString());
                if (anarchy < 1 || anarchy > 999) logDirect("Анархия должна быть от 1 до 999.", Formatting.RED);
                else if (target.setBaseAnarchy(anarchy)) logDirect("База " + moduleName + ": " + anarchy, Formatting.GREEN);
                else logDirect("Не удалось выбрать базу.", Formatting.RED);
            }
        }
    }

    @Override
    public Stream<String> tabComplete(String command, IArgConsumer args) throws CommandException {
        if (!args.hasAny()) return actions().stream();
        String prefix = args.getString().toLowerCase(Locale.ROOT);
        return args.hasAny() ? Stream.empty() : actions().stream().filter(action -> action.startsWith(prefix));
    }

    private void usage() {
        logDirect("." + label + " <" + String.join("|", actions()) + ">");
        if (orderedRoute()) logDirect("Первый add — база, второй add — фарм.");
    }

    private int number(String value) {
        try { return Integer.parseInt(value); }
        catch (NumberFormatException ignored) { return -1; }
    }

    @Override
    public String getShortDesc() { return "Настраивает анархии для " + moduleName; }

    @Override
    public List<String> getLongDesc() {
        return orderedRoute()
                ? List.of("Первый .warden add <анархия> — база.", "Второй .warden add <анархия> — фарм.", ".warden remove <анархия> | list | clear",
                        ".warden supply — запомнить сундук расходников под прицелом, .warden loot — сундук выгрузки.",
                        ".warden chests — показать сундуки, .warden forget — забыть.")
                : List.of("." + label + " <base|add|remove|list|clear>");
    }
}