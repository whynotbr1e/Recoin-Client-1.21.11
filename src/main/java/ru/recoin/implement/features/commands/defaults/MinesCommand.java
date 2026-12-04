package ru.recoin.implement.features.commands.defaults;

import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.common.util.britva.SpookyMinesFeed;
import ru.recoin.implement.features.modules.misc.AutoMine;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class MinesCommand extends Command {
    private static final List<String> ACTIONS = List.of("login", "code", "password", "status", "list", "logout");

    public MinesCommand() {
        super("mines");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        SpookyMinesFeed feed = SpookyMinesFeed.getInstance();
        String action = args.hasAny() ? args.getString().toLowerCase(Locale.ROOT) : "status";
        switch (action) {
            case "login" -> {
                AutoMine module = AutoMine.getInstance();
                if (module == null) {
                    logDirect("AutoMine не загружен", Formatting.RED);
                    return;
                }
                module.connectTelegram();
                logDirect("Подключаюсь к Telegram…", Formatting.GRAY);
            }
            case "code", "password" -> {
                if (!args.hasAny()) {
                    logDirect("." + label + " " + action + " <значение>", Formatting.RED);
                    return;
                }
                String value = args.getString();
                if (feed.submit(value)) logDirect("Отправил в Telegram", Formatting.GRAY);
                else logDirect("Telegram сейчас ничего не ждёт. Сначала .mines login", Formatting.RED);
            }
            case "list" -> {
                List<SpookyMinesFeed.Mine> mines = feed.mines();
                if (mines.isEmpty()) {
                    logDirect("Шахт ещё нет. Статус: " + feed.status(), Formatting.GRAY);
                    return;
                }
                for (SpookyMinesFeed.Mine mine : mines) {
                    long left = Math.max(0L, mine.leftMillis() / 1000L);
                    logDirect("Анархия " + mine.anarchy() + " — " + (mine.level() == null ? "?" : mine.level())
                            + ", через " + left / 60L + ":" + String.format("%02d", left % 60L), Formatting.GRAY);
                }
            }
            case "logout" -> {
                feed.logout();
                logDirect("Вышел из Telegram", Formatting.GRAY);
            }
            default -> {
                long age = feed.ageMillis();
                logDirect("Telegram: " + feed.status() + (feed.error().isEmpty() ? "" : " (" + feed.error() + ")")
                        + ", шахт: " + feed.mines().size() + (age == Long.MAX_VALUE ? "" : ", обновлено " + age / 1000L + "с назад"), Formatting.GRAY);
            }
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
        return List.of(".mines login — войти в Telegram (данные в настройках AutoMine)",
                ".mines code <код> — код из Telegram, .mines password <пароль> — облачный пароль",
                ".mines list — шахты из @spookytimebot, .mines status, .mines logout");
    }
}
