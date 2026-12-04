package ru.recoin.implement.features.commands.defaults;

import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.common.util.session.SharedSession;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class SessionCommand extends Command {
    private static final String USAGE = "Использование: .session <start [порт] [пароль]|stop|take|give|status>";
    private static final int DEFAULT_PORT = 25570;

    public SessionCommand() {
        super("session", "share");
    }

    @Override
    public void execute(String label, IArgConsumer args) {
        String raw = args.rawRest().trim();
        if (raw.isEmpty()) {
            logDirect(USAGE, Formatting.GRAY);
            return;
        }
        String[] split = raw.split("\\s+");
        String result = switch (split[0].toLowerCase(Locale.ROOT)) {
            case "start" -> {
                int port = DEFAULT_PORT;
                if (split.length > 1) {
                    try {
                        port = Integer.parseInt(split[1]);
                    } catch (NumberFormatException e) {
                        yield "Порт должен быть числом";
                    }
                    if (port < 1 || port > 65535) yield "Порт должен быть от 1 до 65535";
                }
                yield SharedSession.start(port, split.length > 2 ? split[2] : "");
            }
            case "stop" -> SharedSession.stop();
            case "take" -> SharedSession.take();
            case "give" -> SharedSession.give();
            case "status" -> SharedSession.status();
            default -> USAGE;
        };
        logDirect(result, Formatting.LIGHT_PURPLE);
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) {
        String trimmed = args.rawRest().stripLeading();
        if (trimmed.contains(" ")) return Stream.empty();
        String prefix = trimmed.toLowerCase(Locale.ROOT);
        return Stream.of("start", "stop", "take", "give", "status").filter(value -> value.startsWith(prefix));
    }

    @Override
    public String getShortDesc() {
        return "Общая сессия: друг заходит по твоему IP и видит твой мир";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of(
                "> session start [порт] [пароль] — открыть сессию (порт по умолчанию " + DEFAULT_PORT + ", пароль = ник друга)",
                "> session stop — закрыть сессию",
                "> session give — передать управление другу",
                "> session take — забрать управление",
                "> session status — показать состояние",
                "Друг в чате: !take — взять управление, !give — вернуть"
        );
    }
}
