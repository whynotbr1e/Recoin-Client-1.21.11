package ru.recoin.implement.screens.autobuy;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.features.draggables.HudKit;
import ru.recoin.implement.features.draggables.HudStyle;
import ru.recoin.implement.features.modules.misc.Collector;
import ru.recoin.implement.features.modules.misc.collector.CollectorItem;

import java.util.ArrayList;
import java.util.List;

public final class CollectorScreen extends Screen {
    private static final int PANEL_WIDTH = 460;
    private static final int PANEL_HEIGHT = 252;
    private static final int COLUMNS = 7;
    private static final int CELL = 26;
    private static final int STEP = 30;
    private static final int GRID_X = 15;
    private static final int GRID_Y = 61;
    private static final int SETTINGS_X = 235;
    private static final int ENABLED_GREEN = 0xFF2AD87D;
    private final Collector owner;
    private final Screen parent;
    private final List<Action> actions = new ArrayList<>();
    private CollectorItem selected;
    private boolean dirty;

    public CollectorScreen(Collector owner, Screen parent) {
        super(Text.literal("Collector"));
        this.owner = owner;
        this.parent = parent;
        selected = owner.items().getFirst();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        float scale = scale();
        float pointerX = localX(mouseX);
        float pointerY = localY(mouseY);
        actions.clear();
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        context.getMatrices().pushMatrix();
        try {
            int shade = ColorUtil.overCol(HudStyle.DARK, HudStyle.accent(), 0.28F);
            HudStyle.verticalGradient(MatrixStackCompat.from(context.getMatrices()), 0, 0, width, height, 0,
                    ColorUtil.multAlpha(HudStyle.DARK, 0.25F), ColorUtil.multAlpha(shade, 0.49F));
            context.drawDeferredElements();
            GuiRenderFlusher.flush();

            context.getMatrices().translate(left(), top());
            context.getMatrices().scale(scale, scale);
            MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
            HudStyle.guiPanel(matrix, 0, 0, PANEL_WIDTH, PANEL_HEIGHT, 10.0F);
            HudStyle.rect(matrix, 12, 39, PANEL_WIDTH - 24, 1, 0.5F, HudStyle.BORDER);
            HudStyle.rect(matrix, 224, 46, 1, 161, 0.5F, HudStyle.BORDER);

            HudStyle.rect(matrix, 14, 10, 22, 22, 6, HudStyle.accent(0.18F));
            HudKit.iconCenter(context, HudKit.LOGO, 25, 21, 14, HudStyle.accent());
            float captionX = 50 + HudStyle.text(matrix, HudStyle.title(), "Collector", 44, 8, 15, HudStyle.TEXT);
            label(matrix, HudStyle.small(11), "| Соберет вам сам полностью инвентарь.", captionX, 8, 15,
                    (int) (320 - captionX), HudStyle.MUTED);
            label(matrix, HudStyle.small(10), "SpookyTime", 44, 22, 10, 112, HudStyle.MUTED);
            long enabled = owner.items().stream().filter(CollectorItem::enabled).count();
            label(matrix, HudStyle.small(11), "Выбрано " + enabled + " / " + owner.items().size(), 328, 10, 22, 115, HudStyle.MUTED);

            label(matrix, HudStyle.label(), "Предметы", GRID_X, 44, 14, 190, HudStyle.TEXT);
            drawGrid(context, matrix, pointerX, pointerY);
            drawSettings(context, matrix, pointerX, pointerY);
            drawFooter(matrix, pointerX, pointerY);
            Render2DUtil.onRender(context);
        } finally {
            context.getMatrices().popMatrix();
            Render2DUtil.setQueuedShapeActive(false);
            Render2DUtil.setActiveContext(null);
        }
    }

