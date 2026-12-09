package ru.recoin.implement.screens.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.core.Main;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ScriptCodeEditor {
    private static final float FONT_SIZE = 10.5F;
    private static final float LINE_HEIGHT = 14.5F;
    private static final float GUTTER = 30.0F;
    private static final int KEYWORD = 0xFFC792EA;
    private static final int STRING = 0xFFC3E88D;
    private static final int NUMBER = 0xFFF78C6C;
    private static final int COMMENT = 0xFF687384;
    private static final int ANNOTATION = 0xFFFFCB6B;
    private static final int TYPE = 0xFF82AAFF;
    private static final Set<String> KEYWORDS = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const", "continue", "default",
            "do", "double", "else", "enum", "extends", "final", "finally", "float", "for", "goto", "if", "implements", "import",
            "instanceof", "int", "interface", "long", "native", "new", "package", "private", "protected", "public", "return",
            "short", "static", "strictfp", "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try",
            "void", "volatile", "while", "var", "record", "yield", "true", "false", "null", "sealed", "permits"
    );

    private final List<StringBuilder> lines = new ArrayList<>();
    private final List<CachedLine> lineCache = new ArrayList<>();
    private final Deque<Snapshot> undo = new ArrayDeque<>();
    private final Deque<Snapshot> redo = new ArrayDeque<>();
    private final Map<Integer, String> problems = new HashMap<>();
    private static final List<String> LINE_NUMBERS = new ArrayList<>();
    private int caretLine;
    private int caretColumn;
    private int anchorLine = -1;
    private int anchorColumn = -1;
    private float scroll;
    private float smoothScroll;
    private float scrollX;
    private boolean focused;
    private boolean dragging;
    private boolean dirty;
    private long lastEdit;
    private long caretMoved;
    private float boxX;
    private float boxY;
    private float boxWidth;
    private float boxHeight;
    private Runnable saveAction;
    private boolean chrome = true;

    public ScriptCodeEditor() {
        lines.add(new StringBuilder());
    }

    public void onSave(Runnable action) {
        this.saveAction = action;
    }

    public void setText(String text) {
        lines.clear();
        lineCache.clear();
        for (String line : (text == null ? "" : text.replace("\r", "").replace("\t", "    ")).split("\n", -1)) lines.add(new StringBuilder(line));
        if (lines.isEmpty()) lines.add(new StringBuilder());
        caretLine = 0;
        caretColumn = 0;
        clearSelection();
        scroll = 0;
        smoothScroll = 0;
        scrollX = 0;
        undo.clear();
        redo.clear();
        dirty = false;
    }

    public String getText() {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) builder.append('\n');
            builder.append(lines.get(i));
        }
        return builder.toString();
    }

    public boolean isDirty() {
        return dirty;
    }

    public void markSaved() {
        dirty = false;
    }

    public boolean isFocused() {
        return focused;
    }

    public void setFocused(boolean focused) {
        this.focused = focused;
        if (!focused) dragging = false;
    }

    public void setProblems(List<String> messages) {
        problems.clear();
        for (String message : messages) {
            int colon = message.indexOf(".java:");
            if (colon < 0) continue;
            int start = colon + 6;
            int end = start;
            while (end < message.length() && Character.isDigit(message.charAt(end))) end++;
            if (end == start) continue;
            try {
                int line = Integer.parseInt(message.substring(start, end)) - 1;
                String text = message.substring(Math.min(message.length(), end + 3)).trim();
                problems.merge(line, text, (a, b) -> a + "; " + b);
            } catch (NumberFormatException ignored) {
            }
        }
    }

    public int lineCount() {
        return lines.size();
    }

    public int caretLine() {
        return caretLine;
    }

    public int caretColumn() {
        return caretColumn;
    }

    public String problemAtCaret() {
        return problems.get(caretLine);
    }

    public void render(MatrixStack matrix, float x, float y, float width, float height, int mouseX, int mouseY) {
        boxX = x;
        boxY = y;
        boxWidth = width;
        boxHeight = height;
        FontRenderer font = MenuStyle.font(FONT_SIZE);
        if (chrome) {
            MenuStyle.fill(matrix, x, y, width, height, 6, 0x22000000);
            MenuStyle.outline(matrix, x, y, width, height, 6, 0.6F, focused ? ColorUtil.multAlpha(MenuStyle.accent(), 0.7F) : MenuStyle.border());
        }
        float content = lines.size() * LINE_HEIGHT + 8;
        float max = Math.max(0, content - height);
        scroll = Math.max(-max, Math.min(0, scroll));
        smoothScroll = (float) MathUtil.interpolateSmooth(2, smoothScroll, scroll);
        smoothScroll = Math.max(-max, Math.min(0, smoothScroll));
        float textX = x + GUTTER + 4;
        float textWidth = width - GUTTER - 10;
        if (System.currentTimeMillis() - caretMoved < 60) keepCaretVisible(font, textWidth);
        var scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), x + 1, y + 1, width - 2, height - 2);
        try {
            int first = Math.max(0, (int) Math.floor(-smoothScroll / LINE_HEIGHT));
            int last = Math.min(lines.size() - 1, first + (int) Math.ceil(height / LINE_HEIGHT) + 1);
            boolean comment = commentState(first);
            for (int i = first; i <= last; i++) {
                float lineY = y + 4 + i * LINE_HEIGHT + smoothScroll;
                if (problems.containsKey(i)) {
                    MenuStyle.fill(matrix, x + GUTTER + 1, lineY - 1, width - GUTTER - 2, LINE_HEIGHT, 0, ColorUtil.multAlpha(MenuKit.RED, 0.09F));
                } else if (i == caretLine) {
                    MenuStyle.fill(matrix, x + GUTTER + 1, lineY - 1, width - GUTTER - 2, LINE_HEIGHT, 0, 0x0AFFFFFF);
                }
                String number = lineNumber(i + 1);
                int numberColor = problems.containsKey(i) ? MenuKit.RED : i == caretLine ? MenuStyle.TEXT : ColorUtil.multAlpha(MenuStyle.MUTED, 0.45F);
                font.drawString(matrix, number, x + GUTTER - 4 - font.getStringWidth(number), lineY, numberColor);
                drawSelection(matrix, font, i, textX - scrollX, lineY);
                comment = drawLine(matrix, font, i, textX - scrollX, lineY, comment, x + GUTTER + 2, x + width);
            }
            if (focused && (System.currentTimeMillis() - caretMoved < 500 || System.currentTimeMillis() % 1000 < 520)) {
                float caretX = textX - scrollX + font.getStringWidth(lines.get(caretLine).substring(0, Math.min(caretColumn, lines.get(caretLine).length())));
                float caretY = y + 4 + caretLine * LINE_HEIGHT + smoothScroll;
                MenuStyle.fill(matrix, caretX, caretY - 1, 0.8F, LINE_HEIGHT - 1, 0, MenuStyle.TEXT);
            }
        } finally {
            scissor.pop();
        }
        MenuKit.scrollbar(matrix, x + width - 4, y + 2, height - 4, content, smoothScroll);
    }

    public void setChrome(boolean chrome) {
        this.chrome = chrome;
    }

    public int hoveredLine(int mouseX, int mouseY) {
        if (mouseX < boxX || mouseX > boxX + boxWidth || mouseY < boxY || mouseY > boxY + boxHeight) return -1;
        return (int) Math.floor((mouseY - boxY - 4 - smoothScroll) / LINE_HEIGHT);
    }

    public String problem(int line) {
        return problems.get(line);
    }

    public int problemCount() {
        return problems.size();
    }

    public float lineBottom(int line) {
        return boxY + 4 + (line + 1) * LINE_HEIGHT + smoothScroll;
    }

    public boolean lineVisible(int line) {
        float top = boxY + 4 + line * LINE_HEIGHT + smoothScroll;
        return top >= boxY && top + LINE_HEIGHT <= boxY + boxHeight;
    }

    public void goToLine(int line) {
        caretLine = Math.max(0, Math.min(lines.size() - 1, line));
        caretColumn = Math.min(caretColumn, lines.get(caretLine).length());
        clearSelection();
        focused = true;
        float target = caretLine * LINE_HEIGHT - boxHeight / 3;
        scroll = -Math.max(0, target);
        caretMoved = System.currentTimeMillis();
    }

    private void keepCaretVisible(FontRenderer font, float textWidth) {
        float caretY = caretLine * LINE_HEIGHT;
        if (caretY + smoothScroll < 0) scroll = -caretY;
        if (caretY + LINE_HEIGHT + 8 + scroll > boxHeight) scroll = -(caretY + LINE_HEIGHT + 8 - boxHeight);
        float caretX = font.getStringWidth(lines.get(caretLine).substring(0, Math.min(caretColumn, lines.get(caretLine).length())));
        if (caretX - scrollX > textWidth - 10) scrollX = caretX - textWidth + 20;
        if (caretX - scrollX < 0) scrollX = Math.max(0, caretX - 20);
    }

    private boolean commentState(int untilLine) {
        boolean inside = false;
        for (int i = 0; i < untilLine && i < lines.size(); i++) {
            StringBuilder line = lines.get(i);
            int index = 0;
            while (index < line.length()) {
                if (inside) {
                    int end = line.indexOf("*/", index);
                    if (end < 0) break;
                    inside = false;
                    index = end + 2;
                } else {
                    char c = line.charAt(index);
                    if (c == '"' || c == '\'') {
                        index = skipString(line, index);
                    } else if (startsWith(line, "//", index)) {
                        break;
                    } else if (startsWith(line, "/*", index)) {
                        inside = true;
                        index += 2;
                    } else {
                        index++;
                    }
                }
            }
        }
        return inside;
    }

    private static boolean startsWith(CharSequence text, String prefix, int offset) {
        int len = prefix.length();
        if (offset + len > text.length()) return false;
        for (int i = 0; i < len; i++) {
            if (text.charAt(offset + i) != prefix.charAt(i)) return false;
        }
        return true;
    }

    private int skipString(CharSequence line, int start) {
        char quote = line.charAt(start);
        int index = start + 1;
        while (index < line.length()) {
            char c = line.charAt(index);
            if (c == '\\') index += 2;
            else if (c == quote) return index + 1;
            else index++;
        }
        return line.length();
    }

    private boolean drawLine(MatrixStack matrix, FontRenderer font, int lineIndex, float x, float y, boolean comment, float left, float right) {
        CachedLine cached = lineIndex < lineCache.size() ? lineCache.get(lineIndex) : null;
        StringBuilder sb = lines.get(lineIndex);
        if (cached == null || cached.commentIn != comment || cached.font != font || !matches(sb, cached.text)) {
            cached = tokenizeLine(sb.toString(), comment, font);
            while (lineCache.size() <= lineIndex) lineCache.add(null);
            lineCache.set(lineIndex, cached);
        }
        float cursor = x;
        for (Token token : cached.tokens) {
            if (cursor + token.width >= left && cursor <= right) font.drawString(matrix, token.text, cursor, y, token.color);
            cursor += token.width;
            if (cursor > right) break;
        }
        return cached.commentOut;
    }

    private CachedLine tokenizeLine(String line, boolean comment, FontRenderer font) {
        boolean commentIn = comment;
        List<Token> tokens = new ArrayList<>();
        int index = 0;
        while (index < line.length()) {
            int start = index;
            int color;
            if (comment) {
                int end = line.indexOf("*/", index);
                index = end < 0 ? line.length() : end + 2;
                comment = end < 0;
                color = COMMENT;
            } else {
                char c = line.charAt(index);
                if (line.startsWith("//", index)) {
                    index = line.length();
                    color = COMMENT;
                } else if (line.startsWith("/*", index)) {
                    int end = line.indexOf("*/", index + 2);
                    index = end < 0 ? line.length() : end + 2;
                    comment = end < 0;
                    color = COMMENT;
                } else if (c == '"' || c == '\'') {
                    index = skipString(line, index);
                    color = STRING;
                } else if (c == '@') {
                    index++;
                    while (index < line.length() && Character.isJavaIdentifierPart(line.charAt(index))) index++;
                    color = ANNOTATION;
                } else if (Character.isDigit(c)) {
                    while (index < line.length() && (Character.isLetterOrDigit(line.charAt(index)) || line.charAt(index) == '.' || line.charAt(index) == '_')) index++;
                    color = NUMBER;
                } else if (Character.isJavaIdentifierStart(c)) {
                    while (index < line.length() && Character.isJavaIdentifierPart(line.charAt(index))) index++;
                    String word = line.substring(start, index);
                    color = KEYWORDS.contains(word) ? KEYWORD : Character.isUpperCase(c) ? TYPE : MenuStyle.TEXT;
                } else {
                    while (index < line.length()) {
                        char next = line.charAt(index);
                        if (Character.isJavaIdentifierStart(next) || Character.isDigit(next) || next == '"' || next == '\'' || next == '@'
                                || line.startsWith("//", index) || line.startsWith("/*", index)) break;
                        index++;
                    }
                    if (index == start) index++;
                    color = ColorUtil.multAlpha(MenuStyle.TEXT, 0.85F);
                }
            }
            String token = line.substring(start, index);
            tokens.add(new Token(token, color, font.getStringWidth(token)));
        }
        return new CachedLine(line, commentIn, comment, font, tokens.toArray(new Token[0]));
    }

    private static boolean matches(StringBuilder sb, String text) {
        if (sb.length() != text.length()) return false;
        for (int i = 0; i < sb.length(); i++) {
            if (sb.charAt(i) != text.charAt(i)) return false;
        }
        return true;
    }

    private static String lineNumber(int number) {
        while (LINE_NUMBERS.size() <= number) LINE_NUMBERS.add(Integer.toString(LINE_NUMBERS.size()));
        return LINE_NUMBERS.get(number);
    }

    private record Token(String text, int color, float width) {
    }

    private record CachedLine(String text, boolean commentIn, boolean commentOut, FontRenderer font, Token[] tokens) {
    }

    private void drawSelection(MatrixStack matrix, FontRenderer font, int line, float x, float y) {
        if (!hasSelection()) return;
        int[] range = range();
        if (line < range[0] || line > range[2]) return;
        String text = lines.get(line).toString();
        int from = line == range[0] ? Math.min(range[1], text.length()) : 0;
        int to = line == range[2] ? Math.min(range[3], text.length()) : text.length();
        float startX = x + font.getStringWidth(text.substring(0, from));
        float endX = x + font.getStringWidth(text.substring(0, to)) + (line != range[2] ? 3 : 0);
        if (endX > startX) MenuStyle.fill(matrix, startX, y - 1, endX - startX, LINE_HEIGHT, 0, ColorUtil.multAlpha(MenuStyle.accent(), 0.32F));
    }

    private boolean hasSelection() {
        return anchorLine >= 0 && (anchorLine != caretLine || anchorColumn != caretColumn);
    }

    private int[] range() {
        boolean anchorFirst = anchorLine < caretLine || anchorLine == caretLine && anchorColumn <= caretColumn;
        return anchorFirst ? new int[]{anchorLine, anchorColumn, caretLine, caretColumn} : new int[]{caretLine, caretColumn, anchorLine, anchorColumn};
    }

    private void clearSelection() {
        anchorLine = -1;
        anchorColumn = -1;
    }

    private String selectedText() {
        if (!hasSelection()) return "";
        int[] range = range();
        StringBuilder builder = new StringBuilder();
        for (int line = range[0]; line <= range[2]; line++) {
            String text = lines.get(line).toString();
            int from = line == range[0] ? Math.min(range[1], text.length()) : 0;
            int to = line == range[2] ? Math.min(range[3], text.length()) : text.length();
            builder.append(text, from, to);
            if (line != range[2]) builder.append('\n');
        }
        return builder.toString();
    }

    private void deleteSelection() {
        if (!hasSelection()) return;
        int[] range = range();
        StringBuilder first = lines.get(range[0]);
        String tail = lines.get(range[2]).substring(Math.min(range[3], lines.get(range[2]).length()));
        first.setLength(Math.min(range[1], first.length()));
        first.append(tail);
        for (int i = range[2]; i > range[0]; i--) lines.remove(i);
        caretLine = range[0];
        caretColumn = range[1];
        clearSelection();
    }

    private void insert(String text) {
        deleteSelection();
        String normalized = text.replace("\r", "").replace("\t", "    ");
        String[] parts = normalized.split("\n", -1);
        StringBuilder line = lines.get(caretLine);
        String tail = line.substring(caretColumn);
        line.setLength(caretColumn);
        line.append(parts[0]);
        int column = line.length();
        for (int i = 1; i < parts.length; i++) {
            lines.add(caretLine + i, new StringBuilder(parts[i]));
        }
        caretLine += parts.length - 1;
        if (parts.length > 1) column = lines.get(caretLine).length();
        lines.get(caretLine).append(tail);
        caretColumn = column;
        changed();
    }

    private void changed() {
        dirty = true;
        caretMoved = System.currentTimeMillis();
    }

    private void remember() {
        long now = System.currentTimeMillis();
        if (now - lastEdit > 700 || undo.isEmpty()) {
            undo.push(new Snapshot(getText(), caretLine, caretColumn));
            while (undo.size() > 200) undo.removeLast();
            redo.clear();
        }
        lastEdit = now;
    }

    private void restore(Deque<Snapshot> from, Deque<Snapshot> to) {
        if (from.isEmpty()) return;
        to.push(new Snapshot(getText(), caretLine, caretColumn));
        Snapshot snapshot = from.pop();
        String text = snapshot.text;
        lines.clear();
        for (String line : text.split("\n", -1)) lines.add(new StringBuilder(line));
        caretLine = Math.min(snapshot.line, lines.size() - 1);
        caretColumn = Math.min(snapshot.column, lines.get(caretLine).length());
        clearSelection();
        lastEdit = 0;
        changed();
    }

    private void move(int line, int column, boolean select) {
        if (select) {
            if (anchorLine < 0) {
                anchorLine = caretLine;
                anchorColumn = caretColumn;
            }
        } else {
            clearSelection();
        }
        caretLine = Math.max(0, Math.min(lines.size() - 1, line));
        caretColumn = Math.max(0, Math.min(lines.get(caretLine).length(), column));
        caretMoved = System.currentTimeMillis();
    }

    private int indentOf(String line) {
        int count = 0;
        while (count < line.length() && line.charAt(count) == ' ') count++;
        return count;
    }

    public boolean keyPressed(int key, int modifiers) {
        if (!focused) return false;
        boolean control = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        MinecraftClient client = MinecraftClient.getInstance();
        if (control) {
            switch (key) {
                case GLFW.GLFW_KEY_S -> {
                    if (saveAction != null) saveAction.run();
                    return true;
                }
                case GLFW.GLFW_KEY_A -> {
                    anchorLine = 0;
                    anchorColumn = 0;
                    caretLine = lines.size() - 1;
                    caretColumn = lines.get(caretLine).length();
                    return true;
                }
                case GLFW.GLFW_KEY_C -> {
                    if (hasSelection()) client.keyboard.setClipboard(selectedText());
                    else client.keyboard.setClipboard(lines.get(caretLine).toString() + "\n");
                    return true;
                }
                case GLFW.GLFW_KEY_X -> {
                    remember();
                    if (hasSelection()) {
                        client.keyboard.setClipboard(selectedText());
                        deleteSelection();
                    } else {
                        client.keyboard.setClipboard(lines.get(caretLine).toString() + "\n");
                        if (lines.size() > 1) lines.remove(caretLine);
                        else lines.get(0).setLength(0);
                        move(caretLine, 0, false);
                    }
                    changed();
                    return true;
                }
                case GLFW.GLFW_KEY_V -> {
                    String clip = client.keyboard.getClipboard();
                    if (clip != null && !clip.isEmpty()) {
                        lastEdit = 0;
                        remember();
                        insert(clip);
                        lastEdit = 0;
                    }
                    return true;
                }
                case GLFW.GLFW_KEY_Z -> {
                    if (shift) restore(redo, undo);
                    else restore(undo, redo);
                    return true;
                }
                case GLFW.GLFW_KEY_Y -> {
                    restore(redo, undo);
                    return true;
                }
                case GLFW.GLFW_KEY_D -> {
                    remember();
                    lines.add(caretLine + 1, new StringBuilder(lines.get(caretLine)));
                    move(caretLine + 1, caretColumn, false);
                    changed();
                    return true;
                }
                case GLFW.GLFW_KEY_SLASH -> {
                    remember();
                    toggleComment();
                    return true;
                }
                case GLFW.GLFW_KEY_HOME -> {
                    move(0, 0, shift);
                    return true;
                }
                case GLFW.GLFW_KEY_END -> {
                    move(lines.size() - 1, Integer.MAX_VALUE, shift);
                    return true;
                }
                case GLFW.GLFW_KEY_LEFT -> {
                    move(caretLine, wordLeft(), shift);
                    return true;
                }
                case GLFW.GLFW_KEY_RIGHT -> {
                    move(caretLine, wordRight(), shift);
                    return true;
                }
                default -> {
                    return true;
                }
            }
        }
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> {
                setFocused(false);
                return true;
            }
            case GLFW.GLFW_KEY_LEFT -> {
                if (!shift && hasSelection()) {
                    int[] range = range();
                    move(range[0], range[1], false);
                } else if (caretColumn > 0) move(caretLine, caretColumn - 1, shift);
                else if (caretLine > 0) move(caretLine - 1, Integer.MAX_VALUE, shift);
            }
            case GLFW.GLFW_KEY_RIGHT -> {
                if (!shift && hasSelection()) {
                    int[] range = range();
                    move(range[2], range[3], false);
                } else if (caretColumn < lines.get(caretLine).length()) move(caretLine, caretColumn + 1, shift);
                else if (caretLine < lines.size() - 1) move(caretLine + 1, 0, shift);
            }
            case GLFW.GLFW_KEY_UP -> move(caretLine - 1, caretColumn, shift);
            case GLFW.GLFW_KEY_DOWN -> move(caretLine + 1, caretColumn, shift);
            case GLFW.GLFW_KEY_PAGE_UP -> move(caretLine - (int) (boxHeight / LINE_HEIGHT), caretColumn, shift);
            case GLFW.GLFW_KEY_PAGE_DOWN -> move(caretLine + (int) (boxHeight / LINE_HEIGHT), caretColumn, shift);
            case GLFW.GLFW_KEY_HOME -> {
                int indent = indentOf(lines.get(caretLine).toString());
                move(caretLine, caretColumn == indent ? 0 : indent, shift);
            }
            case GLFW.GLFW_KEY_END -> move(caretLine, Integer.MAX_VALUE, shift);
            case GLFW.GLFW_KEY_BACKSPACE -> {
                remember();
                if (hasSelection()) deleteSelection();
                else if (caretColumn > 0) {
                    StringBuilder line = lines.get(caretLine);
                    int remove = 1;
                    if (caretColumn >= 4 && line.substring(0, caretColumn).isBlank()) remove = ((caretColumn - 1) % 4) + 1;
                    line.delete(caretColumn - remove, caretColumn);
                    caretColumn -= remove;
                } else if (caretLine > 0) {
                    StringBuilder previous = lines.get(caretLine - 1);
                    int column = previous.length();
                    previous.append(lines.remove(caretLine));
                    caretLine--;
                    caretColumn = column;
                }
                changed();
            }
            case GLFW.GLFW_KEY_DELETE -> {
                remember();
                if (hasSelection()) deleteSelection();
                else if (caretColumn < lines.get(caretLine).length()) lines.get(caretLine).deleteCharAt(caretColumn);
                else if (caretLine < lines.size() - 1) lines.get(caretLine).append(lines.remove(caretLine + 1));
                changed();
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                remember();
                deleteSelection();
                String current = lines.get(caretLine).toString();
                int indent = indentOf(current);
                String before = current.substring(0, caretColumn).stripTrailing();
                String after = current.substring(caretColumn).strip();
                boolean open = before.endsWith("{") || before.endsWith("(") || before.endsWith("->");
                int nextIndent = indent + (open ? 4 : 0);
                if (open && (after.startsWith("}") || after.startsWith(")"))) {
                    insert("\n" + " ".repeat(nextIndent) + "\n" + " ".repeat(indent));
                    move(caretLine - 1, nextIndent, false);
                } else {
                    insert("\n" + " ".repeat(nextIndent));
                }
                lastEdit = 0;
            }
            case GLFW.GLFW_KEY_TAB -> {
                remember();
                if (shift) {
                    StringBuilder line = lines.get(caretLine);
                    int remove = Math.min(4, indentOf(line.toString()));
                    line.delete(0, remove);
                    caretColumn = Math.max(0, caretColumn - remove);
                    changed();
                } else {
                    insert(" ".repeat(4 - caretColumn % 4));
                }
            }
            default -> {
                return true;
            }
        }
        return true;
    }

    private void toggleComment() {
        int from = caretLine;
        int to = caretLine;
        if (hasSelection()) {
            int[] range = range();
            from = range[0];
            to = range[2];
        }
        boolean all = true;
        for (int i = from; i <= to; i++) {
            if (!lines.get(i).toString().strip().startsWith("//") && !lines.get(i).toString().isBlank()) all = false;
        }
        for (int i = from; i <= to; i++) {
            StringBuilder line = lines.get(i);
            int indent = indentOf(line.toString());
            if (all) {
                int at = line.indexOf("//");
                if (at >= 0) line.delete(at, Math.min(line.length(), at + (line.length() > at + 2 && line.charAt(at + 2) == ' ' ? 3 : 2)));
            } else if (!line.toString().isBlank()) {
                line.insert(indent, "// ");
            }
        }
        caretColumn = Math.min(caretColumn, lines.get(caretLine).length());
        changed();
    }

    private int wordLeft() {
        String line = lines.get(caretLine).toString();
        int index = Math.min(caretColumn, line.length());
        while (index > 0 && !Character.isJavaIdentifierPart(line.charAt(index - 1))) index--;
        while (index > 0 && Character.isJavaIdentifierPart(line.charAt(index - 1))) index--;
        return index;
    }

    private int wordRight() {
        String line = lines.get(caretLine).toString();
        int index = Math.min(caretColumn, line.length());
        while (index < line.length() && !Character.isJavaIdentifierPart(line.charAt(index))) index++;
        while (index < line.length() && Character.isJavaIdentifierPart(line.charAt(index))) index++;
        return index;
    }

    public boolean charTyped(char character) {
        if (!focused || Character.isISOControl(character)) return false;
        remember();
        if (character == '}') {
            StringBuilder line = lines.get(caretLine);
            if (!hasSelection() && line.substring(0, caretColumn).isBlank() && caretColumn >= 4) {
                line.delete(caretColumn - 4, caretColumn);
                caretColumn -= 4;
            }
        }
        insert(String.valueOf(character));
        return true;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button, boolean shift) {
        boolean inside = mouseX >= boxX && mouseX <= boxX + boxWidth && mouseY >= boxY && mouseY <= boxY + boxHeight;
        if (!inside) {
            setFocused(false);
            return false;
        }
        focused = true;
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;
        int[] position = position(mouseX, mouseY);
        move(position[0], position[1], shift);
        if (!shift) {
            anchorLine = caretLine;
            anchorColumn = caretColumn;
        }
        dragging = true;
        return true;
    }

    public boolean mouseDragged(double mouseX, double mouseY) {
        if (!focused || !dragging) return false;
        int[] position = position(mouseX, mouseY);
        caretLine = position[0];
        caretColumn = position[1];
        caretMoved = System.currentTimeMillis();
        return true;
    }

    public void mouseReleased() {
        dragging = false;
        if (anchorLine == caretLine && anchorColumn == caretColumn) clearSelection();
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (mouseX < boxX || mouseX > boxX + boxWidth || mouseY < boxY || mouseY > boxY + boxHeight) return false;
        scroll += (float) amount * LINE_HEIGHT * 3;
        return true;
    }

    private int[] position(double mouseX, double mouseY) {
        FontRenderer font = MenuStyle.font(FONT_SIZE);
        int line = (int) Math.floor((mouseY - boxY - 4 - smoothScroll) / LINE_HEIGHT);
        line = Math.max(0, Math.min(lines.size() - 1, line));
        String text = lines.get(line).toString();
        float relative = (float) (mouseX - (boxX + GUTTER + 4) + scrollX);
        int column = 0;
        float previous = 0;
        for (int i = 1; i <= text.length(); i++) {
            float width = font.getStringWidth(text.substring(0, i));
            if ((previous + width) / 2 > relative) break;
            column = i;
            previous = width;
        }
        return new int[]{line, column};
    }

    private record Snapshot(String text, int line, int column) {
    }
}
