package ru.recoin.implement.screens.menu.components.implement.other;

import lombok.Getter;
import ru.recoin.implement.screens.menu.MenuKit;
import ru.recoin.implement.screens.menu.MenuIcon;
import ru.recoin.implement.screens.menu.MenuStyle;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.ScissorManager;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.api.system.animation.Animation;
import java.util.HashMap;
import java.util.Map;
import ru.recoin.core.Main;
import ru.recoin.implement.screens.menu.components.AbstractComponent;

public class SearchComponent extends AbstractComponent {
    private static final float FONT_SIZE = 10.0F;
    private static final float TEXT_INSET = 11.0F;
    private static final int PLACEHOLDER = 0xFF565656;
    public static boolean typing = false;
    private boolean dragging;
    private final Map<String, Animation> transitions = new HashMap<>();
    private int cursorPosition = 0;
    private int selectionStart = -1;
    private int selectionEnd = -1;
    private long lastClickTime = 0;
    private float xOffset = 0;
    @Getter
    private String text = "";

    public void reset() {
        text = "";
        blur();
        cursorPosition = 0;
        xOffset = 0;
    }

    public void blur() {
        typing = false;
        dragging = false;
        clearSelection();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        FontRenderer font = MenuStyle.font(FONT_SIZE);

        boolean clear = !text.isEmpty();
        width = MenuStyle.SIDEBAR_WIDTH - MenuStyle.SIDEBAR_INSET * 2;
        height = 27;
        updateXOffset(font, cursorPosition);

        MenuStyle.fill(matrix, x, y, width, height, 8, MenuStyle.moduleBackground());
        MenuStyle.outline(matrix, x, y, width, height, 8, 1,
                ColorUtil.overCol(MenuStyle.SUBTLE_STROKE, ColorUtil.multAlpha(MenuStyle.accent(), 0.45F),
                        MenuStyle.toggleProgress(transitions, "focus", typing)));
        String emptyHint = ru.recoin.implement.screens.menu.MenuDescriptionLocalizer.isRussian() ? "Поиск..." : "Search...";
        String displayText = !clear && !typing ? emptyHint : text;
        float textX = x + TEXT_INSET - xOffset;

        ScissorManager scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), x + TEXT_INSET, y, textWidth(), height);

        if (typing && selectionStart != -1 && selectionEnd != -1 && selectionStart != selectionEnd) {
            int start = Math.max(0, Math.min(getStartOfSelection(), text.length()));
            int end = Math.max(0, Math.min(getEndOfSelection(), text.length()));
            if (start < end) {
                float selectionXStart = textX + font.getStringWidth(text.substring(0, start));
                float selectionXEnd = textX + font.getStringWidth(text.substring(0, end));
                float selectionWidth = selectionXEnd - selectionXStart;

                rectangle.render(ShapeProperties.create(matrix, selectionXStart, y + 7.5F, selectionWidth, 12)
                        .color(ColorUtil.multAlpha(MenuStyle.ACCENT, 0.25F))
                        .build());
            }
        }

        MenuKit.leftCentered(matrix, font, displayText, textX, y + height / 2, clear || typing ? MenuStyle.TEXT : PLACEHOLDER);

        long currentTime = System.currentTimeMillis();
        float caretAlpha = (float) (0.5 + 0.5 * Math.cos((currentTime % 1100) * Math.PI / 550));

        if (typing && (selectionStart == -1 || selectionStart == selectionEnd)) {
            float cursorX = font.getStringWidth(text.substring(0, cursorPosition));
            rectangle.render(ShapeProperties.create(matrix, textX + cursorX, y + 7.5F, 0.65F, 12).color(ColorUtil.multAlpha(0xFFE5E7EE, caretAlpha)).build());
        }
        scissor.pop();
        boolean hovered = MathUtil.isHovered(mouseX, mouseY, x + width - 23, y, 23, height);
        int iconColor = ColorUtil.overCol(PLACEHOLDER, MenuStyle.TEXT, MenuStyle.toggleProgress(transitions, "hover", hovered));
        if (clear) drawIcon(matrix, Fonts.getSize(20, Fonts.Type.COMBINED_ICONS), "\uE05C",
                x + width - 15, y + height / 2, iconColor);
        else MenuIcon.SEARCH.draw(matrix, x + width - 15, y + height / 2, iconColor);

        if (dragging) {
            cursorPosition = getCursorIndexAt(mouseX);

            if (selectionStart == -1) {
                selectionStart = cursorPosition + 1;
            }
            selectionEnd = cursorPosition;
        }
    }

    
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!text.isEmpty() && button == 0
                && MathUtil.isHovered(mouseX, mouseY, x + width - 23, y, 23, height)) {
            reset();
            return true;
        }
        if (MathUtil.isHovered(mouseX, mouseY, x, y, width, height) && button == 0) {
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastClickTime < 250) {
                selectionStart = 0;
                selectionEnd = text.length();
            } else {
                typing = true;
                dragging = true;
                lastClickTime = currentTime;
                cursorPosition = getCursorIndexAt(mouseX);
                selectionStart = cursorPosition;
                selectionEnd = cursorPosition;
            }
            return true;
        }
        blur();
        return false;
    }

    
    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    
    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (typing && (hasSelection() || MenuStyle.font(FONT_SIZE).getStringWidth(text) < width - 18)) {
            deleteSelectedText();
            text = text.substring(0, cursorPosition) + chr + text.substring(cursorPosition);
            cursorPosition++;
            clearSelection();
            return true;
        }
        return false;
    }


    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_F && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
            typing = true;
            return true;
        }
        if (typing) {
            if (hasControlDown()) switch (keyCode) {
                case GLFW.GLFW_KEY_A -> selectAllText();
                case GLFW.GLFW_KEY_V -> pasteFromClipboard();
                case GLFW.GLFW_KEY_C -> copyToClipboard();
            }
            else switch (keyCode) {
                case GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_KEY_ENTER -> handleTextModification(keyCode);
                case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT -> moveCursor(keyCode);
            }
        }
        return typing || super.keyPressed(keyCode, scanCode, modifiers);
    }

    
    private void pasteFromClipboard() {
        String clipboardText = GLFW.glfwGetClipboardString(window.getHandle());
        if (clipboardText != null) {
            replaceText(cursorPosition, cursorPosition, clipboardText);
        }
    }

    
    private void copyToClipboard() {
        if (hasSelection()) {
            GLFW.glfwSetClipboardString(window.getHandle(), getSelectedText());
        }
    }

    
    private void selectAllText() {
        selectionStart = 0;
        selectionEnd = text.length();
    }

    
    private void handleTextModification(int keyCode) {
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (hasSelection()) {
                replaceText(getStartOfSelection(), getEndOfSelection(), "");
            } else if (cursorPosition > 0) {
                replaceText(cursorPosition - 1, cursorPosition, "");
            }
        } else if (keyCode == GLFW.GLFW_KEY_ENTER) {
            typing = false;
        }
    }

    
    private void moveCursor(int keyCode) {
        if (keyCode == GLFW.GLFW_KEY_LEFT && cursorPosition > 0) {
            cursorPosition--;
        } else if (keyCode == GLFW.GLFW_KEY_RIGHT && cursorPosition < text.length()) {
            cursorPosition++;
        }
        updateSelectionAfterCursorMove();
    }


    private void updateSelectionAfterCursorMove() {
        if (hasShiftDown()) {
            if (selectionStart == -1) selectionStart = cursorPosition;
            selectionEnd = cursorPosition;
        } else {
            clearSelection();
        }
    }

    
    private void replaceText(int start, int end, String replacement) {
        if (start < 0) start = 0;
        if (end > text.length()) end = text.length();
        if (start > end) start = end;

        text = text.substring(0, start) + replacement + text.substring(end);
        cursorPosition = start + replacement.length();
        clearSelection();
    }

    
    private boolean hasSelection() {
        return selectionStart != -1 && selectionEnd != -1 && selectionStart != selectionEnd;
    }

    

    private String getSelectedText() {
        return text.substring(getStartOfSelection(), getEndOfSelection());
    }

    
    private int getStartOfSelection() {
        return Math.min(selectionStart, selectionEnd);
    }

    
    private int getEndOfSelection() {
        return Math.max(selectionStart, selectionEnd);
    }

    
    private void clearSelection() {
        selectionStart = -1;
        selectionEnd = -1;
    }

    
    private int getCursorIndexAt(double mouseX) {
        FontRenderer font = MenuStyle.font(FONT_SIZE);
        float relativeX = (float) mouseX - x - TEXT_INSET + xOffset;
        int position = 0;
        while (position < text.length()) {
            float textWidth = font.getStringWidth(text.substring(0, position + 1));
            if (textWidth > relativeX) {
                break;
            }
            position++;
        }
        return position;
    }
    private boolean hasControlDown() {
        return InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_LEFT_CONTROL)
                || InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_CONTROL);
    }

    private boolean hasShiftDown() {
        return InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    
    private void updateXOffset(FontRenderer font, int cursorPosition) {
        float cursorX = font.getStringWidth(text.substring(0, cursorPosition));
        if (cursorX < xOffset) {
            xOffset = cursorX;
        } else if (cursorX - xOffset > textWidth() - 2) {
            xOffset = cursorX - (textWidth() - 2);
        }
    }

    private float textWidth() {
        return Math.max(1, width - TEXT_INSET - 25);
    }

    private void drawIcon(MatrixStack matrix, FontRenderer font, String glyph, float centerX, float centerY, int color) {
        FontRenderer.TextBounds bounds = font.getStringBounds(glyph);
        font.drawString(matrix, glyph, centerX - bounds.x() - bounds.width() / 2,
                centerY - bounds.y() - bounds.height() / 2 - Render2DUtil.getTextYOffset(), color);
    }

    
    private void deleteSelectedText() {
        if (hasSelection()) {
            replaceText(getStartOfSelection(), getEndOfSelection(), "");
        }
    }
}
