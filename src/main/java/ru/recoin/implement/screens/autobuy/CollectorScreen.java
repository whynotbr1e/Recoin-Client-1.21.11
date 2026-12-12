package ru.recoin.implement.screens.autobuy;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.features.draggables.HudKit;
import ru.recoin.implement.features.draggables.HudStyle;
import ru.recoin.implement.features.modules.misc.Collector;
import ru.recoin.implement.features.modules.misc.collector.CollectorItem;
import ru.recoin.implement.features.modules.misc.collector.CollectorLoadouts;
import ru.recoin.implement.features.modules.misc.collector.CollectorLoadouts.Loadout;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CollectorScreen extends Screen {
    private static final int WIDTH = 720, HEIGHT = 450;
    private static final int TEXT = 0xffe6e7e8, SUBTEXT = 0xffa2a3a6, MUTED = 0xff85868c;
    private static final int LINE = 0xff242527, SURFACE = 0xff17191d, SLOT = 0xff151618;
    private static final int BLUE = 0xff416fec, BLUE_END = 0xff304bb9;
    private static final int CATALOG_COLUMNS = 7, CATALOG_ROWS = 8;
    private static final float INVENTORY_X = 358.5f, INVENTORY_Y = 112.5f, INVENTORY_STEP_X = 36, INVENTORY_STEP_Y = 27.5f;
    private static final List<String> RECOMMENDED = List.of("Тотем бессмертия", "Перка", "Золотое яблоко", "Фейерверк", "Элитры");
    private final Collector owner;
    private final Screen parent;
    private final Map<String, CollectorItem> catalog = new LinkedHashMap<>();
    private final Map<String, Integer> draft = new LinkedHashMap<>();
    private final Map<Loadout, Long> quotes = new HashMap<>();
    private final List<Loadout> saved = new ArrayList<>();
    private final List<Action> actions = new ArrayList<>();
    private TextFieldWidget itemSearch, setName, setSearch;
    private TextFieldWidget focused;
    private CollectorItem selected;
    private CollectorItem dragItem;
    private CollectorItem hovered;
    private CollectorItem hoveredDraftItem;
    private boolean dragged;
    private boolean showFilters;
    private boolean filtersDirty;
    private boolean loadFailed;
    private int category, itemRow, savedOffset, quantity = 1;
    private float mouseX, mouseY;
    private String message = "Черновик";

    public CollectorScreen(Collector owner, Screen parent) {
        super(Text.literal("Collector"));
        this.owner = owner;
        this.parent = parent;
        owner.items().forEach(item -> catalog.put(item.name(), item));
        selected = catalog.get("Явная пыль");
        if (selected == null) selected = owner.items().getFirst();
        owner.items().stream().filter(CollectorItem::enabled).limit(40)
                .forEach(item -> draft.put(item.name(), item.target()));
        quantity = draft.getOrDefault(selected.name(), selected.target());
        try {
            saved.addAll(CollectorLoadouts.read());
        } catch (IOException failure) {
            loadFailed = true;
            message = "Не удалось прочитать сохранённые сборки";
        }
    }

    @Override
    protected void init() {
        String oldItemSearch = itemSearch == null ? "" : itemSearch.getText();
        String oldSetName = setName == null ? "Моя сборка" : setName.getText();
        String oldSetSearch = setSearch == null ? "" : setSearch.getText();
        itemSearch = field(29, 87, 129, "Поиск предметов", oldItemSearch);
        setName = field(190, 112, 141, "Название сборки", oldSetName);
        setSearch = field(500, 273, 112, "Найти сборку", oldSetSearch);
        itemSearch.setChangedListener(value -> itemRow = 0);
        setSearch.setChangedListener(value -> savedOffset = 0);
        focused = null;
    }

    private TextFieldWidget field(int x, int y, int width, String hint, String initial) {
        var widget = new TextFieldWidget(textRenderer, x + 5, y + 2, width - 10, 14, Text.literal(hint));
        widget.setDrawsBackground(false);
        widget.setMaxLength(48);
        widget.setPlaceholder(Text.literal(hint));
        widget.setText(initial);
        return widget;
    }

    @Override
    public void render(DrawContext context, int pointerX, int pointerY, float delta) {
        mouseX = localX(pointerX);
        mouseY = localY(pointerY);
        actions.clear();
        hovered = null;
        hoveredDraftItem = null;
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        context.getMatrices().pushMatrix();
        try {
            var background = MatrixStackCompat.from(context.getMatrices());
            HudStyle.rect(background, 0, 0, width, height, 0, 0x88090b12);
            context.drawDeferredElements();
            GuiRenderFlusher.flush();
            context.getMatrices().translate(left(), top());
            context.getMatrices().scale(scale(), scale());
            MatrixStack m = MatrixStackCompat.from(context.getMatrices());
            panel(m, 10, 10, 700, 430, 0xff111213);
            header(context, m);
            drawCatalog(context, m);
            drawEditor(context, m);
            drawSaved(context, m);
            if (showFilters) drawFilters(m);
            else if (!dragged && hovered != null) drawItemHint(m);
            Render2DUtil.onRender(context);
        } finally {
            context.getMatrices().popMatrix();
            Render2DUtil.setQueuedShapeActive(false);
            Render2DUtil.setActiveContext(null);
        }
        if (dragged && dragItem != null) {
            context.drawItem(previewIcon(dragItem), pointerX - 8, pointerY - 8);
        }
    }

    private void header(DrawContext context, MatrixStack m) {
        frame(m, 21, 20, 22, 22, 4, 0xff24203c, 0xff383158);
        HudKit.iconCenter(context, HudKit.LOGO, 32, 31, 15, 0xffaea0ff);
        title(m, "Collector", 50, 22, 100);
        small(m, "Закупка инвентаря", 50, 35, 108);
        title(m, "Все сборки", 179, 22, 250);
        small(m, "Создавайте наборы и запускайте сбор на аукционе.", 179, 35, 335);
        frame(m, 608.5f, 22.5f, 57.5f, 17, 4, 0xff181a1b, LINE);
        HudStyle.rect(m, 615, 30, 2, 2, 1, 0xff60d4a1);
        small(m, "SpookyTime", 621, 27, 44);
        frame(m, 672, 22.5f, 20, 17, 4, 0xff191b1d, LINE);
        center(m, "×", 682, 22.5f, 17, MUTED);
        addAction(672, 22.5f, 20, 17, this::close);
        divider(m, 10.5f, 52, 699, 0.5f);
        divider(m, 166.5f, 52.5f, 0.5f, 387);
    }

    private void drawCatalog(DrawContext context, MatrixStack m) {
        title(m, "Добавление предметов", 29, 70, 118);
        small(m, Integer.toString(catalog.size()), 148, 72, 12);
        drawField(m, itemSearch, 29, 87, 129, "Поиск предметов");
        tab(m, 29, 112, 24, "Все", 0);
        tab(m, 56, 112, 39.5f, "Сферы", 1);
        tab(m, 98.5f, 112, 59.5f, "Талисманы", 2);

        List<CollectorItem> filtered = filteredItems();
        int first = Math.min(itemRow, maxItemRow(filtered.size())) * CATALOG_COLUMNS;
        for (int i = first; i < Math.min(filtered.size(), first + CATALOG_COLUMNS * CATALOG_ROWS); i++) {
            int offset = i - first;
            CollectorItem item = filtered.get(i);
            float x = 29 + offset % CATALOG_COLUMNS * 18.5f;
            int y = 137 + offset / CATALOG_COLUMNS * 21;
            drawSlot(context, m, item, x, y, 17, 18, 3, 11, 1, item == selected);
            if (!showFilters && inside(x, y, 17, 18)) hovered = item;
            addAction(x, y, 17, 18, () -> select(item, true));
        }
        divider(m, 29, 312.5f, 129, 0.5f);
        drawIcon(context, selected, 31, 321.5f, 14);
        title(m, displayName(selected), 51, 322, 106);
        small(m, "В инвентаре: " + owner.countInInventory(selected), 51, 333, 106);
        small(m, "Количество", 29, 350, 73);
        frame(m, 115.5f, 342.5f, 42.5f, 16, 3, SLOT, LINE);
        center(m, "−", 123.5f, 342, 16, MUTED);
        center(m, Integer.toString(quantity), 136.5f, 342, 16, TEXT);
        center(m, "+", 150, 342, 16, 0xff9cbcff);
        addAction(115.5f, 342.5f, 15, 16, () -> changeQuantity(-1));
        addAction(143, 342.5f, 15, 16, () -> changeQuantity(1));
        button(m, 29, 365.5f, 129, 18, "+  Добавить в сборку", false, () -> add(selected));
        if (selected.filters().stream().anyMatch(filter -> !filter.excluded())) {
            button(m, 29, 390, 129, 17, "Фильтры предмета", false, () -> showFilters = true);
        }
    }

    private void drawEditor(DrawContext context, MatrixStack m) {
        gradientPanel(m, 179, 66.5f, 513, 195);
        title(m, "Создать сборку", 190, 75, 230);
        small(m, "Дайте набору имя и добавьте нужные предметы.", 190, 87, 255);
        right(m, draft.size() + " из 40 ячеек занято", 681, 82);
        divider(m, 190, 93.5f, 491, 0.5f);
        small(m, "Название", 190, 105, 141);
        drawField(m, setName, 190, 112, 141, "Название сборки");
        small(m, "Броня", 190, 143, 142);
        List<CollectorItem> armor = draft.keySet().stream().map(catalog::get)
                .filter(CollectorScreen::isArmor).limit(4).toList();
        for (int i = 0; i < 4; i++) {
            CollectorItem item = i < armor.size() ? armor.get(i) : null;
            float x = 190 + i * 29.5f;
            drawSlot(context, m, item, x, 151, 25.5f, 25, 4, 16.5f, item == null ? 1 : draft.get(item.name()), selected == item);
            registerDraftSlot(item, x, 151, 25.5f, 25);
        }
        small(m, "Рекомендуемые предметы", 190, 182, 146);
        for (int i = 0; i < RECOMMENDED.size(); i++) {
            CollectorItem item = catalog.get(RECOMMENDED.get(i));
            float x = 190 + i * 26.5f;
            drawSlot(context, m, item, x, 197.5f, 22.5f, 22, 4, 13.5f, 1, false);
            if (item != null) {
                if (inside(x, 197.5f, 22.5f, 22)) hovered = item;
                addAction(x, 197.5f, 22.5f, 22, () -> {
                    select(item, false);
                    add(item);
                });
            }
        }
        divider(m, 345, 101.5f, 0.5f, 123);
        small(m, "Инвентарь", 359, 103, 140);
        right(m, "Перетащите предмет из каталога", 681, 103);
        List<CollectorItem> inventory = draft.keySet().stream().map(catalog::get)
                .filter(item -> !armor.contains(item)).toList();
        for (int i = 0; i < 36; i++) {
            CollectorItem item = i < inventory.size() ? inventory.get(i) : null;
            float x = INVENTORY_X + i % 9 * INVENTORY_STEP_X;
            float y = INVENTORY_Y + i / 9 * INVENTORY_STEP_Y;
            drawSlot(context, m, item, x, y, 31.5f, 24, 4, 17, item == null ? 1 : draft.get(item.name()), selected == item);
            registerDraftSlot(item, x, y, 31.5f, 24);
        }
        divider(m, 190, 230, 491, 0.5f);
        small(m, message, 190, 242, 325);
        if (owner.isCollecting()) button(m, 609, 237, 72, 18, "Остановить", true, owner::stop);
        else button(m, 609, 237, 72, 18, "Сохранить сборку", true, this::saveDraft);
    }

    private void registerDraftSlot(CollectorItem item, float x, float y, float width, float height) {
        if (item == null) return;
        if (inside(x, y, width, height)) {
            hovered = item;
            hoveredDraftItem = item;
        }
        addAction(x, y, width, height, () -> select(item, false));
    }

    private void drawSaved(DrawContext context, MatrixStack m) {
        title(m, "Ваши сборки", 179, 272, 300);
        small(m, "Откройте сохранённый набор, чтобы изменить предметы или начать сбор.", 179, 286, 315);
        drawField(m, setSearch, 500.5f, 273.5f, 112, "Найти сборку");
        button(m, 618.5f, 273.5f, 73.5f, 18, "+  Новая сборка", false, this::newDraft);
        List<Loadout> visible = filteredLoadouts();
        int first = Math.min(savedOffset, Math.max(0, visible.size() - 3));
        for (int i = first; i < Math.min(first + 3, visible.size()); i++) {
            drawCard(context, m, visible.get(i), 179 + (i - first) * 173);
        }
        if (visible.size() > 3) {
            button(m, 659, 431, 14, 9, "‹", false, () -> changeSavedOffset(-1));
            button(m, 677, 431, 14, 9, "›", false, () -> changeSavedOffset(1));
        }
    }

    private void drawCard(DrawContext context, MatrixStack m, Loadout loadout, int x) {
        gradientPanel(m, x, 298, 167, 125);
        title(m, loadout.name(), x + 9, 305, 149);
        boolean preset = CollectorLoadouts.builtIns().contains(loadout);
        List<CollectorItem> items = loadout.resolve(catalog);
        small(m, (preset ? "От Recoin · " : "") + items.size() + " / 40 ячеек", x + 9, 319, 149);
        int shown = Math.min(7, items.size());
        for (int i = 0; i < shown; i++) {
            CollectorItem item = items.get(i);
            int sx = x + 9 + i * 19;
            float sy = 334.5f;
            drawSlot(context, m, item, sx, sy, 16.5f, 16.5f, 3, 11.5f, item.target(), false);
            if (inside(sx, sy, 16.5f, 16.5f)) hovered = item;
        }
        if (items.size() > shown) center(m, "+" + (items.size() - shown), x + 150, 334, 17, TEXT);
        divider(m, x + 9, 360.5f, 149, 0.5f);
        small(m, "Стоимость набора", x + 9, 366, 78);
        Long price = quotes.get(loadout);
        right(m, price == null ? "Не рассчитана" : price == 0 ? "Нет цены" : String.format("%,d", price), x + 158, 366);
        button(m, x + 9, 380, 67, 18, "Рассчитать цену", false, () -> {
            if (owner.isCollecting()) return;
            owner.quote(items, result -> {
                quotes.put(loadout, result);
                if (client != null && client.currentScreen == null) client.setScreen(this);
            });
            message = owner.status();
        });
        divider(m, x + 9, 401.5f, 149, 0.5f);
        center(m, "Открыть", x + 25, 405, 18, SUBTEXT);
        addAction(x + 9, 405, 50, 18, () -> open(loadout));
        button(m, x + 95, 405, 63, 18, "Начать сбор", true, () -> {
            owner.start(items);
            message = owner.status();
        });
    }

    private void drawFilters(MatrixStack m) {
        actions.clear();
        HudStyle.rect(m, 10, 10, 700, 430, 5, 0xc5090b12);
        panel(m, 251, 126, 218, 198, 0xff1b1d21);
        title(m, displayName(selected), 264, 138, 165);
        button(m, 438, 135, 18, 17, "×", false, () -> showFilters = false);
        small(m, "Фильтры при закупке", 264, 156, 188);
        int y = 171;
        for (CollectorItem.Filter filter : selected.filters()) {
            if (filter.excluded()) continue;
            small(m, filter.label(), 264, y + 3, 104);
            if (filter.hasLevel()) {
                button(m, 368, y, 14, 15, "−", false, () -> updateFilter(filter, -1));
                center(m, Integer.toString(filter.level()), 389, y, 15, TEXT);
                button(m, 397, y, 14, 15, "+", false, () -> updateFilter(filter, 1));
            }
            button(m, 418, y, 38, 15, filter.enabled() ? "Вкл" : "Выкл", filter.enabled(), () -> {
                filter.setEnabled(!filter.enabled());
                filtersDirty = true;
            });
            y += 17;
        }
    }

    private void updateFilter(CollectorItem.Filter filter, int delta) {
        filter.setLevel(filter.level() + delta);
        filtersDirty = true;
    }

    private void drawSlot(DrawContext context, MatrixStack m, CollectorItem item, float x, float y, float w, float h,
                          float radius, float iconSize, int count, boolean active) {
        frame(m, x, y, w, h, radius, item != null && w >= 25 ? 0xff1b1e20 : SLOT, active ? 0xff668aea : LINE);
        if (active) HudStyle.verticalGradient(m, x + 0.5f, y + 0.5f, w - 1, h - 1, radius - 0.5f, 0xff26395f, 0xff1b263f);
        if (item == null) {
            HudStyle.rect(m, x + w / 2f - 2.25f, y + h / 2f - 0.3f, 4.5f, 0.6f, 0, 0xff3a465f);
            HudStyle.rect(m, x + w / 2f - 0.3f, y + h / 2f - 2.25f, 0.6f, 4.5f, 0, 0xff3a465f);
            return;
        }
        drawIcon(context, item, x + (w - iconSize) / 2, y + (h - iconSize) / 2, iconSize);
        if (count > 1) {
            HudStyle.rect(m, x + w - 10, y + h - 7, 9, 6, 2, 0xff101112);
            center(m, Integer.toString(count), x + w - 5.5f, y + h - 7, 6, TEXT);
        }
    }

    private static void drawIcon(DrawContext context, CollectorItem item, float x, float y, float size) {
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(size / 16, size / 16);
        context.drawItem(previewIcon(item), 0, 0);
        matrices.popMatrix();
    }

    private void drawField(MatrixStack m, TextFieldWidget field, float x, float y, int w, String placeholder) {
        frame(m, x, y, w, 18, 4, 0xff191b1d, focused == field ? 0xff4563a7 : LINE);
        var font = HudStyle.small(11);
        String text = field.getText();
        int start = visibleStart(field, w - 12);
        String visible = font.trimToWidth(text.substring(start), w - 12);
        int cursor = Math.clamp(field.getCursor() - start, 0, visible.length());
        float cursorX = x + 6 + HudStyle.textWidth(font, visible.substring(0, cursor));
        if (focused == field && !field.getSelectedText().isEmpty()) {
            String selection = field.getSelectedText();
            int other = text.startsWith(selection, field.getCursor())
                    ? cursor + selection.length() : cursor - selection.length();
            other = Math.clamp(other, 0, visible.length());
            float selectionX = x + 6 + HudStyle.textWidth(font, visible.substring(0, other));
            HudStyle.rect(m, Math.min(cursorX, selectionX), y + 4, Math.abs(cursorX - selectionX), 10, 1, 0xff344a78);
        }
        HudStyle.text(m, font, text.isEmpty() ? placeholder : visible, x + 6, y, 18, text.isEmpty() ? MUTED : TEXT);
        if (focused == field && System.currentTimeMillis() / 500 % 2 == 0) {
            HudStyle.rect(m, cursorX, y + 4, 0.75f, 10, 0, 0xff9cbcff);
        }
    }

    private int visibleStart(TextFieldWidget field, int width) {
        if (focused != field) return 0;
        var font = HudStyle.small(11);
        String prefix = field.getText().substring(0, field.getCursor());
        int start = 0;
        while (HudStyle.textWidth(font, prefix.substring(start)) > width) start++;
        return start;
    }

    private void drawItemHint(MatrixStack m) {
        String name = displayName(hovered);
        int w = Math.round(HudStyle.textWidth(HudStyle.small(10), name)) + 12;
        int x = Math.clamp((int) mouseX + 8, 12, WIDTH - w - 12);
        int y = Math.clamp((int) mouseY + 9, 12, HEIGHT - 25);
        panel(m, x, y, w, 15, 0xff1d2027);
        small(m, name, x + 6, y + 3, w - 10);
    }

    private static ItemStack previewIcon(CollectorItem item) {
        return switch (item.name()) {
            case "Явная пыль" -> Items.SUGAR.getDefaultStack();
            case "Трапка" -> Items.NETHERITE_SCRAP.getDefaultStack();
            default -> item.icon();
        };
    }

    private void tab(MatrixStack m, float x, float y, float w, String text, int value) {
        boolean active = category == value;
        frame(m, x, y, w, 18, 4, active ? 0xff23355a : 0xff202223, active ? 0xff39578e : LINE);
        if (active) HudStyle.verticalGradient(m, x + 0.5f, y + 0.5f, w - 1, 17, 3.5f, 0xff26395f, 0xff1b263f);
        center(m, text, x + w / 2, y, 18, active ? 0xffb6c7ff : TEXT);
        addAction(x, y, w, 18, () -> {
            category = value;
            itemRow = 0;
        });
    }

    private void button(MatrixStack m, float x, float y, float w, float h, String text, boolean primary, Runnable run) {
        boolean hover = inside(x, y, w, h);
        frame(m, x, y, w, h, 4, hover ? 0xff2a2d34 : 0xff202223, primary ? 0xff557fec : LINE);
        if (primary) {
            HudStyle.verticalGradient(m, x + 0.5f, y + 0.5f, w - 1, h - 1, 3.5f, hover ? 0xff6088ff : BLUE, BLUE_END);
        }
        center(m, text, x + w / 2f, y, h, TEXT);
        addAction(x, y, w, h, run);
    }

    private static void panel(MatrixStack m, int x, int y, int w, int h, int fill) {
        frame(m, x, y, w, h, 4, fill, LINE);
    }

    private static void frame(MatrixStack m, float x, float y, float w, float h, float radius, int fill, int line) {
        HudStyle.outlined(m, x, y, w, h, radius, fill, line, 0.5f);
    }

    private static void gradientPanel(MatrixStack m, float x, float y, float w, float h) {
        frame(m, x, y, w, h, 4, SURFACE, LINE);
        HudStyle.verticalGradient(m, x + 0.5f, y + 0.5f, w - 1, h - 1, 3.5f, 0xff1b1d21, 0xff15171b);
    }

    private static void divider(MatrixStack m, float x, float y, float w, float h) {
        HudStyle.rect(m, x, y, w, h, 0, LINE);
    }

    private static void title(MatrixStack m, String value, int x, int y, int w) {
        var font = HudStyle.title();
        HudStyle.text(m, font, font.trimToWidth(value, w), x, y, 12, TEXT);
    }

    private static void small(MatrixStack m, String value, int x, int y, int w) {
        var font = HudStyle.small(10);
        HudStyle.text(m, font, font.trimToWidth(value, w), x, y, 9, SUBTEXT);
    }

    private static void right(MatrixStack m, String value, int x, int y) {
        var font = HudStyle.small(10);
        HudStyle.text(m, font, value, x - HudStyle.textWidth(font, value), y, 9, MUTED);
    }

    private static void center(MatrixStack m, String value, float x, float y, float h, int color) {
        var font = HudStyle.small(h < 9 ? 8 : 10);
        HudStyle.text(m, font, value, x - HudStyle.textWidth(font, value) / 2, y, h, color);
    }

    private List<CollectorItem> filteredItems() {
        String query = CollectorItem.normalize(itemSearch.getText());
        return catalog.values().stream().filter(item -> category == 0
                        || item.name().startsWith(category == 1 ? "Сфера " : "Талисман "))
                .filter(item -> CollectorItem.normalize(displayName(item)).contains(query)).toList();
    }

    private List<Loadout> filteredLoadouts() {
        String query = CollectorItem.normalize(setSearch.getText());
        return java.util.stream.Stream.concat(CollectorLoadouts.builtIns().stream(), saved.stream())
                .filter(item -> CollectorItem.normalize(item.name()).contains(query)).toList();
    }

    private void select(CollectorItem item, boolean fromCatalog) {
        selected = item;
        quantity = draft.getOrDefault(item.name(), item.target());
        if (fromCatalog) dragItem = item;
    }

    private void changeQuantity(int delta) {
        quantity = Math.clamp(quantity + delta, 1, selected.maxTarget());
        if (draft.containsKey(selected.name())) draft.put(selected.name(), quantity);
    }

    private void add(CollectorItem item) {
        if (draft.containsKey(item.name())) {
            draft.put(item.name(), quantity);
        } else {
            long armorCount = draft.keySet().stream().map(catalog::get).filter(CollectorScreen::isArmor).count();
            if (draft.size() >= 40 || draft.size() - Math.min(armorCount, 4) >= 36
                    && (!isArmor(item) || armorCount >= 4)) {
                message = "В сборке нет свободных ячеек";
                return;
            }
            draft.put(item.name(), quantity);
        }
        message = "Черновик";
    }

    private void newDraft() {
        draft.clear();
        setName.setText("");
        focus(setName);
        message = "Черновик";
    }

    private void open(Loadout loadout) {
        draft.clear();
        loadout.resolve(catalog).forEach(item -> draft.put(item.name(), item.target()));
        setName.setText(loadout.name());
        select(selected, false);
        message = "Сборка открыта для редактирования";
    }

    private void saveDraft() {
        String name = setName.getText().strip();
        if (name.isEmpty() || draft.isEmpty()) {
            message = "Укажите название и добавьте предметы";
            return;
        }
        if (CollectorLoadouts.builtIns().stream().anyMatch(set -> set.name().equalsIgnoreCase(name))) {
            message = "Укажите новое имя для копии пресета Recoin";
            return;
        }
        if (loadFailed) {
            message = "Файл сборок повреждён. Сохранение недоступно";
            return;
        }
        var updated = new ArrayList<>(saved);
        updated.removeIf(set -> set.name().equalsIgnoreCase(name));
        updated.addFirst(new Loadout(name, draft));
        try {
            CollectorLoadouts.save(updated);
            saved.clear();
            saved.addAll(updated);
            savedOffset = 0;
            message = "Сборка сохранена";
        } catch (IOException failure) {
            message = "Не удалось сохранить сборку";
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        mouseX = localX(click.x());
        mouseY = localY(click.y());
        dragItem = null;
        dragged = false;
        if (click.button() == 1 && !showFilters && hoveredDraftItem != null
                && (inInventory() || inside(190, 151, 112, 24))) {
            draft.remove(hoveredDraftItem.name());
            message = "Предмет удалён из сборки";
            return true;
        }
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        if (!showFilters) {
            if (inside(29, 87, 129, 18)) return clickField(itemSearch, click, doubled);
            if (inside(190, 112, 141, 18)) return clickField(setName, click, doubled);
            if (inside(500.5f, 273.5f, 112, 18)) return clickField(setSearch, click, doubled);
        }
        focus(null);
        for (Action action : actions) {
            if (inside(action.x, action.y, action.w, action.h)) {
                action.run.run();
                return true;
            }
        }
        return showFilters || super.mouseClicked(click, doubled);
    }

    private boolean clickField(TextFieldWidget field, Click click, boolean doubled) {
        int width = field == itemSearch ? 129 : field == setName ? 141 : 112;
        float position = mouseX - field.getX() - 1;
        int start = visibleStart(field, width - 12);
        focus(field);
        var font = HudStyle.small(11);
        int end = start;
        String text = field.getText();
        while (end < text.length() && HudStyle.textWidth(font, text.substring(start, end + 1)) <= position) end++;
        if (doubled) {
            field.setCursorToEnd(false);
            field.setSelectionEnd(0);
        } else field.setCursor(end, false);
        return true;
    }

    private void focus(TextFieldWidget field) {
        if (focused != null) focused.setFocused(false);
        focused = field;
        if (focused != null) focused.setFocused(true);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            if (showFilters) { showFilters = false; return true; }
            if (focused != null) { focus(null); return true; }
        }
        return focused != null && focused.keyPressed(input) || super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        return focused != null && focused.charTyped(input) || super.charTyped(input);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragItem != null && click.button() == 0) {
            dragged = true;
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        mouseX = localX(click.x());
        mouseY = localY(click.y());
        if (dragged && dragItem != null && (inInventory() || inside(190, 151, 115, 24) && isArmor(dragItem))) {
            add(dragItem);
        }
        dragItem = null;
        dragged = false;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        mouseX = localX(x);
        mouseY = localY(y);
        if (!showFilters && vertical != 0) {
            int offset = vertical > 0 ? -1 : 1;
            if (inside(29, 137, 129, 171)) {
                itemRow = Math.clamp(itemRow + offset, 0, maxItemRow(filteredItems().size()));
                return true;
            }
            if (inside(179, 298, 513, 132)) {
                changeSavedOffset(offset);
                return true;
            }
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    private void changeSavedOffset(int offset) {
        savedOffset = Math.clamp(savedOffset + offset, 0, Math.max(0, filteredLoadouts().size() - 3));
    }

    private static int maxItemRow(int size) {
        return Math.max(0, Math.ceilDiv(size, CATALOG_COLUMNS) - CATALOG_ROWS);
    }

    private boolean inInventory() { return inside(INVENTORY_X, INVENTORY_Y, 323, 107); }
    private boolean inside(float x, float y, float w, float h) {
        return mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h;
    }

    private void addAction(float x, float y, float w, float h, Runnable run) { actions.add(new Action(x, y, w, h, run)); }
    private float scale() { return Math.min((width - 10f) / WIDTH, (height - 10f) / HEIGHT); }
    private float left() { return (width - WIDTH * scale()) / 2; }
    private float top() { return (height - HEIGHT * scale()) / 2; }
    private float localX(double x) { return ((float) x - left()) / scale(); }
    private float localY(double y) { return ((float) y - top()) / scale(); }

    private static boolean isArmor(CollectorItem item) {
        return item != null && item.item().getDefaultStack().contains(DataComponentTypes.EQUIPPABLE)
                && !item.name().startsWith("Сфера ") && !item.name().equals("Элитры");
    }

    private static String displayName(CollectorItem item) {
        return switch (item.name()) {
            case "Зачарованное золотое яб" -> "Зачарованное золотое яблоко";
            case "Зелье Палладина" -> "Зелье Паладина";
            case "Перка" -> "Эндер-жемчуг";
            default -> item.name();
        };
    }

    @Override public void close() { client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
    @Override public void removed() {
        if (filtersDirty && owner.save()) filtersDirty = false;
    }

    private record Action(float x, float y, float w, float h, Runnable run) {}
}
