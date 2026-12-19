package ru.recoin.implement.features.draggables;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Formatting;
import net.minecraft.util.Language;
import net.minecraft.world.GameMode;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;

import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StaffRoleMatcher;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.api.repository.staff.StaffRegistry;

import java.util.*;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

public class StaffList extends AbstractDraggable {
    private static final float MIN_WIDTH = 83.5F;
    private static final float ROW_STEP = 11.5F;
    protected static final int STATUS_VANISH = 0xFFFF6B80;
    protected static final int STATUS_NEAR = 0xFFFFB454;
    protected static final int STATUS_ONLINE = 0xFF5CF2C4;
    public static StaffList getInstance() {
        return Instance.getDraggable(StaffList.class);
    }

    public final Map<PlayerListEntry, Animation> list = new LinkedHashMap<>();
    private final Set<String> scoreboardPlayers = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final StaffRoleMatcher roleMatcher = new StaffRoleMatcher(Formatting::strip);
    private final Map<UUID, PlayerListEntry> staffById = new HashMap<>();
    private final Map<String, PlayerListEntry> staffByName = new HashMap<>();
    private final Map<Text, Boolean> teamTextRoles = new IdentityHashMap<>();
    private final Map<String, String> foldedNames = new HashMap<>();
    private final Map<UUID, DisplayRole> displayRoles = new HashMap<>();
    private Scoreboard roleScoreboard;
    private Language roleLanguage;
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final int ROLE_CACHE_LIMIT = 8192;

    public StaffList() {
        super("Staff", 130, 78, 84, 46, true);
    }

