package ru.recoin.implement.screens.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.script.LoadedScript;
import ru.recoin.common.script.ScriptFiles;
import ru.recoin.common.script.ScriptJar;
import ru.recoin.common.script.ScriptLog;
import ru.recoin.common.script.ScriptPaths;
import ru.recoin.common.script.ScriptRuntime;
import ru.recoin.common.script.ScriptSettingsStore;
import ru.recoin.common.script.mcp.McpConfig;
import ru.recoin.common.script.mcp.McpServer;
import ru.recoin.common.script.mcp.McpTools;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.core.Main;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ScriptsPanel {
    public static boolean typing;
    public static float headerAlpha = 1;
    private static ScriptsPanel active;

    private static final String[] TABS_RU = {"Модули", "Редактор", "Консоль", "MCP"};
    private static final String[] TABS_EN = {"Modules", "Editor", "Console", "MCP"};
    private static final String[] TAB_ICONS = {"", "", "", ""};
    private static final int CARD = 0x0BFFFFFF;
    private static final int CARD_LINE = 0x12FFFFFF;
    private static final int INSET = 0x2E000000;
    private static final int SOFT = 0x0DFFFFFF;
    private static final int DIM = 0xFF5F6573;
    private static final int SECONDARY = 0xFFA3A9B5;
    private static final float ROW = 24;
    private static final float BUMP = 2.5F;
    private static final float TRANSITION = 260_000_000.0F;
    private static final Pattern LINE = Pattern.compile("\\.java:(\\d+)");
    private static final Pattern FIELD = Pattern.compile("(\\w+)\\s*=\\s*(checkBox|slider|selectable|combo|colorPicker|input|button|hotkey|custom)\\s*\\(");
    private static final Pattern METHOD = Pattern.compile("^\\s*(?:public|protected|private)\\s+(?:static\\s+)?(?:final\\s+)?[\\w<>\\[\\],\\s]+?\\s+(\\w+)\\s*\\([^;]*$");
    private static final Map<String, String> FIELD_TYPES = Map.of("checkBox", "CheckBox", "slider", "Slider", "selectable", "Selectable",
            "combo", "Combo", "colorPicker", "ColorPicker", "input", "Input", "button", "Button", "hotkey", "Hotkey", "custom", "Custom");

    private final Map<String, Rect> buttons = new LinkedHashMap<>();
    private final Map<String, Float> hover = new LinkedHashMap<>();
    private final ScriptCodeEditor editor = new ScriptCodeEditor();
    private final List<File> openFiles = new ArrayList<>();
    private int tab;
    private long lastFrame;
    private float hoverBlend;
    private Rect panel;
    private Rect header;
    private Rect cardArea;
    private Rect consoleList;
    private Rect filterField;
    private Rect nameField;
    private File current;
    private boolean naming;
    private boolean filtering;
    private String newName = "";
    private String fileFilter = "";
    private String status = "";
    private int statusColor = MenuStyle.MUTED;
    private long statusTime;
    private long deleteArmed;
    private float cardScroll;
    private float cardSmooth;
    private float consoleScroll;
    private float consoleSmooth;
    private boolean followConsole = true;
    private float bodyTop;
    private int moduleFilter;
    private int levelFilter = -1;
    private String sourceFilter = "";
    private boolean showToken;
    private Module focus;
    private List<File> cachedFiles = List.of();
    private long filesTime;
    private String search = "";
    private String page = "";
    private long pageStart;
    private float pillX;
    private float pillW;
    private float pillBlend;
    private Rect listArea;
    private float listScroll;
    private float listSmooth;
    private float consoleMax;

    public ScriptsPanel() {
        active = this;
        editor.onSave(this::save);
        editor.setChrome(false);
    }

    public static void blurAll() {
        if (active != null) active.blur();
    }

    private void blur() {
        editor.setFocused(false);
        naming = false;
        filtering = false;
        updateTyping();
    }

    private void updateTyping() {
        typing = editor.isFocused() || naming || filtering;
    }

    public void open() {
        hover.clear();
        lastFrame = 0;
        blur();
    }

    public Module focusModule() {
        if (focus != null && (tab != 0 || !Main.getInstance().getModuleProvider().getModules().contains(focus))) focus = null;
        return focus;
    }

    public boolean showsModules() {
        return focusModule() != null;
    }

    private List<File> files() {
        long now = System.currentTimeMillis();
        if (now - filesTime > 1000) {
            filesTime = now;
            cachedFiles = ScriptJar.list(ScriptPaths.root());
        }
        return cachedFiles;
    }

    private void refreshFiles() {
        filesTime = 0;
    }

    public float render(DrawContext context, MatrixStack matrix, float x, float y, float width, float height, int mouseX, int mouseY, String searchText) {
        panel = new Rect(x, y, width, height);
        search = searchText == null ? "" : searchText.trim().toLowerCase(Locale.ROOT);
        long now = System.nanoTime();
        float elapsed = lastFrame == 0 ? 1.0F / 60 : Math.min(0.1F, (now - lastFrame) / 1_000_000_000.0F);
        lastFrame = now;
        hoverBlend = 1.0F - (float) Math.exp(-elapsed / 0.05F);
        pillBlend = 1.0F - (float) Math.exp(-elapsed / 0.07F);
        buttons.clear();
        updateTyping();
        renderTabs(matrix, x, y, mouseX, mouseY);
        bodyTop = y;
        String key = tab + (focusModule() != null ? ":settings" : "");
        if (!key.equals(page)) {
            page = key;
            pageStart = now;
        }
        float t = Math.min(1, (now - pageStart) / TRANSITION);
        float eased = t * t * (3 - 2 * t);
        float previousAlpha = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(previousAlpha * eased);
        try {
            switch (tab) {
                case 1 -> renderEditor(matrix, x, y, width, height, mouseX, mouseY);
                case 2 -> renderConsole(matrix, x, y, width, height, mouseX, mouseY);
                case 3 -> renderMcp(matrix, x, y, width, height, mouseX, mouseY);
                default -> {
                    if (focusModule() != null) return renderSettingsHeader(matrix, x, y, width, mouseX, mouseY);
                    renderModules(matrix, x, y, width, height, mouseX, mouseY);
                }
            }
        } finally {
            Render2DUtil.setRenderAlpha(previousAlpha);
        }
        if (tab != 1 && statusVisible()) {
            MenuKit.centered(matrix, font(6.5F), fit(status, width - 40, 6.5F), x + width / 2, y + height + 7, statusColor);
        }
        return y + 30;
    }

    private void renderTabs(MatrixStack matrix, float x, float y, int mouseX, int mouseY) {
        FontRenderer titleFont = MenuStyle.medium(10);
        String title = MenuDescriptionLocalizer.isRussian() ? "Скрипты" : "Scripts";
        if (headerAlpha < 0.5F) {
            header = null;
            if (headerAlpha <= 0.01F) return;
        }
        float previousAlpha = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(previousAlpha * headerAlpha);
        try {
            renderSegments(matrix, x, y, titleFont.getStringWidth(title), mouseX, mouseY);
        } finally {
            Render2DUtil.setRenderAlpha(previousAlpha);
        }
    }

    private void renderSegments(MatrixStack matrix, float x, float y, float titleWidth, int mouseX, int mouseY) {
        String[] tabs = MenuDescriptionLocalizer.isRussian() ? TABS_RU : TABS_EN;
        float segX = x + 19 + titleWidth + 12;
        float segY = y - 50;
        FontRenderer font = medium(8.5F);
        float total = 4;
        float[] widths = new float[tabs.length];
        for (int i = 0; i < tabs.length; i++) {
            widths[i] = font.getStringWidth(tabs[i]) + (i == 3 && tab != 3 ? 15 : 20) + 12;
            total += widths[i] + (i > 0 ? 2 : 0);
        }
        total += 2;
        if (headerAlpha >= 0.5F) header = new Rect(segX, segY, total, 26);
        MenuStyle.fill(matrix, segX, segY, total, 26, 7, SOFT);
        MenuStyle.outline(matrix, segX, segY, total, 26, 7, 0.6F, CARD_LINE);
        float cx = segX + 2;
        float targetX = cx;
        for (int i = 0; i < tab; i++) targetX += widths[i] + 2;
        if (pillW <= 0) {
            pillX = targetX;
            pillW = widths[tab];
        }
        pillX += (targetX - pillX) * pillBlend;
        pillW += (widths[tab] - pillW) * pillBlend;
        MenuStyle.fill(matrix, pillX, segY + 2, pillW, 22, 5.5F, MenuStyle.accent());
        for (int i = 0; i < tabs.length; i++) {
            Rect chip = new Rect(cx, segY + 2, widths[i], 22);
            if (headerAlpha >= 0.5F) buttons.put("Tab:" + i, chip);
            boolean selected = tab == i;
            float hovered = progress("Tab:" + i, chip.hover(mouseX, mouseY));
            if (!selected && hovered > 0.01F) MenuStyle.fill(matrix, chip.x, chip.y, chip.width, chip.height, 5.5F, ColorUtil.multAlpha(0xFFFFFFFF, hovered * 0.05F));
            float active = progress("TabActive:" + i, selected);
            int color = ColorUtil.overCol(MenuStyle.MUTED, 0xFFFFFFFF, active);
            float textX = chip.x + 6;
            if (i == 3 && !selected) {
                int dot = McpServer.INSTANCE.running() ? MenuKit.GREEN : McpServer.INSTANCE.error() != null ? MenuKit.RED : ColorUtil.multAlpha(MenuStyle.MUTED, 0.5F);
                MenuStyle.fill(matrix, textX + 1, chip.y + chip.height / 2 - 2, 4, 4, 2, dot);
                textX += 9;
            } else {
                MenuKit.icon(matrix, TAB_ICONS[i], textX + 4, chip.y + chip.height / 2, 8, color);
                textX += 12;
            }
            MenuKit.leftCentered(matrix, font, tabs[i], textX, chip.y + chip.height / 2, color);
            cx += widths[i] + 2;
        }
    }

    private float renderSettingsHeader(MatrixStack matrix, float x, float y, float width, int mouseX, int mouseY) {
        boolean ru = MenuDescriptionLocalizer.isRussian();
        Rect back = new Rect(x, y, 74, ROW);
        buttons.put("Back", back);
        float hovered = progress("Back", back.hover(mouseX, mouseY));
        MenuStyle.fill(matrix, back.x, back.y, back.width, back.height, 6, ColorUtil.multAlpha(0xFFFFFFFF, 0.05F + hovered * 0.05F));
        MenuStyle.outline(matrix, back.x, back.y, back.width, back.height, 6, 0.6F, CARD_LINE);
        MenuKit.centered(matrix, medium(9.5F), ru ? "‹  Назад" : "‹  Back", back.x + back.width / 2, back.y + back.height / 2, MenuStyle.TEXT);
        MenuKit.leftCentered(matrix, medium(11.0F), focus.getVisibleName(), x + 84, y + ROW / 2, MenuStyle.TEXT);
        MenuKit.leftCentered(matrix, font(9.0F), ru ? "настройки скрипта" : "script settings",
                x + 90 + medium(11.0F).getStringWidth(focus.getVisibleName()),
                y + ROW / 2 + 0.5F, MenuStyle.MUTED);
        return y + ROW + 8;
    }

    private record Entry(String name, File file, LoadedScript script, String error, int errorLine) {
        boolean enabled() {
            return script != null && script.isActive();
        }

        boolean broken() {
            return error != null;
        }
    }

    private List<Entry> entries() {
        List<Entry> result = new ArrayList<>();
        Set<LoadedScript> seen = new LinkedHashSet<>();
        for (File file : files()) {
            List<String> problems = ScriptFiles.problems(file.getName());
            String error = problems.isEmpty() ? null : problems.getFirst();
            int line = error == null ? -1 : lineOf(error);
            boolean any = false;
            for (LoadedScript script : ScriptRuntime.INSTANCE.scripts()) {
                if (script.getJar() == null || !file.equals(script.getJar().file())) continue;
                any = true;
                seen.add(script);
                String runtimeError = script.isFailed() && !script.isActive() ? MenuKit.tr("скрипт упал — подробности в консоли", "script crashed — see console") : null;
                result.add(new Entry(script.getName(), file, script, error != null ? error : runtimeError, line));
            }
            if (!any && error != null) result.add(new Entry(baseName(file), file, null, error, line));
        }
        for (LoadedScript script : ScriptRuntime.INSTANCE.scripts()) {
            if (!seen.contains(script)) result.add(new Entry(script.getName(), script.getJar() == null ? null : script.getJar().file(), script, null, -1));
        }
        return result;
    }

    private static int lineOf(String error) {
        Matcher matcher = LINE.matcher(error);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : -1;
    }

    private static String baseName(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static boolean jar(File file) {
        return file != null && file.getName().toLowerCase(Locale.ROOT).endsWith(".jar");
    }

    private void renderModules(MatrixStack matrix, float x, float y, float width, float height, int mouseX, int mouseY) {
        List<Entry> all = entries();
        int enabled = 0;
        int broken = 0;
        for (Entry entry : all) {
            if (entry.enabled()) enabled++;
            if (entry.broken()) broken++;
        }
        McpServer server = McpServer.INSTANCE;
        float tileW = (width - 18) / 4;
        stat(matrix, x, y, tileW, "", MenuKit.tr("Загружено", "Loaded"), String.valueOf(ScriptRuntime.INSTANCE.scripts().size()), plural(ScriptRuntime.INSTANCE.scripts().size()), MenuStyle.TEXT);
        stat(matrix, x + (tileW + 6), y, tileW, "", MenuKit.tr("Включено", "Enabled"), String.valueOf(enabled), MenuKit.tr("из ", "of ") + all.size(), MenuStyle.TEXT);
        stat(matrix, x + (tileW + 6) * 2, y, tileW, "", MenuKit.tr("Ошибки", "Errors"), String.valueOf(broken), broken > 0 ? MenuKit.tr("есть проблемы", "has issues") : MenuKit.tr("всё чисто", "all clean"),
                broken > 0 ? 0xFFFF7D88 : MenuStyle.TEXT);
        stat(matrix, x + (tileW + 6) * 3, y, tileW, "", "MCP", server.running() ? MenuKit.tr("онлайн", "online") : MenuKit.tr("выкл", "off"),
                server.running() ? server.requests() + MenuKit.tr(" запросов", " requests") : "", server.running() ? MenuKit.GREEN : MenuStyle.MUTED);

        float rowY = y + 52;
        String[] filters = {MenuKit.tr("Все", "All"), MenuKit.tr("Включённые", "Enabled"), MenuKit.tr("С ошибками", "Errors")};
        int[] counts = {all.size(), enabled, broken};
        float chipX = x;
        for (int i = 0; i < filters.length; i++) chipX = filterChip(matrix, "Filter:" + i, filters[i], counts[i], chipX, rowY, moduleFilter == i, 0, mouseX, mouseY) + 4;
        float right = x + width;
        right = button(matrix, "New", MenuKit.tr("Новый скрипт", "New script"), "", right, rowY - 1, MenuKit.Kind.PRIMARY, mouseX, mouseY) - 5;
        right = button(matrix, "Reload", MenuKit.tr("Обновить", "Reload"), "", right, rowY - 1, MenuKit.Kind.SECONDARY, mouseX, mouseY) - 5;
        iconButton(matrix, "Folder", "", right - ROW, rowY - 1, ROW, mouseX, mouseY);

        List<Entry> visible = new ArrayList<>();
        for (Entry entry : all) {
            if (moduleFilter == 1 && !entry.enabled()) continue;
            if (moduleFilter == 2 && !entry.broken()) continue;
            if (!search.isEmpty() && !entry.name().toLowerCase(Locale.ROOT).contains(search)) continue;
            visible.add(entry);
        }
        float top = y + 83;
        cardArea = new Rect(x, top, width, y + height - top);
        float cardW = (width - 6) / 2;
        float cardH = 90;
        int slots = visible.size() + 1;
        float content = ((slots + 1) / 2) * (cardH + 6);
        float max = Math.max(0, content - cardArea.height);
        cardScroll = Math.max(-max, Math.min(0, cardScroll));
        cardSmooth = (float) MathUtil.interpolateSmooth(2, cardSmooth, cardScroll);
        cardSmooth = Math.max(-max, Math.min(0, cardSmooth));
        var scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), cardArea.x, cardArea.y, cardArea.width, cardArea.height);
        try {
            for (int i = 0; i < slots; i++) {
                float cx = x + (i % 2) * (cardW + 6);
                float cy = top + (i / 2) * (cardH + 6) + cardSmooth;
                if (cy + cardH < cardArea.y || cy > cardArea.y + cardArea.height) continue;
                if (i < visible.size()) card(matrix, visible.get(i), i, cx, cy, cardW, cardH, mouseX, mouseY);
                else newCard(matrix, cx, cy, cardW, cardH, mouseX, mouseY);
            }
        } finally {
            scissor.pop();
        }
        MenuKit.scrollbar(matrix, x + width - 2, cardArea.y, cardArea.height, content, cardSmooth);
    }

    private void stat(MatrixStack matrix, float x, float y, float w, String icon, String label, String value, String suffix, int valueColor) {
        MenuStyle.fill(matrix, x, y, w, 45, 8, CARD);
        MenuStyle.outline(matrix, x, y, w, 45, 8, 0.6F, CARD_LINE);
        MenuKit.icon(matrix, icon, x + 12, y + 12, 7.5F, MenuStyle.MUTED);
        MenuKit.leftCentered(matrix, font(7), label, x + 20, y + 12, MenuStyle.MUTED);
        FontRenderer big = medium(12.0F);
        MenuKit.leftCentered(matrix, big, value, x + 9, y + 31, valueColor);
        if (!suffix.isEmpty()) {
            MenuKit.leftCentered(matrix, font(7), fit(suffix, w - 22 - big.getStringWidth(value), 7), x + 13 + big.getStringWidth(value), y + 32, MenuStyle.MUTED);
        }
    }

    private float filterChip(MatrixStack matrix, String key, String label, int count, float x, float y, boolean selected, int textColor, int mouseX, int mouseY) {
        FontRenderer font = font(7.5F);
        FontRenderer small = medium(6.5F);
        String number = count < 0 ? "" : String.valueOf(count);
        float w = font.getStringWidth(label) + 14 + (number.isEmpty() ? 0 : small.getStringWidth(number) + 10);
        Rect chip = new Rect(x, y, w, 22);
        buttons.put(key, chip);
        float hovered = progress(key, chip.hover(mouseX, mouseY));
        MenuStyle.fill(matrix, chip.x, chip.y, chip.width, chip.height, 5, selected ? ColorUtil.multAlpha(MenuStyle.accent(), 0.16F)
                : ColorUtil.multAlpha(0xFFFFFFFF, 0.045F + hovered * 0.04F));
        MenuStyle.outline(matrix, chip.x, chip.y, chip.width, chip.height, 5, 0.6F, selected ? ColorUtil.multAlpha(MenuStyle.accent(), 0.45F) : CARD_LINE);
        int color = textColor != 0 ? textColor : selected ? MenuStyle.TEXT : SECONDARY;
        MenuKit.leftCentered(matrix, font, label, chip.x + 7, chip.y + 11, color);
        if (!number.isEmpty()) {
            float nw = small.getStringWidth(number) + 7;
            float nx = chip.x + chip.width - 6 - nw;
            MenuStyle.fill(matrix, nx, chip.y + 5.0F, nw, 12, 3, 0x14FFFFFF);
            MenuKit.centered(matrix, small, number, nx + nw / 2, chip.y + 11, 0xFFC4C9D3);
        }
        return chip.x + chip.width;
    }

    private float button(MatrixStack matrix, String key, String label, String icon, float right, float y, MenuKit.Kind kind, int mouseX, int mouseY) {
        FontRenderer font = medium(8);
        float w = font.getStringWidth(label) + 18 + (icon == null ? 0 : 12);
        Rect rect = new Rect(right - w, y, w, ROW);
        buttons.put(key, rect);
        float hovered = progress(key, rect.hover(mouseX, mouseY));
        drawButton(matrix, rect, label, icon, kind, hovered);
        return rect.x;
    }

    private float leftButton(MatrixStack matrix, String key, String label, String icon, float x, float y, float h, MenuKit.Kind kind, int mouseX, int mouseY) {
        FontRenderer font = medium(h < 20 ? 7 : 8);
        float w = font.getStringWidth(label) + 16 + (icon == null ? 0 : 11);
        Rect rect = new Rect(x, y, w, h);
        buttons.put(key, rect);
        drawButton(matrix, rect, label, icon, kind, progress(key, rect.hover(mouseX, mouseY)));
        return x + w;
    }

    private void drawButton(MatrixStack matrix, Rect rect, String label, String icon, MenuKit.Kind kind, float hovered) {
        int fill;
        int text;
        switch (kind) {
            case PRIMARY -> {
                fill = ColorUtil.multAlpha(MenuStyle.accent(), 0.88F + hovered * 0.12F);
                text = 0xFFFFFFFF;
            }
            case DANGER -> {
                fill = ColorUtil.multAlpha(MenuKit.RED, 0.12F + hovered * 0.1F);
                text = 0xFFFF7D88;
            }
            default -> {
                fill = ColorUtil.multAlpha(0xFFFFFFFF, 0.05F + hovered * 0.04F);
                text = 0xFFDDE1EA;
            }
        }
        MenuStyle.fill(matrix, rect.x, rect.y, rect.width, rect.height, 6, fill);
        if (kind == MenuKit.Kind.SECONDARY) MenuStyle.outline(matrix, rect.x, rect.y, rect.width, rect.height, 6, 0.6F, CARD_LINE);
        FontRenderer font = medium(rect.height < 20 ? 7 : 8);
        float textW = font.getStringWidth(label);
        float start = rect.x + (rect.width - textW - (icon == null ? 0 : 11)) / 2;
        if (icon != null) {
            MenuKit.icon(matrix, icon, start + 3.5F, rect.y + rect.height / 2, 7.5F, text);
            start += 11;
        }
        MenuKit.leftCentered(matrix, font, label, start, rect.y + rect.height / 2, text);
    }

    private void iconButton(MatrixStack matrix, String key, String icon, float x, float y, float size, int mouseX, int mouseY) {
        Rect rect = new Rect(x, y, size, size);
        buttons.put(key, rect);
        float hovered = progress(key, rect.hover(mouseX, mouseY));
        MenuStyle.fill(matrix, x, y, size, size, 6, ColorUtil.multAlpha(0xFFFFFFFF, 0.05F + hovered * 0.04F));
        MenuStyle.outline(matrix, x, y, size, size, 6, 0.6F, CARD_LINE);
        MenuKit.icon(matrix, icon, x + size / 2, y + size / 2, size > 20 ? 8 : 7.5F, 0xFFDDE1EA);
    }

    private void card(MatrixStack matrix, Entry entry, int index, float x, float y, float w, float h, int mouseX, int mouseY) {
        boolean inside = cardArea.hover(mouseX, mouseY);
        int accent = MenuStyle.accent();
        MenuStyle.fill(matrix, x, y, w, h, 8, CARD);
        int line = entry.broken() ? ColorUtil.multAlpha(MenuKit.RED, 0.45F) : entry.enabled() ? ColorUtil.multAlpha(accent, 0.55F) : CARD_LINE;
        MenuStyle.outline(matrix, x, y, w, h, 8, entry.enabled() || entry.broken() ? 0.9F : 0.6F, line);
        int tileColor = entry.broken() ? ColorUtil.multAlpha(MenuKit.RED, 0.14F) : jar(entry.file()) ? ColorUtil.multAlpha(MenuKit.GREEN, 0.12F) : ColorUtil.multAlpha(accent, 0.16F);
        int iconColor = entry.broken() ? 0xFFFF8C96 : jar(entry.file()) ? 0xFF8BE3A4 : ColorUtil.overCol(accent, 0xFFFFFFFF, 0.35F);
        MenuStyle.fill(matrix, x + 9, y + 9, 23, 23, 6, tileColor);
        MenuKit.icon(matrix, jar(entry.file()) ? "" : "", x + 20.5F, y + 20.5F, 10, iconColor);
        MenuKit.leftCentered(matrix, medium(9), fitMedium(entry.name(), w - 80, 9), x + 39, y + 15, MenuStyle.TEXT);
        String kind = jar(entry.file()) ? ".jar" : ".java";
        FontRenderer chipFont = medium(5.5F);
        float chipW = chipFont.getStringWidth(kind) + 7;
        MenuStyle.fill(matrix, x + 39, y + 22.5F, chipW, 9, 3, 0x14FFFFFF);
        MenuKit.centered(matrix, chipFont, kind, x + 39 + chipW / 2, y + 27, 0xFFB4BAC6);
        String fileName = entry.file() == null ? "" : entry.file().getName();
        MenuKit.leftCentered(matrix, font(6.5F), fit(fileName, w - 100 - chipW, 6.5F), x + 43 + chipW, y + 27, MenuStyle.MUTED);

        if (entry.script() != null) {
            Rect toggle = new Rect(x + w - 9 - 23, y + 12, 23, 13);
            buttons.put("Toggle:" + index, toggle);
            float on = progress("Switch:" + entry.name(), entry.enabled());
            MenuStyle.fill(matrix, toggle.x, toggle.y, toggle.width, toggle.height, 6.5F, ColorUtil.overCol(0x1FFFFFFF, accent, on));
            MenuStyle.fill(matrix, toggle.x + 1.5F + 10 * on, toggle.y + 1.5F, 10, 10, 5, ColorUtil.overCol(0xFF8C93A1, 0xFFFFFFFF, on));
        }

        float midY = y + 46;
        if (entry.broken()) {
            MenuStyle.fill(matrix, x + 9, midY - 8, w - 18, 17, 5, ColorUtil.multAlpha(MenuKit.RED, 0.08F));
            MenuStyle.outline(matrix, x + 9, midY - 8, w - 18, 17, 5, 0.6F, ColorUtil.multAlpha(MenuKit.RED, 0.25F));
            MenuKit.leftCentered(matrix, font(7), fit(entry.error(), w - 32, 7), x + 15, midY + 0.5F, 0xFFFF8C96);
        } else {
            String description = entry.script() == null ? "" : entry.script().description();
            List<String> lines = wrap(description, font(7.5F), w - 20, 2);
            for (int i = 0; i < lines.size(); i++) {
                MenuKit.leftCentered(matrix, font(7.5F), lines.get(i), x + 10, midY - 4 + i * 11, SECONDARY);
            }
        }

        float footY = y + h - 15;
        float mx = x + 9;
        if (entry.broken()) {
            mx = meta(matrix, "", entry.script() == null ? MenuKit.tr("не скомпилирован", "not compiled") : MenuKit.tr("отключён", "disabled"), mx, footY, 0xFFFF8C96, null, mouseX, mouseY, inside) + 4;
            if (entry.file() != null && !jar(entry.file())) {
                link(matrix, "Line:" + index, entry.errorLine() > 0 ? MenuKit.tr("Открыть строку ", "Open line ") + entry.errorLine() : MenuKit.tr("Открыть файл", "Open file"), x + w - 9, footY, 0xFFFF8C96, mouseX, mouseY, inside);
            } else {
                link(matrix, "Console", MenuKit.tr("Консоль", "Console"), x + w - 9, footY, 0xFFFF8C96, mouseX, mouseY, inside);
            }
            return;
        }
        int count = entry.script() == null ? 0 : ScriptSettingsStore.settings(entry.script().getScript()).size();
        if (count > 0) mx = meta(matrix, "", count + " " + settingsWord(count), mx, footY, MenuStyle.MUTED, "Meta:" + index, mouseX, mouseY, inside) + 4;
        Module module = entry.script() == null ? null : entry.script().getModule();
        if (module != null && module.getKey() >= 0) meta(matrix, "", StringUtil.getBindName(module.getKey()), mx, footY, MenuStyle.MUTED, null, mouseX, mouseY, inside);
        if (entry.file() != null && !jar(entry.file())) link(matrix, "Edit:" + index, MenuKit.tr("Изменить", "Edit"), x + w - 9, footY, ColorUtil.overCol(accent, 0xFFFFFFFF, 0.3F), mouseX, mouseY, inside);
        else if (count > 0) link(matrix, "Settings:" + index, MenuKit.tr("Настройки", "Settings"), x + w - 9, footY, ColorUtil.overCol(accent, 0xFFFFFFFF, 0.3F), mouseX, mouseY, inside);
    }

    private float meta(MatrixStack matrix, String icon, String text, float x, float cy, int color, String key, int mouseX, int mouseY, boolean inside) {
        FontRenderer font = font(6.5F);
        float w = font.getStringWidth(text) + 20;
        Rect rect = new Rect(x, cy - 6, w, 12);
        float hovered = 0;
        if (key != null) {
            buttons.put(key, rect);
            hovered = progress(key, inside && rect.hover(mouseX, mouseY));
        }
        MenuStyle.fill(matrix, rect.x, rect.y, rect.width, rect.height, 4, ColorUtil.multAlpha(0xFFFFFFFF, 0.05F + hovered * 0.05F));
        MenuKit.icon(matrix, icon, x + 7, cy, 6, color);
        MenuKit.leftCentered(matrix, font, text, x + 13, cy, ColorUtil.overCol(color, MenuStyle.TEXT, hovered * 0.5F));
        return x + w;
    }

    private void link(MatrixStack matrix, String key, String text, float right, float cy, int color, int mouseX, int mouseY, boolean inside) {
        FontRenderer font = medium(7);
        float w = font.getStringWidth(text) + 10;
        Rect rect = new Rect(right - w, cy - 6, w, 12);
        buttons.put(key, rect);
        float hovered = progress(key, inside && rect.hover(mouseX, mouseY));
        int shown = ColorUtil.overCol(color, 0xFFFFFFFF, hovered * 0.3F);
        MenuKit.leftCentered(matrix, font, text, rect.x, cy, shown);
        MenuKit.leftCentered(matrix, font, "›", right - 4, cy - 0.5F, shown);
    }

    private void newCard(MatrixStack matrix, float x, float y, float w, float h, int mouseX, int mouseY) {
        Rect rect = new Rect(x, y, w, h);
        buttons.put("NewCard", rect);
        float hovered = progress("NewCard", cardArea.hover(mouseX, mouseY) && rect.hover(mouseX, mouseY));
        int accent = MenuStyle.accent();
        MenuStyle.fill(matrix, x, y, w, h, 8, ColorUtil.multAlpha(accent, 0.03F + hovered * 0.04F));
        MenuStyle.outline(matrix, x, y, w, h, 8, 0.7F, ColorUtil.multAlpha(accent, 0.35F + hovered * 0.2F));
        String title = MenuKit.tr("Новый скрипт", "New script");
        String hint = MenuKit.tr("или положи .java / .jar в папку", "or drop .java / .jar in folder");
        float textW = Math.max(medium(8.5F).getStringWidth(title), font(7).getStringWidth(hint));
        float cx = x + (w - (22 + 9 + textW)) / 2;
        float cy = y + h / 2;
        MenuStyle.fill(matrix, cx, cy - 11, 22, 22, 6, ColorUtil.multAlpha(accent, 0.16F));
        MenuKit.icon(matrix, "", cx + 11, cy, 9, ColorUtil.overCol(accent, 0xFFFFFFFF, 0.35F));
        MenuKit.leftCentered(matrix, medium(8.5F), title, cx + 31, cy - 5.5F, ColorUtil.overCol(accent, 0xFFFFFFFF, 0.35F));
        MenuKit.leftCentered(matrix, font(7), hint, cx + 31, cy + 6, MenuStyle.MUTED);
    }

    private void renderEditor(MatrixStack matrix, float x, float y, float width, float height, int mouseX, int mouseY) {
        float listW = 131;
        MenuStyle.fill(matrix, x, y, listW, height, 8, 0x08FFFFFF);
        MenuStyle.outline(matrix, x, y, listW, height, 8, 0.6F, CARD_LINE);
        filterField = new Rect(x + 6, y + 6, listW - 12 - 23, 19);
        boolean filterFocused = filtering;
        MenuStyle.fill(matrix, filterField.x, filterField.y, filterField.width, filterField.height, 5, SOFT);
        MenuStyle.outline(matrix, filterField.x, filterField.y, filterField.width, filterField.height, 5, 0.6F,
                filterFocused ? ColorUtil.multAlpha(MenuStyle.accent(), 0.6F) : CARD_LINE);
        MenuKit.icon(matrix, "", filterField.x + 9, filterField.y + 9.5F, 6.5F, 0xFF6B7180);
        String filterShown = fileFilter.isEmpty() && !filterFocused ? MenuKit.tr("Найти файл", "Find file") : fileFilter;
        MenuKit.leftCentered(matrix, font(7), fit(filterShown, filterField.width - 24, 7), filterField.x + 16, filterField.y + 9.5F,
                fileFilter.isEmpty() && !filterFocused ? 0xFF6B7180 : MenuStyle.TEXT);
        if (filterFocused && System.currentTimeMillis() % 1000 < 520) {
            float caret = filterField.x + 16 + font(7).getStringWidth(fileFilter) + 0.5F;
            MenuStyle.fill(matrix, caret, filterField.y + 5, 0.7F, 9, 0, MenuStyle.TEXT);
        }
        Rect add = new Rect(x + listW - 6 - 19, y + 6, 19, 19);
        buttons.put("Create", add);
        float addHover = progress("Create", add.hover(mouseX, mouseY));
        MenuStyle.fill(matrix, add.x, add.y, add.width, add.height, 5, ColorUtil.multAlpha(MenuStyle.accent(), 0.88F + addHover * 0.12F));
        MenuKit.icon(matrix, "", add.x + 9.5F, add.y + 9.5F, 7.5F, 0xFFFFFFFF);
        MenuStyle.separator(matrix, x, y + 31, listW, false);

        List<File> sources = new ArrayList<>();
        List<File> packages = new ArrayList<>();
        for (File file : files()) {
            if (!fileFilter.isEmpty() && !file.getName().toLowerCase(Locale.ROOT).contains(fileFilter.toLowerCase(Locale.ROOT))) continue;
            if (jar(file)) packages.add(file);
            else sources.add(file);
        }
        float footY = y + height - 25;
        listArea = new Rect(x, y + 32, listW, footY - 6 - (y + 32));
        float listTop = y + 36;
        float rowY = listTop + listSmooth;
        var scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), listArea.x, listArea.y, listArea.width, listArea.height);
        try {
            if (naming) {
                nameField = new Rect(x + 6, rowY + 2, listW - 12, 19);
                MenuKit.field(matrix, nameField.x, nameField.y, nameField.width, nameField.height, newName, MenuKit.tr("ИмяСкрипта", "ScriptName"), true, false);
                rowY += 25;
            } else {
                nameField = null;
            }
            rowY = section(matrix, MenuKit.tr("СКРИПТЫ", "SCRIPTS"), String.valueOf(sources.size()), x, rowY, listW);
            for (File file : sources) rowY = fileRow(matrix, file, x, rowY, listW, mouseX, mouseY) + 1;
            if (sources.isEmpty()) {
                MenuKit.leftCentered(matrix, font(7), MenuKit.tr("нет .java — нажми +", "no .java — click +"), x + 10, rowY + 8, MenuStyle.MUTED);
                rowY += 18;
            }
            if (!packages.isEmpty()) {
                rowY = section(matrix, MenuKit.tr("ПАКЕТЫ", "PACKAGES"), String.valueOf(packages.size()), x, rowY + 2, listW);
                for (File file : packages) rowY = fileRow(matrix, file, x, rowY, listW, mouseX, mouseY) + 1;
            }
            if (current != null && !jar(current)) {
                rowY = section(matrix, MenuKit.tr("СТРУКТУРА", "OUTLINE"), baseName(current), x, rowY + 2, listW);
                rowY = renderOutline(matrix, x, rowY, listW, mouseX, mouseY);
            }
        } finally {
            scissor.pop();
        }
        float listContent = rowY - listSmooth - listTop + 4;
        float listMax = Math.max(0, listContent - (listArea.y + listArea.height - listTop));
        listScroll = Math.max(-listMax, Math.min(0, listScroll));
        listSmooth = (float) MathUtil.interpolateSmooth(2, listSmooth, listScroll);
        listSmooth = Math.max(-listMax, Math.min(0, listSmooth));
        MenuKit.scrollbar(matrix, x + listW - 3, listArea.y + 2, listArea.height - 4, listContent, listSmooth);
        MenuStyle.separator(matrix, x, footY - 5, listW, false);
        float half = (listW - 12 - 4) / 2;
        footButton(matrix, "Folder", "", MenuKit.tr("Папка", "Folder"), "", x + 6, footY, half, mouseX, mouseY);
        footButton(matrix, "Trash", "", MenuKit.tr("Корзина", "Trash"), String.valueOf(trashCount()), x + 10 + half, footY, half, mouseX, mouseY);

        float codeX = x + listW + 7;
        float codeW = width - listW - 7;
        renderCode(matrix, codeX, y, codeW, height, mouseX, mouseY);
    }

    private float section(MatrixStack matrix, String title, String right, float x, float y, float width) {
        FontRenderer font = medium(6);
        font.drawString(matrix, title, x + 9, y + 5, DIM);
        MenuKit.rightCentered(matrix, font, fit(right, width * 0.5F, 6), x + width - 9, y + 8.5F, 0xFF6B7180);
        return y + 15;
    }

    private float fileRow(MatrixStack matrix, File file, float x, float y, float width, int mouseX, int mouseY) {
        Rect row = new Rect(x + 4, y, width - 8, 26);
        String key = "File:" + file.getName();
        buttons.put(key, row);
        boolean selected = file.equals(current);
        float hovered = progress(key, inList(mouseX, mouseY) && row.hover(mouseX, mouseY));
        if (selected) {
            MenuStyle.fill(matrix, row.x, row.y, row.width, row.height, 6, 0x10FFFFFF);
            MenuStyle.fill(matrix, x + 1, row.y + 7, 2, 12, 1, MenuStyle.accent());
        } else if (hovered > 0.01F) {
            MenuStyle.fill(matrix, row.x, row.y, row.width, row.height, 6, ColorUtil.multAlpha(0xFFFFFFFF, hovered * 0.04F));
        }
        boolean isJar = jar(file);
        List<String> problems = ScriptFiles.problems(file.getName());
        LoadedScript script = loadedFor(file);
        int accent = MenuStyle.accent();
        int tile;
        int icon;
        String sub;
        int subColor;
        if (!problems.isEmpty()) {
            tile = ColorUtil.multAlpha(MenuKit.RED, 0.14F);
            icon = 0xFFFF8C96;
            int line = lineOf(problems.getFirst());
            sub = line > 0 ? MenuKit.tr("ошибка · стр ", "error · line ") + line : MenuKit.tr("ошибка компиляции", "compile error");
            subColor = 0xFFFF8C96;
        } else if (isJar) {
            tile = ColorUtil.multAlpha(MenuKit.GREEN, 0.12F);
            icon = 0xFF8BE3A4;
            sub = MenuKit.tr("пакет · только чтение", "package · read-only");
            subColor = 0xFF6B7180;
        } else if (script != null && script.isActive()) {
            tile = ColorUtil.multAlpha(accent, 0.16F);
            icon = ColorUtil.overCol(accent, 0xFFFFFFFF, 0.35F);
            int count = ScriptSettingsStore.settings(script.getScript()).size();
            sub = MenuKit.tr("включён", "enabled") + (count > 0 ? " · " + count + " " + settingsWord(count) : "");
            subColor = MenuKit.GREEN;
        } else {
            tile = 0x10FFFFFF;
            icon = MenuStyle.MUTED;
            sub = script != null && script.isFailed() ? MenuKit.tr("упал · см. консоль", "crashed · see console") : MenuKit.tr("выключен", "disabled");
            subColor = script != null && script.isFailed() ? MenuKit.AMBER : 0xFF6B7180;
        }
        MenuStyle.fill(matrix, x + 9, y + 5.5F, 15, 15, 4, tile);
        MenuKit.icon(matrix, isJar ? "" : "", x + 16.5F, y + 13, 7, icon);
        FontRenderer nameFont = font(7.5F);
        String name = fit(file.getName(), width - 46, 7.5F);
        MenuKit.leftCentered(matrix, nameFont, name, x + 29, y + 9.5F, 0xFFE6E9F0);
        if (selected && editor.isDirty()) MenuStyle.fill(matrix, x + 32 + nameFont.getStringWidth(name), y + 8, 3.5F, 3.5F, 1.75F, MenuKit.AMBER);
        MenuKit.leftCentered(matrix, font(6), fit(sub, width - 40, 6), x + 29, y + 19, subColor);
        return y + 26;
    }

    private float renderOutline(MatrixStack matrix, float x, float y, float width, int mouseX, int mouseY) {
        List<Symbol> symbols = symbols();
        int caret = editor.caretLine();
        int currentIndex = -1;
        for (int i = 0; i < symbols.size(); i++) {
            if (symbols.get(i).method && symbols.get(i).line <= caret) currentIndex = i;
        }
        float rowY = y;
        for (int i = 0; i < symbols.size(); i++) {
            Symbol symbol = symbols.get(i);
            Rect row = new Rect(x + 4, rowY, width - 8, 17);
            String key = "Symbol:" + symbol.line;
            buttons.put(key, row);
            float hovered = progress(key, inList(mouseX, mouseY) && row.hover(mouseX, mouseY));
            boolean cur = i == currentIndex;
            if (cur || hovered > 0.01F) MenuStyle.fill(matrix, row.x, row.y, row.width, row.height, 4, cur ? 0x0DFFFFFF : ColorUtil.multAlpha(0xFFFFFFFF, hovered * 0.04F));
            int iconColor = symbol.method ? ColorUtil.overCol(MenuStyle.accent(), 0xFFFFFFFF, 0.3F) : MenuStyle.MUTED;
            MenuKit.icon(matrix, symbol.method ? "" : "", x + 12, rowY + 8.5F, 6, iconColor);
            FontRenderer font = font(7);
            String label = symbol.name + (symbol.method ? "()" : "");
            MenuKit.leftCentered(matrix, font, fit(label, width - 50, 7), x + 19, rowY + 8.5F, 0xFFC4C9D3);
            if (!symbol.type.isEmpty()) {
                MenuKit.leftCentered(matrix, font(6.5F), fit(symbol.type, width - 40 - font.getStringWidth(label), 6.5F),
                        x + 23 + font.getStringWidth(label), rowY + 8.5F, 0xFF6B7180);
            }
            MenuKit.rightCentered(matrix, font(6), String.valueOf(symbol.line + 1), x + width - 9, rowY + 8.5F, DIM);
            rowY += 17;
        }
        return rowY;
    }

    private boolean inList(double mouseX, double mouseY) {
        return listArea != null && listArea.hover(mouseX, mouseY);
    }

    private record Symbol(String name, String type, int line, boolean method) {
    }

    private List<Symbol> symbols() {
        List<Symbol> result = new ArrayList<>();
        String[] lines = editor.getText().split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            Matcher field = FIELD.matcher(line);
            if (field.find()) {
                result.add(new Symbol(field.group(1), FIELD_TYPES.getOrDefault(field.group(2), ""), i, false));
                continue;
            }
            Matcher method = METHOD.matcher(line);
            if (method.find() && !line.contains(" class ") && !line.contains(" new ")) result.add(new Symbol(method.group(1), "", i, true));
        }
        return result;
    }

    private void footButton(MatrixStack matrix, String key, String icon, String label, String count, float x, float y, float w, int mouseX, int mouseY) {
        Rect rect = new Rect(x, y, w, 19);
        buttons.put(key, rect);
        float hovered = progress(key, rect.hover(mouseX, mouseY));
        MenuStyle.fill(matrix, x, y, w, 19, 5, ColorUtil.multAlpha(0xFFFFFFFF, 0.05F + hovered * 0.04F));
        MenuStyle.outline(matrix, x, y, w, 19, 5, 0.6F, CARD_LINE);
        FontRenderer font = font(7);
        FontRenderer small = medium(5.5F);
        float badgeW = count.isEmpty() || count.equals("0") ? 0 : small.getStringWidth(count) + 7;
        float iconW = 8;
        float gap = 5;
        float total = iconW + gap + font.getStringWidth(label) + (badgeW > 0 ? gap + badgeW : 0);
        float start = x + (w - total) / 2;
        MenuKit.icon(matrix, icon, start + iconW / 2, y + 9.5F, 6.5F, 0xFFC4C9D3);
        float textX = start + iconW + gap;
        MenuKit.leftCentered(matrix, font, label, textX, y + 9.5F, 0xFFC4C9D3);
        if (badgeW > 0) {
            float bx = textX + font.getStringWidth(label) + gap;
            MenuStyle.fill(matrix, bx, y + 5, badgeW, 9, 2.5F, 0x14FFFFFF);
            MenuKit.centered(matrix, small, count, bx + badgeW / 2, y + 9.5F, SECONDARY);
        }
    }

    private int trashCount() {
        File[] files = new File(ScriptPaths.root(), ".trash").listFiles();
        return files == null ? 0 : files.length;
    }

    private void renderCode(MatrixStack matrix, float x, float y, float width, float height, int mouseX, int mouseY) {
        MenuStyle.fill(matrix, x, y, width, height, 8, 0x1A000000);
        MenuStyle.outline(matrix, x, y, width, height, 8, 0.6F, editor.isFocused() ? ColorUtil.multAlpha(MenuStyle.accent(), 0.45F) : CARD_LINE);
        if (current == null) {
            float cx = x + width / 2;
            float cy = y + height / 2 - 8;
            MenuKit.icon(matrix, "", cx, cy - 16, 13, ColorUtil.multAlpha(MenuStyle.MUTED, 0.45F));
            MenuKit.centered(matrix, medium(9), MenuKit.tr("Выбери файл слева или создай новый", "Select a file on the left or create a new one"), cx, cy + 4, MenuStyle.TEXT);
            MenuKit.centered(matrix, font(7.5F), MenuKit.tr("Ctrl+S — сохранить и перезагрузить скрипты", "Ctrl+S — save and reload scripts"), cx, cy + 17, MenuStyle.MUTED);
            return;
        }
        float right = x + width - 5;
        Rect save = new Rect(right - 64, y + 4.5F, 64, 17);
        buttons.put("Save", save);
        drawButton(matrix, save, MenuKit.tr("Сохранить", "Save"), "", MenuKit.Kind.PRIMARY, progress("Save", save.hover(mouseX, mouseY)));
        right = save.x - 4;
        LoadedScript script = loadedFor(current);
        if (script != null) {
            String label = script.isActive() ? MenuKit.tr("Выключить", "Disable") : MenuKit.tr("Включить", "Enable");
            float w = medium(7).getStringWidth(label) + 16;
            Rect toggle = new Rect(right - w, y + 4.5F, w, 17);
            buttons.put("ToggleCurrent", toggle);
            drawButton(matrix, toggle, label, null, MenuKit.Kind.SECONDARY, progress("ToggleCurrent", toggle.hover(mouseX, mouseY)));
            right = toggle.x - 4;
        }
        String deleteLabel = System.currentTimeMillis() - deleteArmed < 3000 ? MenuKit.tr("Точно?", "Sure?") : "";
        Rect delete = new Rect(right - (deleteLabel.isEmpty() ? 17 : 44), y + 4.5F, deleteLabel.isEmpty() ? 17 : 44, 17);
        buttons.put("Delete", delete);
        float deleteHover = progress("Delete", delete.hover(mouseX, mouseY));
        MenuStyle.fill(matrix, delete.x, delete.y, delete.width, delete.height, 5, ColorUtil.multAlpha(MenuKit.RED, 0.08F + deleteHover * 0.1F));
        if (deleteLabel.isEmpty()) MenuKit.icon(matrix, "", delete.x + 8.5F, delete.y + 8.5F, 6.5F, 0xFFFF7D88);
        else MenuKit.centered(matrix, medium(7), deleteLabel, delete.x + delete.width / 2, delete.y + 8.5F, 0xFFFF7D88);
        float tabX = x + 5;
        List<File> tabs = new ArrayList<>(openFiles);
        tabs.removeIf(file -> !file.exists());
        openFiles.retainAll(tabs);
        for (File file : tabs) {
            FontRenderer font = font(7);
            String name = file.getName();
            boolean selected = file.equals(current);
            boolean broken = !ScriptFiles.problems(name).isEmpty();
            float w = font.getStringWidth(name) + 26 + (selected && editor.isDirty() ? 6 : 0);
            if (tabX + w > delete.x - 6) break;
            Rect rect = new Rect(tabX, y + 4, w, 18);
            buttons.put("TabFile:" + name, rect);
            float hovered = progress("TabFile:" + name, rect.hover(mouseX, mouseY));
            if (selected) MenuStyle.fill(matrix, rect.x, rect.y, rect.width, rect.height, 5, 0x10FFFFFF);
            else if (hovered > 0.01F) MenuStyle.fill(matrix, rect.x, rect.y, rect.width, rect.height, 5, ColorUtil.multAlpha(0xFFFFFFFF, hovered * 0.04F));
            int iconColor = broken ? 0xFFFF8C96 : ColorUtil.overCol(MenuStyle.accent(), 0xFFFFFFFF, 0.35F);
            MenuKit.icon(matrix, "", rect.x + 10, rect.y + 9, 6.5F, iconColor);
            MenuKit.leftCentered(matrix, font, name, rect.x + 17, rect.y + 9, selected ? MenuStyle.TEXT : MenuStyle.MUTED);
            if (selected && editor.isDirty()) MenuStyle.fill(matrix, rect.x + 19 + font.getStringWidth(name), rect.y + 7.5F, 3.5F, 3.5F, 1.75F, MenuKit.AMBER);
            tabX += w + 3;
        }
        MenuStyle.separator(matrix, x, y + 25, width, false);

        float boxY = y + 26;
        float boxH = height - 26 - 19;
        editor.render(matrix, x, boxY, width, boxH, mouseX, mouseY);
        int hovered = editor.hoveredLine(mouseX, mouseY);
        int bubbleLine = hovered >= 0 && editor.problem(hovered) != null ? hovered : editor.problem(editor.caretLine()) != null ? editor.caretLine() : -1;
        if (bubbleLine >= 0 && editor.lineVisible(bubbleLine)) {
            String text = MenuKit.tr("Строка ", "Line ") + (bubbleLine + 1) + ". " + editor.problem(bubbleLine);
            FontRenderer font = font(7);
            float bw = Math.min(width - 60, 290);
            List<String> lines = wrap(text, font, bw - 26, 3);
            float bh = lines.size() * 11 + 10;
            float bx = x + 40;
            float by = editor.lineBottom(bubbleLine) + 2;
            if (by + bh > boxY + boxH) by = editor.lineBottom(bubbleLine) - 13 - bh;
            MenuStyle.fill(matrix, bx, by, bw, bh, 5, 0xF51A1216);
            MenuStyle.outline(matrix, bx, by, bw, bh, 5, 0.6F, ColorUtil.multAlpha(MenuKit.RED, 0.4F));
            MenuKit.icon(matrix, "", bx + 10, by + 10, 6.5F, 0xFFFF8C96);
            for (int i = 0; i < lines.size(); i++) MenuKit.leftCentered(matrix, font, lines.get(i), bx + 19, by + 10 + i * 11, 0xFFFFB3BA);
        }

        float statusY = y + height - 19;
        MenuStyle.separator(matrix, x, statusY, width, false);
        float cy = statusY + 9.5F;
        FontRenderer small = font(6.5F);
        float sx = x + 9;
        int problems = editor.problemCount();
        if (problems > 0) {
            MenuKit.icon(matrix, "", sx + 3, cy, 6, 0xFFFF8C96);
            String text = problems + " " + (MenuDescriptionLocalizer.isRussian() ? (problems == 1 ? "ошибка" : problems < 5 ? "ошибки" : "ошибок") : (problems == 1 ? "error" : "errors"));
            MenuKit.leftCentered(matrix, small, text, sx + 9, cy, 0xFFFF8C96);
            sx += 18 + small.getStringWidth(text);
        } else {
            MenuKit.icon(matrix, "", sx + 3, cy, 6, MenuKit.GREEN);
            String okText = MenuKit.tr("без ошибок", "no errors");
            MenuKit.leftCentered(matrix, small, okText, sx + 9, cy, MenuKit.GREEN);
            sx += 18 + small.getStringWidth(okText);
        }
        String position = MenuKit.tr("Стр ", "Ln ") + (editor.caretLine() + 1) + MenuKit.tr(", стл ", ", Col ") + (editor.caretColumn() + 1);
        MenuKit.leftCentered(matrix, small, position, sx, cy, MenuStyle.MUTED);
        String hint = MenuKit.tr("Ctrl+S — сохранить", "Ctrl+S — save");
        MenuKit.rightCentered(matrix, small, hint, x + width - 9, cy, ColorUtil.overCol(MenuStyle.accent(), 0xFFFFFFFF, 0.3F));
        float hintLeft = x + width - 19 - small.getStringWidth(hint);
        if (statusVisible()) {
            MenuKit.rightCentered(matrix, small, fit(status, hintLeft - sx - 6, 6.5F), hintLeft, cy, statusColor);
        } else {
            MenuKit.rightCentered(matrix, small, editor.isDirty() ? MenuKit.tr("Не сохранено", "Unsaved") : MenuKit.tr("Сохранено", "Saved"), hintLeft, cy, MenuStyle.MUTED);
        }
    }

    private void renderConsole(MatrixStack matrix, float x, float y, float width, float height, int mouseX, int mouseY) {
        List<ScriptLog.Line> all = ScriptLog.INSTANCE.lines();
        int[] counts = new int[3];
        List<String> sources = new ArrayList<>();
        for (ScriptLog.Line line : all) {
            counts[line.level()]++;
            if (!sources.contains(line.source())) sources.add(line.source());
        }
        if (!sourceFilter.isEmpty() && !sources.contains(sourceFilter)) sourceFilter = "";
        float chipX = x;
        chipX = filterChip(matrix, "Level:-1", MenuKit.tr("Все", "All"), all.size(), chipX, y, levelFilter == -1, 0, mouseX, mouseY) + 4;
        chipX = filterChip(matrix, "Level:0", MenuKit.tr("Инфо", "Info"), counts[0], chipX, y, levelFilter == 0, 0, mouseX, mouseY) + 4;
        chipX = filterChip(matrix, "Level:1", MenuKit.tr("Предупр.", "Warn"), counts[1], chipX, y, levelFilter == 1, 0xFFE8C46A, mouseX, mouseY) + 4;
        chipX = filterChip(matrix, "Level:2", MenuKit.tr("Ошибки", "Errors"), counts[2], chipX, y, levelFilter == 2, 0xFFFF7D88, mouseX, mouseY) + 4;
        filterChip(matrix, "Source", sourceFilter.isEmpty() ? MenuKit.tr("Все источники  ▾", "All sources  ▾") : fit(sourceFilter, 80, 7) + "  ▾", -1, chipX, y, !sourceFilter.isEmpty(), 0, mouseX, mouseY);
        float right = x + width;
        iconButton(matrix, "Clear", "", right - 18, y, 18, mouseX, mouseY);
        iconButton(matrix, "CopyLog", "", right - 40, y, 18, mouseX, mouseY);
        FontRenderer liveFont = font(7);
        float liveX = right - 48 - liveFont.getStringWidth("live");
        MenuStyle.fill(matrix, liveX - 8, y + 7, 4, 4, 2, followConsole ? MenuKit.GREEN : ColorUtil.multAlpha(MenuStyle.MUTED, 0.5F));
        MenuKit.leftCentered(matrix, liveFont, "live", liveX, y + 9, followConsole ? MenuKit.GREEN : MenuStyle.MUTED);
        buttons.put("Live", new Rect(liveX - 10, y, liveFont.getStringWidth("live") + 12, 18));

        List<ScriptLog.Line> lines = new ArrayList<>();
        for (ScriptLog.Line line : all) {
            if (levelFilter >= 0 && line.level() != levelFilter) continue;
            if (!sourceFilter.isEmpty() && !line.source().equals(sourceFilter)) continue;
            if (!search.isEmpty() && !line.text().toLowerCase(Locale.ROOT).contains(search) && !line.source().toLowerCase(Locale.ROOT).contains(search)) continue;
            lines.add(line);
        }
        consoleList = new Rect(x, y + 26, width, height - 26);
        MenuStyle.fill(matrix, consoleList.x, consoleList.y, consoleList.width, consoleList.height, 8, 0x1A000000);
        MenuStyle.outline(matrix, consoleList.x, consoleList.y, consoleList.width, consoleList.height, 8, 0.6F, CARD_LINE);
        float rowH = 22;
        float content = lines.size() * rowH + 8;
        float max = Math.max(0, content - consoleList.height);
        consoleMax = max;
        if (followConsole) consoleScroll = -max;
        consoleScroll = Math.max(-max, Math.min(0, consoleScroll));
        consoleSmooth = (float) MathUtil.interpolateSmooth(2, consoleSmooth, consoleScroll);
        consoleSmooth = Math.max(-max, Math.min(0, consoleSmooth));
        var scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), consoleList.x, consoleList.y + 1, consoleList.width, consoleList.height - 2);
        try {
            FontRenderer font = font(7);
            FontRenderer badge = medium(5.5F);
            int first = Math.max(0, (int) (-consoleSmooth / rowH) - 1);
            for (int i = first; i < lines.size(); i++) {
                float rowY = consoleList.y + 4 + i * rowH + consoleSmooth;
                if (rowY > consoleList.y + consoleList.height) break;
                if (i % 2 == 1) MenuStyle.fill(matrix, consoleList.x + 2, rowY, consoleList.width - 4, rowH, 0, 0x06FFFFFF);
                ScriptLog.Line line = lines.get(i);
                float cy = rowY + rowH / 2;
                MenuKit.leftCentered(matrix, font, line.stamp(), consoleList.x + 9, cy, DIM);
                int badgeFill = line.level() == ScriptLog.ERROR ? ColorUtil.multAlpha(MenuKit.RED, 0.14F)
                        : line.level() == ScriptLog.WARN ? ColorUtil.multAlpha(MenuKit.AMBER, 0.14F) : 0x2282AAFF;
                int badgeText = line.level() == ScriptLog.ERROR ? 0xFFFF7D88 : line.level() == ScriptLog.WARN ? MenuKit.AMBER : 0xFF82AAFF;
                MenuStyle.fill(matrix, consoleList.x + 46, cy - 5.5F, 29, 11, 3, badgeFill);
                MenuKit.centered(matrix, badge, ScriptLog.level(line.level()), consoleList.x + 60.5F, cy, badgeText);
                MenuKit.leftCentered(matrix, medium(7), fitMedium(line.source(), 54, 7), consoleList.x + 83, cy,
                        ColorUtil.overCol(MenuStyle.accent(), 0xFFFFFFFF, 0.3F));
                int textColor = line.level() == ScriptLog.ERROR ? 0xFFFF9AA3 : 0xFFD7DCE6;
                MenuKit.leftCentered(matrix, font, fit(line.text(), consoleList.width - 155, 7), consoleList.x + 143, cy, textColor);
            }
            if (lines.isEmpty()) {
                MenuKit.centered(matrix, font(8), all.isEmpty() ? MenuKit.tr("Консоль пуста — тут будут log(), ошибки компиляции и падения скриптов", "Console is empty — log(), compile errors and crashes will appear here")
                        : MenuKit.tr("Ничего не подходит под фильтр", "No matching entries"), consoleList.x + consoleList.width / 2, consoleList.y + consoleList.height / 2, MenuStyle.MUTED);
            }
        } finally {
            scissor.pop();
        }
        MenuKit.scrollbar(matrix, consoleList.x + consoleList.width - 3, consoleList.y + 2, consoleList.height - 4, content, consoleSmooth);
    }

    private void renderMcp(MatrixStack matrix, float x, float y, float width, float height, int mouseX, int mouseY) {
        McpServer server = McpServer.INSTANCE;
        McpConfig config = server.config();
        boolean running = server.running();
        float leftW = Math.round((width - 7) * 0.535F);
        float rightX = x + leftW + 7;
        float rightW = width - leftW - 7;
        MenuStyle.fill(matrix, x, y, leftW, height, 8, CARD);
        MenuStyle.outline(matrix, x, y, leftW, height, 8, 0.6F, CARD_LINE);
        MenuStyle.fill(matrix, rightX, y, rightW, height, 8, CARD);
        MenuStyle.outline(matrix, rightX, y, rightW, height, 8, 0.6F, CARD_LINE);

        float pad = 10;
        float lx = x + pad;
        float innerW = leftW - pad * 2;
        int stateColor = running ? MenuKit.GREEN : server.error() != null ? MenuKit.RED : MenuStyle.MUTED;
        MenuStyle.fill(matrix, lx, y + 10, 24, 24, 6.5F, ColorUtil.multAlpha(stateColor, 0.14F));
        MenuKit.icon(matrix, running ? "" : server.error() != null ? "" : "", lx + 12, y + 22, 10, stateColor);
        String title = running ? MenuKit.tr("MCP-сервер работает", "MCP server running") : server.error() != null ? MenuKit.tr("MCP-сервер не запустился", "MCP server failed to start") : MenuKit.tr("MCP-сервер выключен", "MCP server stopped");
        MenuKit.leftCentered(matrix, medium(9.5F), title, lx + 32, y + 17, MenuStyle.TEXT);
        String client = server.clientName().isEmpty() ? MenuKit.tr("агент ещё не подключался", "no agent connected yet") : server.clientName() + MenuKit.tr(" подключён", " connected");
        String subtitle = running ? client + " · " + server.requests() + MenuKit.tr(" запросов", " requests") : server.error() != null ? server.error() : MenuKit.tr("включи, чтобы ИИ-агент писал скрипты", "enable to let an AI agent write scripts");
        MenuKit.leftCentered(matrix, font(7), fit(subtitle, innerW - 70, 7), lx + 32, y + 28, running ? MenuKit.GREEN : stateColor);
        Rect toggle = new Rect(lx + innerW - 27, y + 15, 27, 15);
        buttons.put("McpToggle", toggle);
        float on = progress("McpSwitch", config.isEnabled());
        MenuStyle.fill(matrix, toggle.x, toggle.y, toggle.width, toggle.height, 7.5F, ColorUtil.overCol(0x1FFFFFFF, MenuStyle.accent(), on));
        MenuStyle.fill(matrix, toggle.x + 1.5F + 12 * on, toggle.y + 1.5F, 12, 12, 6, ColorUtil.overCol(0xFF8C93A1, 0xFFFFFFFF, on));

        float fieldY = y + 44;
        field(matrix, "URL", config.url(), lx, fieldY, innerW);
        iconButton(matrix, "CopyUrl", "", lx + innerW - 21, fieldY + 3, 18, mouseX, mouseY);
        String token = config.getToken() == null ? "" : config.getToken();
        String shownToken = showToken ? token : "•".repeat(20) + (token.length() > 3 ? token.substring(token.length() - 3) : "");
        field(matrix, MenuKit.tr("ТОКЕН", "TOKEN"), shownToken, lx, fieldY + 29, innerW - 22);
        iconButton(matrix, "ShowToken", "", lx + innerW - 43, fieldY + 32, 18, mouseX, mouseY);
        iconButton(matrix, "Token", "", lx + innerW - 21, fieldY + 32, 18, mouseX, mouseY);

        float captionY = fieldY + 64;
        medium(6).drawString(matrix, MenuKit.tr("КЛИЕНТ", "CLIENT"), lx, captionY, DIM);
        McpConfig.McpClient[] clients = McpConfig.McpClient.values();
        float cellW = (innerW - 12) / 4;
        float gridY = captionY + 9;
        for (int i = 0; i < clients.length; i++) {
            Rect cell = new Rect(lx + (i % 4) * (cellW + 4), gridY + (i / 4) * 26, cellW, 22);
            String key = "Client:" + clients[i].name();
            buttons.put(key, cell);
            boolean selected = config.clientType() == clients[i];
            float hovered = progress(key, cell.hover(mouseX, mouseY));
            MenuStyle.fill(matrix, cell.x, cell.y, cell.width, cell.height, 5.5F, selected ? ColorUtil.multAlpha(MenuStyle.accent(), 0.16F)
                    : ColorUtil.multAlpha(0x000000, 0.18F + hovered * 0.04F) | 0);
            MenuStyle.outline(matrix, cell.x, cell.y, cell.width, cell.height, 5.5F, 0.6F, selected ? ColorUtil.multAlpha(MenuStyle.accent(), 0.5F) : CARD_LINE);
            FontRenderer font = selected ? medium(7) : font(7);
            MenuKit.centered(matrix, font, fit(clients[i].getTitle(), cellW - 6, 7), cell.x + cell.width / 2, cell.y + 11, selected ? MenuStyle.TEXT : SECONDARY);
        }
        float snippetY = gridY + ((clients.length + 3) / 4) * 26 + 4;
        McpConfig.McpClient type = config.clientType();
        String where = type.getPath() == null ? MenuKit.tr("Команда для терминала", "Terminal command") : MenuKit.tr("Добавь в ", "Add to ") + type.getPath();
        medium(6).drawString(matrix, where.toUpperCase(Locale.ROOT), lx, snippetY, DIM);
        String snippet = token.isEmpty() ? config.snippet() : config.snippet().replace(token, "••••");
        FontRenderer code = font(7);
        List<String> codeLines = new ArrayList<>();
        for (String raw : snippet.split("\n")) codeLines.addAll(wrap(raw, code, innerW - 16, 8));
        float buttonsY = y + height - 10 - ROW;
        float boxY = snippetY + 9;
        float maxBox = buttonsY - 7 - boxY;
        int maxLines = Math.max(1, (int) ((maxBox - 10) / 11));
        if (codeLines.size() > maxLines) codeLines = new ArrayList<>(codeLines.subList(0, maxLines));
        float boxH = Math.min(maxBox, codeLines.size() * 11 + 10);
        MenuStyle.fill(matrix, lx, boxY, innerW, boxH, 6, INSET);
        MenuStyle.outline(matrix, lx, boxY, innerW, boxH, 6, 0.6F, CARD_LINE);
        for (int i = 0; i < codeLines.size(); i++) {
            String line = codeLines.get(i);
            float lineY = boxY + 10 + i * 11;
            if (i == 0 && type.getPath() == null) {
                MenuKit.leftCentered(matrix, code, "$", lx + 8, lineY, DIM);
                MenuKit.leftCentered(matrix, code, line, lx + 15, lineY, 0xFFC3E88D);
            } else {
                MenuKit.leftCentered(matrix, code, line, lx + 8, lineY, 0xFFC3E88D);
            }
        }
        float bx = leftButton(matrix, "CopySnippet", type.getPath() == null ? MenuKit.tr("Скопировать команду", "Copy command") : MenuKit.tr("Скопировать конфиг", "Copy config"), "", lx, buttonsY, ROW, MenuKit.Kind.PRIMARY, mouseX, mouseY);
        leftButton(matrix, "CopyUrl2", MenuKit.tr("Только URL", "URL only"), null, bx + 5, buttonsY, ROW, MenuKit.Kind.SECONDARY, mouseX, mouseY);

        float rx = rightX + pad;
        float rw = rightW - pad * 2;
        medium(6).drawString(matrix, MenuKit.tr("КАК ПОДКЛЮЧИТЬ", "HOW TO CONNECT"), rx, y + 11, DIM);
        String[] steps = {
                type.getPath() == null ? MenuKit.tr("Скопируй команду и выполни её в терминале", "Copy the command and run it in your terminal") : MenuKit.tr("Скопируй конфиг и добавь его в ", "Copy the config and add it to ") + type.getPath(),
                MenuKit.tr("Открой новую сессию агента — инструменты recoin появятся сами", "Start a new agent session — recoin tools will appear automatically"),
                MenuKit.tr("Попроси: «напиши скрипт и включи его»", "Ask: \"write a script and enable it\"")
        };
        float stepY = y + 22;
        FontRenderer stepFont = font(7.5F);
        for (int i = 0; i < steps.length; i++) {
            List<String> lines = wrap(steps[i], stepFont, rw - 22, 3);
            MenuStyle.fill(matrix, rx, stepY, 13, 13, 4, ColorUtil.multAlpha(MenuStyle.accent(), 0.16F));
            MenuKit.centered(matrix, medium(7), String.valueOf(i + 1), rx + 6.5F, stepY + 6.5F, ColorUtil.overCol(MenuStyle.accent(), 0xFFFFFFFF, 0.35F));
            for (int k = 0; k < lines.size(); k++) MenuKit.leftCentered(matrix, stepFont, lines.get(k), rx + 20, stepY + 6.5F + k * 11, 0xFFC4C9D3);
            stepY += Math.max(17, lines.size() * 11 + 7);
        }
        float feedY = stepY + 6;
        medium(6).drawString(matrix, MenuKit.tr("ПОСЛЕДНИЕ ВЫЗОВЫ", "RECENT CALLS"), rx, feedY, DIM);
        feedY += 9;
        List<McpTools.Call> calls = server.recentCalls();
        if (calls.isEmpty()) {
            MenuKit.leftCentered(matrix, font(7), MenuKit.tr("Пока нет вызовов", "No calls yet"), rx, feedY + 10, MenuStyle.MUTED);
            return;
        }
        FontRenderer toolFont = font(7);
        FontRenderer small = font(6.5F);
        for (int i = 0; i < calls.size(); i++) {
            float rowY = feedY + i * 22;
            if (rowY + 22 > y + height - 6) break;
            McpTools.Call call = calls.get(i);
            if (i % 2 == 0) MenuStyle.fill(matrix, rx - 4, rowY, rw + 8, 22, 5, 0x0AFFFFFF);
            float cy = rowY + 11;
            MenuKit.icon(matrix, call.ok() ? "" : "", rx + 3, cy, 6.5F, call.ok() ? MenuKit.GREEN : 0xFFFF7D88);
            MenuKit.leftCentered(matrix, toolFont, call.tool(), rx + 11, cy, 0xFFE6E9F0);
            float sumX = rx + 16 + toolFont.getStringWidth(call.tool());
            float timeW = small.getStringWidth(call.time());
            MenuKit.leftCentered(matrix, small, fit(call.summary(), rx + rw - timeW - 8 - sumX, 6.5F), sumX, cy, call.ok() ? MenuStyle.MUTED : 0xFFFF8C96);
            MenuKit.rightCentered(matrix, small, call.time(), rx + rw, cy, DIM);
        }
    }

    private void field(MatrixStack matrix, String label, String value, float x, float y, float width) {
        MenuStyle.fill(matrix, x, y, width, 24, 6, INSET);
        MenuStyle.outline(matrix, x, y, width, 24, 6, 0.6F, CARD_LINE);
        medium(6).drawString(matrix, label, x + 8, y + 9, DIM);
        MenuKit.leftCentered(matrix, font(7.5F), fit(value, width - 72, 7.5F), x + 44, y + 12, 0xFFE6E9F0);
    }

    private static FontRenderer font(float size) {
        return MenuStyle.font(size + BUMP);
    }

    private static FontRenderer medium(float size) {
        return MenuStyle.medium(size + BUMP);
    }

    private static String fit(String text, float width, float size) {
        return MenuStyle.fit(text, width, size + BUMP);
    }

    private static String fitMedium(String text, float width, float size) {
        return MenuStyle.fitMedium(text, width, size + BUMP);
    }

    private static List<String> wrap(String text, FontRenderer font, float width, int maxLines) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isEmpty()) return result;
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (font.getStringWidth(candidate) <= width || line.isEmpty()) {
                line.setLength(0);
                line.append(candidate);
            } else {
                result.add(line.toString());
                line.setLength(0);
                line.append(word);
                if (result.size() == maxLines) break;
            }
        }
        if (result.size() < maxLines && !line.isEmpty()) result.add(line.toString());
        if (result.size() == maxLines) {
            String last = result.get(maxLines - 1);
            if (font.getStringWidth(last) > width) result.set(maxLines - 1, fit(last, width, 7));
        }
        return result;
    }

    private static String plural(int count) {
        if (!MenuDescriptionLocalizer.isRussian()) return count == 1 ? "script" : "scripts";
        int mod10 = count % 10, mod100 = count % 100;
        if (mod10 == 1 && mod100 != 11) return "скрипт";
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) return "скрипта";
        return "скриптов";
    }

    private static String settingsWord(int count) {
        if (!MenuDescriptionLocalizer.isRussian()) return count == 1 ? "setting" : "settings";
        int mod10 = count % 10, mod100 = count % 100;
        if (mod10 == 1 && mod100 != 11) return "настройка";
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) return "настройки";
        return "настроек";
    }

    private LoadedScript loadedFor(File file) {
        for (LoadedScript script : ScriptRuntime.INSTANCE.scripts()) {
            if (script.getJar() != null && file.equals(script.getJar().file())) return script;
        }
        return null;
    }

    private void select(File file) {
        if (file == null) return;
        if (jar(file)) {
            say(file.getName() + MenuKit.tr(" — пакет, его правят через MCP или вне игры", " — package, edit via MCP or externally"), MenuStyle.MUTED);
            return;
        }
        if (editor.isDirty() && current != null && !current.equals(file)) save();
        String text = ScriptFiles.read(file);
        if (text == null) {
            say(MenuKit.tr("Не удалось прочитать ", "Failed to read ") + file.getName(), MenuKit.RED);
            return;
        }
        current = file;
        openFiles.remove(file);
        openFiles.addFirst(file);
        while (openFiles.size() > 5) openFiles.removeLast();
        editor.setText(text);
        editor.setProblems(ScriptFiles.problems(file.getName()));
        editor.setFocused(true);
        updateTyping();
    }

    private void openAt(File file, int line) {
        tab = 1;
        if (!file.equals(current)) select(file);
        if (file.equals(current) && line > 0) editor.goToLine(line - 1);
        updateTyping();
    }

    private void save() {
        if (current == null) return;
        String error = ScriptFiles.write(current, editor.getText());
        if (error != null) {
            say(MenuKit.tr("Не сохранилось: ", "Save failed: ") + error, MenuKit.RED);
            return;
        }
        editor.markSaved();
        ScriptRuntime.INSTANCE.reload();
        refreshFiles();
        List<String> problems = ScriptFiles.problems(current.getName());
        editor.setProblems(problems);
        if (problems.isEmpty()) say(MenuKit.tr("Сохранено и перезагружено", "Saved and reloaded"), MenuKit.GREEN);
        else say(MenuKit.tr("Ошибок компиляции: ", "Compile errors: ") + problems.size(), MenuKit.RED);
    }

    private void create() {
        String name = ScriptFiles.clean(newName);
        if (name.isEmpty()) {
            say(MenuKit.tr("Впиши имя скрипта латиницей", "Enter a Latin script name"), MenuKit.AMBER);
            return;
        }
        File file = ScriptFiles.file(name);
        if (file.exists()) {
            naming = false;
            say(file.getName() + MenuKit.tr(" уже есть", " already exists"), MenuKit.AMBER);
            select(file);
            return;
        }
        String error = ScriptFiles.write(file, ScriptFiles.template(name));
        if (error != null) {
            say(MenuKit.tr("Не создалось: ", "Creation failed: ") + error, MenuKit.RED);
            return;
        }
        naming = false;
        newName = "";
        ScriptRuntime.INSTANCE.reload();
        refreshFiles();
        select(file);
        say(MenuKit.tr("Создан ", "Created ") + file.getName(), MenuKit.GREEN);
    }

    private boolean statusVisible() {
        return !status.isEmpty() && System.currentTimeMillis() - statusTime < 5000;
    }

    private void say(String text, int color) {
        status = text;
        statusColor = color;
        statusTime = System.currentTimeMillis();
    }

    private float progress(String key, boolean value) {
        float current = hover.getOrDefault(key, 0.0F);
        current += ((value ? 1.0F : 0.0F) - current) * hoverBlend;
        hover.put(key, current);
        return current;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean inHeader = header != null && header.hover(mouseX, mouseY);
        if (!inHeader && (panel == null || !panel.hover(mouseX, mouseY))) {
            blur();
            return false;
        }
        boolean shift = InputShift.down();
        if (tab == 1 && current != null && editor.mouseClicked(mouseX, mouseY, button, shift)) {
            naming = false;
            filtering = false;
            updateTyping();
            return true;
        }
        if (nameField != null && nameField.hover(mouseX, mouseY)) {
            naming = true;
            filtering = false;
            updateTyping();
            return true;
        }
        if (tab == 1 && filterField != null && filterField.hover(mouseX, mouseY)) {
            filtering = true;
            naming = false;
            updateTyping();
            return true;
        }
        filtering = false;
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            updateTyping();
            return inHeader || tab != 0 || focus == null;
        }
        for (Map.Entry<String, Rect> entry : buttons.entrySet()) {
            if (!entry.getValue().hover(mouseX, mouseY)) continue;
            String key = entry.getKey();
            if (tab == 0 && isCardKey(key) && cardArea != null && !cardArea.hover(mouseX, mouseY)) continue;
            if (tab == 1 && (key.startsWith("File:") || key.startsWith("Symbol:")) && !inList(mouseX, mouseY)) continue;
            perform(key);
            updateTyping();
            return true;
        }
        if (naming) naming = false;
        updateTyping();
        return inHeader || tab != 0 || focus == null || mouseY < bodyTop + ROW + 8;
    }

    private boolean isCardKey(String key) {
        return key.startsWith("Toggle:") || key.startsWith("Edit:") || key.startsWith("Line:") || key.startsWith("Settings:") || key.startsWith("Meta:") || key.equals("NewCard") || key.equals("Console");
    }

    private void perform(String key) {
        if (key.startsWith("Tab:")) {
            tab = Integer.parseInt(key.substring(4));
            focus = null;
            blur();
            return;
        }
        if (key.startsWith("Filter:")) {
            moduleFilter = Integer.parseInt(key.substring(7));
            cardScroll = 0;
            return;
        }
        if (key.startsWith("Level:")) {
            levelFilter = Integer.parseInt(key.substring(6));
            followConsole = true;
            return;
        }
        if (key.startsWith("Meta:")) key = "Settings:" + key.substring(5);
        if (key.startsWith("Toggle:") || key.startsWith("Edit:") || key.startsWith("Line:") || key.startsWith("Settings:")) {
            int index = Integer.parseInt(key.substring(key.indexOf(':') + 1));
            List<Entry> visible = visibleEntries();
            if (index < 0 || index >= visible.size()) return;
            Entry entry = visible.get(index);
            if (key.startsWith("Toggle:") && entry.script() != null) ScriptRuntime.INSTANCE.toggle(entry.script());
            else if (key.startsWith("Settings:") && entry.script() != null && entry.script().getModule() != null) focus = entry.script().getModule();
            else if (entry.file() != null) openAt(entry.file(), key.startsWith("Line:") ? entry.errorLine() : -1);
            return;
        }
        if (key.startsWith("File:") || key.startsWith("TabFile:")) {
            String name = key.substring(key.indexOf(':') + 1);
            for (File file : files()) {
                if (file.getName().equals(name)) select(file);
            }
            return;
        }
        if (key.startsWith("Symbol:")) {
            editor.goToLine(Integer.parseInt(key.substring(7)));
            return;
        }
        if (key.startsWith("Client:")) {
            McpConfig config = McpServer.INSTANCE.config();
            config.setClient(key.substring(7));
            config.save();
            return;
        }
        switch (key) {
            case "Back" -> focus = null;
            case "New", "NewCard", "Create" -> {
                tab = 1;
                naming = true;
                newName = "";
                editor.setFocused(false);
            }
            case "Reload" -> {
                int count = ScriptRuntime.INSTANCE.reload();
                refreshFiles();
                int errors = ScriptRuntime.INSTANCE.loader().errors().size();
                say(MenuKit.tr("Загружено скриптов: ", "Loaded scripts: ") + count + (errors > 0 ? MenuKit.tr(", проблем: ", ", issues: ") + errors : ""), errors > 0 ? MenuKit.AMBER : MenuKit.GREEN);
                if (current != null) editor.setProblems(ScriptFiles.problems(current.getName()));
            }
            case "Folder" -> openFolder(ScriptPaths.root());
            case "Trash" -> openFolder(new File(ScriptPaths.root(), ".trash"));
            case "Console" -> tab = 2;
            case "Save" -> save();
            case "ToggleCurrent" -> {
                LoadedScript script = current == null ? null : loadedFor(current);
                if (script != null) ScriptRuntime.INSTANCE.toggle(script);
            }
            case "Delete" -> {
                if (current == null) return;
                if (System.currentTimeMillis() - deleteArmed > 3000) {
                    deleteArmed = System.currentTimeMillis();
                    return;
                }
                deleteArmed = 0;
                String error = ScriptFiles.trash(current);
                if (error != null) {
                    say(MenuKit.tr("Не удалилось: ", "Delete failed: ") + error, MenuKit.RED);
                    return;
                }
                say(current.getName() + MenuKit.tr(" перемещён в корзину", " moved to trash"), MenuStyle.MUTED);
                openFiles.remove(current);
                current = null;
                editor.setText("");
                editor.setFocused(false);
                ScriptRuntime.INSTANCE.reload();
                refreshFiles();
            }
            case "Source" -> {
                List<String> sources = new ArrayList<>();
                for (ScriptLog.Line line : ScriptLog.INSTANCE.lines()) {
                    if (!sources.contains(line.source())) sources.add(line.source());
                }
                if (sources.isEmpty()) return;
                int index = sourceFilter.isEmpty() ? -1 : sources.indexOf(sourceFilter);
                sourceFilter = index + 1 >= sources.size() ? "" : sources.get(index + 1);
                followConsole = true;
            }
            case "Live" -> followConsole = !followConsole;
            case "Clear" -> ScriptLog.INSTANCE.clear();
            case "CopyLog" -> {
                StringBuilder builder = new StringBuilder();
                for (ScriptLog.Line line : ScriptLog.INSTANCE.lines()) {
                    builder.append(line.stamp()).append(' ').append(ScriptLog.level(line.level())).append(' ').append(line.source()).append(": ")
                            .append(line.text()).append('\n');
                }
                MinecraftClient.getInstance().keyboard.setClipboard(builder.toString());
                say(MenuKit.tr("Лог скопирован", "Log copied"), MenuKit.GREEN);
            }
            case "McpToggle" -> {
                boolean enable = !McpServer.INSTANCE.config().isEnabled();
                McpServer.INSTANCE.setEnabled(enable);
                if (enable && McpServer.INSTANCE.running()) say(MenuKit.tr("MCP запущен", "MCP started"), MenuKit.GREEN);
                else if (enable) say(MenuKit.tr("MCP не запустился", "MCP failed to start"), MenuKit.RED);
                else say(MenuKit.tr("MCP остановлен", "MCP stopped"), MenuStyle.MUTED);
            }
            case "CopySnippet" -> {
                MinecraftClient.getInstance().keyboard.setClipboard(McpServer.INSTANCE.config().snippet());
                say(MenuKit.tr("Скопировано вместе с токеном", "Copied with token"), MenuKit.GREEN);
            }
            case "CopyUrl", "CopyUrl2" -> {
                MinecraftClient.getInstance().keyboard.setClipboard(McpServer.INSTANCE.config().url());
                say(MenuKit.tr("URL скопирован", "URL copied"), MenuKit.GREEN);
            }
            case "ShowToken" -> showToken = !showToken;
            case "Token" -> {
                McpServer.INSTANCE.regenerate();
                say(MenuKit.tr("Токен обновлён — переподключи агента", "Token rotated — reconnect your agent"), MenuKit.AMBER);
            }
            default -> {
            }
        }
    }

    private List<Entry> visibleEntries() {
        List<Entry> visible = new ArrayList<>();
        for (Entry entry : entries()) {
            if (moduleFilter == 1 && !entry.enabled()) continue;
            if (moduleFilter == 2 && !entry.broken()) continue;
            if (!search.isEmpty() && !entry.name().toLowerCase(Locale.ROOT).contains(search)) continue;
            visible.add(entry);
        }
        return visible;
    }

    private void openFolder(File folder) {
        if (!folder.isDirectory()) folder.mkdirs();
        Util.getOperatingSystem().open(folder);
    }

    public boolean mouseDragged(double mouseX, double mouseY) {
        return tab == 1 && editor.mouseDragged(mouseX, mouseY);
    }

    public void mouseReleased() {
        editor.mouseReleased();
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (tab == 0 && focus == null && cardArea != null && cardArea.hover(mouseX, mouseY)) {
            cardScroll += (float) amount * 30;
            return true;
        }
        if (tab == 1 && inList(mouseX, mouseY)) {
            listScroll += (float) amount * 26;
            return true;
        }
        if (tab == 1 && editor.mouseScrolled(mouseX, mouseY, amount)) return true;
        if (tab == 2 && consoleList != null && consoleList.hover(mouseX, mouseY)) {
            consoleScroll = Math.max(-consoleMax, Math.min(0, consoleScroll + (float) amount * 30));
            followConsole = consoleScroll <= -consoleMax + 1;
            return true;
        }
        return false;
    }

    public boolean keyPressed(int key, int modifiers) {
        if (naming) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) create();
            else if (key == GLFW.GLFW_KEY_ESCAPE) naming = false;
            else if (key == GLFW.GLFW_KEY_BACKSPACE && !newName.isEmpty()) newName = newName.substring(0, newName.length() - 1);
            updateTyping();
            return true;
        }
        if (filtering) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_ESCAPE) filtering = false;
            else if (key == GLFW.GLFW_KEY_BACKSPACE && !fileFilter.isEmpty()) fileFilter = fileFilter.substring(0, fileFilter.length() - 1);
            updateTyping();
            return true;
        }
        if (tab == 1 && editor.isFocused()) {
            boolean handled = editor.keyPressed(key, modifiers);
            updateTyping();
            return handled;
        }
        if (tab == 1 && current != null && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0 && key == GLFW.GLFW_KEY_S) {
            save();
            return true;
        }
        return false;
    }

    public boolean charTyped(char character) {
        if (naming) {
            if (newName.length() < 40 && (Character.isLetterOrDigit(character) && character < 128 || character == '_')) newName += character;
            return true;
        }
        if (filtering) {
            if (fileFilter.length() < 40 && !Character.isISOControl(character)) fileFilter += character;
            return true;
        }
        return tab == 1 && editor.charTyped(character);
    }

    private static final class InputShift {
        static boolean down() {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.getWindow() == null) return false;
            long handle = client.getWindow().getHandle();
            return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        }
    }

    private record Rect(float x, float y, float width, float height) {
        private boolean hover(double mx, double my) {
            return mx >= x && my >= y && mx < x + width && my < y + height;
        }
    }
}
