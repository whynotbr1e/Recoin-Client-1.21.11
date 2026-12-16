package ru.recoin.implement.screens.autobuy;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.common.util.render.ItemGuiAlpha;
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
    private static final int WIDTH = 764, HEIGHT = 520;
    private static final int TEXT = 0xffdadbdd, SUBTEXT = 0xff75777c, MUTED = 0xff696b70;
    private static final int BACKGROUND = 0xff0f1110, LINE = 0xff1a1b1d, SURFACE = 0xff17191a, SLOT = 0xff1b1d1f;
    private static final int CONTROL = 0xff191b1d, ACCENT = 0xff9098eb;
    private static final int WORLD_DIM = 0x48000000;
    private static final int GRID_X = 10, GRID_Y = 116, GRID_WIDTH = 172, COLUMNS = 6, PITCH = 28;
    private static final int INVENTORY_SLOTS = 36, OFFHAND_SLOT = 40, SLOT_SIZE = 24;
    private static final int HOTBAR_START = 27, HOTBAR_Y = 163;
    private static final List<EquipmentSlot> ARMOR_SLOTS = List.of(
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final List<String> EQUIPMENT_LABELS = List.of("Шлем", "Нагрудник", "Поножи", "Ботинки", "Левая рука");
    private static final String[] TAB_ICONS = {"ALL", HudKit.SWORD, HudKit.SHIELD, HudKit.BACKPACK,
            HudKit.POTION, HudKit.GEM, HudKit.FEATHER};
    private static final String[] TAB_NAMES = {"Все", "Оружие", "Броня", "Еда", "Зелья", "Сферы", "Талисманы"};
    private final Collector owner;
    private final Screen parent;
    private final Map<String, CollectorItem> catalog = new LinkedHashMap<>();
    private final Map<String, Integer> draft = new LinkedHashMap<>();
    private final Map<Integer, String> positions = new LinkedHashMap<>();
    private final Map<Loadout, Long> quotes = new HashMap<>();
    private final List<Loadout> saved = new ArrayList<>();
    private final List<Action> actions = new ArrayList<>();
    private TextFieldWidget itemSearch, setName, setSearch;
    private TextFieldWidget focused;
    private CollectorItem selected;
    private CollectorItem dragItem;
    private CollectorItem hovered;
    private String categoryHint;
    private int dragSource = -1;
    private boolean dragged;
    private boolean showFilters;
    private final Map<String, CollectorItem> original = new LinkedHashMap<>();
    private boolean loadFailed;
    private int category, savedOffset, quantity = 1;
    private final int[] itemRows = new int[TAB_ICONS.length];
    private final Map<String, ItemStack> previews = new HashMap<>();
    private float mouseX, mouseY, dragX, dragY;
    private String message = "Черновик";

    public CollectorScreen(Collector owner, Screen parent) {
        super(Text.literal("Collector"));
        this.owner = owner;
        this.parent = parent;
        owner.items().forEach(item -> original.put(item.name(), item));
        resetCatalog();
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
        itemSearch = field(10, 69, 172, "Поиск предметов", oldItemSearch);
        setName = field(207, 87, 231, "Название сборки", oldSetName);
        setSearch = field(626, 223, 124, "Найти сборку", oldSetSearch);
        itemSearch.setChangedListener(value -> java.util.Arrays.fill(itemRows, 0));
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
        updateDragState();
        actions.clear();
        hovered = null;
        categoryHint = null;
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        context.getMatrices().pushMatrix();
        try {
            var background = MatrixStackCompat.from(context.getMatrices());
            HudStyle.rect(background, 0, 0, width, height, 0, WORLD_DIM);
            context.drawDeferredElements();
            GuiRenderFlusher.flush();
            context.getMatrices().translate(left(), top());
            context.getMatrices().scale(scale(), scale());
            MatrixStack m = MatrixStackCompat.from(context.getMatrices());
            long now = System.nanoTime();
            elapsed = Math.min(.05f, (now-lastFrame)*1e-9f);
            step = 1 - (float)Math.exp(-elapsed / .074f);
            lastFrame = now;
            HudStyle.rect(m, 0, 0, WIDTH, HEIGHT, 5, BACKGROUND);
            header(context, m);
            drawCatalog(context, m);
            drawEditor(context, m);
            drawSaved(context, m);
            if (!dragged && (hovered != null || categoryHint != null)) drawItemHint(m);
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

    private final Map<String, Float> motion = new HashMap<>();
    private long lastFrame;
    private float step;
    private boolean folded, details = true;
    private String expanded = "Гидра+Ареса";
    private float listY;
    private int rows;
    private float settingsHeight;
    private Loadout draftSnapshot;
    private Layout draftLayout;
    private float animate(String key, boolean on) {
        float goal = on ? 1 : 0;
        float value = motion.getOrDefault(key, goal);
        value += (goal - value) * step;
        if (Math.abs(goal - value) < .005f) value = goal;
        motion.put(key, value);
        return value;
    }

    private void header(DrawContext context, MatrixStack m) {
        HudStyle.rect(m, 10, 10, 23, 24, 6, 0xff22233a);
        HudKit.iconCenter(context, HudKit.BACKPACK, 21, 22, 11, 0xff8389df);
        title(m, "Auto Inventory", 38, 10, 145);
        small(m, "Собери лучший инвентарь с Recoin", 38, 24, 153);
        title(m, "Все твои инвентари", 207, 10, 240);
        small(m, "Ниже все твои сборки и интерфейс для создания новых", 207, 24, 400);
        button(m, 733, 11, 20, 19, "×", false, this::close);
        divider(m, 0, 43, WIDTH, .5f);
        divider(m, 193, 0, .5f, HEIGHT);
    }

    private void drawCatalog(DrawContext ctx, MatrixStack m) {
        small(m, "ДОБАВЛЕНИЕ ПРЕДМЕТА", 10, 54, 172);
        drawField(m, itemSearch, 10, 69, 172, "Название предмета...");
        var rules = selected.editableFilters();
        float targetHeight = showFilters ? 109 + (details ? rules.size() * 17 : 0) : 0;
        settingsHeight = slide("settings", targetHeight, 0);
        float y = HEIGHT - settingsHeight;
        float gridHeight = y - GRID_Y - 3;
        rows = Math.max(1, (int) (gridHeight / PITCH));
        drawCategories(ctx, m, gridHeight);
        if (settingsHeight > 1) drawItemSettings(ctx, m, rules, y);
    }

    private void drawCategories(DrawContext ctx, MatrixStack m, float gridHeight) {
        // Keep the previous page moving until it fades, even when another tab is clicked mid-transition.
        String query = CollectorItem.normalize(itemSearch.getText());
        clip(ctx, m, GRID_X, GRID_Y, GRID_WIDTH, gridHeight);
        try {
            for (int i = 0; i < TAB_ICONS.length; i++) {
                float visibility = slide("tab:" + i, i == category ? 1 : 0, i == 0 ? 1 : 0);
                float offset = slide("tabX:" + i, 16 * Integer.signum(i - category), i == 0 ? 0 : 16);
                if (visibility < .002f) continue;
                float previous = ItemGuiAlpha.push(visibility);
                try {
                    drawItemGrid(ctx, m, i, query, offset, visibility, gridHeight);
                } finally {
                    ItemGuiAlpha.pop(previous);
                }
            }
        } finally {
            unclip(ctx);
        }

        for (int i = 0; i < TAB_ICONS.length; i++) {
            int x = GRID_X + i * 25;
            float weight = motion.get("tab:" + i);
            boolean over = inside(x, 94, 21, 14);
            float hover = animate("tabHover:" + i, over);
            int base = ColorUtil.overCol(0xff191a1c, 0xff222327, hover);
            HudStyle.rect(m, x, 94, 21, 14, 4, ColorUtil.overCol(base, 0xff1c1e34, weight));
            int color = ColorUtil.overCol(SUBTEXT, ACCENT, weight);
            if (i == 0) center(m, TAB_ICONS[i], x + 10.5f, 94, 14, color);
            else HudKit.iconCenter(ctx, TAB_ICONS[i], x + 10.5f, 101, 8, color);
            if (over) categoryHint = TAB_NAMES[i];
            int tab = i;
            addAction(x, 94, 21, 14, () -> category = tab);
        }
        float indicator = slide("tabIndicator", category, 0);
        HudStyle.rect(m, GRID_X + 5 + indicator * 25, 109, 11, 1.25f, .6f, ACCENT);
    }

    private void drawItemGrid(DrawContext ctx, MatrixStack m, int tab, String query,
                              float offset, float visibility, float gridHeight) {
        List<CollectorItem> items = filteredItems(tab, query);
        int lastRow = maxItemRow(items.size());
        itemRows[tab] = Math.min(itemRows[tab], lastRow);
        float scroll = Math.min(lastRow, slide("row:" + tab, itemRows[tab], 0));
        int start = (int) scroll * COLUMNS;
        boolean interactive = tab == category && visibility >= .5f;
        for (int i = start; i < items.size(); i++) {
            float y = GRID_Y + (i / COLUMNS - scroll) * PITCH;
            if (y >= GRID_Y + gridHeight) break;
            float x = GRID_X + i % COLUMNS * PITCH + offset;
            CollectorItem item = items.get(i);
            float left = Math.max(x, GRID_X);
            float top = Math.max(y, GRID_Y);
            float w = Math.min(x + 26, GRID_X + GRID_WIDTH) - left;
            float h = Math.min(y + 26, GRID_Y + gridHeight) - top;
            if (w <= 0 || h <= 0) continue;
            boolean over = interactive && inside(left, top, w, h);
            float glow = animate("cat:" + tab + ":" + item.name(), over || showFilters && selected == item);
            if (glow > 0) HudStyle.rect(m, x, y, 26, 26, 5, alpha(0xff222327, visibility * glow));
            drawIcon(ctx, item, x + 6, y + 6, 14);
            if (over) hovered = item;
            if (interactive) addAction(left, top, w, h, () -> {
                if (tab == category) beginDrag(item);
            });
        }
    }

    private void drawItemSettings(DrawContext ctx, MatrixStack m, List<CollectorItem.Filter> rules, float y) {
        clip(ctx, m, 0, 0, 193, HEIGHT);
        try {
            panel(m, 7, y, 179, HEIGHT - y, 0xff191a1c);
            drawIcon(ctx, selected, 14, y + 8, 16);
            title(m, displayName(selected), 36, y + 8, 123);
            button(m, 162, y + 6, 17, 16, "×", false, () -> showFilters = false);
            small(m, "Количество", 15, y + 34, 80);
            button(m, 113, y + 30, 16, 16, "−", false, () -> changeQuantity(-1));
            center(m, Integer.toString(quantity), 145, y + 30, 16, TEXT);
            button(m, 161, y + 30, 16, 16, "+", false, () -> changeQuantity(1));
            if (!rules.isEmpty()) {
                button(m, 15, y + 51, 162, 16, details ? "Зачарования  −" : "Зачарования  +",
                        false, () -> details = !details);
            }
            button(m, 15, Math.max(y + 80, HEIGHT - 29), 162, 21, "+  Добавить в инвентарь", true, () -> {
                add(selected);
                showFilters = false;
            });
        } finally {
            unclip(ctx);
        }

        float firstY = y + 70;
        float height = HEIGHT - 39 - firstY;
        if (height <= 0 || rules.isEmpty()) return;
        clip(ctx, m, 7, firstY, 179, height);
        try {
            for (var rule : rules) {
                if (firstY >= HEIGHT - 39) break;
                drawRule(m, rule, firstY);
                firstY += 17;
            }
        } finally {
            unclip(ctx);
        }
    }

    private void drawRule(MatrixStack m, CollectorItem.Filter rule, float y) {
        String label = rule.label();
        float k = animate("rule:" + selected.name() + ":" + label, rule.enabled());
        var font = HudStyle.small(13);
        HudStyle.text(m, font, font.trimToWidth(label, rule.hasLevel() ? 84 : 132),
                15, y, 16, SUBTEXT);
        if (rule.hasLevel()) {
            button(m, 100, y, 14, 15, "−", false, () -> updateFilter(rule, -1));
            center(m, Integer.toString(rule.level()), 125, y, 15, TEXT);
            button(m, 135, y, 14, 15, "+", false, () -> updateFilter(rule, 1));
        }
        HudStyle.rect(m, 155, y + 3, 21, 10, 5, ColorUtil.overCol(0xff35363c, 0xff31b98c, k));
        HudStyle.rect(m, 157 + 11 * k, y + 5, 6, 6, 3, TEXT);
        addAction(152, y, 27, 16, () -> {
            rule.setEnabled(!rule.enabled());
            quotes.clear();
        });
    }

    private static Layout layout(List<CollectorItem> items, Map<Integer, String> positions) {
        CollectorItem[] slots = new CollectorItem[OFFHAND_SLOT + 1];
        Map<String, CollectorItem> byName = new HashMap<>();
        Map<String, Integer> remaining = new HashMap<>();
        for (CollectorItem item : items) {
            byName.put(item.name(), item);
            remaining.put(item.name(), item.target());
        }
        for (var entry : positions.entrySet()) {
            Integer slot = entry.getKey();
            CollectorItem item = byName.get(entry.getValue());
            if (slot != null && slot >= 0 && slot < slots.length && item != null && accepts(slot, item)) {
                placeStack(slots, slot, item, remaining);
            }
        }
        for (CollectorItem item : items) {
            int armor = armorSlot(item);
            if (isArmor(item) && armor >= INVENTORY_SLOTS && slots[armor] == null) {
                placeStack(slots, armor, item, remaining);
            }
        }
        int next = 0;
        for (CollectorItem item : items) {
            while (remaining.get(item.name()) > 0) {
                while (next < INVENTORY_SLOTS && slots[next] != null) next++;
                if (next == INVENTORY_SLOTS) return new Layout(slots, true);
                placeStack(slots, next++, item, remaining);
            }
        }
        return new Layout(slots, false);
    }

    private static void placeStack(CollectorItem[] slots, int slot, CollectorItem item, Map<String, Integer> remaining) {
        int capacity = slot >= INVENTORY_SLOTS && slot < OFFHAND_SLOT ? 1 : item.item().getMaxCount();
        int count = Math.min(capacity, remaining.get(item.name()));
        if (count > 0) {
            slots[slot] = item.withTarget(count);
            remaining.put(item.name(), remaining.get(item.name()) - count);
        }
    }

    private static boolean accepts(int slot, CollectorItem item) {
        return slot < INVENTORY_SLOTS || slot == OFFHAND_SLOT || slot == armorSlot(item);
    }

    private static int armorSlot(CollectorItem item) {
        var equippable = item.item().getDefaultStack().get(DataComponentTypes.EQUIPPABLE);
        int index = equippable == null ? -1 : ARMOR_SLOTS.indexOf(equippable.slot());
        return index < 0 ? -1 : INVENTORY_SLOTS + index;
    }

    private static int slotX(int slot) {
        return slot < INVENTORY_SLOTS ? 499 + slot % 9 * PITCH : 457;
    }

    private static int slotY(int slot) {
        if (slot < HOTBAR_START) return 62 + slot / 9 * PITCH;
        if (slot < INVENTORY_SLOTS) return HOTBAR_Y;
        if (slot == OFFHAND_SLOT) return HOTBAR_Y + 5;
        return 62 + (slot - INVENTORY_SLOTS) * 26;
    }

    private Layout draftLayout() {
        if (draftSnapshot == null || !draftSnapshot.items().equals(draft) || !draftSnapshot.positions().equals(positions)) {
            draftSnapshot = new Loadout("draft", draft, Map.of(), positions);
            draftLayout = layout(draftSnapshot.resolve(catalog), positions);
        }
        return draftLayout;
    }

    private void drawEditor(DrawContext ctx,MatrixStack m){
        float open=slide("editor",folded?0:1,1);
        listY=102+121*open;
        title(m,"Создать инвентарь",207,56,167);
        small(m,"Собери инвентарь своей мечты вместе с нами",207,70,171);
        button(m,381,58,57,18,folded?"Развернуть":"Свернуть",false,()->folded=!folded);
        if(open>0){
            clip(ctx,m,194,44,570,listY-60);
            try{
            drawField(m,setName,207,87,231,"Название инвентаря...");
            {
                small(m,"РЕКОМЕНДУЕМЫЕ ПРЕДМЕТЫ",214,120,156);
                right(m,"ПЕРЕТАЩИ",431,120);
                var recommended=List.of("Незеритовый шлем","Незеритовый нагрудник","Незеритовые поножи","Незеритовые ботинки","Незеритовый меч","Арбалет","Золотое яблоко","Зачарованное золотое яб");
                for(int i=0;i<recommended.size();i++){
                    var item=catalog.get(recommended.get(i));
                    int x=214+i*28;
                    drawSlot(ctx,m,item,x,135,24,24,5,13,1,false);
                    if(inside(x,135,24,24))hovered=item;
                    addAction(x,135,24,24,()->beginDrag(item));
                }
            }
            button(m,207,174,231,19,owner.isCollecting()?"Остановить":"Добавить новый инвентарь",false,()->{if(owner.isCollecting())owner.stop();else saveDraft();});
            var slots = draftLayout().slots();
            for (int slot = 0; slot < slots.length; slot++) {
                int x = slotX(slot), y = slotY(slot);
                if (y >= clipBottom) continue;
                CollectorItem item = slots[slot];
                drawSlot(ctx, m, item, x, y, SLOT_SIZE, SLOT_SIZE, 5, 12, item == null ? 1 : item.target(), false);
                if (inside(x, y, SLOT_SIZE, SLOT_SIZE) && !folded) {
                    if (item != null) hovered = item;
                    else if (slot >= INVENTORY_SLOTS) categoryHint = EQUIPMENT_LABELS.get(slot - INVENTORY_SLOTS);
                    if (dragItem != null && accepts(slot, dragItem)) {
                        HudStyle.outlined(m, x, y, SLOT_SIZE, SLOT_SIZE, 5, 0x00000000, ACCENT, 1);
                    }
                }
            }
            }finally{unclip(ctx);}
        }
        divider(m,194,listY-16,570,.5f);
        if(!message.equals("Черновик"))small(m,message,207,listY-13,510);
    }

    private final Map<Loadout, List<CollectorItem>> resolvedSets = new HashMap<>();
    private final Map<Loadout, Layout> inventories = new HashMap<>();
    private final List<Loadout> presets = CollectorLoadouts.builtIns();
    private final Map<String, Float> velocities = new HashMap<>();
    private float elapsed;

    // Critically damped motion preserves velocity when the user reverses direction.
    private float slide(String key, float target, float initial) {
        float offset = motion.getOrDefault(key, initial) - target;
        float speed = velocities.getOrDefault(key, 0f);
        float rate = 26f;
        float decay = (float) Math.exp(-rate * elapsed);
        float impulse = (speed + rate * offset) * elapsed;
        float value = target + (offset + impulse) * decay;
        speed = (speed - rate * impulse) * decay;
        if (Math.abs(value-target)<.0002f && Math.abs(speed)<.004f) {
            value=target;
            speed=0;
        }
        velocities.put(key,speed);
        motion.put(key,value);
        return value;
    }

    private static int alpha(int color, float opacity) {
        return color & 0xffffff | Math.round(255*Math.clamp(opacity,0f,1f)) << 24;
    }

    private float clipBottom=HEIGHT;
    private void clip(DrawContext ctx, MatrixStack m, float x,float y,float w,float h) {
        ru.recoin.core.Main.getInstance().getScissorManager().push(m.peek().getPositionMatrix(),x,y,w,h);
        clipBottom=y+h;
        ctx.enableScissor((int)x,(int)y,(int)Math.ceil(x+w),(int)Math.ceil(y+h));
    }

    private void unclip(DrawContext ctx) {
        clipBottom=HEIGHT;
        ctx.disableScissor();
        ru.recoin.core.Main.getInstance().getScissorManager().pop();
    }

    private void drawSaved(DrawContext ctx,MatrixStack m){
        title(m,"Твои инвентари",207,listY,170);
        small(m,"Собери нужные предметы и сохрани эту сборку",207,listY+14,260);
        drawField(m,setSearch,626,listY,124,"Название инвентаря...");
        button(m,563,listY,55,18,"+ Новый",false,this::newDraft);
        var sets=filteredLoadouts();
        float x=207;
        for(int i=savedOffset;i<Math.min(sets.size(),savedOffset+3);i++){
            var set=sets.get(i);
            boolean active=set.name().equals(expanded);
            float k=slide("card:"+set.name(),active?1:0,active?1:0);
            float w=155+54*k;
            drawCard(ctx,m,set,x,listY+30,w,k);
            x+=w+8;
        }
    }

    private void drawCard(DrawContext ctx,MatrixStack m,Loadout set,float x,float y,float w,float k){
        var items=resolvedSets.computeIfAbsent(set,key->key.resolve(original));
        var slots = inventories.computeIfAbsent(set, key -> layout(items, key.positions())).slots();
        float h=55+150*k;
        HudStyle.rect(m,x,y,w,h,4,SURFACE);
        float reveal=Math.clamp((k-.13f)*1.6f,0f,1f);
        float compact=1-Math.clamp(k*4,0f,1f);
        clip(ctx,m,x,y,w,h);
        try {
            if(compact>0) HudStyle.text(m,HudStyle.small(12),saved.contains(set)?"Моя сборка":"От Recoin",
                    x+8,y+5-8*k,9,alpha(SUBTEXT,compact));
            title(m,set.name(),x+8,y+18-12*k,(int)(w-44-52*k));
            if(reveal>0){
                HudStyle.text(m,HudStyle.small(12),"Сборку можно применить или изменить",x+8,y+21,9,alpha(SUBTEXT,reveal));
                HudStyle.text(m,HudStyle.small(10),"БРОНЯ",x+8,y+41,9,alpha(SUBTEXT,reveal));
                HudStyle.text(m,HudStyle.small(10),"ИНВЕНТАРЬ",x+8,y+58,9,alpha(SUBTEXT,reveal));
                float bx=x+w-88;
                HudStyle.rect(m,bx,y+5,81,15,4,alpha(0xff202124,reveal));
                center(m,"Изменить копию",bx+40.5f,y+5,15,alpha(TEXT,reveal));
                if(k>.85f)addAction(bx,y+5,81,15,()->open(set));
            }
            int equipment = 0;
            for (int i = INVENTORY_SLOTS; i <= OFFHAND_SLOT; i++) {
                CollectorItem item = slots[i];
                if (item == null) continue;
                float ax = x + 7 + 15 * equipment + (36 + 14 * equipment) * k;
                HudStyle.rect(m, ax, y + 36, 12 + 13 * k, 12 + 4 * k, 3, alpha(SLOT, k));
                drawIcon(ctx, item, ax + 6.5f * k, y + 36 + 2 * k, 12);
                equipment++;
            }
            if (compact > 0) {
                int occupied = equipment;
                for (int i = 0; i < INVENTORY_SLOTS; i++) {
                    if (slots[i] == null) continue;
                    if (occupied < 8) drawIcon(ctx, slots[i], x + 7 + occupied * 15, y + 36, 12 * compact);
                    occupied++;
                }
                if (occupied > 8) center(m, "+" + (occupied - 8), x + w - 15, y + 35, 12, alpha(SUBTEXT, compact));
            }
            if(k>0){
                for(int i=0;i<INVENTORY_SLOTS;i++){
                    float sx=x+8+i%9*21.5f, sy=y+70+i/9*22;
                    if(sy>=y+h)break;
                    var item=slots[i];
                    drawSlot(ctx,m,item,sx,sy,19,19,3,11,item==null?1:item.target(),false);
                    if(item!=null && mouseY<y+h && inside(sx,sy,19,19))hovered=item;
                }
                HudStyle.verticalGradient(m,x,y+155,w,50,3,SURFACE,0xff1e1f2c);
                small(m,"Текущая цена инвентаря",x+8,y+162,117);
                Long price=quotes.get(set);
                right(m,price==null?"Неизвестно":price==0?"Нет цены":String.format("%,d",price),x+w-8,y+162);
                button(m,x+8,y+178,84,19,"Спарсить цены",true,()->{
                    if(owner.isCollecting())return;
                    owner.quote(set.resolve(original),result->{quotes.put(set,result);if(client!=null&&client.currentScreen==null)client.setScreen(this);});
                    message=owner.status();
                });
                button(m,x+97,y+178,w-105,19,"Начать сбор",false,()->{owner.start(set.resolve(original));message=owner.status();});
            }
        }finally{unclip(ctx);}
        addAction(x,y,w,h,()->expanded=set.name().equals(expanded)?"":set.name());
    }

    private void updateFilter(CollectorItem.Filter filter, int delta) {
        filter.setLevel(filter.level() + delta);
        quotes.clear();
    }

    private void drawSlot(DrawContext context, MatrixStack m, CollectorItem item, float x, float y, float w, float h,
                          float radius, float iconSize, int count, boolean active) {
        HudStyle.rect(m,x,y,w,h,radius,item==null?0xff131515:w>=23?SURFACE:SLOT);
        if (item == null) {
            HudStyle.rect(m, x + w / 2f - 2.25f, y + h / 2f - 0.3f, 4.5f, 0.6f, 0, 0xff56585c);
            HudStyle.rect(m, x + w / 2f - 0.3f, y + h / 2f - 2.25f, 0.6f, 4.5f, 0, 0xff56585c);
            return;
        }
        drawIcon(context, item, x + (w - iconSize) / 2, y + (h - iconSize) / 2, iconSize);
        if (count > 1) {
            HudStyle.rect(m, x + w - 10, y + h - 7, 9, 6, 2, 0xff101112);
            center(m, Integer.toString(count), x + w - 5.5f, y + h - 7, 6, TEXT);
        }
    }

    private void drawIcon(DrawContext context, CollectorItem item, float x, float y, float size) {
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(size / 16, size / 16);
        context.drawItem(previewIcon(item), 0, 0);
        matrices.popMatrix();
    }

    private void drawField(MatrixStack m, TextFieldWidget field, float x, float y, int w, String placeholder) {
        frame(m,x,y,w,18,4,SURFACE,focused==field?0xff746643:LINE);
        var font = HudStyle.small(11);
        if(field!=setName){
            HudStyle.outlined(m,x+7,y+5,6,6,3,SURFACE,MUTED,1);
            HudStyle.rect(m,x+12,y+10,1.5f,1.5f,.5f,MUTED);
            HudStyle.rect(m,x+13,y+11,1.5f,1.5f,.5f,MUTED);
            x+=13;
            w-=13;
        }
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
        String name = categoryHint != null ? categoryHint : displayName(hovered);
        int w = Math.round(HudStyle.textWidth(HudStyle.small(12), name)) + 12;
        int x = Math.clamp((int) mouseX + 8, 12, WIDTH - w - 12);
        int y = Math.clamp((int) mouseY + 9, 12, HEIGHT - 25);
        panel(m, x, y, w, 15, 0xff1d2027);
        small(m, name, x + 6, y + 3, w - 10);
    }

    private ItemStack previewIcon(CollectorItem item) {
        return previews.computeIfAbsent(item.name(), name -> switch (name) {
            case "Явная пыль" -> Items.SUGAR.getDefaultStack();
            case "Трапка" -> Items.NETHERITE_SCRAP.getDefaultStack();
            default -> item.icon();
        });
    }

    private void button(MatrixStack m,float x,float y,float w,float h,String text,boolean primary,Runnable run){
        float k=animate("btn"+text+":"+(int)x+":"+Math.round(y/5),inside(x,y,w,h));
        HudStyle.rect(m,x,y,w,h,4,primary?0xff24263f:CONTROL);
        HudStyle.rect(m,x,y,w,h,4,((int)(k*19)<<24)|0xffffff);
        center(m,text,x+w/2,y,h,primary?0xff8993ee:SUBTEXT);
        addAction(x,y,w,h,run);
    }

    private static void panel(MatrixStack m, float x, float y, float w, float h, int fill) {
        frame(m, x, y, w, h, 4, fill, LINE);
    }

    private static void frame(MatrixStack m, float x, float y, float w, float h, float radius, int fill, int line) {
        HudStyle.outlined(m, x, y, w, h, radius, fill, line, 0.5f);
    }

    private static void divider(MatrixStack m, float x, float y, float w, float h) {
        HudStyle.rect(m, x, y, w, h, 0, LINE);
    }

    private static void title(MatrixStack m, String value, float x, float y, int w) {
        var font = HudStyle.small(17);
        HudStyle.text(m, font, font.trimToWidth(value, w), x, y, 12, TEXT);
    }

    private static void small(MatrixStack m, String value, float x, float y, int w) {
        var font = HudStyle.small(12);
        HudStyle.text(m, font, font.trimToWidth(value, w), x, y, 9, SUBTEXT);
    }

    private static void right(MatrixStack m, String value, float x, float y) {
        var font = HudStyle.small(12);
        HudStyle.text(m, font, value, x - HudStyle.textWidth(font, value), y, 9, MUTED);
    }

    private static void center(MatrixStack m, String value, float x, float y, float h, int color) {
        var font = HudStyle.small(h < 9 ? 9 : 12);
        HudStyle.text(m, font, value, x - HudStyle.textWidth(font, value) / 2, y, h, color);
    }

    private List<CollectorItem> filteredItems(int tab, String query) {
        return catalog.values().stream().filter(item -> switch(tab){
            case 1 -> item.crusherName()!=null && !isArmor(item) || item.item()==Items.TRIDENT;
            case 2 -> isArmor(item) || item.item()==Items.ELYTRA;
            case 3 -> item.item().getDefaultStack().contains(DataComponentTypes.FOOD);
            case 4 -> item.item()==Items.POTION || item.item()==Items.SPLASH_POTION;
            case 5 -> item.name().startsWith("Сфера ");
            case 6 -> item.name().startsWith("Талисман ");
            default -> true;
        })
                .filter(item -> query.isEmpty() || CollectorItem.normalize(displayName(item)).contains(query)).toList();
    }

    private List<Loadout> filteredLoadouts() {
        String query = CollectorItem.normalize(setSearch.getText());
        return java.util.stream.Stream.concat(saved.stream(), presets.stream())
                .filter(item -> query.isEmpty() || CollectorItem.normalize(item.name()).contains(query)).toList();
    }

    private void beginDrag(CollectorItem item) {
        selected = item;
        quantity = draft.getOrDefault(item.name(), item.target());
        dragItem = item;
    }

    private void changeQuantity(int delta) {
        quantity = Math.clamp(quantity + delta, 1, selected.maxTarget());
        if (draft.containsKey(selected.name())) add(selected);
    }

    private void add(CollectorItem item) {
        Integer old = draft.put(item.name(), quantity);
        if (draftLayout().overflow()) {
            if(old==null) draft.remove(item.name()); else draft.put(item.name(),old);
            quantity=old==null?1:old;
            message="В сборке нет свободных ячеек";
            return;
        }
        message="Черновик";
    }

    private void drop(int target) {
        if (target == dragSource) return;
        if (!accepts(target, dragItem)) {
            message = "Этот предмет не подходит для слота";
            return;
        }

        CollectorItem[] current = draftLayout().slots();
        Map<Integer, String> updated = new LinkedHashMap<>();
        updated.put(target, dragItem.name());
        for (int i = 0; i < current.length; i++) {
            if (i != target && i != dragSource && current[i] != null) updated.put(i, current[i].name());
        }
        CollectorItem replaced = current[target];
        if (dragSource >= 0 && replaced != null && accepts(dragSource, replaced)) {
            updated.put(dragSource, replaced.name());
        }

        Integer oldCount = draft.get(dragItem.name());
        if (dragSource < 0) draft.put(dragItem.name(), quantity);
        Layout updatedLayout = layout(new Loadout("draft", draft).resolve(catalog), updated);
        if (updatedLayout.overflow()) {
            if (oldCount == null) draft.remove(dragItem.name());
            else draft.put(dragItem.name(), oldCount);
            message = "В сборке нет свободных ячеек";
            return;
        }
        positions.clear();
        positions.putAll(updated);
        draftSnapshot = null;
        message = "Черновик";
    }

    private void resetCatalog(){
        draftSnapshot=null;
        original.forEach((name,item)->catalog.put(name,item.withTarget(item.target())));
        if(selected!=null)selected=catalog.get(selected.name());
        showFilters=folded=false;
    }

    private void newDraft() {
        resetCatalog();
        draft.clear();
        positions.clear();
        setName.setText("");
        focus(setName);
        message = "Черновик";
    }

    private void open(Loadout loadout) {
        resetCatalog();
        draft.clear();
        positions.clear();
        positions.putAll(loadout.positions());
        loadout.resolve(original).forEach(item -> {catalog.put(item.name(),item);draft.put(item.name(), item.target());});
        setName.setText(loadout.name() + " (копия)");
        selected=catalog.get(selected.name());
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
        if (draftLayout().overflow()) {
            message="Освободите лишние ячейки инвентаря";
            return;
        }
        var updated = new ArrayList<>(saved);
        updated.removeIf(set -> set.name().equalsIgnoreCase(name));
        Map<String,Map<String,Integer>> options=new LinkedHashMap<>();
        draft.keySet().forEach(key->options.put(key,catalog.get(key).options()));
        updated.addFirst(new Loadout(name,draft,options,positions));
        try {
            CollectorLoadouts.save(updated);
            saved.clear();
            saved.addAll(updated);
            expanded=name;
            setSearch.setText("");
            quotes.clear();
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
        int slot = draftSlotAtMouse();
        CollectorItem slotItem = slot < 0 ? null : draftLayout().slots()[slot];
        if (click.button() == 1 && slotItem != null) {
            draft.remove(slotItem.name());
            positions.values().removeIf(slotItem.name()::equals);
            message = "Предмет удалён из сборки";
            return true;
        }
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        dragItem = null;
        dragged = false;
        dragSource = -1;
        dragX = mouseX;
        dragY = mouseY;
        if(inside(10,69,172,18))return clickField(itemSearch,click,doubled);
        if(!folded && mouseY<listY-16 && inside(207,87,231,18))return clickField(setName,click,doubled);
        if(inside(626,listY,124,18))return clickField(setSearch,click,doubled);
        focus(null);
        if (slotItem != null) {
            dragSource = slot;
            beginDrag(catalog.get(slotItem.name()));
            return true;
        }
        for (Action action : actions) {
            if (inside(action.x, action.y, action.w, action.h)) {
                action.run.run();
                return true;
            }
        }
        return showFilters || super.mouseClicked(click, doubled);
    }

    private boolean clickField(TextFieldWidget field, Click click, boolean doubled) {
        int width = field == itemSearch ? 172 : field == setName ? 231 : 124;
        if (field!=setName) width-=13;
        float position = mouseX - field.getX() - 1 - (field==setName?0:13);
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
            mouseX = localX(click.x());
            mouseY = localY(click.y());
            updateDragState();
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (click.button() != 0 || dragItem == null) return super.mouseReleased(click);
        mouseX = localX(click.x());
        mouseY = localY(click.y());
        updateDragState();
        int target = draftSlotAtMouse();
        if (dragged && target >= 0) drop(target);
        if (!dragged) showFilters = details = true;
        dragItem = null;
        dragged = false;
        dragSource = -1;
        return true;
    }

    private void updateDragState() {
        if (dragItem != null && (Math.abs(mouseX - dragX) >= 3 || Math.abs(mouseY - dragY) >= 3)) {
            dragged = true;
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        mouseX = localX(x);
        mouseY = localY(y);
        if (vertical != 0) {
            int offset = vertical > 0 ? -1 : 1;
            if (inside(GRID_X, GRID_Y, GRID_WIDTH, HEIGHT - settingsHeight - GRID_Y - 3)) {
                int size = filteredItems(category, CollectorItem.normalize(itemSearch.getText())).size();
                itemRows[category] = Math.clamp(itemRows[category] + offset, 0, maxItemRow(size));
                return true;
            }
            if (inside(207,listY,545,HEIGHT-listY)) {
                changeSavedOffset(offset);
                return true;
            }
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    private void changeSavedOffset(int offset) {
        savedOffset = Math.clamp(savedOffset + offset, 0, Math.max(0, filteredLoadouts().size() - 3));
    }

    private int maxItemRow(int size) {
        return Math.max(0, Math.ceilDiv(size, COLUMNS) - rows);
    }

    private int draftSlotAtMouse() {
        if (folded || mouseY >= listY - 16) return -1;
        for (int slot = 0; slot <= OFFHAND_SLOT; slot++) {
            if (inside(slotX(slot), slotY(slot), SLOT_SIZE, SLOT_SIZE)) return slot;
        }
        return -1;
    }
    private boolean inside(float x, float y, float w, float h) {
        return mouseY<clipBottom && mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h;
    }

    private void addAction(float x, float y, float w, float h, Runnable run) { if(y<clipBottom) actions.add(new Action(x, y, w, Math.min(h,clipBottom-y), run)); }
    private float scale() { return Math.min(width * .64f / WIDTH, height * .70f / HEIGHT); }
    private float left() { return (width - WIDTH * scale()) / 2; }
    private float top() { return (height - HEIGHT * scale()) / 2; }
    private float localX(double x) { return ((float) x - left()) / scale(); }
    private float localY(double y) { return ((float) y - top()) / scale(); }

    private static boolean isArmor(CollectorItem item) {
        return item != null && (item.item()==Items.NETHERITE_HELMET || item.item()==Items.NETHERITE_CHESTPLATE
                || item.item()==Items.NETHERITE_LEGGINGS || item.item()==Items.NETHERITE_BOOTS);
    }

    private static String displayName(CollectorItem item) {
        if (item.crusher()) return item.crusherName();
        if (item.name().equals("Меч Крушителя")) return "Незеритовый меч";
        if (item.name().equals("Булава Крушителя")) return "Булава";
        return switch (item.name()) {
            case "Зачарованное золотое яб" -> "Зачарованное золотое яблоко";
            case "Зелье Палладина" -> "Зелье Паладина";
            case "Перка" -> "Эндер-жемчуг";
            default -> item.name();
        };
    }

    @Override public void close() { client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
    private record Layout(CollectorItem[] slots, boolean overflow) {}
    private record Action(float x, float y, float w, float h, Runnable run) {}
}
