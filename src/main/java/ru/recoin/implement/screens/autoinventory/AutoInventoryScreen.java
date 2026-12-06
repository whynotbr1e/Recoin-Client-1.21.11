package ru.recoin.implement.screens.autoinventory;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.features.modules.misc.AutoInventory;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.List;

public final class AutoInventoryScreen extends Screen implements ru.recoin.implement.screens.RecoinScreen, QuickImports {
    private static final String LOGO_ICON = "\uE108";
    private static final int COLUMNS = 10;
    private static final int PANEL_WIDTH = 590;
    private static final int PANEL_HEIGHT = 338;
    private static final float DISPLAY_SCALE = 0.75F;
    private static final int HEADER_HEIGHT = 40;
    private static final int GRID_SLOT = 28;
    private static final int GRID_GAP = 4;
    private static final int TEXT = 0xFFE9EBF5;
    private static final int MUTED = 0xFF74798A;

    private static final long OPEN_TIME = 180L;

    private final AutoInventory owner;
    private final long openedAt = System.currentTimeMillis();
    private AutoInventory.Entry focusedEntry;
    private AutoInventory.Entry hoveredEntry;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;

    public AutoInventoryScreen(AutoInventory owner) {
        super(Text.literal("AutoInventory Collector"));
        this.owner = owner;
        this.focusedEntry = owner.catalog().stream().filter(entry -> owner.selected(entry.name()))
                .findFirst().orElse(owner.catalog().isEmpty() ? null : owner.catalog().getFirst());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        try {
            panelWidth = Math.min(PANEL_WIDTH, Math.round((width - 20.0F) / DISPLAY_SCALE));
            panelHeight = Math.min(PANEL_HEIGHT, Math.round((height - 20.0F) / DISPLAY_SCALE));
            left = Math.round((virtualWidth() - panelWidth) / 2.0F);
            top = Math.round((virtualHeight() - panelHeight) / 2.0F);

            float scale = openScale() * DISPLAY_SCALE;
            int virtualMouseX = toVirtualX(mouseX);
            int virtualMouseY = toVirtualY(mouseY);
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(width / 2.0F, height / 2.0F);
            context.getMatrices().scale(scale, scale);
            context.getMatrices().translate(-virtualWidth() / 2.0F, -virtualHeight() / 2.0F);
            try {
                renderCollector(context, MatrixStackCompat.from(context.getMatrices()), virtualMouseX, virtualMouseY);
            } finally {
                context.getMatrices().popMatrix();
            }
            super.render(context, mouseX, mouseY, delta);
        } finally {
            blur.setLiveMode(false);
            Render2DUtil.setActiveContext(null);
            Render2DUtil.setQueuedShapeActive(false);
        }
    }

    private void renderCollector(DrawContext context, MatrixStack matrix, int mouseX, int mouseY) {
        int accent = ColorUtil.getClientColor();
        Layout layout = layout();
        hoveredEntry = null;
        owner.refreshCatalogIcons();

        blur.beginFrame();
        drawPanel(matrix, left, top, panelWidth, panelHeight);
        drawImmediateRect(matrix, left + 14.0F, top + HEADER_HEIGHT, panelWidth - 28.0F,
                1.0F, 0.5F, 0.0F, 0x243E4252);
        drawImmediateRect(matrix, layout.dividerX, top + HEADER_HEIGHT + 13.0F, 1.0F,
                panelHeight - HEADER_HEIGHT - 26.0F, 0.5F, 0.0F, 0x243E4252);

        drawCollectorFrames(matrix, layout, accent);

        drawHeaderShapes(matrix, accent);
        drawGridShapesAndItems(context, matrix, layout, mouseX, mouseY, accent);
        drawDetailShapesAndItems(context, matrix, layout, mouseX, mouseY, accent);
        context.drawDeferredElements();
        drawSelectedItemIndicators(matrix, layout, accent);
        drawHeaderText(matrix, accent);
        drawGridText(matrix, layout);
        drawDetailText(matrix, layout, accent);
        FontRenderer.flushQueuedText(context);

        if (hoveredEntry != null) drawTooltip(context, matrix, mouseX, mouseY);
    }

