package ru.recoin.implement.screens.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import ru.recoin.api.repository.way.WayRepository;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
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

    private String activeTab = TAB_ALL;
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
        boolean ru = MenuDescriptionLocalizer.isRussian();
        service.ensureStarted();
        panel = new Rect(x, y, width, height);
        long now = System.nanoTime();
        float elapsed = lastFrame == 0 ? 1.0F / 60.0F : Math.min(0.1F, (now - lastFrame) / 1_000_000_000.0F);
        lastFrame = now;
        hoverBlend = 1.0F - (float) Math.exp(-elapsed / 0.05F);

        tabBounds.clear();
        actions.clear();

        List<TelegramEventsService.ServerEvent> allEvents = service.getEvents();
        int activeCount = 0;
        for (TelegramEventsService.ServerEvent event : allEvents) {
            if (event.active()) activeCount++;
        }

        // Top filter tabs + Refresh button
        float tabX = x;
        for (String tab : List.of(TAB_ALL, TAB_ACTIVE, TAB_WAITING)) {
            String label = tabLabel(tab, ru, allEvents.size(), activeCount);
            float tabW = Math.max(82.0F, MenuStyle.medium(10.5F).getStringWidth(label) + 22.0F);
            Rect bounds = new Rect(tabX, y, tabW, 23.0F);
            tabBounds.put(tab, bounds);
            MenuKit.button(matrix, bounds.x, bounds.y, bounds.width, bounds.height, label,
                    activeTab.equals(tab) ? MenuKit.Kind.PRIMARY : MenuKit.Kind.SECONDARY,
                    true, progress("Tab:" + tab, bounds.hover(mouseX, mouseY)));
            tabX += tabW + 6.0F;
        }

        // Table caption + separator
        float captionY = y + 34.0F;
        MenuKit.caption(matrix, ru ? "Ивент / Анархия" : "Event / Anarchy", x + 6.0F, captionY);
        MenuKit.captionRight(matrix, ru ? "Таймер / Действия" : "Timer / Actions", x + width - 6.0F, captionY);
        MenuStyle.separator(matrix, x, captionY + 12.0F, width, false);

        float listTop = captionY + 16.0F;
        float footY = y + height - 8.0F;
        list = new Rect(x, listTop, width, Math.max(40.0F, footY - 14.0F - listTop));

        List<TelegramEventsService.ServerEvent> shown = filterEvents(allEvents, query);

        float contentHeight = 0.0F;
        for (TelegramEventsService.ServerEvent event : shown) {
            contentHeight += (event.active() ? 52.0F : 30.0F) + 5.0F;
        }
        if (contentHeight > 0.0F) contentHeight -= 5.0F;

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
                float cardW = list.width - (maxScroll > 0 ? 7.0F : 0.0F);
                for (TelegramEventsService.ServerEvent event : shown) {
                    float cardH = event.active() ? 52.0F : 30.0F;
                    if (cursorY + cardH >= list.y - 4.0F && cursorY <= list.y + list.height + 4.0F) {
                        renderEventCard(matrix, event, list.x, cursorY, cardW, cardH, mouseX, mouseY, ru, query);
                    }
                    cursorY += cardH + 5.0F;
                }
            }
        } finally {
            scissor.pop();
        }
        MenuKit.scrollbar(matrix, list.x + list.width - 2.0F, list.y, list.height, contentHeight, smoothScroll);

        // Footer bar
        MenuStyle.separator(matrix, x, footY - 10.0F, width, false);
        int dotColor = service.isConnected() ? MenuKit.GREEN : MenuKit.RED;
        MenuStyle.fill(matrix, x + 4.0F, footY - 2.5F, 5.0F, 5.0F, 2.5F, dotColor);
        String leftStatus = service.isConnected()
                ? (service.getBotName() + "  •  " + activeCount + " " + (ru ? "акт." : "active") + " / " + allEvents.size())
                : (ru ? "Мост не подключён (запустите start.bat)" : "Bridge offline (start start.bat)");
        MenuKit.leftCentered(matrix, MenuStyle.font(9.0F),
                MenuStyle.fit(leftStatus, width * 0.62F, 9.0F),
                x + 14.0F, footY, service.isConnected() ? MenuStyle.MUTED : MenuKit.RED);

        String rightStatus;
        int rightColor;
        if (!toast.isEmpty() && System.currentTimeMillis() < toastUntil) {
            rightStatus = toast;
            rightColor = toastColor;
        } else if (!service.isConnected() && !service.getLastError().isEmpty()) {
            rightStatus = service.getLastError();
            rightColor = MenuKit.RED;
        } else if (service.getUpdatedAtMs() > 0L) {
            rightStatus = (ru ? "Обновлено: " : "Updated: ") + MenuKit.when(Instant.ofEpochMilli(service.getUpdatedAtMs()));
            rightColor = MenuStyle.MUTED;
        } else {
            rightStatus = "";
            rightColor = MenuStyle.MUTED;
        }
        if (!rightStatus.isEmpty()) {
            MenuKit.rightCentered(matrix, MenuStyle.font(9.0F),
                    MenuStyle.fit(rightStatus, width * 0.36F, 9.0F),
                    x + width - 4.0F, footY, rightColor);
        }
    }

    private void renderEventCard(MatrixStack matrix, TelegramEventsService.ServerEvent event,
                                 float cx, float cy, float cw, float ch,
                                 int mouseX, int mouseY, boolean ru, String query) {
        String key = event.anarchy() + ":" + event.slot() + ":" + event.active();
        Rect card = new Rect(cx, cy, cw, ch);
        boolean inList = list.hover(mouseX, mouseY);
        boolean hovered = inList && card.hover(mouseX, mouseY);
        float rowHover = progress("Row:" + key, hovered);

        int bg = ColorUtil.overCol(MenuStyle.card(), MenuStyle.cardHover(), rowHover);
        MenuStyle.fill(matrix, cx, cy, cw, ch, 8.0F, bg);
        MenuStyle.outline(matrix, cx, cy, cw, ch, 8.0F, 0.65F,
                hovered ? ColorUtil.multAlpha(MenuStyle.accent(), 0.35F) : MenuStyle.border());

        int accentColor = event.active() ? lootColor(event.lootLevel()) : MenuStyle.MUTED;
        if (event.active()) {
            MenuStyle.fill(matrix, cx + 1.5F, cy + 8.0F, 2.2F, ch - 16.0F, 1.1F, accentColor);
        }

        // Always-visible action buttons on the right
        float btnH = 19.0F;
        float btnY = cy + (ch - btnH) * 0.5F;
        float joinW = 58.0F;
        Rect joinBtn = new Rect(cx + cw - joinW - 8.0F, btnY, joinW, btnH);
        MenuKit.button(matrix, joinBtn.x, joinBtn.y, joinBtn.width, joinBtn.height,
                "/an " + event.anarchy(), MenuKit.Kind.PRIMARY, true,
                progress("Join:" + key, inList && joinBtn.hover(mouseX, mouseY)));

        BlockPos coords = parseCoords(event);
        Rect wayBtn = null;
        float rightContentEdge = joinBtn.x - 8.0F;
        if (coords != null) {
            String wayLabel = ru ? "Метка" : "Way";
            float wayW = Math.max(52.0F, MenuStyle.medium(10.5F).getStringWidth(wayLabel) + 16.0F);
            wayBtn = new Rect(joinBtn.x - wayW - 5.0F, btnY, wayW, btnH);
            MenuKit.button(matrix, wayBtn.x, wayBtn.y, wayBtn.width, wayBtn.height,
                    wayLabel, MenuKit.Kind.SECONDARY, true,
                    progress("Way:" + key, inList && wayBtn.hover(mouseX, mouseY)));
            rightContentEdge = wayBtn.x - 8.0F;
        }
        actions.add(new EventAction(event, coords, joinBtn, wayBtn, card));

        String timerText = event.formattedRemaining(ru);
        int timerColor = event.active()
                ? (event.remainingSeconds() <= 60 ? MenuKit.AMBER : MenuKit.GREEN)
                : (event.remainingSeconds() <= 30 ? MenuKit.GREEN : MenuStyle.MUTED);

        if (event.active()) {
            float topY = cy + 16.0F;
            float botY = cy + 36.0F;
            float leftX = cx + 10.0F;

            String anTag = (ru ? "АН " : "AN ") + event.anarchy();
            float anW = MenuKit.tag(matrix, anTag, leftX, topY, MenuStyle.accent());
            float titleX = leftX + anW + 7.0F;

            FontRenderer timerFont = MenuStyle.medium(10.5F);
            float timerW = timerFont.getStringWidth(timerText);
            MenuKit.rightCentered(matrix, timerFont, timerText, rightContentEdge, topY, timerColor);

            float lootW = 0.0F;
            if (!event.lootLevel().isEmpty()) {
                lootW = MenuStyle.medium(8.0F).getStringWidth(event.lootLevel()) + 16.0F;
            }
            float maxTitleW = Math.max(40.0F, rightContentEdge - timerW - 10.0F - titleX - lootW);
            FontRenderer titleFont = MenuStyle.medium(11.0F);
            String title = MenuStyle.fitMedium(event.name(), maxTitleW, 11.0F);
            MenuSearch.draw(matrix, titleFont, title, titleX, topY - 5.5F, MenuStyle.TEXT, query);

            if (!event.lootLevel().isEmpty()) {
                MenuKit.tag(matrix, event.lootLevel(), titleX + titleFont.getStringWidth(title) + 6.0F, topY, accentColor);
            }

            StringBuilder meta = new StringBuilder();
            if (!event.status().isEmpty()) {
                meta.append(event.status());
            }
            if (!event.location().isEmpty()) {
                if (!meta.isEmpty()) meta.append("  •  ");
                meta.append(event.isWarp() ? event.location() : ((ru ? "Корды: " : "Coords: ") + event.location()));
            }
            String metaText = MenuStyle.fit(meta.toString(), Math.max(50.0F, rightContentEdge - leftX - 4.0F), 9.5F);
            MenuKit.leftCentered(matrix, MenuStyle.font(9.5F), metaText, leftX, botY, MenuStyle.MUTED);
        } else {
            float midY = cy + ch * 0.5F;
            float leftX = cx + 10.0F;
            String anTag = (ru ? "АН " : "AN ") + event.anarchy();
            float anW = MenuKit.tag(matrix, anTag, leftX, midY, ColorUtil.multAlpha(MenuStyle.TEXT, 0.72F));
            float textX = leftX + anW + 8.0F;
            FontRenderer timerFont = MenuStyle.medium(10.0F);
            MenuKit.rightCentered(matrix, timerFont, timerText, rightContentEdge, midY, timerColor);
            float maxDescW = Math.max(40.0F, rightContentEdge - timerFont.getStringWidth(timerText) - 10.0F - textX);
            String waitingLabel = ru ? "До следующего ивента" : "Until next event";
            MenuKit.leftCentered(matrix, MenuStyle.font(10.0F), MenuStyle.fit(waitingLabel, maxDescW, 10.0F),
                    textX, midY, MenuStyle.MUTED);
        }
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
        } else if (!query.isBlank()) {
            headline = ru ? "Ничего не найдено" : "Nothing found";
            subtitle = ru ? "Попробуйте другой номер анархии или название ивента"
                    : "Try another anarchy number or event name";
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
                activeTab = entry.getKey();
                scroll = 0.0F;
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
        scroll += (float) amount * 28.0F;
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
            case TAB_ACTIVE -> (ru ? "Активные" : "Active") + " (" + active + ")";
            case TAB_WAITING -> (ru ? "Ожидание" : "Upcoming") + " (" + Math.max(0, total - active) + ")";
            default -> (ru ? "Все" : "All") + " (" + total + ")";
        };
    }

    private static int lootColor(String lootLevel) {
        String lower = lootLevel == null ? "" : lootLevel.toLowerCase(Locale.ROOT);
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
