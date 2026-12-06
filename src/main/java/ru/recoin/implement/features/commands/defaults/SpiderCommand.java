package ru.recoin.implement.features.commands.defaults;

import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import ru.recoin.core.Main;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;
import ru.recoin.implement.features.modules.movement.Spider;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public class SpiderCommand extends Command {
    private final Spider spider;

    public SpiderCommand(Main main) {
        super("spider");
        spider = main.getModuleProvider().get(Spider.class);
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        String query = args.rawRest().trim();
        if (query.isEmpty()) {
            Item current = spider.getCustomBlockItem();
            String name = current != null ? current.getName().getString() : "не задан";
            logDirect(Formatting.GRAY + "Текущий предмет: " + Formatting.WHITE + name
                    + Formatting.GRAY + " (" + spider.getCustomBlockId() + ")");
            logDirect(Formatting.GRAY + "Использование: .spider <item_id>");
            return;
        }

        String normalized = query.toLowerCase(Locale.ROOT).replace(' ', '_');
        Identifier id = Identifier.tryParse(normalized.contains(":") ? normalized : "minecraft:" + normalized);
        if (id == null || !Registries.ITEM.containsId(id) || Registries.ITEM.get(id) == Items.AIR) {
            logDirect(Formatting.RED + "Предмет не найден: " + query);
            return;
        }

        Item item = Registries.ITEM.get(id);
        spider.setCustomBlockId(id.toString());
        logDirect(Formatting.GREEN + "Предмет для Spider установлен: " + Formatting.WHITE + item.getName().getString()
                + Formatting.GREEN + " (" + id.getPath() + ")");
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) {
        String prefix = args.rawRest().trim().toLowerCase(Locale.ROOT);
        return new TabCompleteHelper()
                .append(Registries.ITEM.stream()
                        .filter(item -> item != Items.AIR)
                        .map(item -> Registries.ITEM.getId(item).getPath())
                        .distinct())
                .filterPrefix(prefix)
                .sortAlphabetically()
                .stream()
                .limit(60);
    }

    @Override
    public String getShortDesc() {
        return "Выбирает предмет для режима FunTime Old модуля Spider";
    }

    @Override
    public List<String> getLongDesc() {
        return Arrays.asList(
                "Выбирает предмет, который будет использовать режим FunTime Old модуля Spider.",
                "",
                "Использование:",
                "> spider <item_id> - задать предмет (например: oak_button, stone_slab, cobblestone)",
                "> spider - показать текущий предмет"
        );
    }
}
