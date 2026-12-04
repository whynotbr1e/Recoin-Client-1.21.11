package ru.recoin.api.feature.command.datatypes;

import ru.recoin.api.feature.command.argument.ICommandArgument;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.exception.CommandInvalidTypeException;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

public enum BoxColorDataType implements IDatatypeFor<Integer> {
    INSTANCE;

    private static final Map<String, Integer> COLORS = new LinkedHashMap<>();

    static {
        add("красный", "red", 0xFFFF0000);
        add("зеленый", "green", 0xFF00FF00);
        add("синий", "blue", 0xFF0000FF);
        add("голубой", "cyan", 0xFF00FFFF);
        add("желтый", "yellow", 0xFFFFFF00);
        add("оранжевый", "orange", 0xFFFF8000);
        add("фиолетовый", "purple", 0xFFAA55FF);
        add("розовый", "pink", 0xFFFF55AA);
        add("белый", "white", 0xFFFFFFFF);
        add("черный", "black", 0xFF000000);
        add("серый", "gray", 0xFF808080);
        COLORS.put("grey", 0xFF808080);
    }

    private static void add(String russian, String english, int color) {
        COLORS.put(russian, color);
        COLORS.put(english, color);
    }

    @Override
    public Stream<String> tabComplete(IDatatypeContext context) throws CommandException {
        String prefix = context.getConsumer().getString();
        return new TabCompleteHelper()
                .append(COLORS.keySet().stream().filter(name -> !name.matches("[a-z]+")))
                .filterPrefix(prefix)
                .sortAlphabetically()
                .stream();
    }

    @Override
    public Integer get(IDatatypeContext context) throws CommandException {
        ICommandArgument argument = context.getConsumer().get();
        String value = normalize(argument.getValue());
        Integer color = COLORS.get(value);
        if (color != null) {
            return color;
        }

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new CommandInvalidTypeException(
                    argument,
                    "название цвета",
                    argument.getValue(),
                    exception
            );
        }
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replace('ё', 'е');
    }
}
