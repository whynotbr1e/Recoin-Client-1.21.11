package ru.recoin.implement.features.commands.defaults;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;
import ru.recoin.common.QuickImports;
import ru.recoin.core.Main;
import ru.recoin.implement.features.commands.CommandDispatcher;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class PrefixCommand extends Command implements QuickImports {
    protected PrefixCommand() {
        super("prefix");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        if (!args.hasAny()) {
            logDirect("Текущий префикс команд: '" + CommandDispatcher.prefix + "'. Используй .prefix set <символ> или .prefix reset.", Formatting.GRAY);
            return;
        }

        String arg = args.getString().toLowerCase(Locale.US);
        if (arg.equals("set")) {
            args.requireMin(1);
            String newPrefix = args.getString();
            if (newPrefix.isBlank() || newPrefix.chars().anyMatch(Character::isWhitespace)) {
                logDirect("Префикс должен быть непустым и без пробелов.", Formatting.RED);
                return;
            }
            CommandDispatcher.prefix = newPrefix;
            logDirect("Установлен префикс команд: '" + newPrefix + "'. Точка также продолжит работать.", Formatting.GRAY);
        } else if (arg.equals("reset")) {
            CommandDispatcher.prefix = CommandDispatcher.DEFAULT_PREFIX;
            logDirect("Префикс команд сброшен: '.'.", Formatting.GRAY);
        } else {
            logDirect("Использование: .prefix set <символ> | .prefix reset", Formatting.GRAY);
        }
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) throws CommandException {
        if (args.hasAny()) {
            String arg = args.getString();
            if (arg.equalsIgnoreCase("set")) {
                return new TabCompleteHelper().sortAlphabetically().prepend("name").stream();
            } else {
                return new TabCompleteHelper().sortAlphabetically().prepend("set").filterPrefix(arg).stream();
            }
        }
        return Stream.empty();
    }

    @Override
    public String getShortDesc() {
        return "РџРѕР·РІРѕР»СЏРµС‚ РјРµРЅСЏС‚СЊ РїСЂРµС„РёРєСЃ РєРѕРјР°РЅРґ РІ РјРѕРґРµ";
    }
    @Override
    public List<String> getLongDesc() {
        return Arrays.asList(
                "РЎ РїРѕРјРѕС‰СЊСЋ СЌС‚РѕР№ РєРѕРјР°РЅРґС‹ РјРѕР¶РЅРѕ РёР·РјРµРЅРёС‚СЊ РїСЂРµС„РёРєСЃ РєРѕРјР°РЅРґ РІ РјРѕРґРµ",
                "",
                "РСЃРїРѕР»СЊР·РѕРІР°РЅРёРµ:",
                "> prefix set <name> - СѓСЃС‚Р°РЅР°РІР»РёРІР°РµС‚ РїСЂРµС„РёРєСЃ РєРѕРјР°РЅРґ"
        );
    }
}

