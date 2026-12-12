package ru.recoin.implement.features.commands.defaults;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.common.site.SiteService;
import ru.recoin.common.site.IrcTags;
import ru.recoin.common.site.IrcChatStyle;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class SiteCommand extends Command {
    private final String kind;
    private final SiteService site = SiteService.INSTANCE;

    public SiteCommand(String kind) { super(kind); this.kind = kind; }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        try {
            switch (kind) {
                case "irc" -> irc(args);
                case "cloud" -> cloud(args);
                case "friends" -> friends(args);
                default -> {
                    String action = args.hasAny() ? args.getString() : "status";
                    args.requireExactly(0);
                    if (action.equalsIgnoreCase("reconnect")) site.reconnect();
                    logDirect(site.status());
                }
            }
        } catch (IllegalArgumentException error) { logDirect(SiteService.describe(error)); }
    }

    private void irc(IArgConsumer args) {
        String text = args.rawRest().strip();
        String[] parts = text.split("\\s+", 2);
        if (parts[0].equalsIgnoreCase("tags") || parts[0].equalsIgnoreCase("tag")) {
            if (parts.length > 1) {
                report(site.selectIrcTag(parts[1]), tag -> logDirect("Тег IRC: " + tag.label()));
            } else {
                logDirect("Теги IRC — нажми на нужный или введи .irc tags <название>");
                IrcTags.Tag selected = site.ircTag();
                for (IrcTags.Tag tag : IrcTags.ALL) {
                    logDirect(IrcChatStyle.tagChoice(tag, tag.equals(selected), site.canChooseIrcTag(tag)));
                }
                logDirect(IrcChatStyle.tagChoice(IrcTags.NONE, selected.equals(IrcTags.NONE), true));
            }
            return;
        }
        switch (text.toLowerCase(Locale.ROOT)) {
            case "", "status" -> logDirect("IRC " + (site.ircEnabled() ? "включён. " : "выключен. ") + site.status() + ". Отправка: .irc текст");
            case "on", "off" -> {
                site.setIrcEnabled(text.equalsIgnoreCase("on"));
                logDirect("IRC " + (site.ircEnabled() ? "включён" : "выключен"));
            }
            default -> report(site.sendMessage(text), message -> {});
        }
    }

    private void cloud(IArgConsumer args) throws CommandException {
        String action = args.hasAny() ? args.getString().toLowerCase(Locale.ROOT) : "list";
        switch (action) {
            case "list" -> {
                args.requireExactly(0);
                report(site.configs(), configs -> {
                    logDirect("Облачные конфиги: " + configs.size());
                    configs.forEach(c -> logDirect("#" + c.id() + " · " + SiteService.clean(c.title())));
                });
            }
            case "save" -> {
                String title = args.rawRest().strip();
                if (title.isBlank() || title.length() > 64) throw new IllegalArgumentException("Использование: .cloud save <имя до 64 символов>");
                report(site.saveConfig(title), c -> logDirect("Сохранён облачный конфиг #" + c.id()));
            }
            case "load", "download" -> {
                args.requireExactly(1);
                long id = id(args.getString());
                report(action.equals("load") ? site.configContent(id) : site.marketContent(id), content -> {
                    try { site.applyConfig(content); logDirect("Конфиг загружен. Предыдущие настройки сохранены локально"); }
                    catch (Exception error) { logDirect(SiteService.describe(error)); }
                });
            }
            case "delete" -> {
                args.requireExactly(1);
                report(site.deleteConfig(id(args.getString())), result -> logDirect("Облачный конфиг удалён"));
            }
            case "update" -> {
                args.requireExactly(1);
                report(site.updateConfig(id(args.getString())), config -> logDirect("Облачный конфиг обновлён"));
            }
            case "market" -> {
                args.requireExactly(0);
                report(site.market(), items -> {
                    logDirect("Маркет: " + items.size() + " конфигов. Покупка — на recoindlc.fun/market");
                    items.forEach(i -> logDirect("#" + i.id() + " · " + SiteService.clean(i.title()) + " · " + i.price() + " ₽"));
                });
            }
            case "site" -> Util.getOperatingSystem().open(URI.create("https://recoindlc.fun/configs"));
            default -> logDirect(String.join("\n", getLongDesc()));
        }
    }

    private void friends(IArgConsumer args) throws CommandException {
        String action = args.hasAny() ? args.getString().toLowerCase(Locale.ROOT) : "list";
        if (action.equals("list")) {
            args.requireExactly(0);
            report(site.refreshFriends(), lists -> {
                logDirect("Друзья сайта:");
                lists.friends().forEach(p -> logDirect("#" + p.uid() + " · " + SiteService.clean(p.nickname()) + (p.online() ? " · в сети" : "")));
                lists.incoming().forEach(p -> logDirect("Заявка: #" + p.uid() + " · " + SiteService.clean(p.nickname())));
                lists.outgoing().forEach(p -> logDirect("Отправлена: #" + p.uid() + " · " + SiteService.clean(p.nickname())));
            });
        } else if (action.equals("search")) {
            String query = args.rawRest().strip();
            if (query.isBlank()) throw new IllegalArgumentException("Использование: .friends search <ник или UID>");
            report(site.searchFriends(query), players -> players.forEach(p -> logDirect("#" + p.uid() + " · " + SiteService.clean(p.nickname()))));
        } else if (List.of("request", "accept", "decline", "cancel", "remove").contains(action)) {
            args.requireExactly(1);
            report(site.friendAction(action, id(args.getString())), lists -> logDirect("Список друзей сайта обновлён"));
        } else logDirect(String.join("\n", getLongDesc()));
    }

    private static long id(String value) {
        try {
            long id = Long.parseLong(value.replaceFirst("^#", ""));
            if (id > 0) return id;
        } catch (NumberFormatException ignored) {}
        throw new IllegalArgumentException("Нужен положительный UID или ID");
    }

    private <T> void report(CompletableFuture<T> future, Consumer<T> done) {
        future.whenComplete((value, error) -> MinecraftClient.getInstance().execute(() -> {
            if (error == null) done.accept(value);
            else logDirect(SiteService.describe(error));
        }));
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) {
        List<String> choices = switch (kind) {
            case "irc" -> List.of("on", "off", "status", "tags");
            case "cloud" -> List.of("list", "save", "load", "update", "delete", "market", "download", "site");
            case "friends" -> List.of("list", "search", "request", "accept", "decline", "cancel", "remove");
            default -> List.of("status", "reconnect");
        };
        String prefix = args.rawRest().toLowerCase(Locale.ROOT);
        if (kind.equals("irc") && (prefix.startsWith("tags ") || prefix.startsWith("tag "))) {
            String tagPrefix = prefix.substring(prefix.indexOf(' ') + 1);
            Stream<String> tags = IrcTags.ALL.stream().filter(site::canChooseIrcTag).map(IrcTags.Tag::id);
            return Stream.concat(tags, Stream.of("none"))
                    .filter(tag -> tag.startsWith(tagPrefix));
        }
        return choices.stream().filter(c -> c.startsWith(prefix));
    }

    @Override
    public String getShortDesc() {
        return switch (kind) {
            case "irc" -> "Чат между пользователями Recoin";
            case "cloud" -> "Облачные конфиги и маркет Recoin";
            case "friends" -> "Друзья с сайта Recoin";
            default -> "Подключение к сайту Recoin";
        };
    }

    @Override
    public List<String> getLongDesc() {
        return switch (kind) {
            case "irc" -> List.of(".irc <текст> — отправить в IRC", ".irc on/off/status",
                    ".irc tags — цветные теги с выбором кликом", ".irc tags <название> — выбрать тег", ".irc tags none — убрать тег");
            case "cloud" -> List.of(".cloud list/save <имя>/load <id>/update <id>/delete <id>",
                    ".cloud market/download <id>/site", "Конфиги маркета после покупки доступны в .cloud list");
            case "friends" -> List.of(".friends list/search <ник или UID>", ".friends request/accept/decline/cancel/remove <UID>");
            default -> List.of(".site status", ".site reconnect — перечитать данные входа");
        };
    }
}
