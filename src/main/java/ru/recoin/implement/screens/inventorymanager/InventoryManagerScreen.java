package ru.recoin.implement.screens.inventorymanager;

import net.minecraft.client.gui.Click;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;
import ru.recoin.common.util.render.ItemGuiAlpha;
import ru.recoin.common.util.math.MathUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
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
import ru.recoin.implement.features.modules.misc.InventoryManager;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

public final class InventoryManagerScreen extends Screen implements ru.recoin.implement.screens.RecoinScreen, QuickImports {
    private static final String LOGO_ICON = "\uE108";
    private static final int PANEL_WIDTH = 650;
    private static final int PANEL_HEIGHT = 370;
    private static final float DISPLAY_SCALE = 0.75F;
    private static final int HEADER_HEIGHT = 42;
    private static final int SLOT = 24;
    private static final int GAP = 3;
    private static final int CATALOG_COLUMNS = 8;
    private static final int CATALOG_ROWS = 4;
    private static final int PAGE_SIZE = CATALOG_COLUMNS * CATALOG_ROWS;
    private static final int TEXT = MenuStyle.TEXT;
    private static final int MUTED = MenuStyle.MUTED;
    private static final long OPEN_TIME = MenuStyle.OPEN_ANIMATION_MS;
    private static final long CLOSE_TIME = MenuStyle.CLOSE_ANIMATION_MS;

    private final InventoryManager owner;
    private final Screen parent;
    private final Map<Long, Float> buttonHover = new HashMap<>();
    private final Map<Long, Float> selectionAnimation = new HashMap<>();
    private float displayScale = DISPLAY_SCALE;
    private final long openedAt = System.currentTimeMillis();
    private long closedAt;
    private boolean closing;
    private float closeStartAlpha;
    private List<InventoryManager.LayoutSlot> layout;
    private AutoInventory.Entry hoveredEntry;
    private int selectedCatalog = -1;
    private int selectedInventory = -1;
    private int page;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;

    public InventoryManagerScreen(InventoryManager owner, Screen parent) {
        super(Text.literal("Inventory Manager"));
        this.owner = owner;
        this.parent = parent;
        this.layout = new ArrayList<>(owner.readLayout());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        float previousAlpha = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(previousAlpha * guiAlpha());
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        try {
            displayScale = Math.max(0.05F, Math.min(DISPLAY_SCALE,
                    Math.min((width - 20.0F) / PANEL_WIDTH, (height - 20.0F) / PANEL_HEIGHT)));
            panelWidth = PANEL_WIDTH;
            panelHeight = PANEL_HEIGHT;
            left = Math.round((virtualWidth() - panelWidth) / 2.0F);
            top = Math.round((virtualHeight() - panelHeight) / 2.0F);

            float scale = displayScale;
            int virtualMouseX = toVirtualX(mouseX);
            int virtualMouseY = toVirtualY(mouseY);
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(width / 2.0F, height / 2.0F);
            context.getMatrices().scale(scale, scale);
            context.getMatrices().translate(-virtualWidth() / 2.0F, -virtualHeight() / 2.0F);
            try {
                ItemGuiAlpha.render(guiAlpha(), () -> renderManager(context,
                        MatrixStackCompat.from(context.getMatrices()), virtualMouseX, virtualMouseY));
            } finally {
                context.getMatrices().popMatrix();
            }
            super.render(context, mouseX, mouseY, delta);
        } finally {
            blur.setLiveMode(false);
            Render2DUtil.setActiveContext(null);
            Render2DUtil.setQueuedShapeActive(false);
            Render2DUtil.setRenderAlpha(previousAlpha);
        }
    }

