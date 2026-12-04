package ru.recoin.implement.features.commands.defaults;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.repository.rct.RCTRepository;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.core.Main;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import ru.recoin.implement.features.modules.misc.PvPSafe;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class RCTCommand extends Command implements QuickImports {
    private final RCTRepository repository;

    protected RCTCommand(Main main) {
        super("rct");
        repository = main.getRCTRepository();
    }
    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        if (PvPSafe.getInstance().isState() && ServerUtil.isPvp()) {
            PvPSafe.getInstance().warnBlocked();
            return;
        }
        if (args.hasAny()) {
            args.requireMin(1);
            int anarchy = args.getArgs().getFirst().getAs(Integer.class);
            repository.reconnect(anarchy);
        } else repository.reconnect(ServerUtil.getAnarchy());
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) throws CommandException {
        return Stream.empty();
    }


    @Override
    public String getShortDesc() {
        return "РџРµСЂРµР·Р°С…РѕРґРёС‚ РЅР° Р°РЅР°СЂС…РёСЋ";
    }


    @Override
    public List<String> getLongDesc() {
        return Arrays.asList(
                "РџРµСЂРµР·Р°С…РѕРґРёС‚ РЅР° Р°РЅР°СЂС…РёСЋ",
                "",
                "РСЃРїРѕР»СЊР·РѕРІР°РЅРёРµ:",
                "> rct <anarchy> - Р—Р°С…РѕРґРёС‚ РЅР° <anarchy>",
                "> rct - РџРµСЂРµР·Р°С…РѕРґРёС‚ РЅР° Р°РЅР°СЂС…РёСЋ РіРґРµ РІС‹ С‚РѕР»СЊРєРѕ С‡С‚Рѕ Р±С‹Р»Рё"
        );
    }
}