    private void drawCollectorFrames(MatrixStack matrix, Layout layout, int accent) {
        float sectionY = top + HEADER_HEIGHT + 5.0F;
        float sectionH = panelHeight - HEADER_HEIGHT - 15.0F;
        int outline = ColorUtil.multAlpha(accent, 0.88F);

        drawImmediateOutline(matrix, left + 9.0F, sectionY,
                layout.dividerX - left - 16.0F, sectionH, 9.0F, 2.3F, outline);
        drawImmediateOutline(matrix, layout.dividerX + 7.0F, sectionY,
                left + panelWidth - layout.dividerX - 16.0F, sectionH, 9.0F, 2.3F, outline);

        drawImmediateOutline(matrix, layout.gridX - 5.0F, top + HEADER_HEIGHT + 5.0F,
                72.0F, 21.0F, 7.0F, 2.0F, ColorUtil.multAlpha(accent, 0.94F));
        drawImmediateOutline(matrix, layout.gridX + 74.0F, top + HEADER_HEIGHT + 5.0F,
                226.0F, 21.0F, 7.0F, 2.0F, ColorUtil.multAlpha(accent, 0.86F));
        drawImmediateOutline(matrix, layout.gridX - 5.0F, top + panelHeight - 27.0F,
                230.0F, 21.0F, 7.0F, 2.0F, ColorUtil.multAlpha(accent, 0.82F));
    }

    private void drawHeaderShapes(MatrixStack matrix, int accent) {
        drawImmediateOutline(matrix, left + 15.0F, top + 8.0F, 24.0F, 24.0F, 7.0F,
                ColorUtil.multAlpha(accent, 0.72F));
        drawImmediateRect(matrix, left + 51.0F, top + 11.0F, 1.0F, 18.0F,
                0.5F, 0.0F, 0x38484D5E);
    }

    private void drawGridShapesAndItems(DrawContext context, MatrixStack matrix, Layout layout,
                                        int mouseX, int mouseY, int accent) {
        List<AutoInventory.Entry> entries = owner.catalog();
        for (int index = 0; index < entries.size(); index++) {
            AutoInventory.Entry entry = entries.get(index);
            float x = layout.gridX + (index % COLUMNS) * (GRID_SLOT + GRID_GAP);
            float y = layout.gridY + (index / COLUMNS) * (GRID_SLOT + GRID_GAP);
            boolean focused = entry == focusedEntry;
            boolean selected = owner.selected(entry.name());
            boolean hovered = inside(mouseX, mouseY, x, y, GRID_SLOT, GRID_SLOT);
            if (hovered) hoveredEntry = entry;

            if (focused || hovered) {
                drawImmediateRect(matrix, x, y, GRID_SLOT, GRID_SLOT, 8.0F, 0.2F,
                        focused ? 0x171C2030 : 0x0F1C2030);
            }
            drawImmediateOutline(matrix, x, y, GRID_SLOT, GRID_SLOT, 8.0F,
                    focused ? ColorUtil.multAlpha(accent, 0.72F)
                            : ColorUtil.multAlpha(Hud.getInstance().themeOutlineColor(), 0.55F));
            context.drawItem(owner.iconStack(entry), Math.round(x + 6.0F), Math.round(y + 6.0F), 200);
        }
    }

    private void drawSelectedItemIndicators(MatrixStack matrix, Layout layout, int accent) {
        List<AutoInventory.Entry> entries = owner.catalog();
        for (int index = 0; index < entries.size(); index++) {
            AutoInventory.Entry entry = entries.get(index);
            if (!owner.selected(entry.name())) continue;

            float x = layout.gridX + (index % COLUMNS) * (GRID_SLOT + GRID_GAP);
            float y = layout.gridY + (index / COLUMNS) * (GRID_SLOT + GRID_GAP);
            drawImmediateRect(matrix, x + GRID_SLOT - 7.5F, y + 1.5F,
                    6.0F, 6.0F, 3.0F, 0.0F, 0xD60B0C13);
            drawImmediateRect(matrix, x + GRID_SLOT - 6.5F, y + 2.5F,
                    4.0F, 4.0F, 2.0F, 0.0F, accent);
        }
    }

