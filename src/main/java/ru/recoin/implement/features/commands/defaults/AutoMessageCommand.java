package ru.recoin.implement.features.commands.defaults;

import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.implement.features.modules.misc.AutoMessage;

import java.util.List;
import java.util.stream.Stream;

public final class AutoMessageCommand extends Command {
    private static final int MAX_MESSAGE_LENGTH = 256;

    public AutoMessageCommand() {
        super("automessage");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        AutoMessage autoMessage = AutoMessage.getInstance();
        if (autoMessage == null) {
            logDirect("[AutoMessage] Модуль не загружен", Formatting.RED);
            return;
        }

        String message = unwrapQuotes(args.rawRest().trim());
        if (message.isEmpty()) {
            String current = autoMessage.getMessage();
            logDirect("Использование: .AutoMessage <текст>", Formatting.GRAY);
            if (!current.isBlank()) {
                logDirect("Текущий текст: " + current, Formatting.WHITE);
            }
            return;
        }
        if (message.length() > MAX_MESSAGE_LENGTH) {
            logDirect("[AutoMessage] Максимальная длина — " + MAX_MESSAGE_LENGTH + " символов", Formatting.RED);
            return;
        }

        autoMessage.setMessage(message);
        logDirect("[AutoMessage] Текст сохранён: " + message, Formatting.GREEN);
    }

    private String unwrapQuotes(String value) {
        if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1).trim();
        }
        return value;
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) {
        return Stream.empty();
    }

    @Override
    public String getShortDesc() {
        return "Сохраняет личное сообщение после убийства для AutoMessage";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of("> AutoMessage <текст> — сохранить сообщение для /msg после убийства видимого игрока в незеритовой броне");
    }
}
