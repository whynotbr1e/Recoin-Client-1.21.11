package ru.recoin.implement.features.modules.misc.emotes;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.features.modules.misc.Emotes;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.implement.screens.wheel.WheelKit;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class EmoteWheelScreen extends Screen {
    private static final float INNER_RADIUS = 52.0F;
    private static final float OUTER_RADIUS = 96.0F;
    private static final float ICON_RADIUS = 74.0F;
    private static final int ICON_SIZE = 24;
    private static final float DEAD_ZONE = 24.0F;
    private static final float SEGMENT_GAP_DEGREES = 2.5F;
    private static final int PICKER_COLUMNS = 5;
    private static final int PICKER_CELL_W = 58;
    private static final int PICKER_CELL_H = 64;
    private static final int PICKER_GAP = 4;
    private static final int PICKER_ROWS = 3;
    private static final int PICKER_PADDING = 8;
    private static final int PICKER_HEAD = 34;
    private static final int PICKER_PREVIEW = 136;
    private static final Pattern CATEGORY = Pattern.compile("^(.*?)\\s*\\((.+)\\)$");

    private final Emotes owner;
    private final InputUtil.Type openingType;
    private final int openingCode;
    private final float[] hoverProgress = new float[Emotes.SLOTS_PER_PAGE];
    private boolean consumeOpeningMouse;
    private boolean consumeOpeningKey;
    private boolean interacted;
    private final long[] lastFrame = new long[1];
    private long openedAt = System.currentTimeMillis();
    private int lastPickerSlot = -1;
    private int lastMouseX;
    private int lastMouseY;
    private int page;
    private int pickerSlot = -1;
    private int pickerRow;

    public EmoteWheelScreen(Emotes owner, InputUtil.Type openingType, int openingCode) {
        super(Text.literal("Emotes"));
        this.owner = owner;
        this.openingType = openingType;
        this.openingCode = openingCode;
        this.consumeOpeningMouse = openingType == InputUtil.Type.MOUSE;
        this.consumeOpeningKey = openingType == InputUtil.Type.KEYSYM;
    }

    @Override
    public void tick() {
        if (!owner.isState() || client == null || client.player == null || client.world == null) close();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    private void paint(DrawContext context, int mouseX, int mouseY) {
        WheelKit.begin(context, centerX(), centerY(), openedAt);
        WheelKit.dim(context, width, height, pickerSlot >= 0 ? 0x80000000 : 0x2E000000);
        MatrixStack matrices = MatrixStackCompat.from(context.getMatrices());
        if (pickerSlot >= 0) {
            drawPicker(context, matrices, mouseX, mouseY);
        } else {
            drawWheel(context, matrices, mouseX, mouseY);
        }
        WheelKit.end(context);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        try {
            if (pickerSlot != lastPickerSlot) {
                lastPickerSlot = pickerSlot;
                openedAt = System.currentTimeMillis();
            }
            paint(context, mouseX, mouseY);
        } finally {
            Render2DUtil.setQueuedShapeActive(false);
            Render2DUtil.setActiveContext(null);
        }
    }

    private void drawWheel(DrawContext context, MatrixStack matrices, int mouseX, int mouseY) {
        float centerX = centerX();
        float centerY = centerY();
        int hovered = hoverIndex(mouseX, mouseY);
        WheelKit.animate(hoverProgress, hovered, lastFrame);
        int count = Emotes.SLOTS_PER_PAGE;

        WheelKit.ringBlur(centerX, centerY, INNER_RADIUS, OUTER_RADIUS, SEGMENT_GAP_DEGREES, count);
        for (int index = 0; index < count; index++) {
            WheelKit.sector(context, centerX, centerY, INNER_RADIUS, OUTER_RADIUS, index, count, SEGMENT_GAP_DEGREES,
                    hoverProgress[index], emoteAt(index) == null, false, WheelKit.ACCENT);
        }
        WheelKit.hub(matrices, centerX, centerY);
        if (hovered >= 0) WheelKit.pointer(context, centerX, centerY, WheelKit.slotAngle(hovered, count), WheelKit.ACCENT);

        for (int index = 0; index < count; index++) {
            float angle = WheelKit.slotAngle(index, count);
            float radius = WheelKit.slotRadius(INNER_RADIUS, OUTER_RADIUS, hoverProgress[index]);
            float x = centerX + (float) Math.cos(angle) * radius;
            float y = centerY + (float) Math.sin(angle) * radius;
            EmoteRegistry.Emote emote = emoteAt(index);
            if (emote != null) {
                Render2DUtil.drawTexture(context, emote.icon(), x - ICON_SIZE / 2.0F, y - ICON_SIZE / 2.0F, ICON_SIZE);
            } else {
                WheelKit.plus(matrices, x, y, 9.5F, hoverProgress[index] > 0.5F ? WheelKit.TEXT : WheelKit.MUTED);
            }
        }

        String sub = "Страница " + (page + 1) + "/" + Emotes.PAGES;
        EmoteRegistry.Emote hoveredEmote = hovered >= 0 ? emoteAt(hovered) : null;
        if (EmoteRegistry.all().isEmpty()) {
            WheelKit.hubText(matrices, centerX, centerY, false, "Загрузка...", WheelKit.TEXT, sub, WheelKit.MUTED);
        } else if (hovered < 0) {
            WheelKit.hubText(matrices, centerX, centerY, false, "Эмоции", WheelKit.TEXT, sub, WheelKit.MUTED);
        } else if (hoveredEmote == null) {
            WheelKit.hubBadge(matrices, centerX, centerY, 0xFFFFFFFF);
            WheelKit.plus(matrices, centerX, WheelKit.hubIconY(centerY), 11.0F, 0xFFD5D8E0);
            WheelKit.hubText(matrices, centerX, centerY, true, "Пустой слот", WheelKit.TEXT, sub, WheelKit.MUTED);
        } else {
            Render2DUtil.drawTexture(context, hoveredEmote.icon(), centerX - 12.0F, WheelKit.hubIconY(centerY) - 12.0F, 24);
            WheelKit.hubText(matrices, centerX, centerY, true, title(hoveredEmote), WheelKit.TEXT, sub, WheelKit.MUTED);
        }

        boolean empty = hovered >= 0 && hoveredEmote == null;
        WheelKit.pills(matrices, centerX, centerY + 120.0F, List.of(
                new WheelKit.Pill('L', empty ? "Выбрать" : "Запустить", hovered < 0 ? 0.5F : 1.0F),
                new WheelKit.Pill('R', hovered < 0 ? "Стоп" : "Очистить", empty ? 0.45F : 1.0F),
                new WheelKit.Pill('M', "Страница", 1.0F)));
    }

    private void drawPicker(DrawContext context, MatrixStack matrices, int mouseX, int mouseY) {
        List<EmoteRegistry.Emote> emotes = new ArrayList<>(EmoteRegistry.all().values());
        pickerRow = clampRow(pickerRow, emotes.size());
        int panelWidth = pickerWidth();
        int panelHeight = pickerHeight();
        int x = (width - panelWidth) / 2;
        int y = (height - panelHeight - 30) / 2;
        WheelKit.panelBlur(x, y, panelWidth, panelHeight, 10.0F);
        MenuStyle.fill(matrices, x, y, panelWidth, panelHeight, 10.0F, WheelKit.PANEL);
        MenuStyle.outline(matrices, x, y, panelWidth, panelHeight, 10.0F, 0.6F, WheelKit.PANEL_OUTLINE);
        int slot = pickerSlot % Emotes.SLOTS_PER_PAGE;
        WheelKit.slotIndicator(context, x + PICKER_PADDING, y + 8, slot, Emotes.SLOTS_PER_PAGE);
        WheelKit.top(Fonts.getSize(19, Fonts.Type.INTER_BOLD), 19, matrices, "Выбери эмоцию", x + 32, y + 7, WheelKit.TEXT);
        WheelKit.top(Fonts.getSize(14, Fonts.Type.INTER_SEMI), 14, matrices, "Страница " + (page + 1) + ", слот " + (slot + 1), x + 32, y + 19, WheelKit.MUTED);

        int hovered = pickerIndex(mouseX, mouseY);
        int first = pickerRow * PICKER_COLUMNS;
        FontRenderer name = Fonts.getSize(14, Fonts.Type.INTER_SEMI);
        for (int offset = 0; offset < PICKER_COLUMNS * PICKER_ROWS && first + offset < emotes.size(); offset++) {
            int index = first + offset;
            float cellX = x + PICKER_PADDING + offset % PICKER_COLUMNS * (PICKER_CELL_W + PICKER_GAP);
            float cellY = y + PICKER_HEAD + offset / PICKER_COLUMNS * (PICKER_CELL_H + PICKER_GAP);
            boolean over = index == hovered;
            float hoverAmount = WheelKit.hover(this.getClass().getName() + index, over);
            MenuStyle.fill(matrices, cellX, cellY, PICKER_CELL_W, PICKER_CELL_H, 7.0F, 0x0AFFFFFF);
            WheelKit.hoverFill(matrices, cellX, cellY, PICKER_CELL_W, PICKER_CELL_H, 7.0F, hoverAmount);
            MenuStyle.outline(matrices, cellX, cellY, PICKER_CELL_W, PICKER_CELL_H, 7.0F, 0.6F, 0x0FFFFFFF);
            Render2DUtil.drawTexture(context, emotes.get(index).icon(), cellX + 8.0F, cellY + 4.0F, 42);
            String shown = WheelKit.fit(name, title(emotes.get(index)), PICKER_CELL_W - 4.0F);
            WheelKit.topCentered(name, 14, matrices, shown, cellX + PICKER_CELL_W / 2.0F, cellY + 50.0F, WheelKit.TEXT);
        }

        int gridHeight = PICKER_CELL_H * PICKER_ROWS + PICKER_GAP * (PICKER_ROWS - 1);
        int gridWidth = PICKER_CELL_W * PICKER_COLUMNS + PICKER_GAP * (PICKER_COLUMNS - 1);
        float trackX = x + PICKER_PADDING + gridWidth + 4;
        int rows = (emotes.size() + PICKER_COLUMNS - 1) / PICKER_COLUMNS;
        MenuStyle.fill(matrices, trackX, y + PICKER_HEAD, 2.0F, gridHeight, 1.0F, 0x0FFFFFFF);
        if (rows > PICKER_ROWS) {
            float thumb = Math.max(16.0F, gridHeight * PICKER_ROWS / (float) rows);
            float thumbY = (gridHeight - thumb) * pickerRow / (float) (rows - PICKER_ROWS);
            MenuStyle.fill(matrices, trackX, y + PICKER_HEAD + thumbY, 2.0F, thumb, 1.0F, ColorUtil.multAlpha(WheelKit.MUTED, 0.7F));
        }

        float previewX = trackX + 8.0F;
        float previewY = y + PICKER_HEAD;
        MenuStyle.fill(matrices, previewX, previewY, PICKER_PREVIEW, gridHeight, 8.0F, 0x0AFFFFFF);
        MenuStyle.outline(matrices, previewX, previewY, PICKER_PREVIEW, gridHeight, 8.0F, 0.6F, 0x0FFFFFFF);
        if (hovered >= 0 && hovered < emotes.size()) {
            EmoteRegistry.Emote emote = emotes.get(hovered);
            Render2DUtil.drawTexture(context, emote.icon(), previewX + 18.0F, previewY + 14.0F, 100);
            FontRenderer big = Fonts.getSize(22, Fonts.Type.INTER_BOLD);
            WheelKit.topCentered(big, 22, matrices, WheelKit.fit(big, title(emote), PICKER_PREVIEW - 12.0F), previewX + PICKER_PREVIEW / 2.0F, previewY + 122.0F, WheelKit.TEXT);
            String category = category(emote);
            if (!category.isEmpty()) {
                WheelKit.topCentered(Fonts.getSize(15, Fonts.Type.INTER_SEMI), 15, matrices, category, previewX + PICKER_PREVIEW / 2.0F, previewY + 138.0F, WheelKit.ACCENT);
            }
            WheelKit.topCentered(name, 14, matrices, "Клик: поставить в слот " + (slot + 1), previewX + PICKER_PREVIEW / 2.0F, previewY + 158.0F, WheelKit.MUTED);
        } else {
            WheelKit.topCentered(name, 14, matrices, "Наведи на эмоцию", previewX + PICKER_PREVIEW / 2.0F, previewY + gridHeight / 2.0F, WheelKit.MUTED);
        }
        WheelKit.pills(matrices, width / 2.0F, y + panelHeight + 9.0F, List.of(
                new WheelKit.Pill('L', "Выбрать", 1.0F),
                new WheelKit.Pill('R', "Назад", 1.0F),
                new WheelKit.Pill('M', "Прокрутка", 1.0F)));
    }

    private static String title(EmoteRegistry.Emote emote) {
        Matcher matcher = CATEGORY.matcher(emote.name());
        return matcher.matches() ? matcher.group(1) : emote.name();
    }

    private static String category(EmoteRegistry.Emote emote) {
        Matcher matcher = CATEGORY.matcher(emote.name());
        return matcher.matches() ? matcher.group(2) : "";
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int button = click.buttonInfo().button();
        if (consumeOpeningMouse && button == openingCode) {
            consumeOpeningMouse = false;
            return true;
        }
        consumeOpeningMouse = false;

        if (pickerSlot >= 0) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                pickerSlot = -1;
            } else if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                List<EmoteRegistry.Emote> emotes = new ArrayList<>(EmoteRegistry.all().values());
                int index = pickerIndex(click.x(), click.y());
                if (index >= 0 && index < emotes.size()) {
                    owner.setSlot(pickerSlot, emotes.get(index).id());
                    pickerSlot = -1;
                }
            }
            return true;
        }

        int hovered = hoverIndex(click.x(), click.y());
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && hovered >= 0) {
            EmoteRegistry.Emote emote = emoteAt(hovered);
            if (emote == null) {
                interacted = true;
                pickerSlot = slotIndex(hovered);
                pickerRow = 0;
            } else {
                close();
                owner.play(emote);
            }
        } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            interacted = true;
            if (hovered >= 0) {
                owner.setSlot(slotIndex(hovered), null);
            } else {
                owner.stopEmote();
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (vertical == 0.0D) return true;
        int step = vertical < 0.0D ? 1 : -1;
        if (pickerSlot >= 0) {
            pickerRow = clampRow(pickerRow + step, EmoteRegistry.all().size());
        } else {
            page = Math.floorMod(page + step, Emotes.PAGES);
        }
        return true;
    }

    public void releaseSelection() {
        if (pickerSlot >= 0 || interacted) return;
        double mouseX = client.mouse.getScaledX(client.getWindow());
        double mouseY = client.mouse.getScaledY(client.getWindow());
        int hovered = hoverIndex(mouseX, mouseY);
        EmoteRegistry.Emote emote = hovered >= 0 ? emoteAt(hovered) : null;
        close();
        if (emote != null) owner.play(emote);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (consumeOpeningKey && input.key() == openingCode) {
            consumeOpeningKey = false;
            return true;
        }
        consumeOpeningKey = false;
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (pickerSlot >= 0) {
                pickerSlot = -1;
            } else {
                close();
            }
        }
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        if (client != null && client.currentScreen == this) {
            WheelKit.fade(context -> paint(context, lastMouseX, lastMouseY));
            client.setScreen(null);
        }
    }

    @Override
    public void removed() {
        owner.onScreenRemoved(this);
        super.removed();
    }

    private EmoteRegistry.Emote emoteAt(int index) {
        return EmoteRegistry.find(owner.slot(slotIndex(index)));
    }

    private int slotIndex(int index) {
        return page * Emotes.SLOTS_PER_PAGE + index;
    }

    private float centerX() {
        return width / 2.0F;
    }

    private float centerY() {
        return height / 2.0F - 6.0F;
    }

    private int hoverIndex(double mouseX, double mouseY) {
        float dx = (float) mouseX - centerX();
        float dy = (float) mouseY - centerY();
        if (Math.sqrt(dx * dx + dy * dy) < DEAD_ZONE) return -1;
        float segment = (float) Math.PI * 2.0F / Emotes.SLOTS_PER_PAGE;
        float start = -((float) Math.PI / 2.0F) - segment / 2.0F;
        float angle = (float) Math.atan2(dy, dx);
        while (angle < start) angle += (float) Math.PI * 2.0F;
        return Math.floorMod((int) Math.floor((angle - start) / segment), Emotes.SLOTS_PER_PAGE);
    }

    private float segmentAngle(int index) {
        return -((float) Math.PI / 2.0F) + index * (float) Math.PI * 2.0F / Emotes.SLOTS_PER_PAGE;
    }

    private int pickerWidth() {
        return PICKER_PADDING * 2 + PICKER_CELL_W * PICKER_COLUMNS + PICKER_GAP * (PICKER_COLUMNS - 1) + 12 + PICKER_PREVIEW;
    }

    private int pickerHeight() {
        return PICKER_HEAD + PICKER_PADDING + PICKER_CELL_H * PICKER_ROWS + PICKER_GAP * (PICKER_ROWS - 1);
    }

    private int pickerIndex(double mouseX, double mouseY) {
        int left = (width - pickerWidth()) / 2 + PICKER_PADDING;
        int top = (height - pickerHeight() - 30) / 2 + PICKER_HEAD;
        int column = (int) Math.floor((mouseX - left) / (PICKER_CELL_W + PICKER_GAP));
        int row = (int) Math.floor((mouseY - top) / (PICKER_CELL_H + PICKER_GAP));
        if (column < 0 || column >= PICKER_COLUMNS || row < 0 || row >= PICKER_ROWS) return -1;
        return (pickerRow + row) * PICKER_COLUMNS + column;
    }

    private static int clampRow(int row, int count) {
        int rows = (count + PICKER_COLUMNS - 1) / PICKER_COLUMNS;
        return Math.max(0, Math.min(row, Math.max(0, rows - PICKER_ROWS)));
    }
}