    private void renderManager(DrawContext context, MatrixStack matrix, int mouseX, int mouseY) {
        int accent = MenuStyle.accent();
        hoveredEntry = null;
        owner.catalogOwner().refreshCatalogIcons();
        if (selectedCatalog >= owner.catalogOwner().catalog().size()) selectedCatalog = -1;

        blur.beginFrame();
        drawPanel(matrix, left, top, panelWidth, panelHeight);
        MenuStyle.separator(matrix, left, top + HEADER_HEIGHT, panelWidth, false);
        drawHeader(matrix, mouseX, mouseY, accent);
        drawInventory(context, matrix, mouseX, mouseY, accent);
        drawCatalog(context, matrix, mouseX, mouseY, accent);
        drawFooter(matrix, mouseX, mouseY, accent);

        context.drawDeferredElements();
        FontRenderer.flushQueuedText(context);
        if (hoveredEntry != null && !closing) drawTooltip(context, matrix, mouseX, mouseY);
    }

    private void drawHeader(MatrixStack matrix, int mouseX, int mouseY, int accent) {
        MenuStyle.separator(matrix, left + 51.0F, top + 11.0F, 18.0F, true);

        FontRenderer logo = Fonts.getMenuSize(23, Fonts.Type.COMBINED_ICONS);
        FontRenderer title = MenuStyle.medium(13);
        FontRenderer small = MenuStyle.medium(10);
        drawCenteredText(matrix, logo, LOGO_ICON, left + 15.0F, top + 8.0F, 24.0F, 24.0F, accent);
        drawLeftText(matrix, title, tr("Раскладка инвентаря", "Inventory layout"), left + 62.0F, top + 9.0F, 24.0F, TEXT);

        for (int index = 0; index < 3; index++) {
            float x = left + 356.0F + index * 91.0F;
            boolean active = owner.activePreset() == index;
            drawButton(matrix, x, top + 9.0F, 82.0F, 24.0F, active,
                    inside(mouseX, mouseY, x, top + 9.0F, 82.0F, 24.0F), accent);
            drawCenteredText(matrix, small, tr("Инвентарь ", "Inventory ") + (index + 1),
                    x, top + 9.0F, 82.0F, 24.0F, active ? TEXT : MUTED);
        }
    }

    private void drawInventory(DrawContext context, MatrixStack matrix,
                               int mouseX, int mouseY, int accent) {
        float gridX = left + 20.0F;
        float gridY = top + 78.0F;
        drawSectionFrame(matrix, left + 14.0F, top + 49.0F, 278.0F, 163.0F, accent);
        drawLabelFrame(matrix, gridX - 5.0F, top + 50.0F, 240.0F, 22.0F, accent);
        FontRenderer section = MenuStyle.medium(11);
        FontRenderer small = MenuStyle.medium(10);
        drawLeftText(matrix, section, tr("Раскладка инвентаря", "Inventory layout"), gridX, top + 50.0F, 22.0F, TEXT);

        for (int visual = 0; visual < InventoryManager.INVENTORY_SIZE; visual++) {
            int row = visual / 9;
            int column = visual % 9;
            float x = gridX + column * (SLOT + GAP);
            float y = gridY + row * (SLOT + GAP) + (row == 3 ? 9.0F : 0.0F);
            int inventoryIndex = visualToInventory(visual);
            boolean hovered = inside(mouseX, mouseY, x, y, SLOT, SLOT);
            boolean selected = inventoryIndex == selectedInventory;
            drawButton(matrix, x, y, SLOT, SLOT, selected, hovered, accent);

            InventoryManager.LayoutSlot desired = layout.get(inventoryIndex);
            AutoInventory.Entry entry = owner.entry(desired);
            if (entry != null) {
                context.drawItem(owner.catalogOwner().iconStack(entry),
                        Math.round(x + 4.0F), Math.round(y + 4.0F), 210);
                if (desired.count() > 1) {
                    String count = String.valueOf(desired.count());
                    FontRenderer countFont = MenuStyle.medium(9);
                    FontRenderer.TextBounds bounds = countFont.getStringBounds(count);
                    countFont.drawString(matrix, count, x + SLOT - 2.0F - bounds.width() - bounds.x(),
                            y + SLOT - 2.0F - bounds.height() - bounds.y(), TEXT);
                }
            }
        }

        MenuStyle.separator(matrix, gridX, gridY + 85.0F, 9 * (SLOT + GAP) - GAP, false);
        drawLeftText(matrix, small, tr("Хотбар", "Hotbar"), gridX, gridY + 117.0F, 15.0F, MUTED);
    }

