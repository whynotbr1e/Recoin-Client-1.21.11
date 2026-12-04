package ru.recoin.common.script.adapter;

import hex.script.api.Tab;
import hex.script.api.TabEntry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;
import net.minecraft.world.GameMode;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;

public final class ScriptTab {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final TabEntry[] NO_ENTRIES = new TabEntry[0];
    private static final String[] NO_NAMES = new String[0];
    private static final Comparator<TabEntry> ORDER = Comparator.comparing(TabEntry::name, String.CASE_INSENSITIVE_ORDER);
    private final Tab tab = new Tab(this::entries, this::entry, this::size, this::names, this::text, this::rich);
    private TabEntry[] cachedEntries = NO_ENTRIES;
    private String[] cachedTeams = NO_NAMES;
    private int entriesSize = -1;
    private int entriesHash;
    private int teamsSize = -1;
    private int teamsHash;

    public Tab tab() {
        return tab;
    }

    private Scoreboard scoreboard() {
        return mc.world == null ? null : mc.world.getScoreboard();
    }

    private String string(Text text) {
        return text == null ? "" : text.getString();
    }

    private Team team(Scoreboard scoreboard, String name) {
        return scoreboard != null && name != null && !name.isEmpty() ? scoreboard.getScoreHolderTeam(name) : null;
    }

    private String[] names(int query, String team) {
        Scoreboard scoreboard = scoreboard();
        if (scoreboard == null) {
            cachedTeams = NO_NAMES;
            teamsSize = -1;
            return NO_NAMES;
        }
        if (query != 1) return teams(scoreboard);
        Team found = scoreboard.getTeam(team);
        if (found == null) return NO_NAMES;
        Collection<String> players = found.getPlayerList();
        return players.isEmpty() ? NO_NAMES : players.toArray(new String[0]);
    }

    private String[] teams(Scoreboard scoreboard) {
        Collection<Team> teams = scoreboard.getTeams();
        int size = teams.size();
        int hash = 1;
        for (Team team : teams) hash = 31 * hash + team.getName().hashCode();
        if (size == teamsSize && hash == teamsHash) return cachedTeams;
        String[] result = new String[size];
        int index = 0;
        for (Team team : teams) {
            if (index == result.length) break;
            result[index++] = team.getName();
        }
        if (index < result.length) result = Arrays.copyOf(result, index);
        Arrays.sort(result);
        cachedTeams = result;
        teamsSize = size;
        teamsHash = hash;
        return result;
    }

    private int size() {
        ClientPlayNetworkHandler handler = mc.getNetworkHandler();
        return handler == null ? 0 : handler.getPlayerList().size();
    }

    private hex.script.api.Text rich(int query, String name) {
        Scoreboard scoreboard = scoreboard();
        Team team = scoreboard == null ? null : scoreboard.getTeam(name);
        return team == null ? hex.script.api.Text.empty() : ScriptTexts.toScript(query == 1 ? team.getSuffix() : team.getPrefix());
    }

    private TabEntry entry(String name) {
        for (TabEntry entry : entries()) {
            if (entry.is(name)) return entry;
        }
        return null;
    }

    private String text(int query, String name) {
        if (query >= 2) {
            Scoreboard scoreboard = scoreboard();
            Team team = scoreboard == null ? null : scoreboard.getTeam(name);
            if (team == null) return "";
            return switch (query) {
                case 2 -> string(team.getPrefix());
                case 3 -> string(team.getSuffix());
                default -> string(team.getDisplayName());
            };
        }
        if (mc.inGameHud == null || mc.getNetworkHandler() == null) return "";
        PlayerListHud hud = mc.inGameHud.getPlayerListHud();
        return string(query == 1 ? hud.footer : hud.header);
    }

    private int hash(Collection<PlayerListEntry> all, Collection<PlayerListEntry> listed, Scoreboard scoreboard) {
        int hash = 1;
        for (PlayerListEntry entry : all) {
            GameMode mode = entry.getGameMode();
            hash = 31 * hash + entry.getProfile().id().hashCode();
            hash = 31 * hash + entry.getLatency();
            hash = 31 * hash + (mode == null ? -1 : mode.getIndex());
            hash = 31 * hash + System.identityHashCode(entry.getDisplayName());
            hash = 31 * hash + (listed.contains(entry) ? 1 : 0);
            Team team = team(scoreboard, entry.getProfile().name());
            if (team != null) {
                hash = 31 * hash + team.getName().hashCode();
                hash = 31 * hash + System.identityHashCode(team.getPrefix());
                hash = 31 * hash + System.identityHashCode(team.getSuffix());
            }
        }
        return hash;
    }

    private TabEntry[] entries() {
        ClientPlayNetworkHandler handler = mc.getNetworkHandler();
        if (handler == null) {
            cachedEntries = NO_ENTRIES;
            entriesSize = -1;
            return NO_ENTRIES;
        }
        Collection<PlayerListEntry> all = handler.getPlayerList();
        Collection<PlayerListEntry> listed = handler.getListedPlayerListEntries();
        Scoreboard scoreboard = scoreboard();
        int size = all.size();
        int hash = hash(all, listed, scoreboard);
        if (size == entriesSize && hash == entriesHash) return cachedEntries;
        TabEntry[] result = new TabEntry[size];
        int index = 0;
        for (PlayerListEntry entry : all) {
            if (index == result.length) break;
            result[index++] = convert(entry, listed, scoreboard);
        }
        if (index < result.length) result = Arrays.copyOf(result, index);
        Arrays.sort(result, ORDER);
        cachedEntries = result;
        entriesSize = size;
        entriesHash = hash;
        return result;
    }

    private TabEntry convert(PlayerListEntry entry, Collection<PlayerListEntry> listed, Scoreboard scoreboard) {
        String name = entry.getProfile().name();
        if (name == null) name = "";
        Team team = team(scoreboard, name);
        String prefix = team == null ? "" : string(team.getPrefix());
        String suffix = team == null ? "" : string(team.getSuffix());
        Text display = entry.getDisplayName();
        GameMode mode = entry.getGameMode();
        TabEntry result = new TabEntry();
        result.set(name, entry.getProfile().id().toString(), display == null ? prefix + name + suffix : display.getString(),
                entry.getLatency(), mode == null ? -1 : mode.getIndex(), team == null ? "" : team.getName(), prefix, suffix, skin(entry),
                listed.contains(entry));
        return result;
    }

    private String skin(PlayerListEntry entry) {
        try {
            return String.valueOf(entry.getSkinTextures().body().texturePath());
        } catch (Throwable e) {
            return "";
        }
    }
}
