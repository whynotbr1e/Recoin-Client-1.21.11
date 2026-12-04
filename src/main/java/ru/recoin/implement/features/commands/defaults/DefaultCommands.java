package ru.recoin.implement.features.commands.defaults;

import ru.recoin.core.Main;
import ru.recoin.api.feature.command.ICommand;

import java.util.*;

public final class DefaultCommands {
    public static List<ICommand> createAll() {
        Main main = Main.getInstance();
        List<ICommand> commands = new ArrayList<>(Arrays.asList(
                new BoxESPCommand(main),
                new ConfigCommand(main),
                new MacroCommand(main),
                new HelpCommand(main),
                new BindCommand(main),
                new GpsCommand(),
                new VClipCommand(),
                new InvCommand(),
                new ItemDumpCommand(),
                new WayCommand(main),
                new RCTCommand(main),
                new FriendCommand(),
                new SiteCommand("irc"),
                new SiteCommand("cloud"),
                new SiteCommand("friends"),
                new SiteCommand("site"),
                new StaffCommand(),
                new ItemSearcherCommand(),
                new AiRotationCommand(),
                new SessionCommand(),
                new ScriptCommand(),
                new NeuroCommand(),
                new TokenCommand(),
                new PrefixCommand(),
                new AutoEndCommand(),
                new AutoMessageCommand(),
                new WardenCommand(),
                new WardenCommand("medka", "AutoMedka", ru.recoin.implement.features.modules.misc.AutoMedka::getInstance),
                new MinesCommand(),
                new DebugCommand(),
                new BotCommand(),
                new SpiderCommand(main),
                new TVCommand()
        ));
        return Collections.unmodifiableList(commands);
    }
}
