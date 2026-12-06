package ru.recoin.implement.screens.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.bot.BotSession;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.common.util.bot.BotPreferences;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.core.Main;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

public final class BotsPanel {
    private static final float SIDEBAR_W = 122;
    private static final float GAP = 8;
    private static final float BOT_ROW = 31;
    private static final float SLOT = 20;
    private static final float SLOT_PITCH = 22;
    private static final float CHAT_PADDING = 8;
    private static final float NOTICE_LINE = 17;
    private static final Pattern LINE_BREAK = Pattern.compile("\\R");
    private static final String[] TABS_RU = {"Чат", "Инвентарь", "Настройки", "Общее", "Модули", "Уведомления", "Экран"};
    private static final String[] TABS_EN = {"Chat", "Inventory", "Settings", "General", "Modules", "Alerts", "Screen"};
    private static final int NAME = 0, ADDRESS = 1, CHAT = 2, BROADCAST = 3;
    private static final int PASSWORD = 4, COMMAND = 5;

    private static final Map<String, String> known = new LinkedHashMap<>(BotPreferences.known());
    private static final Map<String, Identifier> skins = new LinkedHashMap<>();
    private static final java.util.Set<String> forgotten = new java.util.HashSet<>();

    private final Map<String, Hit> buttons = new LinkedHashMap<>();
    private final Map<String, Float> hover = new LinkedHashMap<>();
    private final String[] inputs = {"", "", "", "", "", ""};
    private String settingsFor;
    private String status = "";
    private int statusColor = MenuStyle.MUTED;
    private long statusTime;
    private int editing = -1;
    private boolean selectAll;
    private long lastFrame;
    private float hoverBlend;
    private float listScroll;
    private float listSmooth;
    private float chatScroll;
    private float chatSmooth;
    private final MenuStyle.PageFade pageFade = new MenuStyle.PageFade();
    private int tab;
    private String selected;
    private int selectedSlot = -1;
    private Rect panel;
    private Rect list;
    private Rect historyArea;
    private final Rect[] fields = new Rect[6];

