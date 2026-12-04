package ru.recoin.implement.features.commands.defaults;

import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.implement.features.modules.misc.TelegramAPI;

import java.util.List;
import java.util.stream.Stream;

public final class TokenCommand extends Command {
    public TokenCommand() {
        super("token");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        String value = args.rawRest().trim();
        if ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'"))) {
            value = value.length() > 1 ? value.substring(1, value.length() - 1).trim() : "";
        }
        if (value.isEmpty()) {
            logDirect("Использование: .token \"токен от BotFather\"", Formatting.GRAY);
            return;
        }

        TelegramAPI telegram = TelegramAPI.getInstance();
        if (telegram == null) {
            logDirect("TelegramAPI не загружен", Formatting.RED);
            return;
        }
        telegram.setBotToken(value);
        logDirect("Bot Token сохранён. Теперь можно включить Telegram API.", Formatting.GREEN);
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) {
        return Stream.empty();
    }

    @Override
    public String getShortDesc() {
        return "Устанавливает токен Telegram-бота";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of("Использование:", "> token \"токен от BotFather\"");
    }
}