    private void drawCatalog(DrawContext context, MatrixStack matrix,
                             int mouseX, int mouseY, int accent) {
        float x0 = left + 342.0F;
        float y0 = top + 78.0F;
        drawSectionFrame(matrix, left + 328.0F, top + 49.0F, 252.0F, 157.0F, accent);
        drawLabelFrame(matrix, x0 - 5.0F, top + 50.0F, 118.0F, 22.0F, accent);
        drawLabelFrame(matrix, x0 + 198.0F, top + 50.0F, 32.0F, 22.0F, accent);
        List<AutoInventory.Entry> entries = owner.catalogOwner().catalog();
        int pages = Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.min(page, pages - 1);
        FontRenderer section = MenuStyle.medium(11);
        FontRenderer small = MenuStyle.medium(10);
        drawLeftText(matrix, section, tr("Предметы сета", "Set items"), x0, top + 50.0F, 22.0F, TEXT);
        drawCenteredText(matrix, small, (page + 1) + "/" + pages, x0 + 198.0F, top + 50.0F, 32.0F, 22.0F, MUTED);

        int start = page * PAGE_SIZE;
        int end = Math.min(entries.size(), start + PAGE_SIZE);
        for (int index = start; index < end; index++) {
            int local = index - start;
            float x = x0 + (local % CATALOG_COLUMNS) * (SLOT + GAP);
            float y = y0 + (local / CATALOG_COLUMNS) * (SLOT + GAP);
            boolean hovered = inside(mouseX, mouseY, x, y, SLOT, SLOT);
            boolean selected = selectedCatalog == index;
            drawButton(matrix, x, y, SLOT, SLOT, selected, hovered, accent);
            context.drawItem(owner.catalogOwner().iconStack(entries.get(index)),
                    Math.round(x + 4.0F), Math.round(y + 4.0F), 210);
            if (hovered) hoveredEntry = entries.get(index);
        }

        drawButton(matrix, x0, y0 + 143.0F, 42.0F, 23.0F, false,
                inside(mouseX, mouseY, x0, y0 + 143.0F, 42.0F, 23.0F), accent);
        drawButton(matrix, x0 + 180.0F, y0 + 143.0F, 42.0F, 23.0F, false,
                inside(mouseX, mouseY, x0 + 180.0F, y0 + 143.0F, 42.0F, 23.0F), accent);
        drawChevron(matrix, x0 + 21.0F, y0 + 154.5F, false, TEXT);
        drawChevron(matrix, x0 + 201.0F, y0 + 154.5F, true, TEXT);

        AutoInventory.Entry selected = selectedCatalog < 0 || selectedCatalog >= entries.size()
                ? null : entries.get(selectedCatalog);
        String selectedName = selected == null ? tr("Выберите предмет", "Select an item") : selected.name();
        FontRenderer navigation = MenuStyle.medium(11);
        drawLabelFrame(matrix, x0 + 48.0F, y0 + 142.0F, 126.0F, 25.0F, accent);
        drawCenteredText(matrix, navigation, ellipsis(selectedName, navigation, 116.0F),
                x0 + 48.0F, y0 + 142.0F, 126.0F, 25.0F, selected == null ? MUTED : TEXT);
        drawLabelFrame(matrix, x0 - 4.0F, y0 + 175.0F, 230.0F, 25.0F, accent);
        drawCenteredText(matrix, small, tr("ЛКМ — положить  •  ПКМ — очистить", "LMB — assign  •  RMB — clear"),
                x0 - 4.0F, y0 + 175.0F, 230.0F, 25.0F, MUTED);
    }