    public void open() {
        editing = -1;
        hover.clear();
        lastFrame = 0;
        if (inputs[ADDRESS].isBlank()) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.getCurrentServerEntry() != null) inputs[ADDRESS] = mc.getCurrentServerEntry().address;
        }
    }

    public void render(DrawContext context, MatrixStack matrix, float x, float y, float width, float height,
                       int mouseX, int mouseY) {
        panel = new Rect(x, y, width, height);
        long now = System.nanoTime();
        float elapsed = lastFrame == 0 ? 1.0F / 60 : Math.min(0.1F, (now - lastFrame) / 1_000_000_000.0F);
        lastFrame = now;
        hoverBlend = 1.0F - (float) Math.exp(-elapsed / 0.05F);
        buttons.clear();
        java.util.Arrays.fill(fields, null);
        historyArea = null;
        List<BotSession> sessions = BotSessions.sessions();
        for (BotSession session : sessions) if (!forgotten.contains(session.getName())) known.putIfAbsent(session.getName(), session.getAddress());
        BotSession current = resolveSelected(sessions);
        syncSettings();
        boolean ru = MenuDescriptionLocalizer.isRussian();
        long online = sessions.stream().filter(value -> value.getState() == BotSession.State.PLAYING).count();
        MenuKit.leftCentered(matrix, MenuStyle.font(9.5F),
                online + (ru ? " в игре · " : " in game · ") + known.size() + (ru ? " аккаунтов" : " accounts"),
                x + 2, y + 11, MenuStyle.MUTED);
        boolean canConnect = known.keySet().stream().anyMatch(name -> {
            BotSession session = BotSessions.find(name);
            return session == null || session.getState() == BotSession.State.DISCONNECTED;
        });
        boolean canDisconnect = sessions.stream().anyMatch(session -> !session.isActive() && session.getState() != BotSession.State.DISCONNECTED);
        button(matrix, "Toolbar:connect", new Rect(x + width - 177, y, 86, 22), null,
                ru ? "Включить всех" : "Connect all", MenuKit.Kind.SECONDARY, canConnect, mouseX, mouseY);
        button(matrix, "Toolbar:disconnect", new Rect(x + width - 86, y, 86, 22), null,
                ru ? "Отключить всех" : "Disconnect all", MenuKit.Kind.DANGER, canDisconnect, mouseX, mouseY);
        MenuStyle.separator(matrix, x, y + 29, width, false);
        renderSidebar(matrix, sessions, x, y + 37, SIDEBAR_W, height - 51, mouseX, mouseY);

        float mx = x + SIDEBAR_W + GAP;
        float mw = width - SIDEBAR_W - GAP;
        float top = y + 34;
        float bottom = y + height - 16;
        if (current != null) renderBotHeader(matrix, current, mx, top, mw, mouseX, mouseY);
        else renderOfflineHeader(matrix, mx, top, mw, mouseX, mouseY);
        renderTabs(matrix, mx, top + 44, mw, mouseX, mouseY);
        float contentTop = top + 88;
        float contentH = bottom - contentTop;
        pageFade.render(tab, () -> {
            if (tab == 3) {
                renderGeneral(matrix, sessions, mx, contentTop, mw, contentH, mouseX, mouseY);
            } else if (tab == 2 && selected != null) {
                renderSettings(matrix, mx, contentTop, mw, contentH, mouseX, mouseY);
            } else if (tab == 5 && selected != null) {
                renderNotifications(matrix, selected, mx, contentTop, mw, contentH);
            } else if (current == null) {
                renderNoBot(matrix, known.isEmpty(), mx, contentTop, mw, contentH);
            } else {
                switch (tab) {
                    case 0 -> renderChat(matrix, current, mx, contentTop, mw, contentH, mouseX, mouseY);
                    case 1 -> renderInventory(context, matrix, current, mx, contentTop, mw, contentH, mouseX, mouseY);
                    case 4 -> renderModules(matrix, current, mx, contentTop, mw, contentH, mouseX, mouseY);
                    case 6 -> renderScreen(matrix, current, mx, contentTop, mw, contentH, mouseX, mouseY);
                }
            }
        });

        if (!status.isEmpty() && System.currentTimeMillis() - statusTime < 6000) {
            float alpha = Math.min(1.0F, (6000 - (System.currentTimeMillis() - statusTime)) / 400.0F);
            MenuKit.rightCentered(matrix, MenuStyle.font(7.5F), MenuStyle.fit(singleLine(status), mw - 10, 7.5F), x + width - 6, y + height - 5,
                    ColorUtil.multAlpha(statusColor, alpha));
        }
    }

    private BotSession resolveSelected(List<BotSession> sessions) {
        BotSession found = selected == null ? null : BotSessions.find(selected);
        if (found == null && selected != null && known.containsKey(selected)) return null;
        if (found == null) {
            found = sessions.stream().filter(session -> known.containsKey(session.getName())).findFirst().orElse(null);
            selectBot(found == null ? null : found.getName());
        }
        return found;
    }

    private void renderSidebar(MatrixStack matrix, List<BotSession> sessions, float x, float y, float w, float h,
                               int mouseX, int mouseY) {
        boolean ru = MenuDescriptionLocalizer.isRussian();
        MenuStyle.fill(matrix, x, y, w, h, 8, MenuStyle.card());
        MenuKit.caption(matrix, ru ? "Боты" : "Bots", x + 10, y + 9);
        long playing = sessions.stream().filter(s -> s.getState() == BotSession.State.PLAYING).count();
        String counter = playing + "/" + sessions.size();
        FontRenderer counterFont = MenuStyle.medium(8.0F);
        MenuKit.tag(matrix, counter, x + w - 10 - counterFont.getStringWidth(counter) - 10, y + 12, MenuStyle.accent());

        float formH = 3 * MenuKit.CONTROL_H + 2 * 4 + 10;
        list = new Rect(x + 4, y + 24, w - 8, h - 24 - formH - 6);
        List<String> names = new ArrayList<>(known.keySet());
        float contentHeight = names.size() * BOT_ROW;
        float maximum = Math.max(0, contentHeight - list.height);
        listScroll = Math.max(-maximum, Math.min(0, listScroll));
        listSmooth = (float) MathUtil.interpolateSmooth(2, listSmooth, listScroll);
        listSmooth = Math.max(-maximum, Math.min(0, listSmooth));
        var scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), list.x, list.y, list.width, list.height);
        try {
            for (int i = 0; i < names.size(); i++) {
                Rect row = new Rect(list.x, list.y + i * BOT_ROW + listSmooth, list.width, BOT_ROW - 3);
                if (row.y + row.height < list.y || row.y > list.y + list.height) continue;
                BotSession session = BotSessions.find(names.get(i));
                if (session != null) renderBotRow(matrix, session, row, names.get(i).equals(selected), mouseX, mouseY);
                else renderOfflineRow(matrix, names.get(i), row, mouseX, mouseY);
            }
            if (names.isEmpty()) {
                MenuKit.icon(matrix, "\uE0BE", list.x + list.width / 2, list.y + list.height / 2 - 12, 13,
                        ColorUtil.multAlpha(MenuStyle.MUTED, 0.45F));
                MenuKit.centered(matrix, MenuStyle.font(9.5F), ru ? "Пока пусто" : "Empty", list.x + list.width / 2, list.y + list.height / 2 + 6,
                        MenuStyle.MUTED);
            }
        } finally {
            scissor.pop();
        }

        float fy = y + h - formH;
        float fieldW = w - 16;
        fields[NAME] = new Rect(x + 8, fy + 4, fieldW, MenuKit.CONTROL_H);
        fields[ADDRESS] = new Rect(x + 8, fields[NAME].y + MenuKit.CONTROL_H + 4, fieldW, MenuKit.CONTROL_H);
        field(matrix, fields[NAME].x, fields[NAME].y, fieldW, MenuKit.CONTROL_H, inputs[NAME],
                ru ? "Ник бота" : "Bot nickname", editing == NAME, selectAll);
        field(matrix, fields[ADDRESS].x, fields[ADDRESS].y, fieldW, MenuKit.CONTROL_H, inputs[ADDRESS],
                ru ? "Адрес сервера" : "Server address", editing == ADDRESS, selectAll);
        Rect connect = new Rect(x + 8, fields[ADDRESS].y + MenuKit.CONTROL_H + 4, fieldW, MenuKit.CONTROL_H);
        boolean ready = !inputs[NAME].isBlank() && !inputs[ADDRESS].isBlank();
        button(matrix, "Connect", connect, null, ru ? "Подключить" : "Connect", MenuKit.Kind.PRIMARY, ready, mouseX, mouseY);
    }

    private static Identifier skinOf(BotSession session) {
        if (session.getPlayer() != null) {
            Identifier skin = session.getPlayer().getSkin().body().texturePath();
            skins.put(session.getName(), skin);
            return skin;
        }
        Identifier known = skins.get(session.getName());
        return known != null ? known : DefaultSkinHelper.getSkinTextures(Uuids.getOfflinePlayerUuid(session.getName())).body().texturePath();
    }

    private static void head(MatrixStack matrix, Identifier skin, float x, float y, float size, float u, float v) {
        int color = Render2DUtil.applyRenderAlpha(0xFFFFFFFF);
        ShapeShaderRenderer.renderRoundTexture(ShapeProperties.create(matrix, x, y, size, size).round(4.0F).color(color).build(),
                skin, color, u, v, u + 8.0F / 64.0F, v + 8.0F / 64.0F);
    }

    private void renderBotRow(MatrixStack matrix, BotSession session, Rect row, boolean chosen, int mouseX, int mouseY) {
        String key = "Select:" + session.getName();
        boolean hovered = list.hover(mouseX, mouseY) && row.hover(mouseX, mouseY);
        float rowHover = progress(key, hovered);
        float pick = progress("Picked:" + session.getName(), chosen);
        buttons.put(key, new Hit(row, list));
        MenuStyle.fill(matrix, row.x, row.y, row.width, row.height, 6,
                ColorUtil.multAlpha(0xFFFFFFFF, rowHover * 0.04F + pick * 0.03F));
        if (pick > 0.01F) {
            MenuStyle.fill(matrix, row.x, row.y, row.width, row.height, 6, ColorUtil.multAlpha(MenuStyle.accent(), pick * 0.12F));
        }
        float avatar = 20;
        float ax = row.x + 8;
        float ay = row.y + (row.height - avatar) / 2;
        int stateColor = stateColor(session);
        Identifier skin = skinOf(session);
        head(matrix, skin, ax, ay, avatar, 8.0F / 64.0F, 8.0F / 64.0F);
        head(matrix, skin, ax, ay, avatar, 40.0F / 64.0F, 8.0F / 64.0F);
        MenuStyle.fill(matrix, ax + avatar - 6, ay + avatar - 6, 6, 6, 3, stateColor);

        float tx = ax + avatar + 7;
        float textW = row.x + row.width - tx - 6;
        String nick = MenuStyle.fitMedium(session.getName(), textW - (session.isActive() ? 22 : 0), 10.0F);
        MenuKit.leftCentered(matrix, MenuStyle.medium(10.0F), nick, tx, row.y + 11, MenuStyle.TEXT);
        if (session.isActive()) {
            MenuKit.tag(matrix, MenuDescriptionLocalizer.isRussian() ? "вы" : "you",
                    tx + MenuStyle.medium(10.0F).getStringWidth(nick) + 4, row.y + 11, MenuStyle.accent());
        }
        String sub;
        int subColor = MenuStyle.MUTED;
        if (session.getState() == BotSession.State.PLAYING && session.getPlayer() != null) {
            float hp = session.health();
            sub = String.format(Locale.ROOT, "%.0f HP", hp) + "  " + worldName(session.getPlayer());
            subColor = hp > 12 ? ColorUtil.multAlpha(MenuStyle.MUTED, 0.95F) : hp > 6 ? MenuKit.AMBER : MenuKit.RED;
        } else {
            sub = singleLine(stateText(session));
            subColor = ColorUtil.multAlpha(stateColor, 0.9F);
        }
        MenuKit.leftCentered(matrix, MenuStyle.font(8.5F), MenuStyle.fit(sub, textW, 8.5F), tx, row.y + 23, subColor);
    }

    private void renderTabs(MatrixStack matrix, float x, float y, float w, int mouseX, int mouseY) {
        String[] tabs = MenuDescriptionLocalizer.isRussian() ? TABS_RU : TABS_EN;
        for (int i = 0; i < tabs.length; i++) {
            int row = i < 4 ? 0 : 1;
            int columns = row == 0 ? 4 : 3;
            int column = row == 0 ? i : i - 4;
            float tw = (w - (columns - 1) * 4) / columns;
            Rect rect = new Rect(x + column * (tw + 4), y + row * 21, tw, 18);
            String key = "Tab:" + i;
            buttons.put(key, new Hit(rect, null));
            float hv = progress(key, rect.hover(mouseX, mouseY));
            float pick = progress("TabSelected:" + i, i == tab);
            MenuStyle.fill(matrix, rect.x, rect.y, rect.width, rect.height, 5,
                    ColorUtil.multAlpha(0xFFFFFFFF, 0.025F + hv * 0.045F));
            if (pick > 0.01F) {
                MenuStyle.fill(matrix, rect.x, rect.y, rect.width, rect.height, 5,
                        ColorUtil.multAlpha(MenuStyle.accent(), pick * 0.14F));
            }
            int color = i == tab ? MenuStyle.TEXT : ColorUtil.overCol(MenuStyle.MUTED, MenuStyle.TEXT, hv * 0.6F);
            MenuKit.centered(matrix, MenuStyle.medium(9.0F), tabs[i], rect.x + rect.width / 2, rect.y + rect.height / 2, color);
        }
    }

    private void renderNoBot(MatrixStack matrix, boolean empty, float x, float y, float w, float h) {
        boolean ru = MenuDescriptionLocalizer.isRussian();
        MenuStyle.fill(matrix, x, y, w, h, 8, MenuStyle.card());
        float cx = x + w / 2;
        float cy = y + h / 2 - 8;
        MenuKit.icon(matrix, "\uE0BE", cx, cy - 16, 16, ColorUtil.multAlpha(MenuStyle.MUTED, 0.45F));
        String title = empty ? MenuKit.tr("Ботов пока нет", "No bots yet") : selected == null ? MenuKit.tr("Выберите бота слева", "Select a bot on the left") : MenuKit.tr("Бот не подключён", "Bot is not connected");
        String hint = empty ? MenuKit.tr("Введите ник бота и адрес сервера", "Enter a bot nickname and server address") : selected == null ? "" : MenuKit.tr("Нажмите «Подключить» над вкладками", "Click Connect above the tabs");
        MenuKit.centered(matrix, MenuStyle.medium(9.5F), title, cx, cy + 6, MenuStyle.TEXT);
        MenuKit.centered(matrix, MenuStyle.font(8), hint, cx, cy + 19, MenuStyle.MUTED);
        if (empty) {
            String fieldWord = ru ? "поле" : "field";
            String connectWord = ru ? "подключить" : "connect";
            FontRenderer small = MenuStyle.font(8.5F);
            float tabWidth = MenuStyle.medium(8.0F).getStringWidth("Tab") + 9;
            float enterWidth = MenuStyle.medium(8.0F).getStringWidth("Enter") + 9;
            float total = tabWidth + 4 + small.getStringWidth(fieldWord) + 12 + enterWidth + 4 + small.getStringWidth(connectWord);
            float hx = cx - total / 2;
            float hy = cy + 38;
            hx += MenuKit.keycap(matrix, "Tab", hx, hy) + 4;
            MenuKit.leftCentered(matrix, small, fieldWord, hx, hy, MenuStyle.MUTED);
            hx += small.getStringWidth(fieldWord) + 12;
            hx += MenuKit.keycap(matrix, "Enter", hx, hy) + 4;
            MenuKit.leftCentered(matrix, small, connectWord, hx, hy, MenuStyle.MUTED);
        }
    }

    private void renderBotHeader(MatrixStack matrix, BotSession session, float x, float y, float w, int mouseX, int mouseY) {
        boolean ru = MenuDescriptionLocalizer.isRussian();
        float h = 36;
        MenuStyle.fill(matrix, x, y, w, h, 8, MenuStyle.card());
        int stateColor = stateColor(session);
        FontRenderer title = MenuStyle.medium(11.0F);
        float actionsW = !session.isActive() && session.getState() == BotSession.State.PLAYING ? 162 : 104;
        String name = MenuStyle.fitMedium(session.getName(), w - actionsW - 65, 11.0F);
        MenuKit.leftCentered(matrix, title, name, x + 10, y + 12, MenuStyle.TEXT);
        String state = switch (session.getState()) {
            case PLAYING -> ru ? "в игре" : "in game";
            case DISCONNECTED -> ru ? "отключён" : "offline";
            default -> ru ? "вход" : "joining";
        };
        MenuKit.tag(matrix, state,
                x + 16 + title.getStringWidth(name), y + 12, stateColor);
        String info = session.getState() == BotSession.State.DISCONNECTED ? session.getStatus() : session.getAddress();
        ClientPlayerEntity player = session.getPlayer();
        if (session.getState() == BotSession.State.PLAYING && player != null) {
            info += String.format(Locale.ROOT, ru ? "   %.0f HP   %d еды   %d %d %d   %.1f мс" : "   %.0f HP   %d food   %d %d %d   %.1f ms",
                    session.health(), player.getHungerManager().getFoodLevel(),
                    player.getBlockX(), player.getBlockY(), player.getBlockZ(),
                    session.getTickMillis());
        }
        MenuKit.leftCentered(matrix, MenuStyle.font(7.5F), MenuStyle.fit(singleLine(info), w - 20, 7.5F), x + 10, y + 29,
                MenuStyle.MUTED);

        float right = x + w - 8;
        if (session.getState() != BotSession.State.DISCONNECTED) {
            Rect disconnect = new Rect(right - 74, y + 3, 74, 18);
            button(matrix, "Disconnect:" + session.getName(), disconnect, null,
                    ru ? "Отключить" : "Disconnect", MenuKit.Kind.DANGER, true, mouseX, mouseY);
            right = disconnect.x - 5;
        } else {
            Rect reconnect = new Rect(right - 96, y + 3, 96, 18);
            button(matrix, "Reconnect:" + session.getName(), reconnect, null,
                    ru ? "Переподключить" : "Reconnect", MenuKit.Kind.PRIMARY, true, mouseX, mouseY);
            right = reconnect.x - 5;
        }
        if (!session.isActive() && session.getState() == BotSession.State.PLAYING) {
            Rect control = new Rect(right - 76, y + 3, 76, 18);
            button(matrix, "Switch:" + session.getName(), control, null,
                    ru ? "Управлять" : "Control", MenuKit.Kind.SECONDARY, true, mouseX, mouseY);
        }
    }

    private void renderOfflineHeader(MatrixStack matrix, float x, float y, float w, int mouseX, int mouseY) {
        boolean ru = MenuDescriptionLocalizer.isRussian();
        MenuStyle.fill(matrix, x, y, w, 36, 8, MenuStyle.card());
        MenuKit.leftCentered(matrix, MenuStyle.medium(11.0F), selected == null ? (ru ? "Выберите бота" : "Select a bot") : selected,
                x + 10, y + 12, MenuStyle.TEXT);
        if (selected == null) return;
        String reason = BotPreferences.disconnectReason(selected);
        MenuKit.leftCentered(matrix, MenuStyle.font(7.5F), MenuStyle.fit(reason.isBlank() ? MenuKit.tr("Не подключён", "Not connected") : singleLine(reason), w - 20, 7.5F),
                x + 10, y + 29, reason.isBlank() ? MenuStyle.MUTED : MenuKit.RED);
        button(matrix, "Reconnect:" + selected, new Rect(x + w - 100, y + 3, 92, 18), null,
                MenuKit.tr("Подключить", "Connect"), MenuKit.Kind.PRIMARY, true, mouseX, mouseY);
    }

    private void renderChat(MatrixStack matrix, BotSession session, float x, float y, float w, float h, int mouseX, int mouseY) {
        float inputH = MenuKit.CONTROL_H;
        historyArea = new Rect(x, y, w, h - inputH - 6);
        MenuStyle.fill(matrix, x, y, w, historyArea.height, 8, MenuStyle.card());
        FontRenderer font = MenuStyle.font(7.5F);
        float lineHeight = Math.max(11, font.getStringHeight("Аg") + 3);
        float innerHeight = historyArea.height - 2 * CHAT_PADDING;
        List<ChatLine> lines = new ArrayList<>();
        for (String message : session.recentChat(50)) {
            int color = chatColor(message);
            for (String paragraph : LINE_BREAK.split(message, -1)) {
                for (String line : wrap(paragraph, font, (int) (w - 2 * CHAT_PADDING - 2))) {
                    lines.add(new ChatLine(line, color));
                }
            }
        }
        float maximum = Math.max(0, lines.size() * lineHeight - innerHeight);
        chatScroll = Math.max(0, Math.min(maximum, chatScroll));
        chatSmooth = (float) MathUtil.interpolateSmooth(2, chatSmooth, chatScroll);
        chatSmooth = Math.max(0, Math.min(maximum, chatSmooth));
        if (lines.isEmpty()) {
            MenuKit.centered(matrix, MenuStyle.font(8), session.getState() == BotSession.State.PLAYING ? MenuKit.tr("Чат пока пуст", "Chat is empty") : MenuKit.tr("Бот не в игре", "Bot is not in game"),
                    x + w / 2, y + historyArea.height / 2, MenuStyle.MUTED);
        } else {
            var scissor = Main.getInstance().getScissorManager();
            scissor.push(matrix.peek().getPositionMatrix(), x + CHAT_PADDING, y + CHAT_PADDING, w - 2 * CHAT_PADDING, innerHeight);
            try {
                float innerBottom = y + historyArea.height - CHAT_PADDING;
                float baseY = innerBottom - lineHeight / 2 + chatSmooth;
                for (int i = lines.size() - 1; i >= 0; i--) {
                    float ly = baseY - (lines.size() - 1 - i) * lineHeight;
                    if (ly + lineHeight / 2 <= y + CHAT_PADDING) break;
                    if (ly - lineHeight / 2 >= innerBottom) continue;
                    ChatLine line = lines.get(i);
                    MenuKit.leftCentered(matrix, font, line.text(), x + CHAT_PADDING + 1, ly, line.color());
                }
            } finally {
                scissor.pop();
            }
        }

        float sendW = 84;
        float iy = y + h - inputH;
        fields[CHAT] = new Rect(x, iy, w - sendW - 5, inputH);
        boolean playing = session.getState() == BotSession.State.PLAYING;
        field(matrix, x, iy, fields[CHAT].width, inputH, inputs[CHAT], playing ? MenuKit.tr("Сообщение или /команда от ", "Message or /command from ") + session.getName()
                : MenuKit.tr("Бот не в игре", "Bot is not in game"), editing == CHAT, selectAll);
        Rect send = new Rect(x + w - sendW, iy, sendW, inputH);
        button(matrix, "Send", send, null, MenuKit.tr("Отправить", "Send"), MenuKit.Kind.PRIMARY, playing && !inputs[CHAT].isBlank(), mouseX, mouseY);
    }

    private void renderInventory(DrawContext context, MatrixStack matrix, BotSession session, float x, float y, float w, float h,
                                 int mouseX, int mouseY) {
        ClientPlayerEntity player = session.getPlayer();
        MenuStyle.fill(matrix, x, y, w, h, 8, MenuStyle.card());
        if (session.getState() != BotSession.State.PLAYING || player == null) {
            MenuKit.centered(matrix, MenuStyle.font(8), MenuKit.tr("Бот не в игре", "Bot is not in game"), x + w / 2, y + h / 2, MenuStyle.MUTED);
            return;
        }
        List<Slot> slots = player.playerScreenHandler.slots;
        int hotbar = player.getInventory().getSelectedSlot();
        float gridX = x + 10 + SLOT_PITCH + 8;
        float gridY = y + 18;
        MenuKit.caption(matrix, MenuKit.tr("Броня", "Armor"), x + 10, y + 7);
        MenuKit.caption(matrix, MenuKit.tr("Инвентарь", "Inventory"), gridX, y + 7);
        Slot hovered = null;
        for (int id = 5; id <= 8; id++) {
            if (drawSlot(context, matrix, slots, id, x + 10, gridY + (id - 5) * SLOT_PITCH, false, mouseX, mouseY)) hovered = slots.get(id);
        }
        if (drawSlot(context, matrix, slots, 45, x + 10, gridY + 4 * SLOT_PITCH + 6, false, mouseX, mouseY)) hovered = slots.get(45);
        for (int id = 9; id <= 35; id++) {
            int index = id - 9;
            if (drawSlot(context, matrix, slots, id, gridX + (index % 9) * SLOT_PITCH, gridY + (index / 9) * SLOT_PITCH, false,
                    mouseX, mouseY)) hovered = slots.get(id);
        }
        float hotbarY = gridY + 3 * SLOT_PITCH + 6;
        for (int id = 36; id <= 44; id++) {
            if (drawSlot(context, matrix, slots, id, gridX + (id - 36) * SLOT_PITCH, hotbarY, id - 36 == hotbar, mouseX, mouseY)) {
                hovered = slots.get(id);
            }
        }

        float statsY = hotbarY + SLOT_PITCH + 10;
        int armor = player.getArmor();
        String stats = String.format(Locale.ROOT, MenuKit.tr("%.0f HP   %d еды   %d брони   %d ур.", "%.0f HP   %d food   %d armor   %d lvl"), session.health(),
                player.getHungerManager().getFoodLevel(), armor, player.experienceLevel);
        MenuKit.leftCentered(matrix, MenuStyle.font(7.5F), stats, gridX, statsY, MenuStyle.MUTED);
        MenuKit.leftCentered(matrix, MenuStyle.font(7), MenuKit.tr("ЛКМ — выбрать, ПКМ — выбросить стак", "LMB — select, RMB — drop stack"), gridX, statsY + 12,
                ColorUtil.multAlpha(MenuStyle.MUTED, 0.7F));

        float sideX = gridX + 9 * SLOT_PITCH + 10;
        float sideW = x + w - 8 - sideX;
        Slot focus = hovered != null ? hovered : selectedSlot >= 0 && selectedSlot < slots.size() ? slots.get(selectedSlot) : null;
        ItemStack stack = focus == null ? ItemStack.EMPTY : focus.getStack();
        MenuKit.caption(matrix, MenuKit.tr("Предмет", "Item"), sideX, y + 7);
        MenuStyle.fill(matrix, sideX, gridY, sideW, 34, 6, MenuKit.FIELD);
        if (stack.isEmpty()) {
            MenuKit.centered(matrix, MenuStyle.font(7.5F), MenuKit.tr("Пусто", "Empty"), sideX + sideW / 2, gridY + 17, MenuStyle.MUTED);
        } else {
            context.drawItem(stack, Math.round(sideX + 6), Math.round(gridY + 9));
            FontRenderer font = MenuStyle.medium(7.5F);
            MenuKit.leftCentered(matrix, font, MenuStyle.fitMedium(stack.getName().getString(), sideW - 32, 7.5F), sideX + 27, gridY + 12,
                    MenuStyle.TEXT);
            MenuKit.leftCentered(matrix, MenuStyle.font(7), "x" + stack.getCount(), sideX + 27, gridY + 23, MenuStyle.MUTED);
        }
        boolean hasSelection = selectedSlot >= 0 && selectedSlot < slots.size() && slots.get(selectedSlot).hasStack();
        float by = gridY + 40;
        String[][] actions = {{"Drop", MenuKit.tr("Выбросить", "Drop")}, {"DropOne", MenuKit.tr("Выбросить 1", "Drop 1")}, {"Hand", MenuKit.tr("Взять в руку", "Hold")}, {"Move", MenuKit.tr("Переложить", "Quick move")}};
        for (String[] action : actions) {
            Rect rect = new Rect(sideX, by, sideW, 17);
            button(matrix, "Inv:" + action[0], rect, null, action[1], MenuKit.Kind.SECONDARY, hasSelection, mouseX, mouseY);
            by += 19;
        }
        Rect dropAll = new Rect(sideX, by + 2, sideW, 17);
        button(matrix, "Inv:DropAll", dropAll, null, MenuKit.tr("Выбросить всё", "Drop all"), MenuKit.Kind.DANGER, true, mouseX, mouseY);
    }

    private boolean drawSlot(DrawContext context, MatrixStack matrix, List<Slot> slots, int id, float sx, float sy, boolean held,
                             int mouseX, int mouseY) {
        if (id >= slots.size()) return false;
        Rect rect = new Rect(sx, sy, SLOT, SLOT);
        String key = "Slot:" + id;
        buttons.put(key, new Hit(rect, null));
        boolean hovered = rect.hover(mouseX, mouseY);
        float hv = progress(key, hovered);
        float pick = progress("SlotPick:" + id, id == selectedSlot);
        MenuStyle.fill(matrix, sx, sy, SLOT, SLOT, 5, ColorUtil.multAlpha(0xFFFFFFFF, 0.045F + hv * 0.06F));
        if (held) MenuStyle.fill(matrix, sx, sy, SLOT, SLOT, 5, ColorUtil.multAlpha(MenuKit.AMBER, 0.12F));
        if (pick > 0.01F) {
            MenuStyle.fill(matrix, sx, sy, SLOT, SLOT, 5, ColorUtil.multAlpha(MenuStyle.accent(), pick * 0.25F));
        }
        ItemStack stack = slots.get(id).getStack();
        if (!stack.isEmpty()) {
            int ix = Math.round(sx + (SLOT - 16) / 2);
            int iy = Math.round(sy + (SLOT - 16) / 2);
            context.drawItem(stack, ix, iy);
            context.drawStackOverlay(MinecraftClient.getInstance().textRenderer, stack, ix, iy);
        }
        return hovered;
    }

    private void renderModules(MatrixStack matrix, BotSession session, float x, float y, float w, float h, int mouseX, int mouseY) {
        boolean usable = session.getState() == BotSession.State.PLAYING;
        List<String> modules = BotSessions.botModules();
        float cardW = (w - 8) / 2;
        float cardH = 46;
        for (int i = 0; i < modules.size(); i++) {
            String module = modules.get(i);
            float cx = x + (i % 2) * (cardW + 8);
            float cy = y + (i / 2) * (cardH + 8);
            Rect card = new Rect(cx, cy, cardW, cardH);
            boolean on = BotSessions.isModuleEnabled(session, module);
            String key = "Module:" + module + ":" + session.getName();
            if (usable) buttons.put(key, new Hit(new Rect(cx + cardW - 40, cy + 7, 34, cardH - 14), null));
            float hv = progress(key, usable && card.hover(mouseX, mouseY));
            float onProgress = progress("ModuleOn:" + module + ":" + session.getName(), on);
            MenuStyle.fill(matrix, cx, cy, cardW, cardH, 8, ColorUtil.overCol(MenuStyle.card(), MenuStyle.cardHover(), hv));
            if (onProgress > 0.01F) MenuStyle.fill(matrix, cx, cy, cardW, cardH, 8, ColorUtil.multAlpha(MenuStyle.accent(), onProgress * 0.09F));
            MenuKit.leftCentered(matrix, MenuStyle.medium(9), MenuStyle.fitMedium(module, cardW - 84, 9), cx + 12, cy + 16,
                    usable ? MenuStyle.TEXT : MenuStyle.MUTED);
            String sub = !usable ? MenuKit.tr("Бот не в игре", "Bot is not in game") : on ? MenuKit.tr("Работает", "Running") : MenuKit.tr("Выключена", "Disabled");
            MenuKit.leftCentered(matrix, MenuStyle.font(7.5F), sub, cx + 12, cy + 31,
                    on && usable ? MenuKit.GREEN : MenuStyle.MUTED);
            MenuStyle.toggle(matrix, cx + cardW - 36, cy + cardH / 2 - 6, onProgress);
            Rect settings = new Rect(cx + cardW - 66, cy + 13, 20, 20);
            icon(matrix, "settings", settings.x + 10, settings.y + 10, 10, MenuStyle.MUTED);
            buttons.put("ModuleSettings:" + module + ":" + session.getName(), new Hit(settings, null, usable));
        }
        if (modules.isEmpty()) {
            MenuKit.centered(matrix, MenuStyle.font(8), MenuKit.tr("Нет функций для ботов", "No bot modules available"), x + w / 2, y + h / 2, MenuStyle.MUTED);
            return;
        }
        float rows = (float) Math.ceil(modules.size() / 2.0F);
        float by = y + rows * (cardH + 8) + 4;
        float half = (w - 8) / 2;
        button(matrix, "BotAll:on:" + session.getName(), new Rect(x, by, half, 20), null, MenuKit.tr("Включить все", "Enable all"), MenuKit.Kind.SECONDARY, usable,
                mouseX, mouseY);
        button(matrix, "BotAll:off:" + session.getName(), new Rect(x + half + 8, by, half, 20), null, MenuKit.tr("Выключить все", "Disable all"), MenuKit.Kind.SECONDARY,
                usable, mouseX, mouseY);
    }

    private void renderGeneral(MatrixStack matrix, List<BotSession> sessions, float x, float y, float w, float h, int mouseX, int mouseY) {
        long playing = sessions.stream().filter(s -> s.getState() == BotSession.State.PLAYING).count();
        long joining = sessions.stream().filter(s -> s.getState() == BotSession.State.CONNECTING || s.getState() == BotSession.State.LOGIN).count();
        double health = sessions.stream().filter(s -> s.getState() == BotSession.State.PLAYING).mapToDouble(BotSession::health).average().orElse(0);
        String[][] stats = {{String.valueOf(sessions.size()), MenuKit.tr("всего", "total")}, {String.valueOf(playing), MenuKit.tr("в игре", "in game")},
                {String.valueOf(joining), MenuKit.tr("заходят", "joining")}, {playing == 0 ? "—" : String.format(Locale.ROOT, "%.0f", health), MenuKit.tr("средний HP", "avg HP")}};
        int[] colors = {MenuStyle.TEXT, MenuKit.GREEN, MenuKit.AMBER, MenuStyle.accent()};
        float statW = (w - 24) / 4;
        for (int i = 0; i < stats.length; i++) {
            float sx = x + i * (statW + 8);
            MenuStyle.fill(matrix, sx, y, statW, 34, 8, MenuStyle.card());
            MenuKit.leftCentered(matrix, MenuStyle.medium(12), stats[i][0], sx + 10, y + 12, colors[i]);
            MenuKit.leftCentered(matrix, MenuStyle.font(7), stats[i][1], sx + 10, y + 26, MenuStyle.MUTED);
        }

        float sy = y + 42;
        float half = (w - 8) / 2;
        MenuKit.caption(matrix, MenuKit.tr("Подключение", "Connection"), x, sy);
        long offline = known.keySet().stream().filter(name -> {
            BotSession session = BotSessions.find(name);
            return session == null || session.getState() == BotSession.State.DISCONNECTED;
        }).count();
        button(matrix, "All:connect", new Rect(x, sy + 10, half, 22), null,
                MenuKit.tr("Включить всех ботов", "Connect all bots") + (offline > 0 ? " (" + offline + ")" : ""), MenuKit.Kind.PRIMARY, offline > 0, mouseX, mouseY);
        button(matrix, "All:disconnect", new Rect(x + half + 8, sy + 10, half, 22), null, MenuKit.tr("Отключить всех ботов", "Disconnect all bots"), MenuKit.Kind.DANGER,
                sessions.stream().anyMatch(s -> !s.isActive() && s.getState() != BotSession.State.DISCONNECTED), mouseX, mouseY);

        sy += 36;
        MenuKit.caption(matrix, MenuKit.tr("Функции у всех ботов", "Modules on all bots"), x, sy);
        float my = sy + 10;
        for (String module : BotSessions.botModules()) {
            MenuStyle.fill(matrix, x, my, w, 22, 6, MenuStyle.card());
            long on = sessions.stream().filter(s -> s.getState() == BotSession.State.PLAYING && BotSessions.isModuleEnabled(s, module)).count();
            MenuKit.leftCentered(matrix, MenuStyle.medium(8.5F), module, x + 10, my + 11, MenuStyle.TEXT);
            MenuKit.leftCentered(matrix, MenuStyle.font(7), MenuKit.tr("работает у " + on + " из " + playing, "active on " + on + " of " + playing),
                    x + 16 + MenuStyle.medium(8.5F).getStringWidth(module), my + 11, MenuStyle.MUTED);
            button(matrix, "Mass:off:" + module, new Rect(x + w - 74, my + 2, 70, 18), null, MenuKit.tr("Выкл всем", "Off all"), MenuKit.Kind.SECONDARY,
                    playing > 0, mouseX, mouseY);
            button(matrix, "Mass:on:" + module, new Rect(x + w - 148, my + 2, 70, 18), null, MenuKit.tr("Вкл всем", "On all"), MenuKit.Kind.SECONDARY,
                    playing > 0, mouseX, mouseY);
            my += 26;
        }

        float by = Math.max(my + 4, y + h - MenuKit.CONTROL_H - 14);
        MenuKit.caption(matrix, MenuKit.tr("Сообщение от всех ботов", "Broadcast from all bots"), x, by);
        float iy = by + 10;
        float sendW = 96;
        fields[BROADCAST] = new Rect(x, iy, w - sendW - 5, MenuKit.CONTROL_H);
        field(matrix, x, iy, fields[BROADCAST].width, MenuKit.CONTROL_H, inputs[BROADCAST], MenuKit.tr("Текст или /команда для каждого бота", "Text or /command for every bot"),
                editing == BROADCAST, selectAll);
        button(matrix, "Broadcast", new Rect(x + w - sendW, iy, sendW, MenuKit.CONTROL_H), null, MenuKit.tr("Всем отправить", "Send all"), MenuKit.Kind.PRIMARY,
                playing > 0 && !inputs[BROADCAST].isBlank(), mouseX, mouseY);
    }

    private static void icon(MatrixStack matrix, String name, float x, float y, float size, int color) {
        String glyph = switch (name) {
            case "settings" -> "\uE037";
            case "bell" -> "\uE0B8";
            default -> "\uE0BE";
        };
        MenuKit.icon(matrix, glyph, x, y, size, color);
    }

    private void renderOfflineRow(MatrixStack matrix, String name, Rect row, int mouseX, int mouseY) {
        String key = "Select:" + name;
        float over = progress(key, list.hover(mouseX, mouseY) && row.hover(mouseX, mouseY));
        MenuStyle.fill(matrix, row.x, row.y, row.width, row.height, 6,
                name.equals(selected) ? ColorUtil.multAlpha(MenuStyle.accent(), 0.12F) : ColorUtil.multAlpha(0x12FFFFFF, over));
        icon(matrix, "bot", row.x + 18, row.y + row.height / 2, 13, MenuStyle.MUTED);
        MenuKit.leftCentered(matrix, MenuStyle.medium(8.5F), MenuStyle.fitMedium(name, row.width - 41, 8.5F),
                row.x + 35, row.y + 11, MenuStyle.TEXT);
        MenuKit.leftCentered(matrix, MenuStyle.font(7), MenuKit.tr("Не подключён", "Not connected"), row.x + 35, row.y + 23, MenuStyle.MUTED);
        buttons.put(key, new Hit(row, list));
    }

    private void syncSettings() {
        if (selected == null || selected.equals(settingsFor)) return;
        settingsFor = selected;
        BotPreferences.Profile profile = BotPreferences.profile(selected);
        inputs[PASSWORD] = profile.password;
        inputs[COMMAND] = profile.command;
    }

    private void renderSettings(MatrixStack matrix, float x, float y, float w, float h, int mouseX, int mouseY) {
        BotPreferences.Profile profile = BotPreferences.profile(selected);
        float half = (w - 8) / 2;
        String[] labels = {MenuKit.tr("Пароль для входа", "Login password"), MenuKit.tr("Команда после входа", "Post-login command")};
        int[] indexes = {PASSWORD, COMMAND};
        for (int i = 0; i < indexes.length; i++) {
            int index = indexes[i];
            float fx = x + i * (half + 8);
            float fy = y;
            MenuKit.caption(matrix, labels[i], fx + 2, fy + 3);
            fields[index] = new Rect(fx, fy + 14, half, 22);
            String shown = index == PASSWORD ? "•".repeat(inputs[index].length()) : inputs[index];
            field(matrix, fx, fy + 14, half, 22, shown, MenuKit.tr("Не задано", "Not set"), editing == index, selectAll);
        }
        float toggleWidth = (w - 10) / 3;
        button(matrix, "Preference:autoLogin", new Rect(x, y + 52, toggleWidth, 20), null,
                (profile.autoLogin ? "✓ " : "") + MenuKit.tr("Автовход", "Auto-login"), MenuKit.Kind.SECONDARY, true, mouseX, mouseY);
        button(matrix, "Preference:autoReconnect", new Rect(x + toggleWidth + 5, y + 52, toggleWidth, 20), null,
                (profile.autoReconnect ? "✓ " : "") + MenuKit.tr("Перезаход", "Reconnect"), MenuKit.Kind.SECONDARY, true, mouseX, mouseY);
        button(matrix, "Preference:notifications", new Rect(x + (toggleWidth + 5) * 2, y + 52, toggleWidth, 20), null,
                (profile.notifications ? "✓ " : "") + MenuKit.tr("Уведомления", "Alerts"), MenuKit.Kind.SECONDARY, true, mouseX, mouseY);
        button(matrix, "SaveSettings", new Rect(x, y + 83, w - 89, 23), null, MenuKit.tr("Сохранить настройки бота", "Save bot settings"), MenuKit.Kind.PRIMARY, true, mouseX, mouseY);
        BotSession session = BotSessions.find(selected);
        button(matrix, "Forget", new Rect(x + w - 83, y + 83, 83, 23), null, MenuKit.tr("Удалить", "Delete"), MenuKit.Kind.DANGER,
                session == null || !session.isActive(), mouseX, mouseY);
    }

    private void saveSettings() {
        if (selected == null) return;
        BotPreferences.Profile profile = BotPreferences.profile(selected);
        profile.password = inputs[PASSWORD];
        profile.command = inputs[COMMAND].strip();
        BotPreferences.save();
        say(MenuKit.tr("Настройки " + selected + " сохранены", "Settings for " + selected + " saved"), MenuKit.GREEN);
    }

    private void renderNotifications(MatrixStack matrix, String name, float x, float y, float w, float h) {
        MenuStyle.fill(matrix, x, y, w, h, 7, MenuStyle.card());
        List<BotPreferences.Notice> notices = BotPreferences.notices(name);
        if (notices.isEmpty()) {
            icon(matrix, "bell", x + w / 2, y + h / 2 - 13, 19, MenuStyle.MUTED);
            MenuKit.centered(matrix, MenuStyle.font(8), MenuKit.tr("Здесь появятся события бота и фарма", "Bot and farming events will appear here"), x + w / 2, y + h / 2 + 12, MenuStyle.MUTED);
            return;
        }
        historyArea = new Rect(x + CHAT_PADDING, y + CHAT_PADDING, w - 2 * CHAT_PADDING, h - 2 * CHAT_PADDING);
        int count = Math.max(1, (int) (historyArea.height / NOTICE_LINE));
        chatScroll = Math.max(0, Math.min(Math.max(0, notices.size() - count) * NOTICE_LINE, chatScroll));
        int skip = (int) (chatScroll / NOTICE_LINE);
        int start = Math.max(0, notices.size() - count - skip);
        for (int i = start; i < Math.min(notices.size(), start + count); i++) {
            var notice = notices.get(i);
            String time = java.time.Instant.ofEpochMilli(notice.time()).atZone(java.time.ZoneId.systemDefault())
                    .toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
            float lineY = historyArea.y + (i - start + 0.5F) * NOTICE_LINE;
            MenuKit.leftCentered(matrix, MenuStyle.font(6.5F), time, historyArea.x, lineY, MenuStyle.MUTED);
            MenuKit.leftCentered(matrix, MenuStyle.font(7.5F), MenuStyle.fit(singleLine(notice.text()), historyArea.width - 31, 7.5F),
                    historyArea.x + 31, lineY, chatColor(notice.text()));
        }
    }

    private void renderScreen(MatrixStack matrix, BotSession session, float x, float y, float w, float h, int mouseX, int mouseY) {
        MenuStyle.fill(matrix, x, y, w, h, 7, MenuStyle.card());
        icon(matrix, "monitor", x + w / 2, y + 26, 22, MenuStyle.accent());
        MenuKit.centered(matrix, MenuStyle.medium(9), session.isActive() ? MenuKit.tr("Вы управляете этим ботом", "You are controlling this bot") : MenuKit.tr("Экран ", "Screen of ") + session.getName(), x + w / 2, y + 51, MenuStyle.TEXT);
        String currentScreen = session.getScreen() == null ? MenuKit.tr("Игровой мир", "Game world") : session.getScreen().getTitle().getString();
        MenuKit.centered(matrix, MenuStyle.font(7.5F), MenuStyle.fit(singleLine(currentScreen), w - 24, 7.5F), x + w / 2, y + 68,
                MenuStyle.MUTED);
        if (session.getPlayer() != null) {
            String position = String.format(Locale.ROOT, "XYZ %.0f %.0f %.0f    %.0f HP",
                    session.getPlayer().getX(), session.getPlayer().getY(), session.getPlayer().getZ(), session.health());
            MenuKit.centered(matrix, MenuStyle.font(7), position, x + w / 2, y + 84, MenuStyle.MUTED);
        }
        button(matrix, "View:" + session.getName(), new Rect(x + w / 2 - 89, y + Math.min(h - 32, 105), 178, 23), null,
                session.isActive() ? MenuKit.tr("Этот экран уже открыт", "This screen is already open") : MenuKit.tr("Открыть экран бота", "Open bot screen"), MenuKit.Kind.PRIMARY,
                !session.isActive() && session.getState() == BotSession.State.PLAYING, mouseX, mouseY);
    }

    private void button(MatrixStack matrix, String key, Rect rect, Rect clip, String label, MenuKit.Kind kind, boolean enabled,
                        int mouseX, int mouseY) {
        buttons.put(key, new Hit(rect, clip, enabled));
        boolean hovered = rect.hover(mouseX, mouseY) && (clip == null || clip.hover(mouseX, mouseY));
        drawButton(matrix, rect, label, kind, enabled, progress(key, enabled && hovered));
    }

    private void drawButton(MatrixStack matrix, Rect rect, String label, MenuKit.Kind kind, boolean enabled, float hover) {
        MenuKit.button(matrix, rect.x, rect.y, rect.width, rect.height, label, kind, enabled, hover);
    }

    private void field(MatrixStack matrix, float x, float y, float w, float h, String value, String placeholder,
                       boolean focused, boolean selectAll) {
        MenuKit.field(matrix, x, y, w, h, singleLine(value), placeholder, focused, selectAll);
    }

    private static String singleLine(String text) {
        return LINE_BREAK.matcher(text).replaceAll(" ");
    }

    private static List<String> wrap(String text, FontRenderer font, int width) {
        List<String> result = new ArrayList<>();
        String remaining = text;
        while (!remaining.isEmpty() && font.getStringWidth(remaining) > width) {
            int end = font.trimToWidth(remaining, width).length();
            if (end == 0) end = Character.charCount(remaining.codePointAt(0));
            int space = remaining.lastIndexOf(' ', end);
            if (space > 0 && !remaining.substring(0, space).isBlank()) end = space;
            result.add(remaining.substring(0, end).stripTrailing());
            remaining = remaining.substring(end).stripLeading();
        }
        if (!remaining.isEmpty() || result.isEmpty()) result.add(remaining);
        return result;
    }

    private int chatColor(String line) {
        String lower = line.toLowerCase(Locale.ROOT);
        if (lower.contains("[autowarden]")) return ColorUtil.multAlpha(MenuStyle.accent(), 0.95F);
        if (line.startsWith("<") || lower.contains("»") || lower.contains("->")) return MenuStyle.TEXT;
        return ColorUtil.multAlpha(MenuStyle.TEXT, 0.72F);
    }

    private static String worldName(ClientPlayerEntity player) {
        return switch (player.getEntityWorld().getRegistryKey().getValue().getPath()) {
            case "the_nether" -> MenuKit.tr("незер", "nether");
            case "the_end" -> MenuKit.tr("энд", "end");
            default -> MenuKit.tr("обычный мир", "overworld");
        };
    }

    private String stateText(BotSession session) {
        return switch (session.getState()) {
            case CONNECTING, LOGIN -> session.getStatus().isBlank() ? MenuKit.tr("заходит", "joining") : session.getStatus();
            case PLAYING -> MenuKit.tr("в игре", "in game");
            case DISCONNECTED -> MenuKit.tr("отключён", "offline") + (session.getStatus().isBlank() ? "" : ": " + session.getStatus());
        };
    }

    private int stateColor(BotSession session) {
        return switch (session.getState()) {
            case PLAYING -> MenuKit.GREEN;
            case DISCONNECTED -> MenuKit.RED;
            default -> MenuKit.AMBER;
        };
    }

    private void say(String text, int color) {
        status = text;
        statusColor = color;
        statusTime = System.currentTimeMillis();
    }

    private float progress(String key, boolean active) {
        float value = hover.getOrDefault(key, 0.0F);
        value += ((active ? 1.0F : 0.0F) - value) * hoverBlend;
        hover.put(key, value);
        return value;
    }

    public boolean mouseClicked(double x, double y, int button) {
        if (panel == null || !panel.hover(x, y)) return false;
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return true;
        selectAll = false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            for (int i = 0; i < fields.length; i++) {
                if (fields[i] != null && fields[i].hover(x, y)) {
                    editing = i;
                    return true;
                }
            }
        }
        editing = -1;
        for (var entry : buttons.entrySet()) {
            Hit hit = entry.getValue();
            if (!hit.enabled) continue;
            if (!hit.rect.hover(x, y) || hit.clip != null && !hit.clip.hover(x, y)) continue;
            String key = entry.getKey();
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                if (key.startsWith("Slot:")) dropSlot(Integer.parseInt(key.substring(5)), true);
                return true;
            }
            perform(key);
            return true;
        }
        return true;
    }

    private void perform(String key) {
        String[] parts = key.split(":");
        BotSession current = selected == null ? null : BotSessions.find(selected);
        switch (parts[0]) {
            case "Connect" -> connect();
            case "Tab" -> selectTab(Integer.parseInt(parts[1]));
            case "Select" -> {
                if (!parts[1].equals(selected)) {
                    selectBot(parts[1]);
                    if (BotSessions.find(selected) == null) {
                        inputs[NAME] = selected;
                        inputs[ADDRESS] = known.getOrDefault(selected, "");
                    }
                }
            }
            case "Send" -> sendChat(current);
            case "SaveSettings" -> saveSettings();
            case "Preference" -> {
                if (selected == null) return;
                BotPreferences.Profile profile = BotPreferences.profile(selected);
                switch (parts[1]) {
                    case "autoLogin" -> profile.autoLogin = !profile.autoLogin;
                    case "autoReconnect" -> { profile.autoReconnect = !profile.autoReconnect; BotPreferences.pauseReconnect(selected, false); }
                    case "notifications" -> profile.notifications = !profile.notifications;
                }
                BotPreferences.save();
            }
            case "Forget" -> {
                if (selected == null || current != null && current.isActive()) return;
                String name = selected;
                BotPreferences.pauseReconnect(name, true);
                if (current != null) BotSessions.disconnect(current);
                known.remove(name);
                forgotten.add(name);
                BotPreferences.forget(name);
                selectBot(null);
                say(name + MenuKit.tr(" удалён из списка", " removed from list"), MenuStyle.MUTED);
            }
            case "ModuleSettings" -> {
                BotSession session = BotSessions.find(parts[2]);
                if (session == null) return;
                var module = BotSessions.module(session, parts[1], true);
                if (module != null) {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    mc.setScreen(new WardenSettingsScreen(mc.currentScreen, module, session.getName()));
                }
            }
            case "Broadcast" -> broadcast();
            case "Slot" -> {
                int slot = Integer.parseInt(parts[1]);
                selectedSlot = selectedSlot == slot ? -1 : slot;
            }
            case "Inv" -> inventoryAction(current, parts[1]);
            case "Module" -> {
                BotSession session = BotSessions.find(parts[2]);
                if (session == null) return;
                boolean enable = !BotSessions.isModuleEnabled(session, parts[1]);
                BotSessions.setModule(session, parts[1], enable);
                say(session.getName() + ": " + parts[1] + (enable ? MenuKit.tr(" включена", " enabled") : MenuKit.tr(" выключена", " disabled")), MenuStyle.MUTED);
            }
            case "BotAll" -> {
                BotSession session = BotSessions.find(parts[2]);
                if (session == null) return;
                boolean enable = parts[1].equals("on");
                for (String module : BotSessions.botModules()) BotSessions.setModule(session, module, enable);
                say(session.getName() + MenuKit.tr(": все функции ", ": all modules ") + (enable ? MenuKit.tr("включены", "enabled") : MenuKit.tr("выключены", "disabled")), MenuStyle.MUTED);
            }
            case "Mass" -> {
                boolean enable = parts[1].equals("on");
                int count = 0;
                for (BotSession session : BotSessions.sessions()) {
                    if (session.getState() != BotSession.State.PLAYING) continue;
                    BotSessions.setModule(session, parts[2], enable);
                    count++;
                }
                say(MenuKit.tr(parts[2] + (enable ? " включена" : " выключена") + " у " + count + " " + plural(count),
                        parts[2] + (enable ? " enabled" : " disabled") + " on " + count + " " + plural(count)), MenuStyle.MUTED);
            }
            case "All", "Toolbar" -> {
                if (parts[1].equals("connect")) connectAll();
                else disconnectAll();
            }
            case "Switch", "View" -> {
                BotSession session = BotSessions.find(parts[1]);
                if (session == null) return;
                if (BotSessions.switchTo(session)) say(MenuKit.tr("Теперь ты за ", "Now controlling ") + session.getName(), MenuKit.GREEN);
                else say(session.getName() + MenuKit.tr(" ещё не в игре", " is not in game yet"), MenuKit.AMBER);
            }
            case "Disconnect" -> {
                BotSession session = BotSessions.find(parts[1]);
                if (session == null) return;
                BotPreferences.pauseReconnect(session.getName(), true);
                BotSessions.disconnect(session);
                say(session.getName() + MenuKit.tr(" выходит", " disconnecting"), MenuStyle.MUTED);
            }
            case "Reconnect" -> {
                String address = known.get(parts[1]);
                if (address == null) return;
                BotPreferences.pauseReconnect(parts[1], false);
                String error = BotSessions.connect(parts[1], address);
                say(error != null ? error : parts[1] + MenuKit.tr(" заходит на ", " joining ") + address, error != null ? MenuKit.RED : MenuStyle.MUTED);
            }
            default -> {
            }
        }
    }

    private void connect() {
        String name = inputs[NAME].strip();
        String address = inputs[ADDRESS].strip();
        if (name.isEmpty() || address.isEmpty()) {
            say(name.isEmpty() ? MenuKit.tr("Впиши ник бота", "Enter bot nickname") : MenuKit.tr("Впиши адрес сервера", "Enter server address"), MenuKit.AMBER);
            editing = name.isEmpty() ? NAME : ADDRESS;
            return;
        }
        BotPreferences.pauseReconnect(name, false);
        String error = BotSessions.connect(name, address);
        if (error != null) {
            say(error, MenuKit.RED);
            return;
        }
        known.put(name, address);
        forgotten.remove(name);
        selectBot(name);
        say(name + MenuKit.tr(" заходит на ", " joining ") + address, MenuStyle.MUTED);
        inputs[NAME] = "";
    }

    private void connectAll() {
        int count = 0;
        String lastError = null;
        for (Map.Entry<String, String> entry : known.entrySet()) {
            BotSession session = BotSessions.find(entry.getKey());
            if (session != null && session.getState() != BotSession.State.DISCONNECTED) continue;
            BotPreferences.pauseReconnect(entry.getKey(), false);
            String error = BotSessions.connect(entry.getKey(), entry.getValue());
            if (error == null) count++;
            else lastError = error;
        }
        if (count > 0) say(MenuKit.tr("Заходят ", "Connecting ") + count + " " + plural(count), MenuKit.GREEN);
        else say(lastError != null ? lastError : MenuKit.tr("Все боты уже в игре", "All bots are already in game"), lastError != null ? MenuKit.RED : MenuStyle.MUTED);
    }

    private void disconnectAll() {
        int count = 0;
        for (String name : known.keySet()) BotPreferences.pauseReconnect(name, true);
        for (BotSession session : BotSessions.sessions()) {
            if (session.isActive() || session.getState() == BotSession.State.DISCONNECTED) continue;
            BotPreferences.pauseReconnect(session.getName(), true);
            BotSessions.disconnect(session);
            count++;
        }
        say(count > 0 ? MenuKit.tr("Отключено ", "Disconnected ") + count + " " + plural(count) : MenuKit.tr("Некого отключать", "No bots to disconnect"), MenuStyle.MUTED);
    }

    private void sendChat(BotSession session) {
        String message = inputs[CHAT].strip();
        if (session == null || message.isEmpty()) return;
        if (session.getState() != BotSession.State.PLAYING) {
            say(session.getName() + MenuKit.tr(" не в игре", " is not in game"), MenuKit.AMBER);
            return;
        }
        BotSessions.sendChat(session, message);
        inputs[CHAT] = "";
        chatScroll = chatSmooth = 0;
    }

    private void broadcast() {
        String message = inputs[BROADCAST].strip();
        if (message.isEmpty()) return;
        int count = 0;
        for (BotSession session : BotSessions.sessions()) {
            if (session.getState() != BotSession.State.PLAYING) continue;
            BotSessions.sendChat(session, message);
            count++;
        }
        inputs[BROADCAST] = "";
        say(count > 0 ? MenuKit.tr("Отправлено от ", "Sent from ") + count + " " + plural(count) : MenuKit.tr("Нет ботов в игре", "No bots in game"), count > 0 ? MenuKit.GREEN : MenuKit.AMBER);
    }

    private void dropSlot(int slot, boolean stack) {
        BotSession session = selected == null ? null : BotSessions.find(selected);
        if (session == null || session.getState() != BotSession.State.PLAYING) return;
        clickInventory(session, slot, stack ? 1 : 0, SlotActionType.THROW);
    }

    private void inventoryAction(BotSession session, String action) {
        if (session == null || session.getState() != BotSession.State.PLAYING) return;
        if (action.equals("DropAll")) {
            BotSessions.runIn(session, () -> {
                ClientPlayerEntity player = MinecraftClient.getInstance().player;
                if (player == null || MinecraftClient.getInstance().interactionManager == null) return;
                if (player.currentScreenHandler != player.playerScreenHandler) player.closeHandledScreen();
                for (int id = 9; id <= 44; id++) {
                    if (!player.playerScreenHandler.slots.get(id).hasStack()) continue;
                    MinecraftClient.getInstance().interactionManager.clickSlot(player.playerScreenHandler.syncId, id, 1,
                            SlotActionType.THROW, player);
                }
            });
            say(session.getName() + MenuKit.tr(" выбросил всё", " dropped everything"), MenuStyle.MUTED);
            return;
        }
        if (selectedSlot < 0) return;
        int slot = selectedSlot;
        switch (action) {
            case "Drop" -> clickInventory(session, slot, 1, SlotActionType.THROW);
            case "DropOne" -> clickInventory(session, slot, 0, SlotActionType.THROW);
            case "Move" -> clickInventory(session, slot, 0, SlotActionType.QUICK_MOVE);
            case "Hand" -> BotSessions.runIn(session, () -> {
                MinecraftClient mc = MinecraftClient.getInstance();
                ClientPlayerEntity player = mc.player;
                if (player == null || mc.interactionManager == null) return;
                if (slot >= 36 && slot <= 44) {
                    player.getInventory().setSelectedSlot(slot - 36);
                    player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot - 36));
                    return;
                }
                if (player.currentScreenHandler != player.playerScreenHandler) player.closeHandledScreen();
                mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, slot, player.getInventory().getSelectedSlot(),
                        SlotActionType.SWAP, player);
            });
            default -> {
            }
        }
    }

    private void clickInventory(BotSession session, int slot, int button, SlotActionType type) {
        BotSessions.runIn(session, () -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            ClientPlayerEntity player = mc.player;
            if (player == null || mc.interactionManager == null) return;
            if (player.currentScreenHandler != player.playerScreenHandler) player.closeHandledScreen();
            if (slot < 0 || slot >= player.playerScreenHandler.slots.size()) return;
            mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, slot, button, type, player);
        });
    }

    private static String plural(int count) {
        if (!MenuDescriptionLocalizer.isRussian()) return count == 1 ? "bot" : "bots";
        int mod10 = count % 10, mod100 = count % 100;
        if (mod10 == 1 && mod100 != 11) return "бот";
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) return "бота";
        return "ботов";
    }

    private void selectBot(String name) {
        if (Objects.equals(selected, name)) return;
        selected = name;
        settingsFor = null;
        selectedSlot = -1;
        historyArea = null;
        chatScroll = chatSmooth = 0;
    }

    private void selectTab(int index) {
        if (tab == index) return;
        tab = index;
        historyArea = null;
        chatScroll = chatSmooth = 0;
    }

    public boolean keyPressed(int key, int modifiers) {
        if (editing < 0) {
            if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_7 && (modifiers & GLFW.GLFW_MOD_ALT) != 0) {
                selectTab(key - GLFW.GLFW_KEY_1);
                return true;
            }
            return false;
        }
        if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0 && key == GLFW.GLFW_KEY_A) {
            selectAll = true;
        } else if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0 && key == GLFW.GLFW_KEY_V) {
            String clip = MinecraftClient.getInstance().keyboard.getClipboard();
            if (clip != null) type(clip.strip());
        } else if (key == GLFW.GLFW_KEY_BACKSPACE) {
            String value = inputs[editing];
            inputs[editing] = selectAll || value.isEmpty() ? "" : value.substring(0, value.offsetByCodePoints(value.length(), -1));
            selectAll = false;
        } else if (key == GLFW.GLFW_KEY_TAB) {
            if (editing == NAME || editing == ADDRESS) editing = editing == NAME ? ADDRESS : NAME;
            selectAll = false;
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            int field = editing;
            selectAll = false;
            switch (field) {
                case CHAT -> sendChat(selected == null ? null : BotSessions.find(selected));
                case BROADCAST -> broadcast();
                case PASSWORD, COMMAND -> { editing = -1; saveSettings(); }
                default -> {
                    editing = -1;
                    connect();
                }
            }
        } else if (key == GLFW.GLFW_KEY_ESCAPE) {
            editing = -1;
            selectAll = false;
        }
        return true;
    }

    public boolean charTyped(char character) {
        if (editing < 0 || Character.isISOControl(character)) return false;
        type(String.valueOf(character));
        return true;
    }

    private void type(String text) {
        String value = selectAll ? "" : inputs[editing];
        selectAll = false;
        int limit = switch (editing) {
            case NAME -> 16;
            case ADDRESS -> 64;
            default -> 256;
        };
        StringBuilder builder = new StringBuilder(value);
        String pasted = singleLine(text);
        for (int offset = 0; offset < pasted.length(); ) {
            int character = pasted.codePointAt(offset);
            int length = Character.charCount(character);
            if (builder.length() + length > limit) break;
            offset += length;
            if (editing == NAME && !(Character.isLetterOrDigit(character) && character < 128 || character == '_')) continue;
            if (editing == ADDRESS && Character.isWhitespace(character)) continue;
            if (Character.isISOControl(character)) continue;
            builder.appendCodePoint(character);
        }
        inputs[editing] = builder.toString();
    }

    public boolean mouseScrolled(double x, double y, double amount) {
        if (list != null && list.hover(x, y)) {
            listScroll += (float) amount * 24;
            return true;
        }
        if (historyArea != null && historyArea.hover(x, y)) {
            chatScroll += (float) amount * (tab == 5 ? NOTICE_LINE : 22);
            return true;
        }
        return false;
    }

    private record ChatLine(String text, int color) {}

    private record Hit(Rect rect, Rect clip, boolean enabled) {
        private Hit(Rect rect, Rect clip) { this(rect, clip, true); }
    }

    private record Rect(float x, float y, float width, float height) {
        private boolean hover(double mx, double my) { return mx >= x && my >= y && mx < x + width && my < y + height; }
    }
}