    private void drawGrid(DrawContext context, MatrixStack matrix, float mouseX, float mouseY) {
        List<CollectorItem> items = owner.items();
        for (int i = 0; i < items.size(); i++) {
            CollectorItem item = items.get(i);
            int x = GRID_X + i % COLUMNS * STEP;
            int y = GRID_Y + i / COLUMNS * STEP;
            Action select = action(x, y, CELL, CELL, () -> selected = item);
            boolean active = selected == item;
            boolean hover = select.contains(mouseX, mouseY);
            int fill = active ? HudStyle.accent(0.10F) : hover ? HudStyle.RAISED : HudStyle.BORDER;
            HudStyle.rect(matrix, x, y, CELL, CELL, 4, fill);
            if (item.enabled()) {
                HudStyle.verticalGradient(matrix, x, y + 5, CELL, CELL - 5, 4,
                        ColorUtil.multAlpha(ENABLED_GREEN, 0.0F), ColorUtil.multAlpha(ENABLED_GREEN, 0.58F));
            }
            HudStyle.outlined(matrix, x, y, CELL, CELL, 4, 0,
                    active ? HudStyle.accent(0.75F) : HudStyle.BORDER, 0.75F);
            context.drawItem(item.icon(), x + 5, y + 4, i);
            if (item.target() > 1) {
                String count = Integer.toString(item.target());
                FontRenderer font = HudStyle.small(9);
                float textWidth = HudStyle.textWidth(font, count);
                HudStyle.rect(matrix, x + CELL - 4 - textWidth, y + CELL - 9, textWidth + 3, 8, 2, HudStyle.DARK);
                HudStyle.text(matrix, font, count, x + CELL - 3 - textWidth, y + CELL - 9, 8,
                        item.enabled() ? HudStyle.TEXT : HudStyle.MUTED);
            }
        }
    }

    private void drawSettings(DrawContext context, MatrixStack matrix, float mouseX, float mouseY) {
        CollectorItem item = selected;
        int x = SETTINGS_X;
        context.drawItem(item.icon(), x + 3, 47, 0);
        label(matrix, HudStyle.title(), displayName(item), x + 25, 43, 16, 182, HudStyle.TEXT);
        label(matrix, HudStyle.small(10), "В инвентаре: " + owner.countInInventory(item), x + 25, 57, 11, 173, HudStyle.MUTED);

        label(matrix, HudStyle.label(), "Собирать", x + 3, 73, 14, 116, HudStyle.TEXT);
        toggle(matrix, x + 186, 80, item.enabled(), () -> item.enabled(!item.enabled()));
        label(matrix, HudStyle.label(), "Количество", x + 3, 93, 14, 104, HudStyle.TEXT);
        stepper(matrix, mouseX, mouseY, x + 143, 94, item.target(), item.maxTarget() > 1,
                change -> item.setTarget(item.target() + change));

        int y = 114;
        for (CollectorItem.Filter filter : item.filters()) {
            if (filter.excluded()) continue;
            int tint = filter.enabled() ? HudStyle.TEXT : HudStyle.MUTED;
            label(matrix, HudStyle.small(11), filter.label(), x + 3, y, 13, filter.hasLevel() ? 124 : 176, tint);
            if (filter.hasLevel()) {
                stepper(matrix, mouseX, mouseY, x + 129, y + 1, filter.level(), filter.enabled(),
                        change -> filter.setLevel(filter.level() + change));
            }
            toggle(matrix, x + 186, y + 6.5F, filter.enabled(), () -> filter.setEnabled(!filter.enabled()));
            y += 13;
        }
    }

    private void drawFooter(MatrixStack matrix, float mouseX, float mouseY) {
        HudStyle.rect(matrix, 12, 212, PANEL_WIDTH - 24, 1, 0.5F, HudStyle.BORDER);
        label(matrix, HudStyle.small(11), owner.status(), 15, 219, 20, 262, HudStyle.MUTED);
        if (owner.isCollecting()) {
            button(matrix, mouseX, mouseY, 289, 219, 95, "Остановить", true, owner::stop);
        } else {
            button(matrix, mouseX, mouseY, 289, 219, 95, "Запустить", true, () -> {
                if (flushSettings()) owner.start();
            });
        }
        button(matrix, mouseX, mouseY, 391, 219, 54, "Назад", false, this::close);
    }