    private void drawDetailShapesAndItems(DrawContext context, MatrixStack matrix, Layout layout,
                                          int mouseX, int mouseY, int accent) {
        if (focusedEntry == null) return;
        float x = layout.detailX;
        float w = layout.detailW;
        float titleY = layout.detailY;

        drawImmediateOutline(matrix, x, titleY, 34.0F, 34.0F, 8.0F,
                ColorUtil.multAlpha(accent, 0.72F));
        context.drawItem(owner.iconStack(focusedEntry), Math.round(x + 9.0F), Math.round(titleY + 8.0F), 220);
        drawToggle(matrix, x + w - 31.0F, titleY + 8.0F, owner.selected(focusedEntry.name()), accent);

        float amountY = titleY + 48.0F;
        drawControlRow(matrix, x, amountY, w, mouseX, mouseY, accent);
        drawSmallButton(matrix, x + w - 62.0F, amountY + 5.0F, 20.0F, 18.0F,
                inside(mouseX, mouseY, x + w - 62.0F, amountY + 5.0F, 20.0F, 18.0F), accent);
        drawSmallButton(matrix, x + w - 24.0F, amountY + 5.0F, 20.0F, 18.0F,
                inside(mouseX, mouseY, x + w - 24.0F, amountY + 5.0F, 20.0F, 18.0F), accent);

        List<String> options = enchantOptions(focusedEntry);
        float rowY = amountY + 43.0F;
        for (String option : options) {
            boolean selected = enchantSelected(focusedEntry, option);
            boolean hovered = inside(mouseX, mouseY, x, rowY, w, 28.0F);
            drawOptionRow(matrix, x, rowY, w, selected, hovered, accent);
            drawToggle(matrix, x + w - 31.0F, rowY + 9.5F, selected, accent);
            rowY += 34.0F;
        }
        if (focusedEntry.filter() == AutoInventory.Filter.ARMOR) {
            boolean selected = owner.rejectThorns.isValue();
            boolean hovered = inside(mouseX, mouseY, x, rowY, w, 28.0F);
            drawOptionRow(matrix, x, rowY, w, selected, hovered, 0xFFE45B68);
            drawToggle(matrix, x + w - 31.0F, rowY + 9.5F, selected, 0xFFE45B68);
            rowY += 34.0F;

            selected = owner.repairedArmor.isValue();
            hovered = inside(mouseX, mouseY, x, rowY, w, 28.0F);
            drawOptionRow(matrix, x, rowY, w, selected, hovered, accent);
            drawToggle(matrix, x + w - 31.0F, rowY + 9.5F, selected, accent);
        }
    }

    private void drawHeaderText(MatrixStack matrix, int accent) {
        FontRenderer logo = Fonts.getMenuSize(23, Fonts.Type.COMBINED_ICONS);
        FontRenderer site = Fonts.getMenuSize(12, Fonts.Type.INTER_SEMI);
        logo.drawCenteredString(matrix, LOGO_ICON, left + 27.0F, top + 12.5F, accent);
        site.drawString(matrix, "RecoinDLC", left + 62.0F, top + 15.0F, 0xFFB8BDCB);
    }

