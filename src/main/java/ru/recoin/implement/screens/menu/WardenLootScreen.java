package ru.recoin.implement.screens.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import ru.recoin.common.util.warden.luxury.WardenLootFilter;

import java.util.ArrayList;
import java.util.List;

public final class WardenLootScreen extends Screen implements ru.recoin.implement.screens.RecoinScreen {
    private final Screen parent;
    private final WardenLootFilter filter = WardenLootFilter.getInstance();
    private int page;
    private String status = "";
    private String query = "";

    public WardenLootScreen(Screen parent) {
        super(Text.literal(MenuKit.tr("AutoWarden · Предметы лута", "AutoWarden · Loot Items")));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = width / 2 - 180, y = Math.max(35, height / 2 - 140);
        TextFieldWidget search = new TextFieldWidget(textRenderer, x, y, 250, 20, Text.literal(MenuKit.tr("Поиск предмета", "Search item")));
        search.setText(query);
        search.setPlaceholder(Text.literal(MenuKit.tr("Название предмета или Minecraft ID", "Item name or Minecraft ID")));
        search.setChangedListener(value -> query = value);
        addDrawableChild(search);
        addDrawableChild(ButtonWidget.builder(Text.literal(MenuKit.tr("Найти", "Search")), button -> { page = 0; rebuild(); }).dimensions(x + 256, y, 104, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(filter.isOnlyListed() ? MenuKit.tr("Брать только из списка", "Loot only listed") : MenuKit.tr("Брать всё, кроме списка", "Loot all except listed")), button -> {
            filter.setOnlyListed(!filter.isOnlyListed());
            rebuild();
        }).dimensions(x, y + 26, 360, 20).build());
        List<Entry> entries = entries();
        page = Math.min(page, Math.max(0, (entries.size() - 1) / 7));
        for (int row = 0; row < 7 && page * 7 + row < entries.size(); row++) {
            Entry entry = entries.get(page * 7 + row);
            addDrawableChild(ButtonWidget.builder(Text.literal(entry.label), button -> { entry.action.run(); rebuild(); })
                    .dimensions(x, y + 54 + row * 21, 360, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("←"), button -> { page = Math.max(0, page - 1); rebuild(); }).dimensions(x, y + 205, 35, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("→"), button -> { page++; rebuild(); }).dimensions(x + 40, y + 205, 35, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(MenuKit.tr("Добавить из руки", "Add from hand")), button -> {
            if (client.player != null) status = filter.addFromHand(client.player.getMainHandStack());
            rebuild();
        }).dimensions(x + 80, y + 205, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(MenuKit.tr("По умолчанию", "Defaults")), button -> { filter.resetToDefaults(); rebuild(); }).dimensions(x + 235, y + 205, 125, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(MenuKit.tr("Готово", "Done")), button -> close()).dimensions(x, y + 231, 360, 20).build());
    }

    private List<Entry> entries() {
        List<Entry> result = new ArrayList<>();
        String search = query.toLowerCase(java.util.Locale.ROOT).strip();
        for (var item : Registries.ITEM) {
            String id = Registries.ITEM.getId(item).getPath();
            String name = item.getName().getString();
            if (!search.isEmpty() && !id.contains(search) && !name.toLowerCase(java.util.Locale.ROOT).contains(search)) continue;
            if (search.isEmpty() && !filter.contains(item)) continue;
            result.add(new Entry((filter.contains(item) ? "[✓] " : "[ ] ") + name, () -> filter.toggle(item)));
        }
        if (search.isEmpty()) {
            for (var rule : List.copyOf(filter.getNamed())) result.add(new Entry("[✓] " + rule.name(), () -> filter.removeNamed(rule)));
            for (String enchant : List.copyOf(filter.getBooks())) result.add(new Entry("[✓] " + MenuKit.tr("Книга: ", "Book: ") + enchant, () -> filter.toggleBook(enchant)));
            for (String custom : List.copyOf(filter.getCustom())) result.add(new Entry("[✓] " + custom, () -> filter.toggleCustom(custom)));
        }
        return result;
    }

    private void rebuild() { clearChildren(); init(); }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xF015181E);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, Math.max(18, height / 2 - 160), 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
        if (!status.isEmpty()) context.drawCenteredTextWithShadow(textRenderer, status, width / 2, height - 19, 0xA7EACB);
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public boolean shouldPause() { return false; }

    private record Entry(String label, Runnable action) {}
}
