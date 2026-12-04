package ru.recoin.implement.features.commands.defaults;

import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.datatypes.FriendDataType;
import ru.recoin.api.feature.command.datatypes.TabPlayerDataType;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.helpers.Paginator;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;
import ru.recoin.api.repository.friend.FriendUtils;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import static ru.recoin.api.feature.command.IBaritoneChatControl.FORCE_COMMAND_PREFIX;

public class FriendCommand extends Command {
    protected FriendCommand() {
        super("friend");
    }
    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        String arg = args.hasAny() ? args.getString().toLowerCase(Locale.US) : "list";
        switch (arg) {
            case "add" -> {
                args.requireExactly(1);
                String name = args.getString().trim();
                if (!FriendUtils.isFriend(name)) {
                    FriendUtils.addFriend(name);
                    logDirect("Вы успешно добавили " + name + " в список друзей!");
                } else {
                    logDirect(name + " уже есть в списке друзей!", Formatting.RED);
                }
            }
            case "remove" -> {
                args.requireExactly(1);
                String name = args.getString().trim();
                if (FriendUtils.isFriend(name)) {
                    FriendUtils.removeFriend(name);
                    logDirect("Вы успешно удалили " + name + " из списка друзей!");
                } else {
                    logDirect(name + " не найден в списке друзей", Formatting.RED);
                }
            }
            case "list" -> {
                args.requireMax(1);
                Paginator.paginate(
                        args, new Paginator<>(FriendUtils.getFriends()),
                        () -> logDirect("Список друзей:"),
                        friend -> {
                            MutableText namesComponent = Text.literal(friend.getName());
                            namesComponent.setStyle(namesComponent.getStyle().withColor(Formatting.WHITE));
                            return namesComponent;
                        },
                        FORCE_COMMAND_PREFIX + label
                );
            }
            case "clear" -> {
                args.requireExactly(0);
                FriendUtils.clear();
                logDirect("Список друзей очищен.");
            }
            default -> logDirect("Использование: .friend add/remove/list/clear", Formatting.RED);
        }
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) throws CommandException {
        if (args.hasAny()) {
            String arg = args.getString();
            if (args.hasExactlyOne()) {
                if (arg.equalsIgnoreCase("add")) {
                    return args.tabCompleteDatatype(TabPlayerDataType.INSTANCE);
                } else if (arg.equalsIgnoreCase("remove")) {
                    return args.tabCompleteDatatype(FriendDataType.INSTANCE);
                }
            } else {
                return new TabCompleteHelper()
                        .sortAlphabetically()
                        .prepend("add", "remove", "list", "clear")
                        .filterPrefix(arg)
                        .stream();
            }
        }
        return Stream.empty();
    }
    @Override
    public String getShortDesc() {
        return "РџРѕР·РІРѕР»СЏРµС‚ СѓРїСЂР°РІР»СЏС‚СЊ СЃРїРёСЃРєРѕРј РґСЂСѓР·РµР№";
    }
    @Override
    public List<String> getLongDesc() {
        return Arrays.asList(
                "РЎ РїРѕРјРѕС‰СЊСЋ СЌС‚РѕР№ РєРѕРјР°РЅРґС‹ РјРѕР¶РЅРѕ РґРѕР±Р°РІР»СЏС‚СЊ/СѓРґР°Р»СЏС‚СЊ РґСЂСѓР·РµР№ РІ С‡РёС‚Рµ",
                "",
                "РСЃРїРѕР»СЊР·РѕРІР°РЅРёРµ:",
                "> friend add <name> - Р”РѕР±Р°РІР»СЏРµС‚ РёРјСЏ РІ СЃРїРёСЃРѕРє РґСЂСѓР·РµР№.",
                "> friend remove <name> - РЈРґР°Р»СЏРµС‚ РёРјСЏ РёР· СЃРїРёСЃРєР° РґСЂСѓР·РµР№.",
                "> friend list - Р’РѕР·РІСЂР°С‰Р°РµС‚ СЃРїРёСЃРѕРє РґСЂСѓР·РµР№",
                "> friend clear - РћС‡РёС‰Р°РµС‚ СЃРїРёСЃРѕРє РґСЂСѓР·РµР№."
        );
    }
}