    private void drawGridText(MatrixStack matrix, Layout layout) {
        FontRenderer section = Fonts.getMenuSize(11, Fonts.Type.INTER_SEMI);
        FontRenderer small = Fonts.getMenuSize(10, Fonts.Type.INTER_SEMI);
        section.drawString(matrix, "\u041f\u0420\u0415\u0414\u041c\u0415\u0422\u042b", layout.gridX, top + HEADER_HEIGHT + 12.0F, TEXT);
        small.drawString(matrix, "\u041b\u041a\u041c \u2014 \u0432\u043a\u043b/\u0432\u044b\u043a\u043b   \u2022   \u041f\u041a\u041c \u2014 \u043e\u0442\u043a\u0440\u044b\u0442\u044c",
                layout.gridX + 83.0F, top + HEADER_HEIGHT + 13.0F, MUTED);
        small.drawString(matrix, "\u0410\u043a\u0442\u0438\u0432\u043d\u044b\u0435 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u044b \u043e\u0442\u043c\u0435\u0447\u0435\u043d\u044b \u0442\u043e\u0447\u043a\u043e\u0439",
                layout.gridX, top + panelHeight - 19.0F, MUTED);
    }

    private void drawDetailText(MatrixStack matrix, Layout layout, int accent) {
        if (focusedEntry == null) return;
        FontRenderer font = Fonts.getMenuSize(12, Fonts.Type.INTER_SEMI);
        FontRenderer small = Fonts.getMenuSize(10, Fonts.Type.INTER_SEMI);
        float x = layout.detailX;
        float w = layout.detailW;
        float titleY = layout.detailY;

        font.drawString(matrix, ellipsis(focusedEntry.name(), font, w - 75.0F),
                    x + 43.0F, titleY + 7.0F, TEXT);
        small.drawString(matrix, owner.selected(focusedEntry.name()) ? "\u0414\u043e\u0431\u0430\u0432\u043b\u0435\u043d \u0432 \u0441\u0431\u043e\u0440\u0449\u0438\u043a" : "\u041d\u0435 \u0441\u043e\u0431\u0438\u0440\u0430\u0435\u0442\u0441\u044f",
                x + 43.0F, titleY + 20.0F, owner.selected(focusedEntry.name()) ? accent : MUTED);

        float amountY = titleY + 48.0F;
        font.drawString(matrix, "\u041a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e", x + 10.0F, amountY + 10.0F, 0xFFC4C8D4);
        small.drawCenteredString(matrix, "\u2212", x + w - 52.0F, amountY + 11.0F, 0xFFD9DCE7);
        small.drawCenteredString(matrix, String.valueOf(owner.target(focusedEntry.name())),
                x + w - 32.5F, amountY + 11.0F, TEXT);
        small.drawCenteredString(matrix, "+", x + w - 14.0F, amountY + 11.0F, 0xFFD9DCE7);

        List<String> options = enchantOptions(focusedEntry);
        float rowY = amountY + 43.0F;
        if (options.isEmpty()) {
            small.drawString(matrix, "\u0414\u043b\u044f \u044d\u0442\u043e\u0433\u043e \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430 \u043d\u0435\u0442 \u0444\u0438\u043b\u044c\u0442\u0440\u043e\u0432 \u0447\u0430\u0440.",
                    x + 10.0F, rowY + 5.0F, MUTED);
            small.drawString(matrix, "\u0421\u0431\u043e\u0440\u0449\u0438\u043a \u043f\u0440\u043e\u0432\u0435\u0440\u0438\u0442 \u0438\u043c\u044f \u0438 \u0442\u0438\u043f \u0432\u0435\u0449\u0438.",
                    x + 10.0F, rowY + 19.0F, MUTED);
            return;
        }
        small.drawString(matrix, "\u0424\u0418\u041b\u042c\u0422\u0420\u042b \u0427\u0410\u0420", x + 10.0F, rowY - 7.0F, MUTED);
        for (String option : options) {
            font.drawString(matrix, option, x + 10.0F, rowY + 5F,
                    enchantSelected(focusedEntry, option) ? TEXT : 0xFF8D92A1);
            rowY += 34.0F;
        }
        if (focusedEntry.filter() == AutoInventory.Filter.ARMOR) {
            font.drawString(matrix, "\u041d\u0435 \u0431\u0440\u0430\u0442\u044c \u0441 \u0428\u0438\u043f\u0430\u043c\u0438", x + 10.0F, rowY + 10.0F,
                    owner.rejectThorns.isValue() ? 0xFFFFDADD : 0xFF9A8B90);
            rowY += 34.0F;
            font.drawString(matrix, "\u0422\u043e\u043b\u044c\u043a\u043e \u043f\u043e\u0447\u0438\u043d\u0435\u043d\u043d\u0430\u044f", x + 10.0F, rowY + 10.0F,
                    owner.repairedArmor.isValue() ? TEXT : 0xFF9A8B90);
        }
    }

