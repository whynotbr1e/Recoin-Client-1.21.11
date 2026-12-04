package ru.recoin.implement.features.commands.defaults;

import hex.script.api.Setting;
import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.common.script.LoadedScript;
import ru.recoin.common.script.ScriptLog;
import ru.recoin.common.script.ScriptRuntime;
import ru.recoin.common.script.ScriptSettingsStore;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class ScriptCommand extends Command {
    private static final String USAGE = "Использование: .script <list|reload|toggle|settings|set|log|clear|status> [скрипт] [настройка] [значение]";
    private static final List<String> ACTIONS = List.of("list", "reload", "toggle", "settings", "set", "log", "clear", "status");

    public ScriptCommand() {
        super("script", "scripts");
    }

    @Override
    public void execute(String label, IArgConsumer args) {
        String raw = args.rawRest().trim();
        if (raw.isEmpty()) {
            logDirect(USAGE, Formatting.GRAY);
            return;
        }
        String[] split = raw.split("\\s+", 4);
        ScriptRuntime runtime = ScriptRuntime.INSTANCE;
        switch (split[0].toLowerCase(Locale.ROOT)) {
            case "list" -> list(runtime);
            case "reload" -> {
                int count = runtime.reload();
                logDirect("Загружено скриптов: " + count, Formatting.LIGHT_PURPLE);
            }
            case "toggle" -> {
                LoadedScript script = find(runtime, split, 1);
                if (script == null) return;
                runtime.toggle(script);
                logDirect(state(script) + script.getName(), Formatting.GRAY);
            }
            case "settings" -> {
                LoadedScript script = find(runtime, split, 1);
                if (script == null) return;
                List<Setting<?>> settings = ScriptSettingsStore.settings(script.getScript());
                if (settings.isEmpty()) {
                    logDirect("У " + script.getName() + " нет настроек", Formatting.GRAY);
                    return;
                }
                for (Setting<?> setting : settings) logDirect(describe(setting), Formatting.GRAY);
            }
            case "set" -> {
                LoadedScript script = find(runtime, split, 1);
                if (script == null) return;
                if (split.length < 4) {
                    logDirect("Использование: .script set <скрипт> <настройка> <значение>", Formatting.GRAY);
                    return;
                }
                if (!runtime.set(script, split[2], split[3])) {
                    logDirect("Настройка " + split[2] + " не найдена или значение не подошло", Formatting.RED);
                    return;
                }
                Setting<?> setting = ScriptSettingsStore.find(script.getScript(), split[2]);
                logDirect(setting == null ? "Готово" : describe(setting), Formatting.GREEN);
            }
            case "log" -> {
                int limit = 15;
                if (split.length > 1) {
                    try {
                        limit = Math.max(1, Integer.parseInt(split[1]));
                    } catch (NumberFormatException ignored) {
                    }
                }
                List<ScriptLog.Line> lines = ScriptLog.INSTANCE.lines();
                if (lines.isEmpty()) {
                    logDirect("Лог скриптов пуст", Formatting.GRAY);
                    return;
                }
                for (ScriptLog.Line line : lines.subList(Math.max(0, lines.size() - limit), lines.size())) {
                    Formatting color = line.level() == ScriptLog.ERROR ? Formatting.RED : line.level() == ScriptLog.WARN ? Formatting.GOLD : Formatting.GRAY;
                    logDirect(line.stamp() + " " + line.source() + ": " + line.text(), color);
                }
            }
            case "clear" -> {
                ScriptLog.INSTANCE.clear();
                logDirect("Лог скриптов очищен", Formatting.GRAY);
            }
            case "status" -> logDirect("Папка: " + runtime.loader().root().getAbsolutePath() + "\nДжарников: " + runtime.loader().jars()
                    + ", исходников: " + runtime.loader().sources() + ", классов: " + runtime.loader().classes()
                    + "\nСкриптов: " + runtime.scripts().size() + ", включено: " + runtime.activeCount() + "\nSDK: " + runtime.sdk(), Formatting.GRAY);
            default -> logDirect(USAGE, Formatting.GRAY);
        }
    }

    private void list(ScriptRuntime runtime) {
        if (runtime.scripts().isEmpty()) {
            logDirect("Скриптов нет. Положи .java или .jar в " + runtime.loader().root().getAbsolutePath(), Formatting.RED);
            return;
        }
        for (LoadedScript script : runtime.scripts()) logDirect(state(script) + script.getName(), Formatting.GRAY);
    }

    private LoadedScript find(ScriptRuntime runtime, String[] split, int index) {
        if (split.length <= index) {
            logDirect("Укажи имя скрипта", Formatting.RED);
            return null;
        }
        LoadedScript script = runtime.find(split[index]);
        if (script == null) logDirect("Скрипт " + split[index] + " не найден", Formatting.RED);
        return script;
    }

    private String state(LoadedScript script) {
        if (script.isFailed() && !script.isActive()) return "[ошибка] ";
        return script.isActive() ? "[вкл] " : "[выкл] ";
    }

    private String describe(Setting<?> setting) {
        String indent = setting.parent() == null ? "" : "  ";
        String value = setting.write();
        return indent + setting.name() + ": " + (value.isEmpty() ? "(кнопка)" : value);
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) {
        String raw = args.rawRest().stripLeading();
        String[] split = raw.split("\\s+", -1);
        if (split.length <= 1) {
            String prefix = raw.toLowerCase(Locale.ROOT);
            return ACTIONS.stream().filter(action -> action.startsWith(prefix));
        }
        if (split.length == 2 && List.of("toggle", "settings", "set").contains(split[0].toLowerCase(Locale.ROOT))) {
            String prefix = split[1].toLowerCase(Locale.ROOT);
            return ScriptRuntime.INSTANCE.scripts().stream().map(LoadedScript::getName).filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix));
        }
        if (split.length == 3 && split[0].equalsIgnoreCase("set")) {
            LoadedScript script = ScriptRuntime.INSTANCE.find(split[1]);
            if (script == null) return Stream.empty();
            String prefix = split[2].toLowerCase(Locale.ROOT);
            return ScriptSettingsStore.settings(script.getScript()).stream().map(Setting::id).filter(id -> id.toLowerCase(Locale.ROOT).startsWith(prefix));
        }
        return Stream.empty();
    }

    @Override
    public String getShortDesc() {
        return "Скрипты клиента из папки recoin/scripts";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of(
                "> script list — список скриптов",
                "> script reload — перезагрузить скрипты",
                "> script toggle <скрипт> — включить или выключить",
                "> script settings <скрипт> — показать настройки",
                "> script set <скрипт> <настройка> <значение> — изменить настройку",
                "> script log [строк] — последние сообщения и ошибки скриптов",
                "> script status — папка, SDK и счётчики"
        );
    }
}
