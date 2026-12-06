package ru.recoin.implement.screens.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;
import ru.kotopushka.protection.cloudconfig.config.CloudConfig;
import ru.kotopushka.protection.friends.Player;
import ru.kotopushka.protection.friends.FriendLists;
import ru.recoin.common.site.MarketClient;
import ru.recoin.common.site.SiteService;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.core.Main;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class SitePanel {
    public enum Page { CLOUD, MARKET, FRIENDS }
    private record Rect(float x, float y, float width, float height) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + width && my >= y && my < y + height; }
    }
    private record Row(long id, String title, String detail, String action, String secondary) {}
    private final SiteService site = SiteService.INSTANCE;
    private final Map<Rect, Runnable> buttons = new LinkedHashMap<>();
    private List<CloudConfig> configs = List.of();
    private List<MarketClient.Item> market = List.of();
    private List<Player> found = List.of();
    private Page page;
    private String friendTab = "Друзья";
    private String name = "";
    private String message = "";
    private String query = "";
    private long searchAt;
    private String armed = "";
    private long armedAt;
    private int generation;
    private boolean busy;
    private boolean editing;
    private boolean selectedName;
    private boolean opened;
    private float scroll;
    private float scrollTarget;
    private final Map<String, ru.recoin.api.system.animation.Animation> buttonAnimations = new LinkedHashMap<>();
    private String buttonGroup = "";
    private Rect list;
    private Rect input;
    private List<Row> cachedRows = List.of();
    private Page rowsPage;
    private String rowsFilter;
    private String rowsTab;
    private List<CloudConfig> rowsConfigs;
    private List<MarketClient.Item> rowsMarket;
    private FriendLists rowsFriends;
    private List<Player> rowsFound;

    private String rowsLanguage;

    public SitePanel(Page page) { this.page = page; }

    private static boolean isRu() {
        return MenuDescriptionLocalizer.isRussian();
    }

    private static String friendTabLabel(String key) {
        if (isRu()) return key;
        return switch (key) {
            case "Друзья" -> "Friends";
            case "Заявки" -> "Requests";
            case "Отправленные" -> "Sent";
            default -> key;
        };
    }

    public void open(Page page) {
        this.page = page;
        generation++;
        buttonAnimations.clear();
        busy = false;
        scroll = scrollTarget = 0;
        editing = false;
        selectedName = false;
        query = "";
        found = List.of();
        armed = "";
        message = "";
        opened = true;
        refresh();
    }

    private <T> void run(CompletableFuture<T> future, Consumer<T> done) {
        int requestGeneration = generation;
        busy = true;
        message = isRu() ? "Загрузка…" : "Loading…";
        future.whenComplete((value, error) -> MinecraftClient.getInstance().execute(() -> {
            if (requestGeneration != generation) return;
            busy = false;
            if (error != null) { message = SiteService.describe(error); return; }
            try { done.accept(value); }
            catch (Exception failure) { message = SiteService.describe(failure); }
        }));
    }

    private void refresh() {
        switch (page) {
            case CLOUD -> run(site.configs(), value -> { configs = value; message = (isRu() ? "Облачные конфиги: " : "Cloud configs: ") + value.size(); });
            case MARKET -> run(site.market(), value -> { market = value; message = isRu() ? "Купленные конфиги доступны во вкладке «Облако»" : "Purchased configs are available in the Cloud tab"; });
            case FRIENDS -> run(site.refreshFriends(), value -> message = isRu() ? "Список друзей обновлён" : "Friends list updated");
        }
    }

    public void render(DrawContext context, MatrixStack matrix, float x, float y, float width, float height,
                       int mouseX, int mouseY, String filter) {
        boolean ru = isRu();
        if (!opened) open(page);
        buttons.clear();
        buttonGroup = "header";
        input = null;
        float right = x + width;
        if (page == Page.CLOUD) {
            input = new Rect(x, y, width - 194, 22);
            MenuKit.field(matrix, input.x, input.y, input.width, input.height, name,
                    ru ? "Имя облачного конфига" : "Cloud config name", editing, selectedName);
            button(matrix, new Rect(right - 188, y, 90, 22), ru ? "Сохранить" : "Save", () -> {
                if (name.isBlank() || name.strip().length() > 64) { message = isRu() ? "Введите имя до 64 символов" : "Enter a name up to 64 characters"; return; }
                run(site.saveConfig(name.strip()), created -> { name = ""; refresh(); });
            }, mouseX, mouseY);
        } else if (page == Page.FRIENDS) {
            float tx = x;
            for (String tab : List.of("Друзья", "Заявки", "Отправленные")) {
                String current = tab;
                Rect rect = new Rect(tx, y, 92, 22);
                button(matrix, rect, friendTabLabel(tab), () -> { friendTab = current; scroll = scrollTarget = 0; }, mouseX, mouseY);
                if (friendTab.equals(tab)) MenuStyle.fill(matrix, tx + 8, y + 21, 76, 1, 0, MenuStyle.accent());
                tx += 96;
            }
        }
        button(matrix, new Rect(right - 92, y, 92, 22), ru ? "Обновить" : "Refresh", this::refresh, mouseX, mouseY);
        float statusY = y + 30;
        MenuStyle.font(9.0F).drawString(matrix, MenuStyle.fit(site.status(), width - 102, 9.0F), x + 2, statusY, MenuStyle.MUTED);
        button(matrix, new Rect(right - 92, y + 26, 92, 19), ru ? "Подключить" : "Connect", () -> {
            site.reconnect();
            refresh();
        }, mouseX, mouseY);

        if (page == Page.FRIENDS) {
            if (!filter.equals(query)) {
                query = filter;
                searchAt = System.currentTimeMillis() + 350;
                found = List.of();
                scroll = scrollTarget = 0;
            }
            if (!query.isBlank() && searchAt > 0 && System.currentTimeMillis() >= searchAt && !busy) {
                searchAt = 0;
                String search = query;
                run(site.searchFriends(search), players -> {
                    if (query.equals(search)) { found = players; message = (isRu() ? "Найдено: " : "Found: ") + players.size(); }
                });
            }
        }

        List<Row> rows = rows(filter);
        list = new Rect(x, y + 51, width, Math.max(20, height - 78));
        float contentHeight = rows.size() * 38.0F;
        float limit = Math.max(0, contentHeight - list.height);
        scrollTarget = Math.max(-limit, Math.min(0, scrollTarget));
        scroll = Math.max(-limit, (float) MathUtil.interpolateSmooth(1.6, scroll, scrollTarget));
        var scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), list.x, list.y, list.width, list.height);
        try {
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                buttonGroup = Long.toString(row.id);
                float rowY = list.y + i * 38 + scroll;
                if (rowY + 36 < list.y || rowY > list.y + list.height) continue;
                MenuStyle.fill(matrix, x, rowY, width - 6, 35, 5, 0x08FFFFFF);
                MenuStyle.medium(10.5F).drawString(matrix, MenuStyle.fitMedium(SiteService.clean(row.title), width - 196, 10.5F), x + 8, rowY + 6, MenuStyle.TEXT);
                MenuStyle.font(9.0F).drawString(matrix, MenuStyle.fit(SiteService.clean(row.detail), width - 196, 9.0F), x + 8, rowY + 20, MenuStyle.MUTED);
                if (page == Page.CLOUD) {
                    button(matrix, new Rect(right - 187, rowY + 7, 62, 21), ru ? "Загрузить" : "Load", () -> action(row, false), mouseX, mouseY);
                    button(matrix, new Rect(right - 122, rowY + 7, 57, 21), ru ? "Записать" : "Update", () -> {
                        if (confirm("update:" + row.id)) configs.stream().filter(c -> c.id() == row.id).findFirst()
                                .ifPresent(c -> run(site.updateConfig(c), result -> refresh()));
                    }, mouseX, mouseY);
                    button(matrix, new Rect(right - 62, rowY + 7, 55, 21), ru ? "Удалить" : "Delete", () -> {
                        if (confirm("delete:" + row.id)) run(site.deleteConfig(row.id), result -> refresh());
                    }, mouseX, mouseY);
                } else {
                    button(matrix, new Rect(right - 174, rowY + 7, 79, 21), row.action,
                            () -> action(row, false), mouseX, mouseY);
                    if (!row.secondary.isBlank()) button(matrix, new Rect(right - 91, rowY + 7, 79, 21), row.secondary,
                            () -> action(row, true), mouseX, mouseY);
                }
            }
            if (rows.isEmpty()) {
                MenuKit.centered(matrix, MenuStyle.medium(11), busy ? (ru ? "Загрузка…" : "Loading…") : (ru ? "Список пуст" : "List is empty"),
                        x + width / 2, list.y + 40, MenuStyle.MUTED);
            }
        } finally { scissor.pop(); }
        MenuKit.scrollbar(matrix, right - 2, list.y, list.height, contentHeight, scroll);
        MenuStyle.font(9.0F).drawString(matrix, MenuStyle.fit(message, width, 9.0F), x + 2, y + height - 12, MenuStyle.MUTED);
    }

    private List<Row> rows(String filter) {
        String lang = isRu() ? "ru" : "en";
        FriendLists friends = site.friends();
        if (rowsPage == page && filter.equals(rowsFilter) && friendTab.equals(rowsTab) && lang.equals(rowsLanguage)
                && rowsConfigs == configs && rowsMarket == market && rowsFriends == friends && rowsFound == found) return cachedRows;
        List<Row> result = createRows(filter, friends);
        rowsPage = page;
        rowsFilter = filter;
        rowsTab = friendTab;
        rowsLanguage = lang;
        rowsConfigs = configs;
        rowsMarket = market;
        rowsFriends = friends;
        rowsFound = found;
        cachedRows = List.copyOf(result);
        return cachedRows;
    }

    private List<Row> createRows(String filter, FriendLists friends) {
        boolean ru = isRu();
        if (page == Page.CLOUD) return configs.stream().filter(c -> MenuSearch.matches(c.title(), filter))
                .map(c -> new Row(c.id(), c.title(), "#" + c.id() + " · " + SiteService.clean(c.ownerName()),
                        ru ? "Загрузить" : "Load", ru ? "Действия" : "Actions")).toList();
        if (page == Page.MARKET) return market.stream().filter(c -> MenuSearch.matches(c.title(), filter))
                .map(c -> new Row(c.id(), c.title(), SiteService.clean(c.author()) + " · " + (c.price() == 0 ? (ru ? "Бесплатно" : "Free") : c.price() + " ₽"),
                        ru ? "На сайте" : "Website", ru ? "Скачать" : "Download")).toList();
        List<Player> players = switch (friendTab) {
            case "Заявки" -> friends.incoming();
            case "Отправленные" -> friends.outgoing();
            default -> friends.friends();
        };
        List<Row> rows = new ArrayList<>();
        for (Player player : players) {
            if (!MenuSearch.matches(player.nickname() + " " + player.uid(), filter)) continue;
            String detail = "#" + player.uid() + " · " + (player.online() ? (ru ? "В сети" : "Online") : (ru ? "Не в сети" : "Offline"));
            if (player.game() != null) detail += " · " + SiteService.clean(player.game().activity());
            rows.add(new Row(player.uid(), player.nickname(), detail,
                    friendTab.equals("Заявки") ? (ru ? "Принять" : "Accept")
                            : friendTab.equals("Отправленные") ? (ru ? "Отменить" : "Cancel") : (ru ? "Удалить" : "Remove"),
                    friendTab.equals("Заявки") ? (ru ? "Отклонить" : "Decline") : ""));
        }
        if (!filter.isBlank()) {
            java.util.Set<Long> knownUids = new java.util.HashSet<>();
            for (Player player : friends.friends()) knownUids.add(player.uid());
            for (Player player : friends.incoming()) knownUids.add(player.uid());
            for (Player player : friends.outgoing()) knownUids.add(player.uid());
            for (Player player : found) {
                boolean known = knownUids.contains(player.uid());
                if (!known) rows.add(new Row(player.uid(), player.nickname(), "#" + player.uid(), ru ? "Добавить" : "Add", ""));
            }
        }
        return rows;
    }

    private void action(Row row, boolean secondary) {
        if (page == Page.MARKET) {
            if (!secondary) { Util.getOperatingSystem().open(URI.create("https://recoindlc.fun/market")); return; }
            run(site.marketContent(row.id), content -> apply(content));
            return;
        }
        if (page == Page.CLOUD) {
            run(site.configContent(row.id), this::apply);
            return;
        }
        String label = secondary ? row.secondary : row.action;
        String action = switch (label) {
            case "Принять", "Accept" -> "accept";
            case "Отклонить", "Decline" -> "decline";
            case "Отменить", "Cancel" -> "cancel";
            case "Добавить", "Add" -> "request";
            default -> "remove";
        };
        if (action.equals("remove") && !confirm("friend:" + row.id)) return;
        run(site.friendAction(action, row.id), result -> message = isRu() ? "Список друзей обновлён" : "Friends list updated");
    }

    private boolean confirm(String action) {
        if (!armed.equals(action) || System.currentTimeMillis() - armedAt > 5000) {
            armed = action;
            armedAt = System.currentTimeMillis();
            message = isRu() ? "Повторите действие в течение 5 секунд для подтверждения" : "Repeat action within 5 seconds to confirm";
            return false;
        }
        armed = "";
        return true;
    }

    private void apply(String content) {
        try { site.applyConfig(content); message = isRu() ? "Конфиг загружен. Предыдущие настройки сохранены локально" : "Config loaded. Previous settings backed up locally"; }
        catch (Exception error) { message = SiteService.describe(error); }
    }

    private void button(MatrixStack matrix, Rect bounds, String label, Runnable action, int mouseX, int mouseY) {
        MenuKit.button(matrix, bounds.x, bounds.y, bounds.width, bounds.height, label, MenuKit.Kind.SECONDARY,
                !busy, MenuStyle.toggleProgress(buttonAnimations, buttonGroup + ":" + label, !busy && bounds.contains(mouseX, mouseY)));
        if (!busy) buttons.put(bounds, action);
    }

    public boolean mouseClicked(double x, double y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        editing = input != null && input.contains(x, y);
        selectedName = editing && !name.isEmpty();
        if (editing) return true;
        for (var entry : buttons.entrySet()) {
            if (entry.getKey().contains(x, y) && (list == null || entry.getKey().y < list.y || list.contains(x, y))) {
                entry.getValue().run();
                return true;
            }
        }
        return false;
    }

    public boolean mouseScrolled(double x, double y, double amount) {
        if (list == null || !list.contains(x, y)) return false;
        scrollTarget += (float) amount * 30;
        return true;
    }

    public boolean keyPressed(int key, int modifiers) {
        if (!editing) return false;
        if (key == GLFW.GLFW_KEY_A && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) selectedName = true;
        else if (key == GLFW.GLFW_KEY_BACKSPACE) {
            name = selectedName || name.isEmpty() ? "" : name.substring(0, name.length() - 1);
            selectedName = false;
        } else if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) editing = false;
        return true;
    }

    public boolean charTyped(char character) {
        if (!editing || Character.isISOControl(character)) return false;
        if (selectedName) { name = ""; selectedName = false; }
        if (name.length() < 64) name += character;
        return true;
    }
}