    private void drawFooter(MatrixStack matrix, int mouseX, int mouseY, int accent) {
        float y = top + panelHeight - 39.0F;
        float saveX = left + 216.0F;
        float captureX = left + 342.0F;
        float applyX = left + 474.0F;
        drawButton(matrix, saveX, y, 116.0F, 26.0F, false,
                inside(mouseX, mouseY, saveX, y, 116.0F, 26.0F), accent);
        drawButton(matrix, captureX, y, 122.0F, 26.0F, false,
                inside(mouseX, mouseY, captureX, y, 122.0F, 26.0F), accent);
        drawButton(matrix, applyX, y, 158.0F, 26.0F, false,
                inside(mouseX, mouseY, applyX, y, 158.0F, 26.0F), accent);
        FontRenderer font = MenuStyle.medium(11);
        drawCenteredText(matrix, font, tr("Сохранить пресет", "Save preset"), saveX, y, 116.0F, 26.0F, TEXT);
        drawCenteredText(matrix, font, tr("Снять текущую", "Capture layout"), captureX, y, 122.0F, 26.0F, TEXT);
        drawCenteredText(matrix, font, tr("Сохранить и разложить", "Save and apply"), applyX, y, 158.0F, 26.0F, TEXT);
    }

    private void drawButton(MatrixStack matrix, float x, float y, float w, float h,
                            boolean active, boolean hovered, int accent) {
        long key = (long) Float.floatToIntBits(x - left) << 32 | Float.floatToIntBits(y - top) & 0xffffffffL;
        float hover = MathUtil.interpolateSmooth(MenuStyle.BUTTON_HOVER_SMOOTH,
                buttonHover.getOrDefault(key, 0.0F), hovered && !closing ? 1.0F : 0.0F);
        buttonHover.put(key, hover);
        float target = active ? 1.0F : 0.0F;
        float selected = MathUtil.interpolateSmooth(MenuStyle.CHIP_SELECTION_SMOOTH,
                selectionAnimation.getOrDefault(key, target), target);
        selectionAnimation.put(key, selected);
        drawImmediateRect(matrix, x, y, w, h, 6.0F, 0.2F, MenuStyle.moduleBackground());
        float highlight = selected * 0.26F + hover * 0.10F * (1.0F - selected);
        if (highlight > 0.001F) {
            drawImmediateRect(matrix, x, y, w, h, 6.0F, 0.2F, ColorUtil.multAlpha(accent, highlight));
        }
    }

    private void drawSectionFrame(MatrixStack matrix, float x, float y, float w, float h, int accent) {
        drawImmediateRect(matrix, x, y, w, h, 9.0F, 0.2F, MenuStyle.moduleBackground());
    }

    private void drawLabelFrame(MatrixStack matrix, float x, float y, float w, float h, int accent) {
        drawImmediateRect(matrix, x, y, w, h, 7.0F, 0.2F, MenuStyle.cardHover());
    }

    private void drawChevron(MatrixStack matrix, float x, float y, boolean right, int color) {
        FontRenderer font = MenuStyle.medium(11);
        drawCenteredText(matrix, font, right ? ">" : "<", x - 9.0F, y - 9.0F, 18.0F, 18.0F, color);
    }

    private void drawCenteredText(MatrixStack matrix, FontRenderer font, String text,
                                  float x, float y, float w, float h, int color) {
        FontRenderer.TextBounds bounds = font.getStringBounds(text);
        font.drawString(matrix, text, x + (w - bounds.width()) / 2.0F - bounds.x(),
                y + (h - bounds.height()) / 2.0F - bounds.y(), color);
    }

    private String tr(String ru, String en) {
        return MenuDescriptionLocalizer.isRussian() ? ru : en;
    }

