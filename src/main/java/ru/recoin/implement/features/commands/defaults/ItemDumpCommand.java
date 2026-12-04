package ru.recoin.implement.features.commands.defaults;

import net.minecraft.component.Component;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;

import java.util.List;
import java.util.stream.Stream;

public final class ItemDumpCommand extends Command {
    public ItemDumpCommand() {
        super("itemdump");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        if (mc.world == null || mc.player == null) return;
        ItemEntity nearest = null;
        double best = 36.0D;
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof ItemEntity item)) continue;
            double distance = mc.player.squaredDistanceTo(item);
            if (distance < best) {
                best = distance;
                nearest = item;
            }
        }
        if (nearest == null) {
            logDirect("Рядом (до 6 блоков) нет лежащих предметов", Formatting.RED);
            return;
        }
        ItemStack stack = nearest.getStack();
        String header = "[itemdump] " + stack.getItem() + " x" + stack.getCount() + " \"" + stack.getName().getString() + "\"";
        logDirect(header, Formatting.GOLD);
        System.out.println(header);
        for (Component<?> component : stack.getComponents()) {
            String line = component.type() + " = " + component.value();
            System.out.println("[itemdump]   " + line);
            logDirect(line.length() > 300 ? line.substring(0, 300) + "..." : line, Formatting.GRAY);
        }
        logDirect("Полный вывод записан в run/logs/latest.log", Formatting.GREEN);
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) {
        return Stream.empty();
    }

    @Override
    public String getShortDesc() {
        return "Данные ближайшего лежащего предмета";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of("itemdump - выводит все компоненты ближайшего лежащего предмета в чат и лог");
    }
}
