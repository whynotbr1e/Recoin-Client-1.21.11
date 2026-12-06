package ru.recoin.implement.screens.autobuy;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ScissorManager;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.player.AutoBuy;
import ru.recoin.implement.screens.menu.MenuKit;
import ru.recoin.implement.screens.menu.MenuStyle;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;

public final class AutoBuyScreen extends Screen implements ru.recoin.implement.screens.RecoinScreen, QuickImports {
    private static final int PANEL_W = 300;
    private static final int PANEL_H = 300;
    private static final int COLUMNS = 11;
    private static final int CELL = 24;
    private static final int TITLE_ICON_SIZE = 18;
    private static final int ACTION_ICON_SIZE = 18;
    private static final long OPEN_ANIMATION_MS = 190L;
    private static final long CLOSE_ANIMATION_MS = 165L;
    private static final float BOUNCE_OVERSHOOT = 0.65F;
    private final AutoBuy autoBuy;
    private final Map<String, Float> itemHighlight = new HashMap<>();
    private final Map<String, HoverTransition> itemHover = new HashMap<>();
    private final Map<String, Float> itemEnabledColor = new HashMap<>();
    private final Map<String, Float> buttonHover = new HashMap<>();
    private final Map<String, Animation> editorToggleAnimation = new HashMap<>();
    private int left, top, panelWidth, panelHeight, gridTop, gridRows, scrollRow;
    private AutoBuy.CatalogItem focused;
    private String priceInput = "500000";
    private boolean priceFocused;
    private boolean priceDragging;
    private int priceCursor;
    private int priceSelectionAnchor = -1;
    private boolean closing;
    private long openAnimStart = System.currentTimeMillis();
    private long closeAnimStart;
    private AutoBuy.CatalogItem searchAfterClose;
    private boolean embedded;
    private int embeddedX;
    private int embeddedY;
    private int gridColumns = COLUMNS;
    private int listWidth;
    private float smoothScrollRow;

    public AutoBuyScreen(AutoBuy autoBuy) {
        super(Text.literal("AutoBuy"));
        this.autoBuy = autoBuy;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void tick() {
        if (closing && System.currentTimeMillis() - closeAnimStart >= CLOSE_ANIMATION_MS) {
            super.close();
            if (searchAfterClose != null) autoBuy.searchOnAuction(searchAfterClose);
            searchAfterClose = null;
        }
        super.tick();
    }

    @Override
    public void close() {
        if (closing) return;
        closing = true;
        closeAnimStart = System.currentTimeMillis();
        priceFocused = false;
        priceDragging = false;
    }

    public void renderOverlay(DrawContext context, int mouseX, int mouseY, float delta) {
        renderOverlay(context, mouseX, mouseY, delta, false);
    }

    public void renderEmbedded(DrawContext context, int mouseX, int mouseY, float delta,
                               int x, int y, int areaWidth, int areaHeight) {
        width = areaWidth;
        height = areaHeight;
        embedded = true;
        embeddedX = x;
        embeddedY = y;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(x, y);
        renderListEditor(context, mouseX - x, mouseY - y);
        context.getMatrices().popMatrix();
    }

    private static final int LIST_ROW = 28;
    private static final int LIST_TOP = 20;
    private static final long[] PRICE_PRESETS = {100_000L, 250_000L, 500_000L, 1_000_000L, 5_000_000L};
    private final Map<String, float[]> editorRects = new HashMap<>();
    private int priceFieldY;

    private void renderListEditor(DrawContext context, int mouseX, int mouseY) {
        panelWidth = width;
        panelHeight = height;
        left = top = 0;
        listWidth = Math.round(width * 0.47F);
        gridTop = LIST_TOP;
        gridRows = Math.max(1, (height - LIST_TOP - 4) / LIST_ROW);
        gridColumns = 1;
        editorRects.clear();
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        List<AutoBuy.CatalogItem> catalog = autoBuy.catalog();
        scrollRow = Math.max(0, Math.min(scrollRow, Math.max(0, catalog.size() - gridRows)));
        smoothScrollRow = (float) MathUtil.interpolateSmooth(2.0D, smoothScrollRow, scrollRow);
        smoothScrollRow = Math.max(0, Math.min(smoothScrollRow, Math.max(0, catalog.size() - gridRows)));

        long enabledCount = catalog.stream().filter(item -> autoBuy.selected(item.name())).count();
        MenuKit.caption(matrix, MenuKit.tr("Предмет", "Item"), 30, 4);
        MenuKit.captionRight(matrix, MenuKit.tr("Покупаю ", "Buying ") + enabledCount + MenuKit.tr(" из ", " of ") + catalog.size(), listWidth - 10, 4);
        MenuStyle.separator(matrix, 4, LIST_TOP - 3, listWidth - 8, false);
        ScissorManager scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), 0, gridTop, listWidth, height - gridTop);
        context.enableScissor(0, gridTop, listWidth, height);
        try {
            int firstRow = (int) Math.floor(smoothScrollRow);
            for (int row = 0; row <= gridRows + 1 && firstRow + row < catalog.size(); row++) {
                AutoBuy.CatalogItem item = catalog.get(firstRow + row);
                float iy = gridTop + 2 + (firstRow + row - smoothScrollRow) * LIST_ROW;
                boolean current = focused != null && focused.name().equals(item.name());
                boolean hovered = inside(mouseX, mouseY, 4, iy, listWidth - 12, LIST_ROW - 2) && mouseY >= gridTop;
                float hover = itemHover.computeIfAbsent(item.name(), key -> new HoverTransition())
                        .update(current ? 1.0F : hovered ? 0.5F : 0.0F);
                MenuStyle.fill(matrix, 4, iy, listWidth - 12, LIST_ROW - 2, 6, ColorUtil.multAlpha(0xFFFFFFFF, hover * 0.05F));
                context.getMatrices().pushMatrix();
                context.getMatrices().translate(0, iy - (float) Math.floor(iy));
                SpecialItemIconRenderer.draw(context, item, 11, (int) Math.floor(iy) + 3);
                context.getMatrices().popMatrix();
                boolean on = autoBuy.selected(item.name());
                float target = on ? 1.0F : 0.0F;
                float enabled = Math.clamp(MathUtil.interpolateSmooth(1.0F,
                        itemEnabledColor.getOrDefault(item.name(), target), target), 0.0F, 1.0F);
                if (Math.abs(enabled - target) < 0.001F) enabled = target;
                itemEnabledColor.put(item.name(), enabled);
                float cy = iy + (LIST_ROW - 2) / 2.0F;
                String price = on ? MenuKit.compact(autoBuy.selectedPrices().getOrDefault(item.name(), 500_000L)) : "";
                float priceW = price.isEmpty() ? 0 : MenuStyle.medium(10.0F).getStringWidth(price) + 10;
                MenuKit.leftCentered(matrix, MenuStyle.font(10.5F), MenuStyle.fit(item.name(), listWidth - 52 - priceW, 10.5F), 31, cy,
                        ColorUtil.overCol(MenuStyle.MUTED, MenuStyle.TEXT, Math.max(enabled, hover * 0.6F)));
                if (on) MenuKit.rightCentered(matrix, MenuStyle.medium(10.0F), price, listWidth - 14, cy, MenuStyle.accent());
            }
        } finally {
            context.disableScissor();
            scissor.pop();
        }
        if (catalog.size() > gridRows) {
            float trackH = height - gridTop - 4;
            float thumb = Math.max(14, trackH * gridRows / catalog.size());
            float sy = gridTop + 2 + (trackH - thumb) * smoothScrollRow / Math.max(1, catalog.size() - gridRows);
            MenuStyle.fill(matrix, listWidth - 4, sy, 2, thumb, 1, ColorUtil.multAlpha(MenuStyle.MUTED, 0.45F));
        }
        MenuStyle.separator(matrix, listWidth + 4, 0, height, true);

