package ru.recoin.implement.features.commands.defaults;

import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;
import ru.recoin.implement.features.modules.render.ItemSearcher;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

public class ItemSearcherCommand extends Command {

    protected ItemSearcherCommand() {
        super("itemsearcher", "isearch");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        String query = args.rawRest().trim();
        if (query.isEmpty()) {
            logDirect("Использование: .itemsearcher <предмет>", Formatting.GRAY);
            logDirect("Пример: .itemsearcher diamond_sword / .itemsearcher алмазный меч", Formatting.GRAY);
            return;
        }

        findItem(query).ifPresentOrElse(item -> {
            ItemSearcher.getInstance().startSearch(item, query);
            logDirect(Text.literal("[ItemSearcher] ").formatted(Formatting.AQUA)
                    .append(Text.literal("Ищу ").formatted(Formatting.GRAY))
                    .append(item.getName().copy().formatted(Formatting.GREEN))
                    .append(Text.literal(" в радиусе 20 блоков").formatted(Formatting.GRAY)));
        }, () -> logDirect("Предмет не найден: " + query, Formatting.RED));
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) {
        String prefix = args.rawRest().trim().toLowerCase(Locale.ROOT);
        return new TabCompleteHelper()
                .append(Registries.ITEM.stream()
                        .filter(item -> item != Items.AIR)
                        .flatMap(item -> Stream.of(
                                Registries.ITEM.getId(item).toString(),
                                Registries.ITEM.getId(item).getPath(),
                                item.getName().getString().replace(" ", "_")
                        ))
                        .distinct())
                .filter(value -> normalize(value).startsWith(normalize(prefix)))
                .sortAlphabetically()
                .stream()
                .limit(60);
    }

    @Override
    public String getShortDesc() {
        return "Ищет предмет в контейнерах рядом и подсвечивает найденные";
    }

    @Override
    public List<String> getLongDesc() {
        return Arrays.asList(
                "Ищет выбранный предмет в известных клиенту контейнерах в радиусе 20 блоков.",
                "",
                "Использование:",
                "> itemsearcher <предмет> - запускает поиск",
                "> isearch <предмет> - короткий вариант",
                "",
                "Важно: сервер обычно не отдаёт содержимое закрытых сундуков, пока клиент его не увидел."
        );
    }

    private Optional<Item> findItem(String query) {
        String normalizedQuery = normalize(query);
        Identifier directId = query.contains(":")
                ? Identifier.tryParse(query.toLowerCase(Locale.ROOT))
                : Identifier.tryParse("minecraft:" + query.toLowerCase(Locale.ROOT));

        if (directId != null && Registries.ITEM.containsId(directId)) {
            Item item = Registries.ITEM.get(directId);
            if (item != Items.AIR) {
                return Optional.of(item);
            }
        }

        for (Item item : Registries.ITEM) {
            if (item == Items.AIR) {
                continue;
            }

            Identifier id = Registries.ITEM.getId(item);
            String path = normalize(id.getPath());
            String fullId = normalize(id.toString());
            String translated = normalize(item.getName().getString());

            if (path.equals(normalizedQuery) || fullId.equals(normalizedQuery) || translated.equals(normalizedQuery)) {
                return Optional.of(item);
            }
        }

        for (Item item : Registries.ITEM) {
            if (item == Items.AIR) {
                continue;
            }

            Identifier id = Registries.ITEM.getId(item);
            if (normalize(id.getPath()).contains(normalizedQuery) || normalize(item.getName().getString()).contains(normalizedQuery)) {
                return Optional.of(item);
            }
        }

        return Optional.empty();
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT)
                .replace("minecraft:", "")
                .replace(' ', '_')
                .replace('-', '_')
                .trim();
    }
}
