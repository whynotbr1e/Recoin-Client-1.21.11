package ru.recoin.implement.features.commands.defaults;

import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;
import ru.recoin.common.util.world.GpsMarker;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public class GpsCommand extends Command {
    public GpsCommand() {
        super("gps");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        args.requireMin(1);

        if (args.hasExactlyOne() && (args.peekString().equalsIgnoreCase("clear")
                || args.peekString().equalsIgnoreCase("off"))) {
            args.getString();
            GpsMarker.clear();
            logDirect("GPS метка удалена", Formatting.GRAY);
            return;
        }

        args.requireMax(2);
        int x = args.getAs(Integer.class);
        int z = args.getAs(Integer.class);
        GpsMarker.set(x, z);
        logDirect("GPS метка установлена: X " + Formatting.RED + x + Formatting.GRAY + " Z " + Formatting.RED + z, Formatting.GRAY);
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) throws CommandException {
        if (!args.hasAny()) {
            return Stream.empty();
        }
        if (args.hasExactlyOne()) {
            return new TabCompleteHelper().prepend("off", "clear", "x").filterPrefix(args.peekString().toLowerCase(Locale.US)).stream();
        }
        if (args.hasExactly(2)) {
            return new TabCompleteHelper().prepend("z").stream();
        }
        return Stream.empty();
    }

    @Override
    public String getShortDesc() {
        return "Ставит GPS метку по координатам X Z";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of(
                "Использование:",
                "> gps <x> <z> - ставит GPS метку",
                "> gps off - удаляет GPS метку",
                "> gps clear - удаляет GPS метку"
        );
    }
}