    private void drawLeftText(MatrixStack matrix, FontRenderer font, String text, float x, float y, float h, int color) {
        FontRenderer.TextBounds bounds = font.getStringBounds(text);
        font.drawString(matrix, text, x - bounds.x(), y + (h - bounds.height()) / 2.0F - bounds.y(), color);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closing) return true;
        double mx = toVirtualX(click.x());
        double my = toVirtualY(click.y());
        int button = click.buttonInfo().button();

        for (int index = 0; index < 3; index++) {
            float x = left + 356.0F + index * 91.0F;
            if (button == 0 && inside(mx, my, x, top + 9.0F, 82.0F, 24.0F)) {
                owner.saveLayout(layout);
                owner.selectPreset(index);
                layout = new ArrayList<>(owner.readLayout());
                selectedInventory = -1;
                return true;
            }
        }

        float gridX = left + 20.0F;
        float gridY = top + 78.0F;
        for (int visual = 0; visual < InventoryManager.INVENTORY_SIZE; visual++) {
            int row = visual / 9;
            float x = gridX + (visual % 9) * (SLOT + GAP);
            float y = gridY + row * (SLOT + GAP) + (row == 3 ? 9.0F : 0.0F);
            if (!inside(mx, my, x, y, SLOT, SLOT)) continue;
            int inventoryIndex = visualToInventory(visual);
            selectedInventory = inventoryIndex;
            if (button == 1) layout.set(inventoryIndex, null);
            else if (button == 0 && selectedCatalog >= 0 && selectedCatalog < owner.catalogOwner().catalog().size()) {
                AutoInventory.Entry entry = owner.catalogOwner().catalog().get(selectedCatalog);
                layout.set(inventoryIndex, new InventoryManager.LayoutSlot(
                        selectedCatalog, Math.max(1, owner.catalogOwner().target(entry.name()))));
            }
            owner.saveLayout(layout);
            return true;
        }

        float x0 = left + 342.0F;
        float y0 = top + 78.0F;
        List<AutoInventory.Entry> entries = owner.catalogOwner().catalog();
        int start = page * PAGE_SIZE;
        int end = Math.min(entries.size(), start + PAGE_SIZE);
        for (int index = start; index < end; index++) {
            int local = index - start;
            float x = x0 + (local % CATALOG_COLUMNS) * (SLOT + GAP);
            float y = y0 + (local / CATALOG_COLUMNS) * (SLOT + GAP);
            if (button == 0 && inside(mx, my, x, y, SLOT, SLOT)) {
                selectedCatalog = index;
                return true;
            }
        }
        int pages = Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        if (button == 0 && inside(mx, my, x0, y0 + 143.0F, 42.0F, 23.0F)) {
            page = Math.max(0, page - 1);
            return true;
        }
        if (button == 0 && inside(mx, my, x0 + 180.0F, y0 + 143.0F, 42.0F, 23.0F)) {
            page = Math.min(pages - 1, page + 1);
            return true;
        }

