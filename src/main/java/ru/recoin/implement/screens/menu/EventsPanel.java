package ru.recoin.implement.screens.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import ru.recoin.api.repository.way.WayRepository;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.core.Main;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class EventsPanel {
    private static final String TAB_ALL = "all";
    private static final String TAB_ACTIVE = "active";
    private static final String TAB_WAITING = "waiting";
    private static final Pattern INT_PATTERN = Pattern.compile("-?\\d+");

    private final TelegramEventsService service = TelegramEventsService.getInstance();
    private final Map<String, Rect> tabBounds = new LinkedHashMap<>();
    private final Map<String, Float> hover = new LinkedHashMap<>();
    private final List<EventAction> actions = new ArrayList<>();

    private boolean mines;
    private static final String EVENTS = "events";
    private static final String MINES = "mines";
    private static final String MYTHIC = "мифическая";
    private static final String LEGENDARY = "легендарная";
    private String activeTab = TAB_ALL;
    private static final float JOIN_W = 62;
    private static final float WAY_W = 54;
    private static final float ACTION_W = JOIN_W + WAY_W + 6;
    private static final float TIMER_W = 62;
    private static final float SERVER_W = 50;
    private String previousQuery = "";
    private float stride;
    private float scroll;
    private float smoothScroll;
    private long lastFrame;
    private float hoverBlend;
    private Rect panel;
    private Rect list;
    private String toast = "";
    private int toastColor = MenuStyle.MUTED;
    private long toastUntil;

    public void open() {
        hover.clear();
        lastFrame = 0;
        service.ensureStarted();
        service.refreshNow(false);
    }

    public void render(DrawContext context, MatrixStack matrix, float x, float y, float width, float height,
                       int mouseX, int mouseY, String query) {
        query = query == null ? "" : query;
        boolean ru = MenuDescriptionLocalizer.isRussian();
        service.ensureStarted();
        panel = new Rect(x, y, width, height);
        long now = System.nanoTime();
        float elapsed = lastFrame == 0 ? 1.0F / 60.0F : Math.min(0.1F, (now - lastFrame) / 1_000_000_000.0F);
        lastFrame = now;
        hoverBlend = 1.0F - (float) Math.exp(-elapsed / 0.05F);

        tabBounds.clear();
        actions.clear();

        var feed = service.getMines();
        List<TelegramEventsService.ServerEvent> allEvents = mines ? mineRows(feed, ru) : service.getEvents();
        int activeCount = 0;
        for (TelegramEventsService.ServerEvent event : allEvents) {
            if (event.active()) activeCount++;
        }

        if (!previousQuery.equals(query)) {
            previousQuery = query;
            scroll = smoothScroll = 0;
        }
        float switchW = 180;
        MenuStyle.fill(matrix, x, y, switchW, 28, 8, MenuStyle.card());
        float half = (switchW - 8) / 2;
        tab(matrix, EVENTS, ru ? "Ивенты" : "Events", !mines, x + 3, y, half, mouseX, mouseY);
        tab(matrix, MINES, ru ? "Шахты" : "Mines", mines, x + 5 + half, y, half, mouseX, mouseY);
        List<String> tabs = mines ? List.of(TAB_ALL, MYTHIC, LEGENDARY) : List.of(TAB_ALL, TAB_ACTIVE, TAB_WAITING);
        float filterX = x + switchW + 8;
        float filterW = width - switchW - 8;
        MenuStyle.fill(matrix, filterX, y, filterW, 28, 8, MenuStyle.card());
        float tabW = (filterW - 10) / tabs.size();
        for (int i = 0; i < tabs.size(); i++) {
            String id = tabs.get(i);
            String label = tabLabel(id, ru, allEvents.size(), activeCount);
            tab(matrix, id, label, activeTab.equals(id), filterX + 3 + i * (tabW + 2), y, tabW, mouseX, mouseY);
        }

        float footY = y + height - 10;
        MenuStyle.fill(matrix, x, y + 35, width, height - 60, 8, MenuStyle.card());
        list = new Rect(x + 5, y + 63, width - 12, height - 93);
        float right = list.x + list.width - 6;
        float captionY = y + 44;
        MenuKit.caption(matrix, ru ? "Анка" : "Server", list.x + 7, captionY);
        MenuKit.caption(matrix, mines ? (ru ? "Следующая шахта" : "Next mine") : (ru ? "Ивент" : "Event"), list.x + SERVER_W + 12, captionY);
        MenuKit.captionRight(matrix, ru ? "Таймер" : "Timer", right - ACTION_W - 12, captionY);
        MenuKit.captionRight(matrix, ru ? "Действия" : "Actions", right, captionY);
        MenuStyle.separator(matrix, list.x + 6, y + 57, list.width - 12, false);

        List<TelegramEventsService.ServerEvent> shown = filterEvents(allEvents, query);
        int visibleRows = Math.max(1, Math.round(list.height / 50.0F));
        stride = (list.height + MenuKit.ROW_GAP) / visibleRows;
        float contentHeight = Math.max(0, shown.size() * stride - MenuKit.ROW_GAP);
        float maxScroll = Math.max(0.0F, contentHeight - list.height);
        scroll = Math.max(-maxScroll, Math.min(0.0F, scroll));
        smoothScroll = (float) MathUtil.interpolateSmooth(2, smoothScroll, scroll);
        smoothScroll = Math.max(-maxScroll, Math.min(0.0F, smoothScroll));

        var scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), list.x, list.y, list.width, list.height);
        try {
            if (shown.isEmpty()) {
                renderEmptyState(matrix, ru, query, allEvents.isEmpty());
            } else {
                float cursorY = list.y + smoothScroll;
                float cardH = stride - MenuKit.ROW_GAP;
                for (TelegramEventsService.ServerEvent event : shown) {
                    if (cursorY + cardH >= list.y - 4.0F && cursorY <= list.y + list.height + 4.0F) {
                        renderEventCard(matrix, event, list.x, cursorY, list.width, cardH, mouseX, mouseY, ru, query);
                    }
                    cursorY += stride;
                }
            }
        } finally {
            scissor.pop();
        }
        MenuKit.scrollbar(matrix, list.x + list.width + 2, list.y, list.height, contentHeight, smoothScroll);

        // Footer bar
        long updated = mines ? feed.updatedAtMs() : service.getUpdatedAtMs();
        String error = mines && service.isConnected() ? feed.error() : service.getLastError();
        boolean online = service.isConnected() && error.isBlank() && (!mines || feed.fresh());
        int dotColor = online ? MenuKit.GREEN : MenuKit.AMBER;
        MenuStyle.fill(matrix, x + 4, footY - 2.5F, 5, 5, 2.5F, dotColor);
        String leftStatus = service.getBotName() + "  •  " + (mines
                ? (ru ? "Шахты " : "Mines ") + shown.size() + " / " + allEvents.size()
                : activeCount + " " + (ru ? "акт." : "active") + " / " + allEvents.size());
        if (!service.isConnected()) leftStatus = ru ? "Запустите start.bat" : "Start start.bat";
        else if (mines && !feed.fresh()) leftStatus = updated == 0
                ? (ru ? "Ожидание шахт" : "Waiting for mines") : (ru ? "Данные устарели" : "Stale data");
        MenuKit.leftCentered(matrix, MenuStyle.font(9.0F),
                MenuStyle.fit(leftStatus, (width - 26) * 0.60F, 9.0F),
                x + 14.0F, footY, online ? MenuStyle.MUTED : MenuKit.AMBER);

        String rightStatus;
        int rightColor;
        if (!toast.isEmpty() && System.currentTimeMillis() < toastUntil) {
            rightStatus = toast;
            rightColor = toastColor;
        } else if (!error.isBlank()) {
            rightStatus = error;
            rightColor = MenuKit.RED;
        } else if (updated > 0L) {
            rightStatus = (ru ? "Обновлено: " : "Updated: ") + MenuKit.when(Instant.ofEpochMilli(updated));
            rightColor = MenuStyle.MUTED;
        } else {
            rightStatus = "";
            rightColor = MenuStyle.MUTED;
        }
        if (!rightStatus.isEmpty()) {
            MenuKit.rightCentered(matrix, MenuStyle.font(9.0F),
                    MenuStyle.fit(rightStatus, (width - 26) * 0.40F, 9.0F),
                    x + width - 4.0F, footY, rightColor);
        }
    }

    private void tab(MatrixStack matrix, String id, String label, boolean selected, float x, float y,
                     float width, int mouseX, int mouseY) {
        Rect bounds = new Rect(x, y + 3, width, MenuKit.CONTROL_H);
        tabBounds.put(id, bounds);
        float hover = progress("Tab:" + id, bounds.hover(mouseX, mouseY));
        float pick = progress("Selected:" + id, selected);
        MenuStyle.fill(matrix, x, bounds.y, width, bounds.height, 6, ColorUtil.multAlpha(0xFFFFFFFF, hover * 0.045F));
        MenuStyle.fill(matrix, x, bounds.y, width, bounds.height, 6, ColorUtil.multAlpha(MenuStyle.accent(), pick * 0.17F));
        MenuKit.centered(matrix, MenuStyle.medium(10.5F), MenuStyle.fitMedium(label, width - 6, 10.5F),
                x + width / 2, y + 14, ColorUtil.overCol(MenuStyle.MUTED, MenuStyle.TEXT, Math.max(pick, hover * 0.75F)));
    }

    private List<TelegramEventsService.ServerEvent> mineRows(TelegramEventsService.MineSnapshot feed, boolean ru) {
        List<TelegramEventsService.ServerEvent> rows = new ArrayList<>();
        if (!feed.fresh()) return rows;
        for (var mine : feed.mines()) {
            String level = mine.level() == null ? "" : mine.level();
            String title = switch (level) {
                case MYTHIC -> ru ? "Мифическая" : "Mythic";
                case LEGENDARY -> ru ? "Легендарная" : "Legendary";
                case "обычная" -> ru ? "Обычная" : "Common";
                default -> level.isBlank() ? (ru ? "Неизвестно" : "Unknown") : level;
            };
            rows.add(new TelegramEventsService.ServerEvent(mine.anarchy(), -1, true, title, level,
                    ru ? "До обновления" : "Until reset", "/warp mine", true, mine.resetAt()));
        }
        return rows;
    }

    private void renderEventCard(MatrixStack matrix, TelegramEventsService.ServerEvent event,
                                 float cx, float cy, float cw, float ch,
                                 int mouseX, int mouseY, boolean ru, String query) {
        String key = event.anarchy() + ":" + event.slot() + ":" + event.active();
        Rect card = new Rect(cx, cy, cw, ch);
        boolean inList = list.hover(mouseX, mouseY);
        boolean hovered = inList && card.hover(mouseX, mouseY);
        float rowHover = progress("Row:" + key, hovered);

        MenuStyle.fill(matrix, cx, cy, cw, ch, 6,
                ColorUtil.overCol(MenuStyle.card(), MenuStyle.cardHover(), rowHover));
        float mid = cy + ch / 2;
        float right = cx + cw - 6;
        float timerRight = right - ACTION_W - 12;
        float titleX = cx + SERVER_W + 12;
        float textWidth = timerRight - TIMER_W - titleX;
        int accent = MenuStyle.accent();
        int serverColor = event.active() ? accent : MenuStyle.MUTED;
        MenuStyle.fill(matrix, cx + 6, mid - 9, SERVER_W, 18, 5, ColorUtil.multAlpha(serverColor, 0.12F));
        MenuKit.centered(matrix, MenuStyle.medium(9.5F), (ru ? "АН " : "AN ") + event.anarchy(),
                cx + 6 + SERVER_W / 2, mid, event.active() ? MenuStyle.TEXT : MenuStyle.MUTED);

        if (event.active()) {
            String loot = event.lootLevel();
            float lootW = MenuStyle.medium(8).getStringWidth(loot) + 16;
            boolean showLoot = !mines && !loot.isBlank() && textWidth - lootW >= 60;
            FontRenderer font = MenuStyle.medium(11);
            String title = MenuStyle.fitMedium(event.name(), textWidth - (showLoot ? lootW : 0), 11);
            float titleY = mid - 8;
            FontRenderer.TextBounds cap = font.getStringBounds("Н");
            MenuSearch.draw(matrix, font, title, titleX - font.getStringBounds(title).x(),
                    titleY - cap.y() - cap.height() / 2 - Render2DUtil.getTextYOffset(), mines ? lootColor(loot) : MenuStyle.TEXT, query);
            if (showLoot) {
                MenuKit.tag(matrix, loot, titleX + font.getStringWidth(title) + 6, titleY, lootColor(loot));
            }
            String meta = event.status();
            if (!event.location().isBlank()) {
                if (!meta.isBlank()) meta += "  •  ";
                meta += event.location();
            }
            MenuKit.leftCentered(matrix, MenuStyle.font(9.5F), MenuStyle.fit(meta, textWidth, 9.5F),
                    titleX, mid + 8, MenuStyle.MUTED);
        } else {
            String waiting = ru ? "До следующего ивента" : "Until next event";
            MenuKit.leftCentered(matrix, MenuStyle.font(10), MenuStyle.fit(waiting, textWidth, 10),
                    titleX, mid, MenuStyle.MUTED);
        }

        long seconds = event.remainingSeconds();
        int timerColor = event.active() ? (seconds <= 60 ? MenuKit.AMBER : MenuKit.GREEN) : MenuStyle.MUTED;
        String timer = (seconds >= 3600 ? seconds / 3600 + ":" : "")
                + twoDigits(seconds / 60 % 60) + ":" + twoDigits(seconds % 60);
        if (mines && seconds == 0) timer = ru ? "Обновл." : "Reset";
        MenuKit.rightCentered(matrix, MenuStyle.medium(10.5F), timer, timerRight, mid, timerColor);

        float buttonY = mid - MenuKit.CONTROL_H / 2;
        Rect join = new Rect(right - JOIN_W, buttonY, JOIN_W, MenuKit.CONTROL_H);
        float joinHover = progress("Join:" + key, inList && join.hover(mouseX, mouseY));
        MenuStyle.fill(matrix, join.x, join.y, join.width, join.height, 6,
                ColorUtil.multAlpha(accent, 0.18F + joinHover * 0.48F));
        MenuKit.centered(matrix, MenuStyle.medium(10.5F), "/an" + event.anarchy(),
                join.x + JOIN_W / 2, mid, MenuStyle.TEXT);

        BlockPos coords = parseCoords(event);
        Rect way = null;
        if (coords != null) {
            way = new Rect(right - ACTION_W, buttonY, WAY_W, MenuKit.CONTROL_H);
            MenuKit.button(matrix, way.x, way.y, way.width, way.height, ru ? "Метка" : "Way",
                    MenuKit.Kind.SECONDARY, true, progress("Way:" + key, inList && way.hover(mouseX, mouseY)));
        }
        actions.add(new EventAction(event, coords, join, way, card));
    }

    private static String twoDigits(long value) {
        return value < 10 ? "0" + value : Long.toString(value);
    }

    private void renderEmptyState(MatrixStack matrix, boolean ru, String query, boolean noData) {
        float cx = list.x + list.width * 0.5F;
        float cy = list.y + list.height * 0.5F;
        String headline;
        String subtitle;
        if (noData && !service.isConnected()) {
            headline = ru ? "Нет связи с Telegram-мостом" : "Telegram bridge not connected";
            subtitle = ru ? "Запустите tools/spooky_events_bridge/start.bat"
                    : "Start tools/spooky_events_bridge/start.bat";
        } else if (mines && noData) {
            headline = ru ? "Ожидание данных шахт" : "Waiting for mine timers";
            subtitle = ru ? "Проверьте, что запущен обновлённый start.bat" : "Check that the updated bridge is running";
        } else if (!query.isBlank()) {
            headline = ru ? "Ничего не найдено" : "Nothing found";
            subtitle = ru ? "Попробуйте другой номер анархии или название ивента"
                    : "Try another anarchy number or event name";
        } else if (mines) {
            headline = ru ? "Нет шахт этого уровня" : "No mines of this tier";
            subtitle = ru ? "Выберите «Все»" : "Select All";
        } else if (TAB_ACTIVE.equals(activeTab)) {
            headline = ru ? "Сейчас нет активных ивентов" : "No active events right now";
            subtitle = ru ? "Переключитесь на «Все» или «Ожидание», чтобы увидеть таймеры"
                    : "Switch to All or Upcoming to view countdowns";
        } else {
            headline = ru ? "Список ивентов пуст" : "No events yet";
            subtitle = ru ? "Подождите следующего опроса @SpookyTimeBot"
                    : "Wait for the next @SpookyTimeBot poll";
        }
        MenuKit.centered(matrix, MenuStyle.medium(11.0F), headline, cx, cy - 6.0F, MenuStyle.TEXT);
        MenuKit.centered(matrix, MenuStyle.font(9.5F), MenuStyle.fit(subtitle, list.width - 24.0F, 9.5F),
                cx, cy + 10.0F, MenuStyle.MUTED);
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (panel == null || !panel.hover(mouseX, mouseY)) return false;
        if (button != 0) return false;

        for (var entry : tabBounds.entrySet()) {
            if (entry.getValue().hover(mouseX, mouseY)) {
                String id = entry.getKey();
                if (EVENTS.equals(id) || MINES.equals(id)) {
                    mines = MINES.equals(id);
                    activeTab = TAB_ALL;
                    toast = "";
                } else {
                    activeTab = id;
                }
                actions.clear();
                scroll = smoothScroll = 0.0F;
                return true;
            }
        }

        if (list != null && list.hover(mouseX, mouseY)) {
            for (EventAction action : actions) {
                if (action.joinButton.hover(mouseX, mouseY)) {
                    joinAnarchy(action.event);
                    return true;
                }
                if (action.wayButton != null && action.wayButton.hover(mouseX, mouseY) && action.coords != null) {
                    addEventWaypoint(action.event, action.coords);
                    return true;
                }
            }
            for (EventAction action : actions) {
                if (action.card.hover(mouseX, mouseY) && !action.event.location().isEmpty()) {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    if (mc != null && mc.keyboard != null) {
                        mc.keyboard.setClipboard(action.event.location());
                        showToast((MenuDescriptionLocalizer.isRussian() ? "Скопировано: " : "Copied: ") + action.event.location(), MenuKit.GREEN);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (list == null || !list.hover(mouseX, mouseY)) return false;
        scroll += (float) amount * stride;
        return true;
    }

    public boolean keyPressed(int keyCode, int modifiers) {
        return false;
    }

    public boolean charTyped(char chr) {
        return false;
    }

    private void joinAnarchy(TelegramEventsService.ServerEvent event) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendChatCommand("an" + event.anarchy());
            showToast((MenuDescriptionLocalizer.isRussian() ? "Переход на /an" : "Joining /an") + event.anarchy(), MenuKit.GREEN);
        } else {
            showToast(MenuDescriptionLocalizer.isRussian() ? "Вы не на сервере" : "Not in-game", MenuKit.AMBER);
        }
    }

    private void addEventWaypoint(TelegramEventsService.ServerEvent event, BlockPos pos) {
        boolean ru = MenuDescriptionLocalizer.isRussian();
        MinecraftClient mc = MinecraftClient.getInstance();
        WayRepository wayRepository = Main.getInstance().getWayRepository();
        if (wayRepository == null) return;

        String name = event.name().isBlank() ? ("Event " + event.anarchy()) : event.name();
        String address = (mc == null || mc.getNetworkHandler() == null || mc.getNetworkHandler().getServerInfo() == null)
                ? "vanilla"
                : mc.getNetworkHandler().getServerInfo().address;

        if (wayRepository.hasWay(name)) {
            wayRepository.deleteWay(name);
        }
        wayRepository.addWay(name, pos, address);
        showToast((ru ? "Метка поставлена: " : "Waypoint set: ") + name + " (" + pos.getX() + " " + pos.getY() + " " + pos.getZ() + ")", MenuKit.GREEN);
    }

    private static BlockPos parseCoords(TelegramEventsService.ServerEvent event) {
        if (!event.active() || event.isWarp() || event.location().isBlank()) return null;
        Matcher matcher = INT_PATTERN.matcher(event.location());
        int[] nums = new int[3];
        int count = 0;
        while (matcher.find() && count < 3) {
            try {
                nums[count++] = Integer.parseInt(matcher.group());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return count == 3 ? new BlockPos(nums[0], nums[1], nums[2]) : null;
    }

    private List<TelegramEventsService.ServerEvent> filterEvents(List<TelegramEventsService.ServerEvent> all, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<TelegramEventsService.ServerEvent> out = new ArrayList<>();
        for (TelegramEventsService.ServerEvent event : all) {
            if (mines && !TAB_ALL.equals(activeTab) && !activeTab.equals(event.lootLevel())) continue;
            if (TAB_ACTIVE.equals(activeTab) && !event.active()) continue;
            if (TAB_WAITING.equals(activeTab) && event.active()) continue;
            if (!q.isEmpty()) {
                String haystack = ("an" + event.anarchy() + " " + event.anarchy() + " "
                        + event.name() + " " + event.lootLevel() + " " + event.status() + " " + event.location())
                        .toLowerCase(Locale.ROOT);
                if (!haystack.contains(q)) continue;
            }
            out.add(event);
        }
        return out;
    }

    private static String tabLabel(String tab, boolean ru, int total, int active) {
        return switch (tab) {
            case MYTHIC -> ru ? "Мифические" : "Mythic";
            case LEGENDARY -> ru ? "Легендарные" : "Legendary";
            case TAB_ACTIVE -> (ru ? "Активные" : "Active") + " (" + active + ")";
            case TAB_WAITING -> (ru ? "Ожидание" : "Upcoming") + " (" + Math.max(0, total - active) + ")";
            default -> (ru ? "Все" : "All") + " (" + total + ")";
        };
    }

    private static int lootColor(String lootLevel) {
        String lower = lootLevel == null ? "" : lootLevel.toLowerCase(Locale.ROOT);
        if (lower.contains("миф")) return 0xFFC09BFF;
        if (lower.contains("элит")) return 0xFFFF5C6C;
        if (lower.contains("легенд")) return 0xFFFF6B9D;
        if (lower.contains("богат")) return 0xFFFFA94D;
        if (lower.contains("солид")) return 0xFF74C0FC;
        if (lower.contains("обыч")) return 0xFFD0D5DD;
        return MenuStyle.accent();
    }

    private float progress(String key, boolean active) {
        float current = hover.getOrDefault(key, active ? 1.0F : 0.0F);
        float next = current + ((active ? 1.0F : 0.0F) - current) * hoverBlend;
        hover.put(key, next);
        return next;
    }

    private void showToast(String message, int color) {
        this.toast = message;
        this.toastColor = color;
        this.toastUntil = System.currentTimeMillis() + 4000L;
    }

    private record EventAction(TelegramEventsService.ServerEvent event, BlockPos coords,
                               Rect joinButton, Rect wayButton, Rect card) {
    }

    private record Rect(float x, float y, float width, float height) {
        boolean hover(double mouseX, double mouseY) {
            return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
        }
    }
}