    private void drawControlRow(MatrixStack matrix, float x, float y, float w,
                                int mouseX, int mouseY, int accent) {
        boolean hovered = inside(mouseX, mouseY, x, y, w, 28.0F);
        if (hovered) drawImmediateRect(matrix, x, y, w, 28.0F, 7.0F, 0.2F, 0x181C2030);
        drawImmediateOutline(matrix, x, y, w, 28.0F, 7.0F,
                hovered ? ColorUtil.multAlpha(accent, 0.50F)
                        : ColorUtil.multAlpha(Hud.getInstance().themeOutlineColor(), 0.55F));
    }

    private void drawOptionRow(MatrixStack matrix, float x, float y, float w,
                               boolean selected, boolean hovered, int color) {
        drawImmediateOutline(matrix, x, y, w, 28.0F, 7.0F,
                selected ? ColorUtil.multAlpha(color, 0.72F)
                        : hovered ? ColorUtil.multAlpha(Hud.getInstance().themeOutlineColor(), 0.68F)
                        : ColorUtil.multAlpha(Hud.getInstance().themeOutlineColor(), 0.50F));
    }

    private void drawSmallButton(MatrixStack matrix, float x, float y, float w, float h,
                                 boolean hovered, int accent) {
        if (hovered) drawImmediateRect(matrix, x, y, w, h, 5.0F, 0.2F, ColorUtil.multAlpha(accent, 0.10F));
        drawImmediateOutline(matrix, x, y, w, h, 5.0F,
                hovered ? ColorUtil.multAlpha(accent, 0.70F)
                        : ColorUtil.multAlpha(Hud.getInstance().themeOutlineColor(), 0.54F));
    }

    private void drawToggle(MatrixStack matrix, float x, float y, boolean state, int accent) {
        float w = 25.0F;
        float h = 11.0F;
        drawImmediateRect(matrix, x, y, w, h, 6.0F, 0.25F,
                state ? ColorUtil.multAlpha(accent, 0.72F) : 0xBF252A35);
        drawImmediateOutline(matrix, x, y, w, h, 6.0F,
                state ? ColorUtil.multAlpha(accent, 0.95F)
                        : ColorUtil.multAlpha(Hud.getInstance().themeOutlineColor(), 0.62F));
        drawImmediateRect(matrix, state ? x + 15.5F : x + 2.5F, y + 2.0F, 7.0F, 7.0F,
                3.5F, 0.3F, state ? 0xFFFFFFFF : 0xFFB6BAC5);
    }

    private void drawTooltip(DrawContext context, MatrixStack matrix, int mouseX, int mouseY) {
        FontRenderer font = Fonts.getMenuSize(11, Fonts.Type.INTER_SEMI);
        float tooltipW = Math.min(260.0F, font.getStringWidth(hoveredEntry.name()) + 14.0F);
        float x = Math.min(mouseX + 10.0F, virtualWidth() - tooltipW - 5.0F);
        float y = Math.min(mouseY + 9.0F, virtualHeight() - 23.0F);
        drawImmediateRect(matrix, x, y, tooltipW, 20.0F, 5.0F, 0.3F, 0xF40B0912);
        drawImmediateOutline(matrix, x, y, tooltipW, 20.0F, 5.0F,
                ColorUtil.multAlpha(Hud.getInstance().themeOutlineColor(), 0.70F));
        font.drawString(matrix, ellipsis(hoveredEntry.name(), font, tooltipW - 12.0F), x + 7.0F, y + 7.0F, TEXT);
        FontRenderer.flushQueuedText(context);
    }