        float footerY = top + panelHeight - 39.0F;
        if (button == 0 && inside(mx, my, left + 216.0F, footerY, 116.0F, 26.0F)) {
            close();
            return true;
        }
        if (button == 0 && inside(mx, my, left + 342.0F, footerY, 122.0F, 26.0F)) {
            captureCurrentInventory();
            owner.saveLayout(layout);
            return true;
        }
        if (button == 0 && inside(mx, my, left + 474.0F, footerY, 158.0F, 26.0F)) {
            owner.saveLayout(layout);
            owner.applyActiveLayout();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    private void captureCurrentInventory() {
        if (client == null || client.player == null) return;
        for (int inventoryIndex = 0; inventoryIndex < InventoryManager.INVENTORY_SIZE; inventoryIndex++) {
            ItemStack stack = client.player.getInventory().getStack(inventoryIndex);
            InventoryManager.LayoutSlot found = null;
            for (int catalogIndex = 0; catalogIndex < owner.catalogOwner().catalog().size(); catalogIndex++) {
                AutoInventory.Entry entry = owner.catalogOwner().catalog().get(catalogIndex);
                if (owner.catalogOwner().matches(entry, stack)) {
                    found = new InventoryManager.LayoutSlot(catalogIndex, stack.getCount());
                    break;
                }
            }
            layout.set(inventoryIndex, found);
        }
    }

    private int visualToInventory(int visual) {
        int row = visual / 9;
        return row == 3 ? visual - 27 : visual + 9;
    }

    private void drawTooltip(DrawContext context, MatrixStack matrix, int mouseX, int mouseY) {
        FontRenderer font = MenuStyle.medium(10);
        float tooltipW = Math.min(250.0F, font.getStringWidth(hoveredEntry.name()) + 14.0F);
        float x = Math.min(mouseX + 10.0F, virtualWidth() - tooltipW - 5.0F);
        float y = Math.min(mouseY + 9.0F, virtualHeight() - 23.0F);
        drawImmediateRect(matrix, x, y, tooltipW, 20.0F, 5.0F, 0.3F, Hud.getInstance().themePanelColor());
        drawLeftText(matrix, font, ellipsis(hoveredEntry.name(), font, tooltipW - 12.0F), x + 7.0F, y, 20.0F, TEXT);
        FontRenderer.flushQueuedText(context);
    }

    private void drawPanel(MatrixStack matrix, float x, float y, float w, float h) {
        boolean oldHud = Render2DUtil.isHudDecorationActive();
        boolean oldGui = Render2DUtil.isGuiDecorationActive();
        Render2DUtil.setHudDecorationActive(true);
        Render2DUtil.setGuiDecorationActive(true);
        try {
            blur.setLiveMode(false);
            blur.setColorlessMode(true);
            blur.setStyledBlurRadius(48.0F);
            MenuStyle.shadow(matrix, x, y, w, h, 12.0F);
            blur.render(ShapeProperties.create(matrix, x, y, w, h)
                    .round(12.0F).softness(5.0F).thickness(0.0F).quality(50)
                    .outlineColor(0x00000000).color(MenuStyle.surface()).build());
        } finally {
            blur.setLiveMode(false);
            blur.setColorlessMode(false);
            blur.resetStyledBlurRadius();
            Render2DUtil.setHudDecorationActive(oldHud);
            Render2DUtil.setGuiDecorationActive(oldGui);
        }
        drawImmediateRect(matrix, x, y, w, h, 12.0F, 0.2F, MenuStyle.surface());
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

    private float guiAlpha() {
        float t = MathHelper.clamp((System.currentTimeMillis() - (closing ? closedAt : openedAt))
                / (float) (closing ? CLOSE_TIME : OPEN_TIME), 0.0F, 1.0F);
        float eased = t * t * (3.0F - 2.0F * t);
        return closing ? closeStartAlpha * (1.0F - eased) : eased;
    }

    @Override
    public void tick() {
        if (closing && System.currentTimeMillis() - closedAt >= CLOSE_TIME) mc.setScreen(parent);
        super.tick();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE || input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return closing || super.keyPressed(input);
    }

    private float virtualWidth() {
        return width / displayScale;
    }

    private float virtualHeight() {
        return height / displayScale;
    }

    private int toVirtualX(double x) {
        return (int) Math.round(x / displayScale);
    }

    private int toVirtualY(double y) {
        return (int) Math.round(y / displayScale);
    }

    private String ellipsis(String value, FontRenderer font, float maxWidth) {
        if (font.getStringWidth(value) <= maxWidth) return value;
        String result = value;
        while (result.length() > 1 && font.getStringWidth(result + "…") > maxWidth) {
            result = result.substring(0, result.length() - 1);
        }
        return result + "…";
    }

    private static boolean inside(double mx, double my, double x, double y, double w, double h) {
        return mx >= x && my >= y && mx <= x + w && my <= y + h;
    }

    @Override
    public void close() {
        if (closing) return;
        owner.saveLayout(layout);
        closeStartAlpha = guiAlpha();
        closedAt = System.currentTimeMillis();
        closing = true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
