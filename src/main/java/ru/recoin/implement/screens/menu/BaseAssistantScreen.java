package ru.recoin.implement.screens.menu;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import ru.recoin.implement.features.modules.misc.BaseAssistant;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class BaseAssistantScreen extends Screen {
    private final BaseAssistant module;
    private final Screen parent;
    private boolean selectedOnly;
    private String query = "";
    private int page;

    public BaseAssistantScreen(BaseAssistant module) {
        super(Text.literal("Base Assistant · Блоки"));
        this.module = module;
        parent = net.minecraft.client.MinecraftClient.getInstance().currentScreen;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(520, width - 20), x = (width - panelWidth) / 2;
        int rows = Math.max(1, Math.min(14, (height - 145) / 23));
        int perPage = rows * 2;
        button(selectedOnly ? "Только выбранные" : "Все блоки", x, 32, panelWidth, () -> {
            selectedOnly = !selectedOnly; page = 0; rebuild();
        });
        TextFieldWidget search = new TextFieldWidget(textRenderer, x, 57, panelWidth - 74, 20, Text.literal("Поиск блоков"));
        search.setMaxLength(120);
        search.setText(query);
        search.setPlaceholder(Text.literal("Название или minecraft:ID"));
        search.setChangedListener(value -> query = value);
        addDrawableChild(search);
        button("Найти", x + panelWidth - 70, 57, 70, () -> { page = 0; rebuild(); });
        List<Block> entries = entries();
        int pages = Math.max(1, (entries.size() + perPage - 1) / perPage);
        page = Math.clamp(page, 0, pages - 1);
        int cellWidth = (panelWidth - 4) / 2;
        for (int i = 0; i < perPage && page * perPage + i < entries.size(); i++) {
            Block block = entries.get(page * perPage + i);
            String id = Registries.BLOCK.getId(block).toString();
            String label = (module.isBlockSelected(block) ? "[+] " : "[ ] ") + block.getName().getString();
            addDrawableChild(ButtonWidget.builder(Text.literal(textRenderer.trimToWidth(label, cellWidth - 12)), action -> {
                module.toggleBlock(block); rebuild();
            }).dimensions(x + (i % 2) * (cellWidth + 4), 83 + (i / 2) * 23, cellWidth, 20)
                    .tooltip(Tooltip.of(Text.literal(block.getName().getString() + "\n" + id))).build());
        }
        int bottom = height - 48;
        button("←", x, bottom, 50, () -> { page--; rebuild(); }).active = page > 0;
        button((page + 1) + " / " + pages + " · Выбрано: " + module.selectedCount(), x + 54, bottom,
                panelWidth - 108, () -> {}).active = false;
        button("→", x + panelWidth - 50, bottom, 50, () -> { page++; rebuild(); }).active = page + 1 < pages;
        button("Готово", x, height - 24, panelWidth, this::close);
    }

    private List<Block> entries() {
        String normalized = query.strip().toLowerCase(Locale.ROOT);
        return Registries.BLOCK.stream().filter(block -> block != Blocks.AIR && block != Blocks.CAVE_AIR && block != Blocks.VOID_AIR)
                .filter(block -> !selectedOnly || module.isBlockSelected(block))
                .filter(block -> normalized.isEmpty() || Registries.BLOCK.getId(block).toString().contains(normalized)
                        || block.getName().getString().toLowerCase(Locale.ROOT).contains(normalized))
                .sorted(Comparator.comparing((Block block) -> !module.isBlockSelected(block))
                        .thenComparing(block -> block.getName().getString())).toList();
    }

    private ButtonWidget button(String label, int x, int y, int w, Runnable action) {
        return addDrawableChild(ButtonWidget.builder(Text.literal(label), button -> action.run()).dimensions(x, y, w, 20).build());
    }

    private void rebuild() { clearChildren(); init(); }

    @Override
    public void render(DrawContext draw, int mouseX, int mouseY, float delta) {
        draw.fill(0, 0, width, height, 0xF015181E);
        draw.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFFFF);
        super.render(draw, mouseX, mouseY, delta);
        draw.drawCenteredTextWithShadow(textRenderer, "BlockESP работает вместе с модулем · Найдено " + module.markedCount()
                + " / " + BaseAssistant.MAX_MARKS, width / 2, height - 62, 0xFFB4DCE8);
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public boolean shouldPause() { return false; }
}