    private List<String> enchantOptions(AutoInventory.Entry entry) {
        if (entry.filter() == AutoInventory.Filter.ARMOR) {
            return List.of("\u0417\u0430\u0449\u0438\u0442\u0430 5", "\u041f\u0440\u043e\u0447\u043d\u043e\u0441\u0442\u044c 5", "\u041f\u043e\u0447\u0438\u043d\u043a\u0430");
        }
        if (entry.filter() == AutoInventory.Filter.SWORD) {
            return List.of("\u042f\u0434", "\u041e\u043a\u0438\u0441\u043b\u0435\u043d\u0438\u0435", "\u0417\u0430\u0433\u043e\u0432\u043e\u0440 \u043e\u0433\u043d\u044f 2", "\u041e\u0441\u0442\u0440\u043e\u0442\u0430 7");
        }
        return List.of();
    }

    private boolean enchantSelected(AutoInventory.Entry entry, String option) {
        return entry.filter() == AutoInventory.Filter.ARMOR
                ? owner.armorEnchants.isSelected(option)
                : owner.swordEnchants.isSelected(option);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = toVirtualX(click.x());
        double mouseY = toVirtualY(click.y());
        int button = click.buttonInfo().button();
        Layout layout = layout();

        List<AutoInventory.Entry> entries = owner.catalog();
        for (int index = 0; index < entries.size(); index++) {
            float x = layout.gridX + (index % COLUMNS) * (GRID_SLOT + GRID_GAP);
            float y = layout.gridY + (index / COLUMNS) * (GRID_SLOT + GRID_GAP);
            if (inside(mouseX, mouseY, x, y, GRID_SLOT, GRID_SLOT)) {
                focusedEntry = entries.get(index);
                if (button == 0) owner.toggle(focusedEntry.name());
                return true;
            }
        }

        if (focusedEntry != null) {
            float x = layout.detailX;
            float w = layout.detailW;
            float titleY = layout.detailY;
            if (button == 0 && inside(mouseX, mouseY, x + w - 31.0F, titleY + 8.0F, 25.0F, 11.0F)) {
                owner.toggle(focusedEntry.name());
                return true;
            }
            float amountY = titleY + 48.0F;
            if (button == 0 && inside(mouseX, mouseY, x + w - 62.0F, amountY + 5.0F, 20.0F, 18.0F)) {
                owner.changeTarget(focusedEntry, -1);
                return true;
            }
            if (button == 0 && inside(mouseX, mouseY, x + w - 24.0F, amountY + 5.0F, 20.0F, 18.0F)) {
                owner.changeTarget(focusedEntry, 1);
                return true;
            }

            List<String> options = enchantOptions(focusedEntry);
            float rowY = amountY + 43.0F;
            for (String option : options) {
                if (button == 0 && inside(mouseX, mouseY, x, rowY, w, 28.0F)) {
                    if (focusedEntry.filter() == AutoInventory.Filter.ARMOR) owner.toggleArmorEnchant(option);
                    else owner.toggleSwordEnchant(option);
                    return true;
                }
                rowY += 34.0F;
            }
            if (focusedEntry.filter() == AutoInventory.Filter.ARMOR
                    && button == 0 && inside(mouseX, mouseY, x, rowY, w, 28.0F)) {
                owner.rejectThorns.setValue(!owner.rejectThorns.isValue());
                return true;
            }
            rowY += 34.0F;
            if (focusedEntry.filter() == AutoInventory.Filter.ARMOR
                    && button == 0 && inside(mouseX, mouseY, x, rowY, w, 28.0F)) {
                owner.repairedArmor.setValue(!owner.repairedArmor.isValue());
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    private Layout layout() {
        float gridX = left + 15.0F;
        float gridY = top + HEADER_HEIGHT + 34.0F;
        float dividerX = left + Math.min(378.0F, panelWidth * 0.60F);
        float detailX = dividerX + 14.0F;
        float detailW = left + panelWidth - 15.0F - detailX;
        return new Layout(gridX, gridY, dividerX, detailX, detailW, top + HEADER_HEIGHT + 22.0F);
    }

    private float virtualWidth() {
        return width / DISPLAY_SCALE;
    }

    private float virtualHeight() {
        return height / DISPLAY_SCALE;
    }

    private int toVirtualX(double x) {
        return (int) Math.round(x / DISPLAY_SCALE);
    }

    private int toVirtualY(double y) {
        return (int) Math.round(y / DISPLAY_SCALE);
    }

    private void drawPanel(MatrixStack matrix, float x, float y, float w, float h) {
        boolean oldHud = Render2DUtil.isHudDecorationActive();
        boolean oldGui = Render2DUtil.isGuiDecorationActive();
        Render2DUtil.setHudDecorationActive(true);
        Render2DUtil.setGuiDecorationActive(true);
        try {
            blur.setLiveMode(true);
            blur.setColorlessMode(true);
            blur.setStyledBlurRadius(92.0F);
            blur.render(ShapeProperties.create(matrix, x, y, w, h)
                    .round(8.0F).softness(5.0F).thickness(0.0F).quality(50)
                    .outlineColor(0x00000000).color(0xF0000000).build());
        } finally {
            blur.resetStyledBlurRadius();
            blur.setColorlessMode(false);
            blur.setLiveMode(false);
            Render2DUtil.setHudDecorationActive(oldHud);
            Render2DUtil.setGuiDecorationActive(oldGui);
        }
        drawImmediateOutline(matrix, x, y, w, h, 8.0F,
                ColorUtil.multAlpha(Hud.getInstance().themeOutlineColor(), 0.72F));
    }

    private void drawImmediateRect(MatrixStack matrix, float x, float y, float w, float h,
                                   float round, float softness, int color) {
        boolean queued = Render2DUtil.isQueuedShapeActive();
        Render2DUtil.setQueuedShapeActive(false);
        try {
            rectangle.render(ShapeProperties.create(matrix, x, y, w, h)
                    .round(round).softness(softness).quality(18).color(color).build());
        } finally {
            Render2DUtil.setQueuedShapeActive(queued);
        }
    }

    private void drawImmediateOutline(MatrixStack matrix, float x, float y, float w, float h,
                                      float round, int color) {
        drawImmediateOutline(matrix, x, y, w, h, round, 2.0F, color);
    }

    private void drawImmediateOutline(MatrixStack matrix, float x, float y, float w, float h,
                                      float round, float thickness, int color) {
        boolean queued = Render2DUtil.isQueuedShapeActive();
        Render2DUtil.setQueuedShapeActive(false);
        try {
            rectangle.render(ShapeProperties.create(matrix, x, y, w, h)
                    .round(round).softness(0.7F).thickness(thickness).quality(28)
                    .outlineColor(color).color(0x74000000).build());
        } finally {
            Render2DUtil.setQueuedShapeActive(queued);
        }
    }

    private float openScale() {
        float t = MathHelper.clamp((System.currentTimeMillis() - openedAt) / (float) OPEN_TIME, 0.0F, 1.0F);
        float shifted = t - 1.0F;
        return 1.0F + 1.7F * shifted * shifted * shifted + 0.7F * shifted * shifted;
    }

    private String ellipsis(String value, FontRenderer font, float maxWidth) {
        if (font.getStringWidth(value) <= maxWidth) return value;
        String result = value;
        while (result.length() > 1 && font.getStringWidth(result + "\u2026") > maxWidth) {
            result = result.substring(0, result.length() - 1);
        }
        return result + "\u2026";
    }

    private static boolean inside(double mx, double my, double x, double y, double w, double h) {
        return mx >= x && my >= y && mx <= x + w && my <= y + h;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private record Layout(float gridX, float gridY, float dividerX,
                          float detailX, float detailW, float detailY) {
    }
}
