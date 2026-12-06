package ru.recoin.implement.screens.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import ru.recoin.common.util.britva.BaseFinderBaseStore;
import ru.recoin.common.util.britva.BaseFinderTarget;
import ru.recoin.implement.features.modules.misc.BaseFinder;

import java.util.List;
import java.util.Locale;

public final class BaseFinderScreen extends Screen implements ru.recoin.implement.screens.RecoinScreen {
    private final BaseFinder module;
    private final Screen parent;
    private boolean basesTab;
    private boolean selectedOnly = true;
    private int page;
    private int rows;
    private String query = "";
    private String status = "";
    private BaseFinderTarget editing;
    private TextFieldWidget minY;
    private TextFieldWidget maxY;

    public BaseFinderScreen(BaseFinder module) {
        super(Text.literal("BaseFinder"));
        this.module = module;
        this.parent = net.minecraft.client.MinecraftClient.getInstance().currentScreen;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(470, width - 24);
        int x = (width - panelWidth) / 2;
        int top = 32;
        button(basesTab ? "Базы" : "Цели поиска", x, top, panelWidth / 2 - 2, () -> {
            basesTab = !basesTab; editing = null; page = 0; rebuild();
        });
        button(basesTab ? "Показать цели" : selectedOnly ? "Только выбранные" : "Весь каталог",
                x + panelWidth / 2 + 2, top, panelWidth / 2 - 2, () -> {
                    if (basesTab) basesTab = false;
                    else selectedOnly = !selectedOnly;
                    page = 0; rebuild();
                });
        TextFieldWidget search = new TextFieldWidget(textRenderer, x, top + 25, panelWidth - 72, 20, Text.literal("Поиск"));
        search.setText(query);
        search.setPlaceholder(Text.literal(basesTab ? "Сервер или координаты" : "Название или ID блока / существа"));
        search.setChangedListener(value -> query = value);
        addDrawableChild(search);
        button("Найти", x + panelWidth - 68, top + 25, 68, () -> { page = 0; rebuild(); });
        rows = Math.max(1, Math.min(10, (height - 180) / 23));
        if (editing != null) {
            renderHeightEditor(x, top + 54, panelWidth);
            return;
        } else if (basesTab) {
            List<BaseFinderBaseStore.Base> entries = bases();
            page = Math.min(page, Math.max(0, (entries.size() - 1) / rows));
            for (int i = 0; i < rows && page * rows + i < entries.size(); i++) {
                var base = entries.get(page * rows + i);
                String label = base.center().toShortString() + " · " + base.score() + " очк. · " + base.anarchy();
                int y = top + 52 + i * 23;
                button(label, x, y, panelWidth - 54, () -> {
                    client.keyboard.setClipboard(base.center().getX() + " " + base.center().getY() + " " + base.center().getZ());
                    status = "Координаты скопированы · " + base.topBlockCounts(3).stream()
                            .map(entry -> entry.getKey().displayName() + " ×" + entry.getValue()).reduce((a, b) -> a + ", " + b).orElse("");
                });
                button("Убрать", x + panelWidth - 50, y, 50, () -> { BaseFinderBaseStore.remove(base); rebuild(); });
            }
        } else {
            List<BaseFinderTarget> entries = targets();
            page = Math.min(page, Math.max(0, (entries.size() - 1) / rows));
            for (int i = 0; i < rows && page * rows + i < entries.size(); i++) {
                var target = entries.get(page * rows + i);
                int y = top + 52 + i * 23;
                String label = (module.isTargetSelected(target.id()) ? "[✓] " : "[ ] ") + target.displayName();
                button(label, x, y, panelWidth - 70, () -> { module.toggleTarget(target); rebuild(); });
                int[] range = module.heightRangeForTarget(target);
                button(range[0] + ".." + range[1], x + panelWidth - 66, y, 66, () -> { editing = target; rebuild(); });
            }
        }
        int footer = height - 72;
        button("←", x, footer, 36, () -> { page = Math.max(0, page - 1); rebuild(); });
        button("→", x + 40, footer, 36, () -> { page++; rebuild(); });
        button("По умолчанию", x + 82, footer, Math.min(150, panelWidth - 82), () -> {
            module.restoreDefaultTargets(); status = "Восстановлены цели по умолчанию"; rebuild();
        });
        button("Готово", x, footer + 26, panelWidth, this::close);
    }

    private void renderHeightEditor(int x, int y, int width) {
        int[] range = module.heightRangeForTarget(editing);
        minY = new TextFieldWidget(textRenderer, x, y + 25, width / 2 - 4, 20, Text.literal("Минимальная высота"));
        maxY = new TextFieldWidget(textRenderer, x + width / 2 + 4, y + 25, width / 2 - 4, 20, Text.literal("Максимальная высота"));
        minY.setText(Integer.toString(range[0]));
        maxY.setText(Integer.toString(range[1]));
        addDrawableChild(minY);
        addDrawableChild(maxY);
        button("Сохранить высоты", x, y + 52, width, () -> {
            try {
                module.setHeightRange(editing, Integer.parseInt(minY.getText()), Integer.parseInt(maxY.getText()));
                editing = null; status = "Диапазон высот сохранён"; rebuild();
            } catch (NumberFormatException error) { status = "Введите целые числа от -64 до 320"; }
        });
        button("Сбросить диапазон", x, y + 78, width, () -> {
            module.clearHeightRange(editing); editing = null; rebuild();
        });
        button("Назад", x, height - 46, width, () -> { editing = null; rebuild(); });
    }

    private List<BaseFinderTarget> targets() {
        String search = query.strip().toLowerCase(Locale.ROOT);
        return BaseFinderTarget.all().stream()
                .filter(target -> !selectedOnly || !search.isEmpty() || module.isTargetSelected(target.id()))
                .filter(target -> search.isEmpty() || target.id().toLowerCase(Locale.ROOT).contains(search)
                        || target.displayName().toLowerCase(Locale.ROOT).contains(search))
                .sorted(java.util.Comparator.comparing(BaseFinderTarget::displayName)).toList();
    }

    private List<BaseFinderBaseStore.Base> bases() {
        String search = query.strip().toLowerCase(Locale.ROOT);
        return BaseFinderBaseStore.listByScore().stream().filter(base -> search.isEmpty()
                || base.anarchy().toLowerCase(Locale.ROOT).contains(search)
                || base.center().toShortString().contains(search)).toList();
    }

    private void button(String text, int x, int y, int width, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(text), button -> action.run()).dimensions(x, y, width, 20).build());
    }

    private void rebuild() { clearChildren(); init(); }

    @Override
    public void render(DrawContext draw, int mouseX, int mouseY, float delta) {
        draw.fill(0, 0, width, height, 0xF015181E);
        draw.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFFFF);
        super.render(draw, mouseX, mouseY, delta);
        if (editing != null) draw.drawCenteredTextWithShadow(textRenderer, editing.displayName() + " · высота Y", width / 2, 88, 0xFFB4EED1);
        else draw.drawCenteredTextWithShadow(textRenderer, "Страница " + (page + 1) + " · выбрано " + module.selectedTargetCount()
                + " · баз " + BaseFinderBaseStore.size(), width / 2, height - 86, 0xFFAAB2BF);
        if (!status.isEmpty()) draw.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(status, width - 20), width / 2, height - 17, 0xFFA7EACB);
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public boolean shouldPause() { return false; }
}