        int rx = listWidth + 16;
        int rw = width - rx - 4;
        if (focused == null) {
            float cx = rx + rw / 2.0F, cy = height / 2.0F;
            MenuKit.icon(matrix, "", cx, cy - 20, 14, ColorUtil.multAlpha(MenuStyle.MUTED, 0.45F));
            MenuKit.centered(matrix, MenuStyle.medium(11.0F), MenuKit.tr("Выбери предмет слева", "Select an item on the left"), cx, cy + 2, MenuStyle.TEXT);
            MenuKit.centered(matrix, MenuStyle.font(9.5F), MenuKit.tr("Здесь задаётся цена, до которой он скупается", "Set the max buyout price here"), cx, cy + 18, MenuStyle.MUTED);
            return;
        }
        boolean on = autoBuy.selected(focused.name());
        MenuStyle.fill(matrix, rx, 4, 44, 44, 9, ColorUtil.multAlpha(on ? MenuStyle.accent() : 0xFFFFFFFF, on ? 0.14F : 0.05F));
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(rx + 6, 10);
        context.getMatrices().scale(2.0F, 2.0F);
        SpecialItemIconRenderer.draw(context, focused, 0, 0);
        context.getMatrices().popMatrix();
        MenuStyle.medium(12.5F).drawString(matrix, MenuStyle.fitMedium(focused.name(), rw - 56, 12.5F), rx + 54, 10, MenuStyle.TEXT);
        MenuKit.leftCentered(matrix, MenuStyle.font(10.0F), on ? MenuKit.tr("Покупается", "Buying") : MenuKit.tr("Не покупается", "Not buying"), rx + 54, 37,
                on ? MenuKit.GREEN : MenuStyle.MUTED);
        float toggleX = rx + rw - 24;
        editorRects.put("buy", new float[]{toggleX - 4, 30, 31, 16});
        drawEditorToggle(matrix, toggleX, 31, on, "selected:" + focused.name());

        float py = 64;
        MenuKit.caption(matrix, MenuKit.tr("Максимальная цена", "Max price"), rx, py);
        priceFieldY = (int) py + 14;
        drawPriceField(matrix, rx, priceFieldY, rw);
        float chipY = priceFieldY + 30;
        float chipX = rx;
        long current = parsePrice();
        for (long preset : PRICE_PRESETS) {
            String label = MenuKit.compact(preset);
            float w = MenuStyle.medium(9.5F).getStringWidth(label) + 14;
            boolean picked = current == preset;
            boolean hovered = inside(mouseX, mouseY, chipX, chipY, w, 19);
            float hover = animate(buttonHover, "preset:" + preset, hovered ? 1.0F : 0.0F);
            MenuStyle.fill(matrix, chipX, chipY, w, 19, 8, picked ? ColorUtil.multAlpha(MenuStyle.accent(), 0.22F)
                    : ColorUtil.multAlpha(0xFFFFFFFF, 0.05F + hover * 0.05F));
            MenuKit.centered(matrix, MenuStyle.medium(9.5F), label, chipX + w / 2, chipY + 9.5F, picked ? MenuStyle.accent() : MenuStyle.TEXT);
            editorRects.put("preset:" + preset, new float[]{chipX, chipY, w, 19});
            chipX += w + 4;
        }

