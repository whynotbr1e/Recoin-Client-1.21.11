package ru.recoin.implement.features.commands.defaults;

import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;
import ru.recoin.implement.features.modules.render.TVScreens;
import ru.recoin.implement.features.modules.render.tv.TVControlScreen;
import ru.recoin.implement.features.modules.render.tv.TVRepository;
import ru.recoin.implement.features.modules.render.tv.TVScreen;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class TVCommand extends Command {
    private static final String DEFAULT_URL = "https://www.youtube.com";

    public TVCommand() {
        super("tv");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        if (mc.player == null || mc.world == null) return;
        String action = args.hasAny() ? args.getString().toLowerCase(Locale.ROOT) : "list";
        switch (action) {
            case "create", "add" -> create(args);
            case "remove", "delete" -> remove(args);
            case "move" -> move(args);
            case "resize", "size" -> resize(args);
            case "url", "open" -> url(args);
            case "control", "panel" -> control(args);
            case "list" -> list();
            case "clear" -> {
                TVRepository.clear();
                logDirect("Все ТВ-экраны удалены", Formatting.GREEN);
            }
            default -> logDirect("Неизвестное действие. Используйте: create, remove, move, resize, url, control, list, clear", Formatting.RED);
        }
    }

    private void create(IArgConsumer args) throws CommandException {
        float width = args.hasAny() ? parseSize(args.getString()) : 4.0F;
        float height = args.hasAny() ? parseSize(args.getString()) : width * 9.0F / 16.0F;
        if (width <= 0.0F || height <= 0.0F) return;
        String url = args.hasAny() ? TVRepository.normalizeUrl(args.rawRest()) : DEFAULT_URL;
        if (url == null) url = DEFAULT_URL;
        TVScreens.Placement placement = TVScreens.placement();
        TVScreen screen = new TVScreen(TVRepository.nextId(), placement.center(), placement.yaw(), placement.pitch(),
                width, height, url, TVRepository.currentServer(), TVRepository.currentDimension());
        TVRepository.add(screen);
        logDirect(Formatting.GREEN + "Создан ТВ-экран #" + screen.getId() + Formatting.GRAY + " " + format(width) + "x" + format(height) + " блоков, " + url);
        TVScreens module = TVScreens.getInstance();
        if (module != null && !module.isState()) {
            logDirect("Включите модуль TV Screens, чтобы увидеть экран", Formatting.YELLOW);
        } else if (!TVRepository.isInstalled()) {
            logDirect("Для показа страниц нужен мод MCEF Modern (modrinth.com/mod/mcef-modern)", Formatting.RED);
        }
    }

    private void remove(IArgConsumer args) throws CommandException {
        TVScreen screen = find(args);
        if (screen == null) return;
        TVRepository.remove(screen);
        logDirect("ТВ-экран #" + screen.getId() + " удалён", Formatting.GREEN);
    }

    private void move(IArgConsumer args) throws CommandException {
        TVScreen screen = find(args);
        if (screen == null) return;
        TVScreens.Placement placement = TVScreens.placement();
        screen.setCenter(placement.center());
        screen.setYaw(placement.yaw());
        screen.setPitch(placement.pitch());
        screen.setServer(TVRepository.currentServer());
        screen.setDimension(TVRepository.currentDimension());
        TVRepository.save();
        logDirect("ТВ-экран #" + screen.getId() + " перемещён", Formatting.GREEN);
    }

    private void resize(IArgConsumer args) throws CommandException {
        args.requireMin(3);
        TVScreen screen = byId(args.getString());
        if (screen == null) return;
        float width = parseSize(args.getString());
        float height = parseSize(args.getString());
        if (width <= 0.0F || height <= 0.0F) return;
        screen.setWidth(width);
        screen.setHeight(height);
        TVRepository.save();
        logDirect("ТВ-экран #" + screen.getId() + ": " + format(width) + "x" + format(height) + " блоков", Formatting.GREEN);
    }

    private void url(IArgConsumer args) throws CommandException {
        args.requireMin(2);
        TVScreen screen = byId(args.getString());
        if (screen == null) return;
        String url = TVRepository.normalizeUrl(args.rawRest());
        if (url == null) return;
        screen.setUrl(url);
        if (screen.getBrowser() != null) screen.getBrowser().load(url);
        TVRepository.save();
        logDirect("ТВ-экран #" + screen.getId() + " открывает " + url, Formatting.GREEN);
    }

    private void control(IArgConsumer args) throws CommandException {
        TVScreen screen = find(args);
        if (screen == null) return;
        mc.send(() -> mc.setScreen(new TVControlScreen(screen)));
    }

    private void list() {
        List<TVScreen> screens = TVRepository.screens;
        if (screens.isEmpty()) {
            logDirect("ТВ-экранов нет. Создайте: .tv create <ширина> <высота> [url]", Formatting.GRAY);
            return;
        }
        logDirect("ТВ-экраны:");
        for (TVScreen screen : screens) {
            Vec3d pos = screen.center();
            logDirect(Text.literal(Formatting.RED + "#" + screen.getId() + Formatting.GRAY + " (" + (int) Math.floor(pos.x) + ", " + (int) Math.floor(pos.y) + ", " + (int) Math.floor(pos.z) + ") "
                    + Formatting.WHITE + format(screen.getWidth()) + "x" + format(screen.getHeight()) + Formatting.GRAY + " " + screen.getServer() + " " + Formatting.WHITE + screen.getUrl()));
        }
    }

    private TVScreen find(IArgConsumer args) throws CommandException {
        if (args.hasAny()) return byId(args.getString());
        TVScreens module = TVScreens.getInstance();
        TVScreens.Hit hit = module == null ? null : module.target();
        if (hit != null) return hit.screen();
        TVScreen nearest = null;
        double best = Double.MAX_VALUE;
        Vec3d eye = mc.player.getEyePos();
        for (TVScreen screen : TVRepository.current()) {
            double distance = screen.center().distanceTo(eye);
            if (distance < best) {
                best = distance;
                nearest = screen;
            }
        }
        if (nearest == null) logDirect("Рядом нет ТВ-экранов", Formatting.RED);
        return nearest;
    }

    private TVScreen byId(String raw) {
        try {
            TVScreen screen = TVRepository.get(Integer.parseInt(raw.replace("#", "")));
            if (screen == null) logDirect("ТВ-экран #" + raw + " не найден", Formatting.RED);
            return screen;
        } catch (NumberFormatException e) {
            logDirect(raw + " не является номером экрана", Formatting.RED);
            return null;
        }
    }

    private float parseSize(String raw) {
        try {
            float value = Float.parseFloat(raw.replace(',', '.'));
            if (value < 0.25F || value > 64.0F) {
                logDirect("Размер должен быть от 0.25 до 64 блоков", Formatting.RED);
                return -1.0F;
            }
            return value;
        } catch (NumberFormatException e) {
            logDirect(raw + " не является числом", Formatting.RED);
            return -1.0F;
        }
    }

    private String format(float value) {
        return value == (int) value ? String.valueOf((int) value) : String.format(Locale.ROOT, "%.2f", value);
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) throws CommandException {
        if (args.hasExactlyOne()) {
            return new TabCompleteHelper().sortAlphabetically()
                    .prepend("create", "remove", "move", "resize", "url", "control", "list", "clear")
                    .filterPrefix(args.getString()).stream();
        }
        return Stream.empty();
    }

    @Override
    public String getShortDesc() {
        return "Управление ТВ-экранами с браузером";
    }

    @Override
    public List<String> getLongDesc() {
        return Arrays.asList(
                "Ставит в мир экраны, на которых открываются сайты (YouTube, Google и др.)",
                "Нужен модуль TV Screens и мод MCEF Modern",
                "",
                "Использование:",
                "> tv create [ширина] [высота] [url] - Экран на блоке под прицелом или перед собой",
                "> tv remove [id] - Удаляет экран под прицелом/ближайший/по номеру",
                "> tv move [id] - Переносит экран на место под прицелом",
                "> tv resize <id> <ширина> <высота> - Меняет размер в блоках",
                "> tv url <id> <url> - Открывает адрес",
                "> tv control [id] - Панель управления (адрес, назад/вперёд, клавиатура)",
                "> tv list - Список экранов",
                "> tv clear - Удаляет все экраны",
                "",
                "Прицелом: ЛКМ - клик, ПКМ - панель, колесо - прокрутка"
        );
    }
}
