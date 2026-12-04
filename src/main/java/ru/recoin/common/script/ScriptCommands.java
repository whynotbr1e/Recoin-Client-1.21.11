package ru.recoin.common.script;

import hex.script.api.Command;
import hex.script.api.CommandContext;
import lombok.experimental.UtilityClass;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.ICommand;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.common.QuickLogger;
import ru.recoin.core.Main;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

@UtilityClass
public class ScriptCommands {
    private final List<Wrapper> REGISTERED = new ArrayList<>();

    public void register(Object owner, Command command) {
        if (owner == null || command == null || Main.getInstance() == null) return;
        List<String> names = new ArrayList<>();
        names.add(command.name());
        names.addAll(command.aliases());
        for (String name : names) {
            ICommand existing = Main.getInstance().getCommandRepository().getCommand(name);
            if (existing != null && !(existing instanceof Wrapper wrapper && wrapper.owner == owner)) {
                ScriptLog.INSTANCE.client(ScriptLog.WARN, "[script] имя ." + name + " уже занято");
                return;
            }
        }
        REGISTERED.removeIf(wrapper -> {
            if (wrapper.owner == owner && wrapper.getNames().contains(command.name())) {
                Main.getInstance().getCommandRepository().getRegistry().unregister(wrapper);
                return true;
            }
            return false;
        });
        Wrapper wrapper = new Wrapper(owner, command, names.toArray(new String[0]));
        REGISTERED.add(wrapper);
        Main.getInstance().getCommandRepository().getRegistry().register(wrapper);
    }

    public void remove(Object owner) {
        if (Main.getInstance() == null) return;
        REGISTERED.removeIf(wrapper -> {
            if (wrapper.owner != owner) return false;
            Main.getInstance().getCommandRepository().getRegistry().unregister(wrapper);
            return true;
        });
    }

    private void reply(String label, String message) {
        ScriptLog.INSTANCE.quiet(ScriptLog.INFO, "[" + label + "] " + message);
        net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
        if (client.player == null) return;
        client.inGameHud.getChatHud().addMessage(QuickLogger.clientMessage(Text.literal("[" + label + "] ").formatted(Formatting.GRAY)
                .append(Text.literal(message).formatted(Formatting.RESET))));
    }

    private static final class Wrapper extends ru.recoin.api.feature.command.Command {
        private final Object owner;
        private final Command command;

        Wrapper(Object owner, Command command, String[] names) {
            super(names);
            this.owner = owner;
            this.command = command;
        }

        @Override
        public void execute(String label, IArgConsumer args) {
            List<String> words = split(args.rawRest());
            Command target = command;
            String path = command.name();
            int consumed = 0;
            while (consumed < words.size()) {
                Command sub = target.subs().get(words.get(consumed).toLowerCase(Locale.ROOT));
                if (sub == null) break;
                target = sub;
                path = path + " " + sub.name();
                consumed++;
            }
            if (target.handler() == null) {
                List<String> subs = new ArrayList<>(target.subs().keySet());
                reply(path, target.usage().isEmpty() ? "подкоманды: " + String.join(", ", subs) : target.usage());
                return;
            }
            List<String> rest = new ArrayList<>(words.subList(consumed, words.size()));
            String finalPath = path;
            ScriptJar previous = ScriptContext.enter(owner);
            try {
                target.handler().run(new CommandContext(finalPath, rest, target.usage(), ScriptCommands::reply));
            } catch (Throwable e) {
                String message = e.getMessage();
                reply(finalPath, "§c" + (message == null ? e.getClass().getSimpleName() : message));
            } finally {
                ScriptContext.leave(previous);
            }
        }

        @Override
        public Stream<String> tabComplete(String label, IArgConsumer args) {
            String raw = args.rawRest();
            List<String> words = split(raw);
            boolean trailing = raw.endsWith(" ");
            if (trailing || words.isEmpty()) words.add("");
            Command target = command;
            int index = 0;
            while (index < words.size() - 1) {
                Command sub = target.subs().get(words.get(index).toLowerCase(Locale.ROOT));
                if (sub == null) break;
                target = sub;
                index++;
            }
            String prefix = words.getLast().toLowerCase(Locale.ROOT);
            List<String> options = new ArrayList<>();
            if (index == words.size() - 1) options.addAll(target.subs().keySet());
            options.addAll(target.complete(words.size() - 1 - index));
            return options.stream().filter(option -> option != null && option.toLowerCase(Locale.ROOT).startsWith(prefix));
        }

        @Override
        public String getShortDesc() {
            return command.usage().isEmpty() ? "Команда скрипта" : command.usage();
        }

        @Override
        public List<String> getLongDesc() {
            List<String> lines = new ArrayList<>();
            for (Map.Entry<String, Command> entry : command.subs().entrySet()) {
                lines.add("> " + command.name() + " " + entry.getKey() + (entry.getValue().usage().isEmpty() ? "" : " — " + entry.getValue().usage()));
            }
            return lines;
        }

        private List<String> split(String raw) {
            List<String> result = new ArrayList<>();
            for (String part : Arrays.asList(raw.trim().split("\\s+"))) {
                if (!part.isEmpty()) result.add(part);
            }
            return result;
        }
    }
}