    @Override
    public boolean visible() {
        return !list.isEmpty() || PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    @Override
    public void tick() {
        if (mc.player == null || mc.world == null) {
            list.clear();
            scoreboardPlayers.clear();
            staffById.clear();
            staffByName.clear();
            clearRoleCaches(null, null);
            return;
        }
        ClientPlayNetworkHandler network = mc.player.networkHandler;
        Scoreboard scoreboard = mc.world.getScoreboard();
        Language language = Language.getInstance();
        if (roleScoreboard != scoreboard || roleLanguage != language) clearRoleCaches(scoreboard, language);
        Collection<PlayerListEntry> playerList = network.getPlayerList();
        staffById.clear();
        staffByName.clear();
        list.keySet().removeIf(entry -> {
            GameProfile profile = entry.getProfile();
            String name = foldName(profile.name());
            if (staffById.containsKey(profile.id()) || staffByName.containsKey(name)) return true;
            staffById.put(profile.id(), entry);
            staffByName.put(name, entry);
            return false;
        });
        for (PlayerListEntry entry : playerList) {
            GameProfile profile = entry.getProfile();
            if (profile == null) continue;
            Team team = scoreboard.getScoreHolderTeam(profile.name());
            Text displayName = entry.getDisplayName();
            String name = foldName(profile.name());
            if (staffById.containsKey(profile.id()) || staffByName.containsKey(name)
                    || StaffRegistry.contains(profile.name()) || hasStaffRole(team)
                    || displayName != null && hasStaffDisplayRole(profile, displayName)) {
                Text staffDisplayName = displayName == null
                        ? Team.decorateName(team, Text.literal(profile.name())) : displayName;
                trackStaff(profile, staffDisplayName, staffById, staffByName);
            }
        }
        scoreboardPlayers.clear();
        boolean namedStaff = !StaffRegistry.isEmpty();
        for (Team team : scoreboard.getTeams()) {
            if (team.getPlayerList().isEmpty()) continue;
            boolean staffTeam = hasStaffRole(team);
            if (!staffTeam && !namedStaff && staffByName.isEmpty()) continue;
            for (String name : team.getPlayerList()) {
                if (staffByName.containsKey(foldName(name))) {
                    scoreboardPlayers.add(name);
                    continue;
                }
                if (!staffTeam && (!namedStaff || !StaffRegistry.contains(name))) continue;
                if (!PLAYER_NAME.matcher(name).matches()) continue;
                PlayerListEntry onlineEntry = network.getPlayerListEntry(name);
                GameProfile profile = onlineEntry == null
                        ? new GameProfile(UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)), name)
                        : onlineEntry.getProfile();
                trackStaff(profile, Team.decorateName(team, Text.literal(name)), staffById, staffByName);
                scoreboardPlayers.add(name);
            }
        }
        for (Map.Entry<PlayerListEntry, Animation> staff : list.entrySet()) {
            boolean inTab = network.getPlayerListEntry(staff.getKey().getProfile().id()) != null;
            String name = staff.getKey().getProfile().name();
            boolean onScoreboard = name != null && !name.isBlank() && scoreboardPlayers.contains(name);
            if (!inTab && !onScoreboard) {
                staff.getValue().setDirection(Direction.BACKWARDS);
            } else {
                staff.getValue().setDirection(Direction.FORWARDS);
            }
        }
        list.values().removeIf(s -> s.isFinished(Direction.BACKWARDS));
        super.tick();
    }

    private boolean hasStaffRole(Team team) {
        return team != null && (hasStaffRole(team.getPrefix()) || hasStaffRole(team.getSuffix()));
    }

    private boolean hasStaffRole(Text text) {
        Boolean cached = teamTextRoles.get(text);
        if (cached != null) return cached;
        boolean staff = roleMatcher.matches(text.getString());
        if (teamTextRoles.size() >= ROLE_CACHE_LIMIT) teamTextRoles.clear();
        teamTextRoles.put(text, staff);
        return staff;
    }

    private boolean hasStaffDisplayRole(GameProfile profile, Text display) {
        DisplayRole cached = displayRoles.get(profile.id());
        if (cached != null && cached.text() == display && cached.name().equals(profile.name())) return cached.staff();
        boolean staff = roleMatcher.matchesDisplay(display.getString(), profile.name());
        if (displayRoles.size() >= ROLE_CACHE_LIMIT) displayRoles.clear();
        displayRoles.put(profile.id(), new DisplayRole(display, profile.name(), staff));
        return staff;
    }

    private String foldName(String name) {
        String existing = foldedNames.get(name);
        if (existing != null) return existing;
        if (foldedNames.size() >= ROLE_CACHE_LIMIT) foldedNames.clear();
        String key = name.toLowerCase(Locale.ROOT);
        foldedNames.put(name, key);
        return key;
    }

    private void clearRoleCaches(Scoreboard scoreboard, Language language) {
        foldedNames.clear();
        teamTextRoles.clear();
        displayRoles.clear();
        roleMatcher.clear();
        roleScoreboard = scoreboard;
        roleLanguage = language;
    }

    private record DisplayRole(Text text, String name, boolean staff) {}

    private void trackStaff(GameProfile profile, Text displayName, Map<UUID, PlayerListEntry> staffById,
                            Map<String, PlayerListEntry> staffByName) {
        String name = foldName(profile.name());
        PlayerListEntry existing = staffById.get(profile.id());
        if (existing == null) existing = staffByName.get(name);
        if (existing != null && existing.getProfile().id().equals(profile.id())) {
            existing.setDisplayName(displayName);
            return;
        }
        PlayerListEntry player = new PlayerListEntry(profile, false);
        player.setDisplayName(displayName);
        Animation animation = existing == null ? null : list.remove(existing);
        if (existing != null) staffById.remove(existing.getProfile().id());
        list.put(player, animation == null ? DimasikHud.rowAnimation() : animation);
        staffById.put(profile.id(), player);
        staffByName.put(name, player);
        if (existing == null && Hud.getInstance().notificationSettings.isSelected("Staff Join")) {
            Notifications.getInstance().addList(Text.empty().append(displayName).append(" - Зашел на сервер!"), 5000);
        }
    }

    @Override
    public void drawDraggable(DrawContext context) {
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        rows.clear();
        if (list.isEmpty()) {
            rows.addAll(PREVIEW);
        } else {
            for (Map.Entry<PlayerListEntry, Animation> staff : list.entrySet()) {
                PlayerListEntry player = staff.getKey();
                if (player == null) continue;
                String name = player.getProfile().name();
                Identifier skin = HudKit.skin(player);
                int status = getStaffStatusColor(player);
                float alpha = HudStyle.clamp01((float) staff.getValue().getOutputValue());
                int i = rows.size();
                Row row = i < rowPool.size() ? rowPool.get(i) : null;
                if (row == null || !row.name.equals(name) || !java.util.Objects.equals(row.skin, skin)
                        || row.status != status || row.alpha != alpha) {
                    row = new Row(name, skin, status, alpha);
                    if (i == rowPool.size()) rowPool.add(row);
                    else rowPool.set(i, row);
                }
                rows.add(row);
            }
        }
        if (HudKit.isHud2()) drawRows(context, matrix);
        else drawList(context, matrix);
    }

    private void drawList(DrawContext context, MatrixStack matrix) {
        FontRenderer font = HudKit.font(11);
        FontRenderer stateFont = HudKit.font(10);
        float width = MIN_WIDTH;
        float count = 0.0F;
        for (Row row : rows) {
            width = Math.max(width, 6.0F + 5.0F + 3.5F + HudKit.width(font, row.name) + 3.5F
                    + chipWidth(stateFont, stateLabel(row.status)) + 6.0F);
            count += row.alpha;
        }
        setWidth((int) Math.ceil(width));
        float height = 22.5F + Math.max(1.0F, count) * ROW_STEP;
        setHeight((int) Math.ceil(height));

        float x = getX();
        float y = getY();
        float left = x + 6.0F;
        float right = x + getWidth() - 6.0F;
        HudKit.panel(matrix, x, y, getWidth(), getHeight(), 0);
        HudStyle.text(matrix, HudKit.font(12), "Staff", left, y + 3.5F, 8.5F, HudKit.TEXT);
        HudKit.iconRight(context, HudKit.USERS, right, y + 3.5F + 8.5F * 0.5F, HudKit.HEADER_ICON, HudKit.accent());
        FontRenderer section = HudKit.font(7);
        HudStyle.text(matrix, section, "ONLINE", left, y + 14.5F, 4.0F, HudKit.MUTED);
        String online = HudKit.number(list.size());
        section.drawAligned(online, right, HudStyle.textY(section, online, y + 14.5F, 4.0F), 1.0F, HudKit.MUTED);

        float top = y + 21.0F;
        for (Row row : rows) {
            float rowTop = top;
            HudStyle.withAlpha(row.alpha, () -> {
                HudKit.head(context, row.skin, left, rowTop + 2.0F, 5.0F, 2.5F, 0xFFFFFFFF);
                String state = stateLabel(row.status);
                float chip = chipWidth(stateFont, state);
                float nameX = left + 8.5F;
                HudStyle.text(matrix, font, HudKit.fit(font, row.name, right - chip - 3.5F - nameX), nameX, rowTop,
                        9.0F, HudKit.TEXT);
                HudKit.chip(matrix, right - chip, rowTop + 0.5F, chip, 8.0F, 2.5F, HudKit.CHIP, HudKit.CHIP_OUTLINE, 0.35F);
                stateFont.drawAligned(state, right - chip * 0.5F, HudStyle.textY(stateFont, state, rowTop + 0.5F, 8.0F),
                        0.5F, stateColor(row.status, HudKit.SUCCESS));
            });
            top += row.alpha * ROW_STEP;
        }
    }

    private static float chipWidth(FontRenderer font, String state) {
        return Math.max(21.5F, HudKit.width(font, state) + 6.0F);
    }

    private final DimasikHud.Rows layout = new DimasikHud.Rows();

    private void drawRows(DrawContext context, MatrixStack matrix) {
        FontRenderer font = HudKit.font(13);
        float width = 63.0F;
        for (Row row : rows) {
            width = Math.max(width, DimasikHud.rowWidth(font, row.name, stateLabel(row.status), true));
        }
        setWidth((int) Math.ceil(width));
        layout.update(rows.size(), index -> rows.get(index).alpha);
        setHeight((int) Math.ceil(layout.height()));
        float x = getX();
        float y = getY();
        DimasikHud.header(matrix, x, y, getWidth(), getHeight(), "O", "StaffList");
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            float alpha = layout.alpha(i);
            float top = y + layout.top(i) - (1.0F - alpha) * DimasikHud.ROW_HEIGHT * 0.5F;
            HudStyle.withAlpha(alpha, () -> {
                DimasikHud.row(matrix, font, x, top, getWidth(), row.name, stateLabel(row.status), true);
                HudKit.head(context, row.skin, x + 5.0F,
                        top + (DimasikHud.ROW_HEIGHT - DimasikHud.ROW_ICON) * 0.5F,
                        DimasikHud.ROW_ICON, 1.0F, 0xFFFFFFFF);
            });
        }
    }

    private static String stateLabel(int status) {
        if (status == STATUS_VANISH) return "VANISH";
        if (status == STATUS_NEAR) return "NEAR";
        return "ACTIVE";
    }

    private static int stateColor(int status, int active) {
        if (status == STATUS_VANISH) return HudKit.DANGER;
        if (status == STATUS_NEAR) return HudKit.GOLD;
        return active;
    }

    private record Row(String name, Identifier skin, int status, float alpha) {
    }

    private static final List<Row> PREVIEW = List.of(
            new Row("moder_ivan", null, STATUS_ONLINE, 1.0F),
            new Row("Sakura", null, STATUS_VANISH, 1.0F));
    private final List<Row> rowPool = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();

    protected String roleLabel(PlayerListEntry player) {
        Text displayName = player.getDisplayName();
        if (displayName == null) return "";
        String full = ColorUtil.removeFormatting(displayName.getString());
        String name = player.getProfile().name();
        int index = full.indexOf(name);
        String prefix = cleanRole(index >= 0 ? full.substring(0, index) : full.replace(name, ""));
        if (prefix.isEmpty() && index >= 0) {
            prefix = cleanRole(full.substring(index + name.length()));
            int space = prefix.indexOf(' ');
            if (space > 0) prefix = prefix.substring(0, space);
        }
        return prefix.length() > 16 ? prefix.substring(0, 16) : prefix;
    }

    private static final java.util.regex.Pattern ROLE_JUNK = java.util.regex.Pattern.compile("[^\\p{L}\\p{N}. -]");
    private static final java.util.regex.Pattern ROLE_SPACES = java.util.regex.Pattern.compile("\\s+");
    private static final java.util.regex.Pattern ROLE_EDGES = java.util.regex.Pattern.compile("^[ .-]+|[ .-]+$");

    private static String cleanRole(String text) {
        String cleaned = ROLE_JUNK.matcher(text).replaceAll(" ");
        cleaned = ROLE_SPACES.matcher(cleaned).replaceAll(" ");
        return ROLE_EDGES.matcher(cleaned).replaceAll("");
    }

    protected int getStaffStatusColor(PlayerListEntry entry) {
        PlayerListEntry onlineEntry = mc.getNetworkHandler() == null
                ? null
                : mc.getNetworkHandler().getPlayerListEntry(entry.getProfile().id());
        if (onlineEntry == null || onlineEntry.getGameMode() == GameMode.SPECTATOR) {
            return STATUS_VANISH;
        }
        if (mc.world != null && mc.world.getPlayerByUuid(entry.getProfile().id()) != null) {
            return STATUS_NEAR;
        }
        return STATUS_ONLINE;
    }
}
