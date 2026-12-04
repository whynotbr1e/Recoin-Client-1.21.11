package ru.recoin.implement.features.commands.navigation;

import net.minecraft.text.Text;
import ru.recoin.common.QuickImports;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public abstract class NavChatCommand implements QuickImports {
    private final List<String> names;
    private final String description;
    private final String usage;

    protected NavChatCommand(String name, String description, String usage) {
        this(name, description, usage, List.of());
    }

    protected NavChatCommand(String name, String description, String usage, List<String> aliases) {
        List<String> all = new ArrayList<>();
        all.add(name.toLowerCase(Locale.ROOT));
        aliases.forEach(alias -> all.add(alias.toLowerCase(Locale.ROOT)));
        this.names = List.copyOf(all);
        this.description = description;
        this.usage = usage;
    }

    public static NavChatCommand byName(String name) {
        return NavCommandDispatcher.find(name);
    }

    public abstract void run(String[] args);

    public List<String> complete(String[] args) {
        return List.of();
    }

    protected void sendChat(String message) {
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal(message), false);
        }
    }

    public List<String> getNames() {
        return names;
    }

    public String getDescription() {
        return description;
    }

    public String getUsage() {
        return usage;
    }
}
