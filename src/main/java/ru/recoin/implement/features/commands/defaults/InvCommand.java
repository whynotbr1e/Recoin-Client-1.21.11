package ru.recoin.implement.features.commands.defaults;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;
import ru.recoin.implement.screens.inventoryview.InventoryViewScreen;

import java.util.List;
import java.util.stream.Stream;

public final class InvCommand extends Command {
    public InvCommand() {
        super("inv");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        args.requireExactly(1);
        if (mc.world == null || mc.player == null) return;
        String name = args.getString();
        PlayerEntity target = mc.world.getPlayers().stream()
                .filter(player -> player.getName().getString().equalsIgnoreCase(name))
                .findFirst().orElse(null);
        if (target == null) {
            logDirect("Игрок " + name + " не найден рядом (должен быть в зоне прорисовки)", Formatting.RED);
            return;
        }
        mc.send(() -> mc.setScreen(new InventoryViewScreen(target)));
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) throws CommandException {
        if (!args.hasExactlyOne() || mc.world == null) return Stream.empty();
        return new TabCompleteHelper()
                .append(mc.world.getPlayers().stream().map(player -> player.getName().getString()))
                .sortAlphabetically()
                .filterPrefix(args.getString())
                .stream();
    }

    @Override
    public String getShortDesc() {
        return "Показывает броню, руки и чары игрока";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of("inv <ник> - броня, правая и левая рука игрока с чарами", "Игрок должен быть в зоне прорисовки");
    }
}