        float ry = chipY + 36;
        MenuStyle.separator(matrix, rx, ry - 10, rw, false);
        MenuKit.leftCentered(matrix, MenuStyle.font(10.5F), MenuKit.tr("Авто-парс", "Auto-reparse"), rx, ry + 2, MenuStyle.TEXT);
        MenuKit.leftCentered(matrix, MenuStyle.font(9.5F), MenuKit.tr("Перепроверять цены на аукционе", "Recheck auction prices"), rx, ry + 17, MenuStyle.MUTED);
        editorRects.put("reparse", new float[]{toggleX - 4, ry - 6, 31, 16});
        drawEditorToggle(matrix, toggleX, ry - 4, autoBuy.autoReparse.isValue(), "autoReparse");

        float by = height - 28;
        editorRects.put("search", new float[]{rx, by, rw, 25});
        MenuKit.button(matrix, rx, by, rw, 25, MenuKit.tr("Найти на /ah", "Find on /ah"), MenuKit.Kind.SECONDARY, true,
                animate(buttonHover, "search", inside(mouseX, mouseY, rx, by, rw, 25) ? 1.0F : 0.0F));
    }

    private void drawPriceField(MatrixStack matrix, float x, float y, float w) {
        FontRenderer font = MenuStyle.font(10.5F);
        MenuStyle.fill(matrix, x, y, w, 24, 6, MenuKit.FIELD);
        MenuStyle.outline(matrix, x, y, w, 24, 6, 0.6F, priceFocused ? ColorUtil.multAlpha(MenuStyle.accent(), 0.8F) : MenuStyle.border());
        String formatted = formatPriceDigits(priceInput);
        float textX = x + 8;
        float textY = y + 7;
        if (priceFocused && hasPriceSelection()) {
            int first = formattedCursorIndex(formatted, Math.min(priceCursor, priceSelectionAnchor));
            int last = formattedCursorIndex(formatted, Math.max(priceCursor, priceSelectionAnchor));
            float sx = textX + font.getStringWidth("$ " + formatted.substring(0, first));
            MenuStyle.fill(matrix, sx, y + 6.0F, font.getStringWidth(formatted.substring(first, last)), 12, 1,
                    ColorUtil.multAlpha(MenuStyle.accent(), 0.35F));
        }
        font.drawString(matrix, "$ ", textX, textY, MenuStyle.MUTED);
        font.drawString(matrix, formatted, textX + font.getStringWidth("$ "), textY, MenuStyle.TEXT);
        if (priceFocused && !hasPriceSelection() && System.currentTimeMillis() % 1000 < 500) {
            float cx = textX + font.getStringWidth("$ " + formatted.substring(0, formattedCursorIndex(formatted, priceCursor)));
            MenuStyle.fill(matrix, cx, y + 5.5F, 0.8F, 13, 0, MenuStyle.TEXT);
        }
        MenuKit.rightCentered(matrix, MenuStyle.font(9.0F), MenuKit.tr("Enter сохранить", "Enter to save"), x + w - 8, y + 12,
                ColorUtil.multAlpha(MenuStyle.MUTED, priceFocused ? 0.9F : 0.0F));
    }

    private void drawEditorToggle(MatrixStack matrix, float x, float y, boolean enabled, String key) {
        float active = MenuStyle.toggleProgress(editorToggleAnimation, key, enabled);
        MenuStyle.toggle(matrix, x, y, active);
    }

    private boolean hit(String key, double mx, double my) {
        float[] r = editorRects.get(key);
        return r != null && inside(mx, my, r[0], r[1], r[2], r[3]);
    }

    private boolean handleEditorClick(double mx, double my, int button) {
        if (button != 0) return false;
        if (inside(mx, my, 4, gridTop, listWidth - 12, height - gridTop)) {
            int index = (int) Math.floor(smoothScrollRow + (my - gridTop - 2) / LIST_ROW);
            if (index >= 0 && index < autoBuy.catalog().size()) {
                focused = autoBuy.catalog().get(index);
                priceInput = Long.toString(autoBuy.selectedPrices().getOrDefault(focused.name(), 500_000L));
                priceCursor = priceInput.length();
                priceSelectionAnchor = -1;
                priceFocused = priceDragging = false;
            }
            return true;
        }
        if (focused == null) return true;
        int rx = listWidth + 16;
        int rw = width - rx - 4;
        priceFocused = inside(mx, my, rx, priceFieldY, rw, 24);
        priceDragging = priceFocused;
        if (priceFocused) {
            priceCursor = priceIndexAt(mx);
            priceSelectionAnchor = priceCursor;
            return true;
        }
        priceSelectionAnchor = -1;
        if (hit("buy", mx, my)) {
            if (autoBuy.selected(focused.name())) autoBuy.toggle(focused);
            else autoBuy.setPrice(focused, parsePrice());
        } else if (hit("reparse", mx, my)) {
            autoBuy.autoReparse.setValue(!autoBuy.autoReparse.isValue());
        } else if (hit("search", mx, my)) {
            autoBuy.searchOnAuction(focused);
        } else {
            for (long preset : PRICE_PRESETS) {
                if (!hit("preset:" + preset, mx, my)) continue;
                priceInput = Long.toString(preset);
                priceCursor = priceInput.length();
                if (autoBuy.selected(focused.name())) autoBuy.setPrice(focused, preset);
                break;
            }
        }
        return true;
    }

    private void renderOverlay(DrawContext context, int mouseX, int mouseY, float delta, boolean embedded) {
        panelWidth = Math.min(PANEL_W, width - 20);
        panelHeight = Math.min(PANEL_H, height - 20);
        if (embedded) {
            panelWidth = Math.max(180, width);
            panelHeight = Math.max(180, height);
        }
        left = embedded ? 0 : (width - panelWidth) / 2;
        top = embedded ? 0 : (height - panelHeight) / 2;
        gridTop = top + 33;
        gridRows = Math.max(1, (panelHeight - 108) / CELL);
        gridColumns = Math.max(1, Math.min(18, (panelWidth - 22) / CELL));
        float scale = renderScale();
        float centerX = left + panelWidth / 2.0F;
        float centerY = top + panelHeight / 2.0F;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(0, (1.0F - scale) * 22.0F);
        context.getMatrices().rotateAbout(-(1.0F - scale) * 0.035F, centerX, centerY);
        context.getMatrices().translate(centerX, centerY);
        context.getMatrices().scale(scale, scale);
        context.getMatrices().translate(-centerX, -centerY);
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        double guiMouseX = logicalMouse(mouseX, centerX);
        double guiMouseY = logicalMouse(mouseY - (1.0F - scale) * 22.0F, centerY);
        int accent = ColorUtil.getClientColor();
        FontRenderer title = Fonts.getMenuSize(18, Fonts.Type.INTER_SEMI);
        FontRenderer font = Fonts.getMenuSize(15, Fonts.Type.INTER_SEMI);
        FontRenderer small = Fonts.getMenuSize(12, Fonts.Type.INTER_SEMI);
        FontRenderer titleIcon = Fonts.getMenuSize(TITLE_ICON_SIZE, Fonts.Type.COMBINED_ICONS);
        FontRenderer actionIcons = Fonts.getMenuSize(ACTION_ICON_SIZE, Fonts.Type.COMBINED_ICONS);
        FontRenderer actionFont = small;

        if (!embedded) blur.beginFrame();
        panel(matrix);
        rect(matrix, left + 1, top + 1, panelWidth - 2, 28, 7, 0x68101319, 0);
        rect(matrix, left + 1, top + 29, panelWidth - 2, 1, 0, 0xFF1E222C, 0);
        title.drawCenteredString(matrix, "AutoBuy", centerX, top + 9.5, 0xFFE7E9F3);
        titleIcon.drawString(matrix, "\uE000", centerX - title.getStringWidth("AutoBuy") / 2.0F
                        - titleIcon.getStringWidth("\uE000") - 4,
                top + 10, accent);

        List<AutoBuy.CatalogItem> catalog = autoBuy.catalog();
        int cellSize = Math.min(CELL, (panelWidth - 22) / gridColumns);
        int gridX = left + (panelWidth - (cellSize * gridColumns - 2)) / 2;
        int totalRows = (catalog.size() + gridColumns - 1) / gridColumns;
        scrollRow = Math.max(0, Math.min(scrollRow, Math.max(0, totalRows - gridRows)));
        for (int row = 0; row < gridRows; row++) {
            for (int col = 0; col < gridColumns; col++) {
                int index = (scrollRow + row) * gridColumns + col;
                if (index >= catalog.size()) break;
                AutoBuy.CatalogItem item = catalog.get(index);
                int x = gridX + col * cellSize;
                int y = gridTop + row * CELL;
                boolean enabled = autoBuy.selected(item.name());
                boolean current = focused != null && focused.name().equals(item.name());
                boolean hovered = inside(guiMouseX, guiMouseY, x, y, cellSize - 2, cellSize - 2);
                float highlight = animate(itemHighlight, item.name(), current || enabled ? 1.0F : hovered ? 0.18F : 0.0F);
                int outline = ColorUtil.overCol(0xFF232731, accent, highlight);
                int slotBg = enabled ? ColorUtil.multAlpha(accent, 0.22F) : (hovered ? 0x601B222E : 0x38121620);
                drawItemFill(matrix, x, y, cellSize - 2, slotBg);
                drawItemOutline(matrix, x, y, cellSize - 2, outline);
                SpecialItemIconRenderer.draw(context, item, x + (cellSize - 18) / 2, y + (cellSize - 16) / 2 - 1);
                if (hovered) context.drawTooltip(textRenderer, Text.literal(item.name()),
                        (int) guiMouseX, (int) guiMouseY);
            }
        }
        if (totalRows > gridRows) {
            float trackX = left + panelWidth - 9;
            float trackH = gridRows * CELL - 3;
            float thumbH = Math.max(18, trackH * gridRows / totalRows);
            float thumbY = gridTop + (trackH - thumbH) * scrollRow / Math.max(1, totalRows - gridRows);
            rect(matrix, trackX, gridTop, 2.5F, trackH, 1.25F, 0x664B5262, 0);
            rect(matrix, trackX, thumbY, 2.5F, thumbH, 1.25F, accent, 0);
        }

        int footerY = top + panelHeight - 67;
        rect(matrix, left + 8, footerY, panelWidth - 16, 59, 5, 0xD8101319, 0x90252B36);
        drawRoundedOutline(matrix, left + 8, footerY, panelWidth - 16, 59, 5, 0x90252B36);
        font.drawString(matrix, focused == null ? MenuKit.tr("Выбери предмет", "Select an item") : ellipsis(focused.name(), font, 157),
                left + 15, footerY + 8, focused == null ? 0xFF9199AA : 0xFFE1E5F0);
        int fieldX = left + 13, fieldY = footerY + 30, fieldW = (panelWidth - 136) * 5 / 6;
        rect(matrix, fieldX, fieldY, fieldW, 19, 4, 0x880C0F14,
                priceFocused ? ColorUtil.multAlpha(accent, 0.70F) : 0xFF252B36);
        drawRoundedOutline(matrix, fieldX, fieldY, fieldW, 19, 4,
                priceFocused ? ColorUtil.multAlpha(accent, 0.70F) : 0xFF252B36);
        String formattedPrice = formatPriceDigits(priceInput);
        String displayedPrice = priceFocused ? "$ " + formattedPrice
                : "$ " + NumberFormat.getIntegerInstance(Locale.US).format(parsePrice());
        if (priceFocused && hasPriceSelection()) {
            int start = Math.min(priceSelectionAnchor, priceCursor);
            int end = Math.max(priceSelectionAnchor, priceCursor);
            int formattedStart = formattedCursorIndex(formattedPrice, start);
            int formattedEnd = formattedCursorIndex(formattedPrice, end);
            float selectionX = fieldX + 7 + small.getStringWidth("$ " + formattedPrice.substring(0, formattedStart));
            float selectionW = small.getStringWidth(formattedPrice.substring(formattedStart, formattedEnd));
            rect(matrix, selectionX, fieldY + 5, selectionW, 9, 1,
                    ColorUtil.multAlpha(accent, 0.42F), 0);
        }
        small.drawString(matrix, displayedPrice, fieldX + 7, fieldY + 5.5,
                focused == null ? 0xFF808899 : 0xFFE3E7F0);
        if (priceFocused && !hasPriceSelection() && System.currentTimeMillis() % 1000 < 500) {
            int formattedCursor = formattedCursorIndex(formattedPrice, priceCursor);
            float cursorX = fieldX + 7 + small.getStringWidth("$ " + formattedPrice.substring(0, formattedCursor));
            rect(matrix, cursorX, fieldY + 5, 1, 9, 0, 0xFFE5E7EE, 0);
        }
        int buttonsX = left + panelWidth - 100;
        button(matrix, buttonsX, footerY + 7, 87, 19, MenuKit.tr("Найти на /ah", "Find on /ah"), "\uE045", false,
                guiMouseX, guiMouseY, actionFont, actionIcons, accent);
        Render2DUtil.onRender(context);
        context.drawDeferredElements();
        FontRenderer.flushQueuedText(context);
        context.getMatrices().popMatrix();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        return handleMouseScrolled(mouseX, mouseY, verticalAmount, true);
    }

    public boolean mouseScrolledEmbedded(double mouseX, double mouseY, double verticalAmount) {
        return handleMouseScrolled(mouseX - embeddedX, mouseY - embeddedY, verticalAmount, false);
    }

    private boolean handleMouseScrolled(double mouseX, double mouseY, double verticalAmount, boolean forward) {
        if (closing) return true;
        if (embedded) {
            if (!inside(mouseX, mouseY, 0, 0, listWidth, height)) return false;
            scrollRow = Math.max(0, Math.min(Math.max(0, autoBuy.catalog().size() - gridRows), scrollRow - (int) Math.signum(verticalAmount)));
            return true;
        }
        double mx = logicalMouse(mouseX, left + panelWidth / 2.0F);
        double my = logicalMouse(mouseY - (1.0F - renderScale()) * 22.0F, top + panelHeight / 2.0F);
        if (inside(mx, my, left + 10, gridTop, panelWidth - 20, gridRows * CELL)) {
            int totalRows = (autoBuy.catalog().size() + gridColumns - 1) / gridColumns;
            scrollRow = Math.max(0, Math.min(Math.max(0, totalRows - gridRows), scrollRow - (int) Math.signum(verticalAmount)));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        return handleMouseClicked(click.x(), click.y(), click.buttonInfo().button(), doubled, click);
    }

    public boolean mouseClickedEmbedded(double mouseX, double mouseY, int button) {
        return handleMouseClicked(mouseX - embeddedX, mouseY - embeddedY, button, false, null);
    }

    private boolean handleMouseClicked(double mouseX, double mouseY, int mouseButton, boolean doubled, Click source) {
        if (closing) return true;
        if (embedded) return handleEditorClick(mouseX, mouseY, mouseButton);
        double mx = logicalMouse(mouseX, left + panelWidth / 2.0F);
        double my = logicalMouse(mouseY - (1.0F - renderScale()) * 22.0F, top + panelHeight / 2.0F);
        if (mouseButton != 0 && mouseButton != 1) return source != null && super.mouseClicked(source, doubled);
        int cellSize = Math.min(CELL, (panelWidth - 22) / gridColumns);
        int gridX = left + (panelWidth - (cellSize * gridColumns - 2)) / 2;
        List<AutoBuy.CatalogItem> catalog = autoBuy.catalog();
        for (int row = 0; row < gridRows; row++) {
            for (int col = 0; col < gridColumns; col++) {
                int index = (scrollRow + row) * gridColumns + col;
                if (index >= catalog.size()) break;
                int x = gridX + col * cellSize, y = gridTop + row * CELL;
                if (!inside(mx, my, x, y, cellSize - 2, cellSize - 2)) continue;
                AutoBuy.CatalogItem item = catalog.get(index);
                if (mouseButton == 1) {
                    if (autoBuy.selected(item.name())) autoBuy.toggle(item);
                    if (focused != null && focused.name().equals(item.name())) focused = null;
                } else {
                    focused = item;
                    priceInput = Long.toString(autoBuy.selectedPrices().getOrDefault(item.name(), 500_000L));
                    priceFocused = false;
                    priceDragging = false;
                    priceCursor = priceInput.length();
                    priceSelectionAnchor = -1;
                }
                return true;
            }
        }
        int footerY = top + panelHeight - 67;
        boolean clickedPrice = mouseButton == 0 && focused != null
                && inside(mx, my, left + 13, footerY + 28, (panelWidth - 136) * 5 / 6, 23);
        priceFocused = clickedPrice;
        if (clickedPrice) {
            priceCursor = priceIndexAt(mx);
            if (doubled) {
                priceSelectionAnchor = 0;
                priceCursor = priceInput.length();
                priceDragging = false;
            } else {
                priceSelectionAnchor = priceCursor;
                priceDragging = true;
            }
        } else {
            priceDragging = false;
            priceSelectionAnchor = -1;
        }
        if (mouseButton == 0 && focused != null) {
            int buttonsX = left + panelWidth - 100;
            if (inside(mx, my, buttonsX, footerY + 7, 87, 19)) {
                if (embedded) {
                    autoBuy.searchOnAuction(focused);
                } else {
                    searchAfterClose = focused;
                    close();
                }
                return true;
            }
        }
        if (clickedPrice) return true;
        return source != null && super.mouseClicked(source, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        return handleMouseDragged(click.x(), click.y(), click);
    }

    public boolean mouseDraggedEmbedded(double mouseX, double mouseY) {
        return handleMouseDragged(mouseX - embeddedX, mouseY - embeddedY, null);
    }

    private boolean handleMouseDragged(double mouseX, double mouseY, Click source) {
        if (priceDragging && priceFocused) {
            double mx = logicalMouse(mouseX, left + panelWidth / 2.0F);
            priceCursor = priceIndexAt(mx);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(Click click) {
        return handleMouseReleased();
    }

    public boolean mouseReleasedEmbedded() {
        return handleMouseReleased();
    }

    private boolean handleMouseReleased() {
        if (priceDragging) {
            priceDragging = false;
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        return handleKeyPressed(input.key(), input.modifiers(), input);
    }

    public boolean keyPressedEmbedded(int key, int modifiers) {
        return handleKeyPressed(key, modifiers, null);
    }

    private boolean handleKeyPressed(int key, int modifiers, KeyInput source) {
        if (closing) return true;
        if (focused != null && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            savePrice();
            return true;
        }
        if (priceFocused) {
            boolean control = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
            boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
            if (control) switch (key) {
                case GLFW.GLFW_KEY_A -> {
                    priceSelectionAnchor = 0;
                    priceCursor = priceInput.length();
                    return true;
                }
                case GLFW.GLFW_KEY_C -> {
                    if (hasPriceSelection()) mc.keyboard.setClipboard(selectedPriceText());
                    return true;
                }
                case GLFW.GLFW_KEY_X -> {
                    if (hasPriceSelection()) {
                        mc.keyboard.setClipboard(selectedPriceText());
                        replacePriceSelection("");
                    }
                    return true;
                }
                case GLFW.GLFW_KEY_V -> {
                    insertPriceDigits(mc.keyboard.getClipboard());
                    return true;
                }
            }
            switch (key) {
                case GLFW.GLFW_KEY_BACKSPACE -> {
                    if (hasPriceSelection()) replacePriceSelection("");
                    else if (priceCursor > 0) replacePriceRange(priceCursor - 1, priceCursor, "");
                    return true;
                }
                case GLFW.GLFW_KEY_DELETE -> {
                    if (hasPriceSelection()) replacePriceSelection("");
                    else if (priceCursor < priceInput.length()) replacePriceRange(priceCursor, priceCursor + 1, "");
                    return true;
                }
                case GLFW.GLFW_KEY_LEFT -> {
                    movePriceCursor(hasPriceSelection() && !shift ? Math.min(priceCursor, priceSelectionAnchor) : priceCursor - 1, shift);
                    return true;
                }
                case GLFW.GLFW_KEY_RIGHT -> {
                    movePriceCursor(hasPriceSelection() && !shift ? Math.max(priceCursor, priceSelectionAnchor) : priceCursor + 1, shift);
                    return true;
                }
                case GLFW.GLFW_KEY_HOME -> {
                    movePriceCursor(0, shift);
                    return true;
                }
                case GLFW.GLFW_KEY_END -> {
                    movePriceCursor(priceInput.length(), shift);
                    return true;
                }
            }
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (embedded) {
                priceFocused = false;
                priceDragging = false;
                return true;
            }
            close();
            return true;
        }
        return source != null && super.keyPressed(source);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (priceFocused) {
            insertPriceDigits(input.asString());
            return true;
        }
        return super.charTyped(input);
    }

    public boolean charTypedEmbedded(char chr) {
        if (!priceFocused) return false;
        insertPriceDigits(String.valueOf(chr));
        return true;
    }

    private void insertPriceDigits(String value) {
        String digits = value.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return;
        int start = hasPriceSelection() ? Math.min(priceSelectionAnchor, priceCursor) : priceCursor;
        int end = hasPriceSelection() ? Math.max(priceSelectionAnchor, priceCursor) : priceCursor;
        int remaining = 10 - (priceInput.length() - (end - start));
        if (remaining <= 0) return;
        replacePriceRange(start, end, digits.substring(0, Math.min(remaining, digits.length())));
    }

    private void replacePriceSelection(String replacement) {
        replacePriceRange(Math.min(priceSelectionAnchor, priceCursor),
                Math.max(priceSelectionAnchor, priceCursor), replacement);
    }

    private void replacePriceRange(int start, int end, String replacement) {
        priceInput = priceInput.substring(0, start) + replacement + priceInput.substring(end);
        priceCursor = start + replacement.length();
        priceSelectionAnchor = -1;
        if (focused != null && !priceInput.isEmpty()) autoBuy.setPrice(focused, parsePrice());
    }

    private void movePriceCursor(int position, boolean shift) {
        if (shift && priceSelectionAnchor < 0) priceSelectionAnchor = priceCursor;
        priceCursor = Math.max(0, Math.min(priceInput.length(), position));
        if (!shift) priceSelectionAnchor = -1;
    }

    private boolean hasPriceSelection() {
        return priceSelectionAnchor >= 0 && priceSelectionAnchor != priceCursor;
    }

    private String selectedPriceText() {
        return priceInput.substring(Math.min(priceSelectionAnchor, priceCursor),
                Math.max(priceSelectionAnchor, priceCursor));
    }

    private int priceIndexAt(double mouseX) {
        FontRenderer font = embedded ? MenuStyle.font(10.5F) : Fonts.getMenuSize(9, Fonts.Type.INTER_SEMI);
        int fieldX = embedded ? listWidth + 16 : left + 13;
        float relativeX = (float) mouseX - fieldX - (embedded ? 8 : 7) - font.getStringWidth("$ ");
        String formatted = formatPriceDigits(priceInput);
        for (int i = 0; i < priceInput.length(); i++) {
            float width = font.getStringWidth(formatted.substring(0, formattedCursorIndex(formatted, i + 1)));
            float previous = font.getStringWidth(formatted.substring(0, formattedCursorIndex(formatted, i)));
            if (relativeX < (previous + width) / 2.0F) return i;
        }
        return priceInput.length();
    }

    private static String formatPriceDigits(String digits) {
        StringBuilder formatted = new StringBuilder(digits.length() + digits.length() / 3);
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) formatted.append(',');
            formatted.append(digits.charAt(i));
        }
        return formatted.toString();
    }

    private static int formattedCursorIndex(String formatted, int digitPosition) {
        int digitsSeen = 0;
        for (int i = 0; i < formatted.length(); i++) {
            if (digitsSeen == digitPosition) return i;
            if (formatted.charAt(i) != ',') digitsSeen++;
        }
        return formatted.length();
    }

    private long parsePrice() {
        if (priceInput.isEmpty()) return 0;
        try { return Long.parseLong(priceInput); }
        catch (NumberFormatException exception) { return 1_000_000_000L; }
    }

    private void savePrice() {
        if (focused == null) return;
        autoBuy.setPrice(focused, parsePrice());
        priceInput = Long.toString(autoBuy.selectedPrices().get(focused.name()));
        priceFocused = false;
        priceCursor = priceInput.length();
        priceSelectionAnchor = -1;
    }

    private void panel(MatrixStack matrix) {
        boolean previousHud = Render2DUtil.isHudDecorationActive();
        boolean previousGui = Render2DUtil.isGuiDecorationActive();
        Render2DUtil.setHudDecorationActive(true);
        Render2DUtil.setGuiDecorationActive(true);
        try {
            blur.setLiveMode(true);
            blur.setStyledBlurRadius(28);
        blur.render(ShapeProperties.create(matrix, left, top, panelWidth, panelHeight)
                    .round(8).softness(5).thickness(0).quality(50)
                    .outlineColor(0).color(ColorUtil.DARK_BLACK).build());
        } finally {
            blur.resetStyledBlurRadius();
            blur.setLiveMode(false);
            Render2DUtil.setHudDecorationActive(previousHud);
            Render2DUtil.setGuiDecorationActive(previousGui);
        }
        rect(matrix, left, top, panelWidth, panelHeight, 8, 0xD8171B25, 0xFF252B36);
    }

    private void rect(MatrixStack matrix, float x, float y, float w, float h, float radius, int color, int outline) {
        rectangle.render(ShapeProperties.create(matrix, x, y, w, h)
                .round(radius).softness(0.6F).thickness(outline == 0 ? 0 : 1.5F).quality(24)
                .outlineColor(outline).color(color).build());
    }

    private void drawItemOutline(MatrixStack matrix, float x, float y, float size, int color) {
        drawRoundedOutline(matrix, x, y, size, size, 6.0F, color);
    }

    private void drawRoundedOutline(MatrixStack matrix, float x, float y, float width, float height,
                                    float radius, int color) {
        boolean queued = Render2DUtil.isQueuedShapeActive();
        Render2DUtil.setQueuedShapeActive(false);
        try {
            rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
                    .round(radius)
                    .softness(-0.32F)
                    .thickness(0.0F)
                    .quality(18)
                    .outlineColor(0x00000000)
                    .color(color)
                    .build());
        } finally {
            Render2DUtil.setQueuedShapeActive(queued);
        }
    }

    private void drawItemFill(MatrixStack matrix, float x, float y, float size, int color) {
        boolean queued = Render2DUtil.isQueuedShapeActive();
        Render2DUtil.setQueuedShapeActive(false);
        try {
            rectangle.render(ShapeProperties.create(matrix, x, y, size, size)
                    .round(6.0F)
                    .softness(0.3F)
                    .quality(18)
                    .color(color)
                    .build());
        } finally {
            Render2DUtil.setQueuedShapeActive(queued);
        }
    }

    private void button(MatrixStack matrix, int x, int y, int w, int h, String label, String icon,
                        boolean active, double mouseX, double mouseY, FontRenderer font, FontRenderer icons, int accent) {
        boolean hovered = inside(mouseX, mouseY, x, y, w, h);
        float hover = animate(buttonHover, label, hovered ? 1.0F : 0.0F);
        int base = active ? ColorUtil.overCol(0xFF14181F, accent, 0.16F) : 0xFF14181F;
        int outline = active ? ColorUtil.multAlpha(accent, 0.66F) : 0xFF2B3444;
        rect(matrix, x, y, w, h, 5,
                ColorUtil.multAlpha(ColorUtil.overCol(base, 0xFF182130, hover), 0.52F),
                ColorUtil.multAlpha(ColorUtil.overCol(outline, 0xFF3A465A, hover), 0.55F));
        drawRoundedOutline(matrix, x, y, w, h, 5,
                ColorUtil.multAlpha(ColorUtil.overCol(outline, 0xFF3A465A, hover), 0.55F));
        float textWidth = font.getStringWidth(label);
        float iconWidth = icons.getStringWidth(icon);
        float groupX = x + (w - textWidth - iconWidth - 8) / 2.0F;
        float verticalOffset = (h - 23.0F) / 2.0F;
        icons.drawString(matrix, icon, groupX, y + 6 + verticalOffset, accent);
        font.drawString(matrix, label, groupX + iconWidth + 4, y + 7.5 + verticalOffset, 0xFFE4E8F2);
    }

    private static final class HoverTransition {
        private float from;
        private float target;
        private long started;

        private float update(float nextTarget) {
            long now = System.nanoTime();
            float progress = Math.clamp((now - started) / 150_000_000.0F, 0.0F, 1.0F);
            float eased = progress * progress * (3.0F - 2.0F * progress);
            float value = from + (target - from) * eased;
            if (nextTarget != target) {
                from = value;
                target = nextTarget;
                started = now;
            }
            return value;
        }
    }

    private static float animate(Map<String, Float> states, String key, float target) {
        float current = states.getOrDefault(key, 0.0F);
        float next = MathUtil.interpolateSmooth(4.0F, current, target);
        if (Math.abs(next - target) < 0.001F) next = target;
        if (next == 0.0F && target == 0.0F) states.remove(key);
        else states.put(key, next);
        return next;
    }

    private float renderScale() {
        long elapsed = System.currentTimeMillis() - (closing ? closeAnimStart : openAnimStart);
        float duration = closing ? CLOSE_ANIMATION_MS : OPEN_ANIMATION_MS;
        float t = Math.max(0.0F, Math.min(1.0F, elapsed / duration));
        if (closing) return 1.0F - easeInBack(t);
        return easeOutBack(t);
    }

    private static float easeOutBack(float t) {
        float shifted = t - 1.0F;
        float coefficient = BOUNCE_OVERSHOOT + 1.0F;
        return 1.0F + coefficient * shifted * shifted * shifted + BOUNCE_OVERSHOOT * shifted * shifted;
    }

    private static float easeInBack(float t) {
        return (BOUNCE_OVERSHOOT + 1.0F) * t * t * t - BOUNCE_OVERSHOOT * t * t;
    }

    private double logicalMouse(double coordinate, float center) {
        float scale = Math.max(renderScale(), 0.001F);
        return center + (coordinate - center) / scale;
    }

    private static String ellipsis(String value, FontRenderer font, float maxWidth) {
        if (font.getStringWidth(value) <= maxWidth) return value;
        while (!value.isEmpty() && font.getStringWidth(value + "...") > maxWidth) value = value.substring(0, value.length() - 1);
        return value + "...";
    }

    private static boolean inside(double x, double y, double bx, double by, double bw, double bh) {
        return x >= bx && x < bx + bw && y >= by && y < by + bh;
    }

    @Override
    public boolean shouldPause() { return false; }
}
