package ru.recoin.implement.screens.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.core.Main;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ConfigPanel {
    private final SitePanel sitePanel = new SitePanel(SitePanel.Page.CLOUD);
    private final Map<String, Rect> sourceTabs = new LinkedHashMap<>();
    private final MenuStyle.PageFade pageFade = new MenuStyle.PageFade();
    private String source = "Локальные";
    private String filteredQuery;
    private List<String> filteredFiles = List.of();
    private final List<String> files = new ArrayList<>();
    private final Map<String, Rect> rows = new LinkedHashMap<>();
    private final Map<String, Rect> buttons = new LinkedHashMap<>();
    private final Map<String, String> dates = new LinkedHashMap<>();
    private final Map<String, Float> hover = new LinkedHashMap<>();
    private String pendingDelete = "";
    private long pendingDeleteTime;
    private long lastFrame;
    private float hoverBlend;
    private String selected = "";
    private String loaded = "";
    private String name = "";
    private String status = "";
    private int statusColor = MenuStyle.MUTED;
    private long statusTime;
    private String pendingSave = "";
    private long pendingSaveTime;
    private boolean editing;
    private boolean selectName;
    private boolean initialized;
    private float scroll;
    private float smoothScroll;
    private Rect panel;
    private Rect list;
    private Rect input;

    public void open() {
        editing = false;
        pendingDelete = "";
        pendingSave = "";
        hover.clear();
        lastFrame = 0;
        refresh();
        if (!source.equals("Локальные")) sitePanel.open(source.equals("Облако") ? SitePanel.Page.CLOUD : SitePanel.Page.MARKET);
    }

    private Path directory() {
        return Main.getInstance().getClientInfoProvider().configsDir().toPath().toAbsolutePath().normalize();
    }

    private void refresh() {
        initialized = true;
        filteredQuery = null;
        filteredFiles = List.of();
        files.clear();
        dates.clear();
        Path root = directory();
        if (!Files.exists(root)) return;
        try (var paths = Files.list(root)) {
            java.util.Map<String, java.time.Instant> modified = new java.util.HashMap<>();
            for (Path path : paths.toList()) {
                String file = path.getFileName().toString();
                if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || !file.toLowerCase(Locale.ROOT).endsWith(".json")) continue;
                BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                modified.put(file, attributes.lastModifiedTime().toInstant());
                files.add(file);
            }
            files.sort(java.util.Comparator.comparing((String file) -> modified.get(file)).reversed()
                    .thenComparing(String.CASE_INSENSITIVE_ORDER));
            if (!files.contains(selected)) selected = "";
            for (String file : files) {
                dates.put(file, MenuKit.when(modified.get(file)));
            }
            hover.keySet().removeIf(key -> key.contains(":") && !files.contains(key.substring(key.indexOf(':') + 1)));
        } catch (IOException error) {
            say(MenuDescriptionLocalizer.isRussian() ? "Не удалось прочитать папку с конфигами" : "Failed to read configs folder", MenuKit.RED);
        }
    }

    private static String sourceLabel(String key) {
        if (MenuDescriptionLocalizer.isRussian()) return key;
        return switch (key) {
            case "Локальные" -> "Local";
            case "Облако" -> "Cloud";
            case "Маркет" -> "Market";
            default -> key;
        };
    }

    public void render(DrawContext context, MatrixStack matrix, float x, float y, float width, float height,
                       int mouseX, int mouseY, String query) {
        sourceTabs.clear();
        float tabX = x;
        for (String tab : List.of("Локальные", "Облако", "Маркет")) {
            Rect bounds = new Rect(tabX, y, 94, 23);
            sourceTabs.put(tab, bounds);
            MenuKit.button(matrix, tabX, y, 94, 23, sourceLabel(tab),
                    source.equals(tab) ? MenuKit.Kind.PRIMARY : MenuKit.Kind.SECONDARY, true,
                    progress("Source:" + tab, bounds.hover(mouseX, mouseY)));
            tabX += 100;
        }
        pageFade.render(source, () -> {
            if (source.equals("Локальные")) renderLocal(context, matrix, x, y + 30, width, height - 30, mouseX, mouseY, query);
            else sitePanel.render(context, matrix, x, y + 30, width, height - 30, mouseX, mouseY, query);
        });
    }

    private void renderLocal(DrawContext context, MatrixStack matrix, float x, float y, float width, float height,
                             int mouseX, int mouseY, String query) {
        boolean ru = MenuDescriptionLocalizer.isRussian();
        if (!initialized) refresh();
        panel = new Rect(x, y, width, height);
        long now = System.nanoTime();
        float elapsed = lastFrame == 0 ? 1.0F / 60 : Math.min(0.1F, (now - lastFrame) / 1_000_000_000.0F);
        lastFrame = now;
        hoverBlend = 1.0F - (float) Math.exp(-elapsed / 0.05F);
        rows.clear();
        buttons.clear();

        float barH = MenuKit.CONTROL_H;
        float saveW = 94;
        input = new Rect(x + 4, y + 2, width - 8 - saveW - 6 - barH - 4, barH);
        MenuKit.field(matrix, input.x, input.y, input.width, input.height, name,
                ru ? "Имя нового конфига" : "New config name", editing, selectName);
        boolean overwrite = !pendingSave.isEmpty() && System.currentTimeMillis() - pendingSaveTime <= 5000;
        Rect save = new Rect(input.x + input.width + 6, input.y, saveW, barH);
        buttons.put("Save", save);
        MenuKit.button(matrix, save.x, save.y, save.width, save.height,
                overwrite ? (ru ? "Перезаписать" : "Overwrite") : (ru ? "Сохранить" : "Save"),
                MenuKit.Kind.PRIMARY, true, progress("Save", save.hover(mouseX, mouseY)));
        Rect folder = new Rect(save.x + save.width + 4, input.y, barH, barH);
        buttons.put("Folder", folder);
        MenuStyle.outline(matrix, folder.x, folder.y, folder.width, folder.height, 6, 0.6F, MenuStyle.border());
        MenuKit.iconButton(matrix, folder.x, folder.y, barH, "", MenuStyle.MUTED, progress("Folder", folder.hover(mouseX, mouseY)));

        float tableTop = y + barH + 15;
        float dateX = x + width * 0.46F;
        MenuKit.caption(matrix, ru ? "Конфиг" : "Config", x + 14, tableTop);
        MenuKit.caption(matrix, ru ? "Изменён" : "Modified", dateX, tableTop);
        MenuStyle.separator(matrix, x + 4, tableTop + 12, width - 8, false);
        list = new Rect(x + 4, tableTop + 15, width - 8, Math.max(32, y + height - 22 - (tableTop + 15)));
        if (!query.equals(filteredQuery)) {
            filteredFiles = files.stream().filter(file -> MenuSearch.matches(file, query)).toList();
            filteredQuery = query;
        }
        List<String> shown = filteredFiles;
        float rowH = 30;
        float contentHeight = shown.size() * rowH;
        float maximum = Math.max(0, contentHeight - list.height);
        scroll = Math.max(-maximum, Math.min(0, scroll));
        smoothScroll = (float) MathUtil.interpolateSmooth(2, smoothScroll, scroll);
        smoothScroll = Math.max(-maximum, Math.min(0, smoothScroll));
        var scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), list.x, list.y, list.width, list.height);
        try {
            for (int i = 0; i < shown.size(); i++) {
                String file = shown.get(i);
                Rect row = new Rect(list.x, list.y + 2 + i * rowH + smoothScroll, list.width - 6, rowH - 2);
                if (row.y + row.height < list.y || row.y > list.y + list.height) continue;
                rows.put(file, row);
                boolean hovered = list.hover(mouseX, mouseY) && row.hover(mouseX, mouseY);
                float rowHover = progress("Row:" + file, hovered);
                float pick = progress("Pick:" + file, file.equals(selected));
                MenuStyle.fill(matrix, row.x, row.y, row.width, row.height, 6,
                        ColorUtil.multAlpha(0xFFFFFFFF, rowHover * 0.04F + pick * 0.045F));
                float cy = row.y + row.height / 2;
                FontRenderer nameFont = MenuStyle.medium(11);
                String fitted = MenuStyle.fitMedium(file.substring(0, file.length() - 5), dateX - row.x - 80, 11);
                MenuSearch.draw(matrix, nameFont, fitted, row.x + 10, cy - 5.5F, MenuStyle.TEXT, query);
                if (file.equals(loaded)) {
                    MenuKit.tag(matrix, ru ? "загружен" : "loaded", row.x + 16 + nameFont.getStringWidth(fitted), cy, MenuKit.GREEN);
                }
                MenuKit.leftCentered(matrix, MenuStyle.font(9.5F), dates.getOrDefault(file, ""), dateX, cy, MenuStyle.MUTED);

                float actions = Math.max(rowHover, pick);
                if (actions > 0.02F) {
                    float previous = Render2DUtil.getRenderAlpha();
                    Render2DUtil.setRenderAlpha(previous * actions);
                    float right = row.x + row.width - 4;
                    boolean armed = file.equals(pendingDelete) && System.currentTimeMillis() - pendingDeleteTime <= 5000;
                    Rect delete = new Rect(right - 20, cy - 10, 20, 20);
                    Rect overwriteIcon = new Rect(delete.x - 22, delete.y, 20, 20);
                    Rect load = new Rect(overwriteIcon.x - 74, cy - 9.5F, 70, 19);
                    buttons.put("Delete:" + file, delete);
                    buttons.put("Save:" + file, overwriteIcon);
                    buttons.put("Load:" + file, load);
                    MenuKit.button(matrix, load.x, load.y, load.width, load.height,
                            ru ? "Загрузить" : "Load", MenuKit.Kind.SECONDARY, true,
                            progress("Load:" + file, load.hover(mouseX, mouseY)));
                    MenuKit.iconButton(matrix, overwriteIcon.x, overwriteIcon.y, 20, "", MenuStyle.MUTED,
                            progress("Save:" + file, overwriteIcon.hover(mouseX, mouseY)));
                    MenuKit.iconButton(matrix, delete.x, delete.y, 20, "", armed ? MenuKit.RED : MenuStyle.MUTED,
                            progress("Delete:" + file, delete.hover(mouseX, mouseY)));
                    Render2DUtil.setRenderAlpha(previous);
                }
            }
            if (shown.isEmpty()) {
                float cx = list.x + list.width / 2;
                float cy = list.y + list.height / 2;
                MenuKit.icon(matrix, "", cx, cy - 18, 14, ColorUtil.multAlpha(MenuStyle.MUTED, 0.45F));
                MenuKit.centered(matrix, MenuStyle.medium(11),
                        query.isBlank()
                                ? (ru ? "Пока ни одного конфига" : "No configs yet")
                                : (ru ? "Ничего не найдено" : "Nothing found"),
                        cx, cy + 2, MenuStyle.TEXT);
                if (query.isBlank()) {
                    MenuKit.centered(matrix, MenuStyle.font(9.5F),
                            ru ? "Введите имя сверху и сохраните текущие настройки" : "Enter a name above to save your current settings",
                            cx, cy + 17, MenuStyle.MUTED);
                }
            }
        } finally {
            scissor.pop();
        }
        MenuKit.scrollbar(matrix, list.x + list.width - 2, list.y, list.height, contentHeight, smoothScroll);

        float footY = y + height - 8;
        MenuStyle.separator(matrix, x + 4, footY - 10, width - 8, false);
        MenuKit.leftCentered(matrix, MenuStyle.font(9.0F), files.size() + " " + plural(files.size(), ru), x + 10, footY, MenuStyle.MUTED);
        if (!status.isEmpty() && System.currentTimeMillis() - statusTime < 6000) {
            MenuKit.rightCentered(matrix, MenuStyle.font(9.0F), MenuStyle.fit(status, width * 0.7F, 9.0F), x + width - 10, footY, statusColor);
        }
    }

    private static String plural(int count, boolean ru) {
        if (!ru) return count == 1 ? "config" : "configs";
        int mod10 = count % 10, mod100 = count % 100;
        if (mod10 == 1 && mod100 != 11) return "конфиг";
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) return "конфига";
        return "конфигов";
    }

    private void say(String text, int color) {
        status = text;
        statusColor = color;
        statusTime = System.currentTimeMillis();
    }

    private float progress(String key, boolean active) {
        float value = hover.getOrDefault(key, 0.0F);
        value += ((active ? 1.0F : 0.0F) - value) * hoverBlend;
        hover.put(key, value);
        return value;
    }

    public boolean mouseClicked(double x, double y, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            for (var tab : sourceTabs.entrySet()) if (tab.getValue().hover(x, y)) {
                source = tab.getKey();
                editing = false;
                if (!source.equals("Локальные")) sitePanel.open(source.equals("Облако") ? SitePanel.Page.CLOUD : SitePanel.Page.MARKET);
                return true;
            }
        }
        if (!source.equals("Локальные")) return sitePanel.mouseClicked(x, y, button);
        if (panel == null || !panel.hover(x, y) || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        editing = input.hover(x, y);
        if (editing) { selectName = !name.isEmpty(); return true; }
        selectName = false;
        for (var entry : buttons.entrySet()) if (entry.getValue().hover(x, y)
                && (!entry.getKey().contains(":") || list.hover(x, y))) {
            String key = entry.getKey();
            int split = key.indexOf(':');
            if (split >= 0) {
                selected = key.substring(split + 1);
                name = selected.substring(0, selected.length() - 5);
                key = key.substring(0, split);
            }
            perform(key);
            return true;
        }
        if (list.hover(x, y)) {
            for (var row : rows.entrySet()) if (row.getValue().hover(x, y)) {
                selected = row.getKey();
                name = selected.substring(0, selected.length() - 5);
                pendingSave = "";
                pendingDelete = "";
                return true;
            }
            selected = "";
        }
        return true;
    }

    private Path resolve(String file) throws IOException {
        Path root = directory();
        Path target = root.resolve(file).normalize();
        if (!target.getParent().equals(root) || Files.isSymbolicLink(root) || Files.isSymbolicLink(target))
            throw new IOException("Invalid configuration path");
        return target;
    }

    private String destination() {
        boolean ru = MenuDescriptionLocalizer.isRussian();
        String value = name.strip();
        if (!value.matches("[\\p{L}\\p{N}_ -]{1,48}")
                || value.endsWith(" ") || value.matches("(?i)(con|prn|aux|nul|com[1-9]|lpt[1-9])"))
            throw new IllegalArgumentException(ru
                    ? "Имя: до 48 букв, цифр, пробелов, дефисов или _"
                    : "Name: up to 48 letters, digits, spaces, - or _");
        return value + ".json";
    }

    private void perform(String action) {
        boolean ru = MenuDescriptionLocalizer.isRussian();
        try {
            if (!action.equals("Delete")) pendingDelete = "";
            if (action.equals("Folder")) {
                if (Files.isSymbolicLink(directory())) throw new IOException("Invalid configuration directory");
                Files.createDirectories(directory());
                Util.getOperatingSystem().open(directory());
                return;
            }
            if (action.equals("Delete")) {
                if (selected.isEmpty()) throw new IllegalArgumentException(ru ? "Выберите конфиг в списке" : "Select a config from the list");
                if (!pendingDelete.equals(selected) || System.currentTimeMillis() - pendingDeleteTime > 5000) {
                    pendingDelete = selected;
                    pendingDeleteTime = System.currentTimeMillis();
                    String shortName = selected.substring(0, selected.length() - 5);
                    say(ru ? "Нажмите ещё раз, чтобы удалить " + shortName : "Click again to delete " + shortName, MenuKit.AMBER);
                    return;
                }
                Path source = resolve(selected);
                if (!Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Configuration not found");
                Path trash = directory().resolve(".trash");
                if (Files.isSymbolicLink(trash)) throw new IOException("Invalid trash directory");
                Files.createDirectories(trash);
                Files.move(source, trash.resolve(System.currentTimeMillis() + "-" + selected));
                String shortName = selected.substring(0, selected.length() - 5);
                say(shortName + (ru ? " перенесён в .trash" : " moved to .trash"), MenuStyle.MUTED);
                if (selected.equals(loaded)) loaded = "";
                pendingDelete = "";
                pendingSave = "";
                refresh();
                return;
            }
            if (action.equals("Load")) {
                if (selected.isEmpty()) throw new IllegalArgumentException(ru ? "Выберите конфиг в списке" : "Select a config from the list");
                if (!Files.isRegularFile(resolve(selected), LinkOption.NOFOLLOW_LINKS)) throw new IOException("Configuration not found");
                Main.getInstance().getFileController().loadFile(selected);
                loaded = selected;
                String shortName = selected.substring(0, selected.length() - 5);
                say((ru ? "Загружен " : "Loaded ") + shortName, MenuKit.GREEN);
                return;
            }
            if (!action.equals("Save")) return;
            String target = destination();
            Path path = resolve(target);
            if (Files.exists(path) && (!pendingSave.equals(target) || System.currentTimeMillis() - pendingSaveTime > 5000)) {
                pendingSave = target;
                pendingSaveTime = System.currentTimeMillis();
                say(ru ? "Такой уже есть. Нажмите «Перезаписать», чтобы заменить" : "Already exists. Click 'Overwrite' to replace", MenuKit.AMBER);
                return;
            }
            Files.createDirectories(directory());
            Main.getInstance().getFileController().saveFile(target);
            pendingSave = "";
            selected = target;
            loaded = target;
            refresh();
            say((ru ? "Сохранён " : "Saved ") + target.substring(0, target.length() - 5), MenuKit.GREEN);
        } catch (IllegalArgumentException error) {
            say(error.getMessage(), MenuKit.AMBER);
        } catch (Exception error) {
            say((ru ? "Ошибка: " : "Error: ") + (error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage()), MenuKit.RED);
        }
    }

    public boolean keyPressed(int key, int modifiers) {
        if (!source.equals("Локальные")) return sitePanel.keyPressed(key, modifiers);
        if (!editing) return false;
        if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0 && key == GLFW.GLFW_KEY_A) selectName = true;
        else if (key == GLFW.GLFW_KEY_BACKSPACE) {
            name = selectName ? "" : name.isEmpty() ? "" : name.substring(0, name.length() - 1);
            selectName = false;
            pendingSave = "";
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            editing = false;
            selectName = false;
            perform("Save");
        } else if (key == GLFW.GLFW_KEY_ESCAPE) { editing = false; selectName = false; }
        return true;
    }

    public boolean charTyped(char character) {
        if (!source.equals("Локальные")) return sitePanel.charTyped(character);
        if (!editing || Character.isISOControl(character)) return false;
        if (selectName) { name = ""; selectName = false; }
        if (name.length() < 48) name += character;
        pendingSave = "";
        return true;
    }

    public boolean mouseScrolled(double x, double y, double amount) {
        if (!source.equals("Локальные")) return sitePanel.mouseScrolled(x, y, amount);
        if (list == null || !list.hover(x, y)) return false;
        scroll += (float) amount * 24;
        return true;
    }

    private record Rect(float x, float y, float width, float height) {
        private boolean hover(double mx, double my) { return mx >= x && my >= y && mx < x + width && my < y + height; }
    }
}
