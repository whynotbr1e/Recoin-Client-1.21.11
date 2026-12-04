package ru.recoin.common.script.adapter;

import hex.script.api.Scoreboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ScriptScoreboard {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final int LIMIT = 15;
    private static final String[] NO_STRINGS = new String[0];
    private static final Text[] NO_TEXTS = new Text[0];
    private static final hex.script.api.Text[] NO_RICH = new hex.script.api.Text[0];
    private static final int[] NO_SCORES = new int[0];
    private static final Comparator<ScoreboardEntry> ORDER = Comparator.comparing(ScoreboardEntry::value).reversed()
            .thenComparing(ScoreboardEntry::owner, String.CASE_INSENSITIVE_ORDER);

    private final Scoreboard scoreboard = new Scoreboard(this::number, this::text, this::rich, this::lines);
    private Text titleSource;
    private hex.script.api.Text titleRich;
    private String title = "";
    private String[] lines = NO_STRINGS;
    private Text[] sources = NO_TEXTS;
    private hex.script.api.Text[] rich = NO_RICH;
    private int[] scores = NO_SCORES;
    private ScoreboardObjective objective;
    private boolean dirty = true;

    public Scoreboard scoreboard() {
        return scoreboard;
    }

    public void invalidate() {
        dirty = true;
    }

    private ScoreboardObjective sidebar() {
        if (mc.world == null || mc.player == null) return null;
        net.minecraft.scoreboard.Scoreboard board = mc.world.getScoreboard();
        Team team = board.getScoreHolderTeam(mc.player.getNameForScoreboard());
        if (team != null) {
            Formatting color = team.getColor();
            ScoreboardDisplaySlot slot = color == null ? null : ScoreboardDisplaySlot.fromFormatting(color);
            ScoreboardObjective colored = slot == null ? null : board.getObjectiveForSlot(slot);
            if (colored != null) return colored;
        }
        return board.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
    }

    private void refresh() {
        ScoreboardObjective current = sidebar();
        if (current == null) {
            if (objective != null) reset();
            return;
        }
        if (!dirty && current == objective) return;
        dirty = false;
        objective = current;
        titleSource = current.getDisplayName();
        String text = titleSource == null ? "" : ScriptClient.protect(titleSource.getString());
        if (!text.equals(title)) {
            title = text;
            titleRich = null;
        }
        net.minecraft.scoreboard.Scoreboard board = current.getScoreboard();
        List<ScoreboardEntry> entries = new ArrayList<>(board.getScoreboardEntries(current));
        entries.removeIf(ScoreboardEntry::hidden);
        entries.sort(ORDER);
        int size = Math.min(entries.size(), LIMIT);
        if (lines.length != size) {
            lines = new String[size];
            sources = new Text[size];
            rich = new hex.script.api.Text[size];
            scores = new int[size];
        }
        for (int i = 0; i < size; i++) {
            ScoreboardEntry entry = entries.get(i);
            Team team = board.getScoreHolderTeam(entry.owner());
            Text name = Team.decorateName(team, entry.name());
            String line = ScriptClient.protect(name.getString());
            if (!line.equals(lines[i])) {
                lines[i] = line;
                rich[i] = null;
            }
            sources[i] = name;
            scores[i] = entry.value();
        }
    }

    private void reset() {
        objective = null;
        titleSource = null;
        titleRich = null;
        title = "";
        lines = NO_STRINGS;
        sources = NO_TEXTS;
        rich = NO_RICH;
        scores = NO_SCORES;
    }

    private int number(int query, int index) {
        refresh();
        return switch (query) {
            case 1 -> index >= 0 && index < scores.length ? scores[index] : 0;
            case 2 -> objective == null ? 0 : 1;
            default -> lines.length;
        };
    }

    private String text(int query, int index) {
        refresh();
        if (query != 1) return title;
        return index >= 0 && index < lines.length ? lines[index] : "";
    }

    private String[] lines() {
        refresh();
        return lines;
    }

    private hex.script.api.Text rich(int query, int index) {
        refresh();
        if (query != 1) {
            if (titleRich == null) titleRich = protect(ScriptTexts.toScript(titleSource));
            return titleRich;
        }
        if (index < 0 || index >= rich.length) return hex.script.api.Text.empty();
        if (rich[index] == null) rich[index] = protect(ScriptTexts.toScript(sources[index]));
        return rich[index];
    }

    private hex.script.api.Text protect(hex.script.api.Text text) {
        for (int i = 0; i < text.parts(); i++) {
            String value = text.partText(i);
            String protectedValue = ScriptClient.protect(value);
            if (!value.equals(protectedValue)) {
                hex.script.api.Text copy = hex.script.api.Text.empty();
                for (int j = 0; j < text.parts(); j++) {
                    copy.append(ScriptClient.protect(text.partText(j)));
                    if (text.partColor(j) != 0) copy.color(text.partColor(j));
                    int flags = text.partFlags(j);
                    if ((flags & hex.script.api.Text.BOLD) != 0) copy.bold();
                    if ((flags & hex.script.api.Text.ITALIC) != 0) copy.italic();
                    if ((flags & hex.script.api.Text.UNDERLINE) != 0) copy.underline();
                    if ((flags & hex.script.api.Text.STRIKE) != 0) copy.strike();
                    if ((flags & hex.script.api.Text.MAGIC) != 0) copy.magic();
                }
                return copy;
            }
        }
        return text;
    }
}
