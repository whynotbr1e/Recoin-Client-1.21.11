package ru.recoin.api.feature.command.datatypes;

import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Team;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.command.helpers.TabCompleteHelper;

import java.util.Collection;
import java.util.stream.Stream;

public enum TabPlayerDataType implements IDatatypeFor<Team> {
    INSTANCE;

    @Override
    public Stream<String> tabComplete(IDatatypeContext ctx) throws CommandException {
        String prefix = ctx.getConsumer().getString();
        if (mc.getNetworkHandler() == null) {
            return Stream.empty();
        }
        return new TabCompleteHelper()
                .append(mc.getNetworkHandler().getPlayerList().stream()
                        .map(PlayerListEntry::getProfile)
                        .map(profile -> profile.name())
                        .filter(name -> name != null && !name.isBlank())
                        .distinct()
                        .limit(500))
                .filterPrefix(prefix)
                .sortAlphabetically()
                .stream();
    }

    @Override
    public Team get(IDatatypeContext datatypeContext) throws CommandException {
        final String username = datatypeContext.getConsumer().getString();
        return getTeam().stream()
                .filter(s -> s.getName().equalsIgnoreCase(username))
                .findFirst().orElse(null);
    }

    public Collection<Team> getTeam() {
        return mc.world.getScoreboard().getTeams();
    }
}
