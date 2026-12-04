package ru.recoin.implement.features.commands.defaults;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.api.file.FileRepository;
import ru.recoin.core.Main;
import ru.recoin.core.client.ClientInfoProvider;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.datatypes.ConfigFileDataType;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.helpers.Paginator;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;
import ru.recoin.api.file.FileController;
import ru.recoin.api.file.exception.FileProcessingException;
import ru.recoin.api.file.exception.FileSaveException;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import static ru.recoin.api.feature.command.IBaritoneChatControl.FORCE_COMMAND_PREFIX;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ConfigCommand extends Command {
    static java.time.format.DateTimeFormatter CREATED_FORMAT = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    FileController fileController;
    ClientInfoProvider clientInfoProvider;

    protected ConfigCommand(Main main) {
        super("config", "cfg");
        this.fileController = main.getFileController();
        this.clientInfoProvider = main.getClientInfoProvider();
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        String arg = args.hasAny() ? args.getString().toLowerCase(Locale.US) : "list";
        args.requireMax(1);
        if (arg.equals("reset")) {
            args.requireExactly(0);
            try {
                fileController.resetModuleConfig();
                logDirect("Настройки модулей и HUD сброшены к заводским. Сохранённые конфиги не изменены.");
            } catch (FileSaveException e) {
                logDirect("Не удалось сохранить сброс настроек: " + e.getMessage(), Formatting.RED);
            }
            return;
        }
        if (arg.contains("load")) {
            String name = args.getString();
            if (new File(clientInfoProvider.configsDir(), name + ".json").exists()) {
                try {
                    fileController.loadFile(name + ".json");
                    logDirect(String.format("Конфигурация %s загружена!", name));
                } catch (FileProcessingException e) {
                    logDirect(String.format("Ошибка при загрузке конфига! Детали: %s", e.getCause().getMessage()), Formatting.RED);
                }
            } else {
                logDirect(String.format("Конфигурация %s не найдена!", name));
            }
        }
        if (arg.contains("save")) {

            String name = args.getString();

            try {
                fileController.saveFile(name + ".json");
                logDirect(String.format("Конфигурация %s сохранена!", name));
                System.out.println("loaded");
            } catch (Exception e) {
                System.out.println(e.getMessage());
                System.out.printf("error %s%n", e.getCause().getMessage());
                logDirect(String.format("Ошибка при сохранении конфига! Детали: %s", e.getCause().getMessage()), Formatting.RED);
            }
        }
        if (arg.contains("list")) {
            Paginator.paginate(
                    args, new Paginator<>(
                            getConfigs()),
                    () -> logDirect("Список конфигов:"),
                    config -> {
                        MutableText namesComponent = Text.literal(config);
                        namesComponent.setStyle(namesComponent.getStyle().withColor(Formatting.WHITE));
                        String created = createdAt(config);
                        if (created != null) {
                            namesComponent.append(Text.literal(" (" + created + ")").formatted(Formatting.GRAY));
                        }
                        return namesComponent;
                    },
                    FORCE_COMMAND_PREFIX + label
            );
        }
        if (arg.contains("dir")) {
            try {
                new ProcessBuilder("explorer", clientInfoProvider.configsDir().getAbsolutePath()).start();
            } catch (IOException e) {
                logDirect("Папка с конфигурациями не найдена!" + e.getMessage());
            }
        }
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) throws CommandException {
        if (args.hasAny()) {
            String arg = args.getString();
            if (args.hasExactlyOne()) {
                if (arg.equalsIgnoreCase("load")) {
                    return args.tabCompleteDatatype(ConfigFileDataType.INSTANCE);
                } else if (arg.equalsIgnoreCase("save")) {
                    return args.tabCompleteDatatype(ConfigFileDataType.INSTANCE);
                }
            } else {
                return new TabCompleteHelper()
                        .sortAlphabetically()
                        .prepend("load", "save", "list", "dir", "reset")
                        .filterPrefix(arg)
                        .stream();
            }
        }
        return Stream.empty();
    }


    @Override
    public String getShortDesc() {
        return "Позволяет взаимодействовать с конфигами в чите";
    }
    @Override
    public List<String> getLongDesc() {
        return Arrays.asList(
                "С помощью этой команды можно загружать/сохранять конфиги",
                "",
                "Использование:",
                "> config load <name> - Загружает конфиг.",
                "> config save <name> - Сохраняет конфиг.",
                "> config reset - Сбрасывает текущие настройки к заводским, не меняя сохранённые конфиги.",
                "> config list - Возвращает список конфигов",
                "> config dir - Открывает папку с конфигами."
        );
    }
    
    private String createdAt(String config) {
        try {
            java.nio.file.Path path = new File(clientInfoProvider.configsDir(), config + ".json").toPath();
            java.nio.file.attribute.BasicFileAttributes attributes =
                    java.nio.file.Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes.class);
            return CREATED_FORMAT.format(attributes.creationTime().toInstant().atZone(java.time.ZoneId.systemDefault()));
        } catch (IOException e) {
            return null;
        }
    }

    public List<String> getConfigs() {
        List<String> configs = new ArrayList<>();
        File[] configFiles = Main.getInstance().getClientInfoProvider().configsDir().listFiles();

        if (configFiles != null) {
            java.util.Arrays.sort(configFiles, java.util.Comparator.comparingLong(File::lastModified).reversed());
            for (File configFile : configFiles) {
                if (configFile.isFile() && configFile.getName().endsWith(".json")) {
                    String configName = configFile.getName().replace(".json", "");
                    configs.add(configName);
                }
            }
        }

        return configs;
    }
}