    private void stepper(MatrixStack matrix, float mouseX, float mouseY, float x, float y, int value,
                         boolean editable, java.util.function.IntConsumer change) {
        HudStyle.rect(matrix, x, y, 39, 11, 3, HudStyle.BORDER);
        FontRenderer font = HudStyle.small(10);
        if (editable && !owner.isCollecting()) {
            Action minus = action(x, y, 12, 11, () -> edit(() -> change.accept(-1)));
            Action plus = action(x + 27, y, 12, 11, () -> edit(() -> change.accept(1)));
            if (minus.contains(mouseX, mouseY)) HudStyle.rect(matrix, x, y, 12, 11, 3, HudStyle.RAISED);
            if (plus.contains(mouseX, mouseY)) HudStyle.rect(matrix, x + 27, y, 12, 11, 3, HudStyle.RAISED);
            center(matrix, font, "−", x + 6, y, 11, HudStyle.accent());
            center(matrix, font, "+", x + 33, y, 11, HudStyle.accent());
        }
        center(matrix, font, Integer.toString(value), x + 19.5F, y, 11, HudStyle.TEXT);
    }

    private void toggle(MatrixStack matrix, float x, float centerY, boolean value, Runnable toggle) {
        HudStyle.toggle(matrix, x, centerY, value ? 1 : 0);
        if (!owner.isCollecting()) action(x - 3, centerY - 6, 20, 12, () -> edit(toggle));
    }

    private void button(MatrixStack matrix, float mouseX, float mouseY, int x, int y, int width, String text,
                        boolean primary, Runnable runnable) {
        Action button = action(x, y, width, 20, runnable);
        boolean hover = button.contains(mouseX, mouseY);
        int fill = primary ? HudStyle.accent(hover ? 0.34F : 0.21F) : hover ? HudStyle.RAISED : HudStyle.BORDER;
        HudStyle.outlined(matrix, x, y, width, 20, 5, fill, primary ? HudStyle.accent(0.45F) : HudStyle.BORDER, 0.75F);
        center(matrix, HudStyle.label(), text, x + width / 2.0F, y, 20, HudStyle.TEXT);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            float x = localX(click.x());
            float y = localY(click.y());
            for (Action action : actions) {
                if (action.contains(x, y)) {
                    action.run.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public void removed() { flushSettings(); }

    @Override
    public boolean shouldPause() { return false; }

    private boolean flushSettings() {
        if (!dirty) return true;
        if (!owner.save()) return false;
        dirty = false;
        return true;
    }

    private void edit(Runnable change) {
        change.run();
        dirty = true;
    }

    private Action action(float x, float y, float width, float height, Runnable run) {
        Action action = new Action(x, y, width, height, run);
        actions.add(action);
        return action;
    }

    private float scale() { return Math.min(1.0F, Math.min((width - 16F) / PANEL_WIDTH, (height - 16F) / PANEL_HEIGHT)); }
    private float left() { return (width - PANEL_WIDTH * scale()) / 2.0F; }
    private float top() { return (height - PANEL_HEIGHT * scale()) / 2.0F; }
    private float localX(double x) { return ((float) x - left()) / scale(); }
    private float localY(double y) { return ((float) y - top()) / scale(); }

    private static String displayName(CollectorItem item) {
        return switch (item.name()) {
            case "Зачарованное золотое яб" -> "Зачарованное золотое яблоко";
            case "Зелье Палладина" -> "Зелье Паладина";
            case "Перка" -> "Эндер-жемчуг";
            default -> item.name();
        };
    }

    private static void label(MatrixStack matrix, FontRenderer font, String text, float x, float y, float height,
                              int width, int color) {
        String visible = HudStyle.textWidth(font, text) <= width ? text
                : font.trimToWidth(text, width - 10) + "…";
        HudStyle.text(matrix, font, visible, x, y, height, color);
    }

    private static void center(MatrixStack matrix, FontRenderer font, String text, float x, float y,
                               float height, int color) {
        HudStyle.text(matrix, font, text, x - HudStyle.textWidth(font, text) / 2.0F, y, height, color);
    }

    private record Action(float x, float y, float width, float height, Runnable run) {
        boolean contains(float pointerX, float pointerY) {
            return pointerX >= x && pointerX < x + width && pointerY >= y && pointerY < y + height;
        }
    }
}
