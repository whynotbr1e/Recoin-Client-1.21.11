package celestial.render;

import celestial.CelestialClient;
import celestial.core.AnimValue;
import celestial.core.Category;
import celestial.core.ColorHelper;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.core.Theme;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ClickGuiScreen extends Screen {
    private static final Identifier ATOM_ICON = new Identifier("minecraft", "celestial/images/atom24.png");
    private static final Identifier SEARCH_ICON = new Identifier("minecraft", "celestial/images/search.png");
    private static final Identifier GEAR_ICON = new Identifier("minecraft", "celestial/images/gear.png");

    private Category selectedCategory = Category.COMBAT;
    private String searchQuery = "";
    private boolean searching;
    private String newConfigName = "";
    private boolean typingConfig;

    private float scrollTarget = 0f;
    private final AnimValue scrollAnim = new AnimValue(0f);
    private final AnimValue openAnim = new AnimValue(0f);

    private Module bindingModule;
    private Setting.Bind bindingSetting;
    private Setting.Number draggingSlider;
    private float sliderX, sliderW;
    private Setting.Text activeTextSetting;

    private float winX = -1f, winY = -1f;
    private boolean draggingWindow;
    private float dragWinOffX, dragWinOffY;

    public ClickGuiScreen() {
        super(new LiteralText("Celestial Beta 1.16.5"));
    }

    @Override
    protected void init() {
        openAnim.setImmediate(0f);
        openAnim.setTarget(1f);
        if (winX < 0f || winY < 0f) {
            winX = (width - panelW()) * 0.5f;
            winY = (height - panelH()) * 0.5f;
        }
        bindingModule = null;
        bindingSetting = null;
        draggingSlider = null;
        draggingWindow = false;
        activeTextSetting = null;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private float panelW() { return 363f; }
    private float panelH() { return 300f; }
    private float panelX() { return Math.max(4f, Math.min(width - panelW() - 4f, winX < 0 ? (width - panelW()) * 0.5f : winX)); }
    private float panelY() { return Math.max(4f, Math.min(height - panelH() - 4f, winY < 0 ? (height - panelH()) * 0.5f : winY)); }
    private float sidebarW() { return 100f; }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
        float open = openAnim.update(14f);
        float scroll = scrollAnim.update(16f);

        // Exact BlurShader pass from celestial.core.ClickGuiScreen (radius 10.0 * openAnim)
        CelestialClient.INSTANCE.blurShader.renderBlur(10.0f * open);
        int bgAlpha = (int) (95 * open);
        Render2D.rect(matrices, 0, 0, width, height, ColorHelper.rgba(6, 8, 14, bgAlpha));

        float px = panelX();
        float py = panelY();
        float pw = panelW();
        float ph = panelH();
        float sw = sidebarW();

        float scaleAnim = 0.88f + 0.12f * open;
        float centerX = px + pw * 0.5f;
        float centerY = py + ph * 0.5f;
        matrices.push();
        matrices.translate(centerX, centerY, 0);
        matrices.scale(scaleAnim, scaleAnim, 1f);
        matrices.translate(-centerX, -centerY, 0);

        int primary = CelestialClient.INSTANCE.themeManager.primary();
        int secondary = CelestialClient.INSTANCE.themeManager.secondary();

        // Main container outer glow + background + gradient outline (from rrfD_2 / rrvJ)
        Render2D.glowRect(matrices, px, py, pw, ph, 10f, 10f, primary, secondary);
        Render2D.roundedRect(matrices, px, py, pw, ph, 10f, 0xEB12101A);
        // Sidebar background
        Render2D.roundedGradientCorners(matrices, px, py, sw, ph, 10f, 0f, 10f, 0f,
                0xF20D0B14, 0xF20D0B14, 0xF20D0B14, 0xF20D0B14);
        Render2D.outlineGradient(matrices, px, py, pw, ph, 10f, 1.0f,
                ColorHelper.withAlpha(primary, 130), ColorHelper.withAlpha(secondary, 130));
        // Top accent bar
        Render2D.roundedGradient(matrices, px + sw, py, pw - sw, 2.5f, 1f, primary, primary, secondary, secondary);

        // Brand header
        Render2D.texture(matrices, ATOM_ICON, px + 8, py + 8, 16, 16, primary);
        FontManager.bold9().drawShadow(matrices, "Celestial", px + 28, py + 8, 0xFFF2F6FF);
        FontManager.regular7().draw(matrices, "Beta 1.16.5", px + 28, py + 18, 0xFF7B859A);

        // Sidebar categories
        float cy = py + 34f;
        String lastSection = "";
        Category[] visibleCats = {
                Category.COMBAT, Category.MOVEMENT, Category.RENDER, Category.PLAYER, Category.UTIL,
                Category.CONFIGS, Category.THEMES
        };
        for (Category cat : visibleCats) {
            if (!cat.section.equals(lastSection)) {
                lastSection = cat.section;
                FontManager.regular7().draw(matrices, cat.section, px + 10, cy, 0xFF606880);
                cy += 11f;
            }
            boolean sel = cat == selectedCategory;
            boolean hov = Render2D.hovered(mouseX, mouseY, px + 6, cy, sw - 12, 19);
            if (sel) {
                Render2D.roundedGradient(matrices, px + 6, cy, sw - 12, 19, 5f,
                        ColorHelper.withAlpha(primary, 210), ColorHelper.withAlpha(primary, 190),
                        ColorHelper.withAlpha(secondary, 210), ColorHelper.withAlpha(secondary, 190));
            } else if (hov) {
                Render2D.roundedRect(matrices, px + 6, cy, sw - 12, 19, 5f, 0xFF1C1928);
            }
            Render2D.texture(matrices, cat.icon, px + 11, cy + 4, 11, 11, sel ? 0xFFFFFFFF : 0xFFA2ACC0);
            FontManager.bold8().draw(matrices, cat.displayName, px + 26, cy + 5.5f, sel ? 0xFFFFFFFF : 0xFFB8C1D4);
            cy += 21.5f;
        }

        // Top bar inside content area
        float contentX = px + sw + 8f;
        float contentW = pw - sw - 16f;
        FontManager.bold9().drawShadow(matrices, selectedCategory.displayName, contentX, py + 10, 0xFFF2F6FF);

        // Search box
        float searchW = 115f;
        float searchX = px + pw - searchW - 8f;
        float searchY = py + 7f;
        Render2D.roundedRect(matrices, searchX, searchY, searchW, 16f, 4.5f, searching ? 0xFF221E32 : 0xFF191624);
        Render2D.texture(matrices, SEARCH_ICON, searchX + 4, searchY + 3.5f, 9, 9, 0xFF8490A8);
        String searchText = searchQuery.isEmpty() && !searching ? "Поиск..." : searchQuery + (searching && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "");
        FontManager.regular7().draw(matrices, searchText, searchX + 16, searchY + 4.5f, searchQuery.isEmpty() ? 0xFF6B758A : 0xFFE8EEF8);

        // Content viewport with scissor
        float viewY = py + 29f;
        float viewH = ph - 35f;
        Render2D.startScissor(contentX - 2, viewY, contentW + 4, viewH);

        if (selectedCategory.isModuleCategory) {
            renderModulesGrid(matrices, contentX, viewY, contentW, viewH, scroll, mouseX, mouseY, primary, secondary);
        } else if (selectedCategory == Category.THEMES) {
            renderThemesTab(matrices, contentX, viewY, contentW, viewH, scroll, mouseX, mouseY);
        } else if (selectedCategory == Category.CONFIGS) {
            renderConfigsTab(matrices, contentX, viewY, contentW, viewH, scroll, mouseX, mouseY, primary, secondary);
        }

        Render2D.endScissor();
        matrices.pop();

        // Update active slider drag
        if (draggingSlider != null) {
            double pct = Math.max(0.0, Math.min(1.0, (mouseX - sliderX) / (double) sliderW));
            draggingSlider.set(draggingSlider.min + (draggingSlider.max - draggingSlider.min) * pct);
        }

        super.render(matrices, mouseX, mouseY, delta);
    }

    private List<Module> filteredModules() {
        List<Module> result = new ArrayList<>();
        String q = searchQuery.trim().toLowerCase();
        for (Module m : CelestialClient.INSTANCE.moduleManager.getAll()) {
            if (!q.isEmpty()) {
                if (m.name.toLowerCase().contains(q) || m.description.toLowerCase().contains(q)) {
                    result.add(m);
                }
            } else if (m.category == selectedCategory) {
                result.add(m);
            }
        }
        return result;
    }

    private float moduleCardHeight(Module m) {
        float h = 38f;
        if (m.expanded) {
            h += 4f;
            for (Setting<?> s : m.getSettings()) {
                if (!s.isVisible()) continue;
                if (s instanceof Setting.Number) h += 24f;
                else if (s instanceof Setting.Mode) h += ((Setting.Mode) s).expanded ? 18f + ((Setting.Mode) s).modes.size() * 14f : 18f;
                else if (s instanceof Setting.Multi) h += ((Setting.Multi) s).expanded ? 18f + ((Setting.Multi) s).get().size() * 14f : 18f;
                else if (s instanceof Setting.Color) h += 22f;
                else h += 18f;
            }
            h += 4f;
        }
        return h;
    }

    private void renderModulesGrid(MatrixStack matrices, float x, float y, float w, float h, float scroll,
                                   int mx, int my, int primary, int secondary) {
        List<Module> modules = filteredModules();
        float gap = 6f;
        float colW = w;
        float cy = y - scroll;

        for (int i = 0; i < modules.size(); i++) {
            Module m = modules.get(i);
            float cx = x;
            float ch = moduleCardHeight(m);

            if (cy + ch >= y - 20 && cy <= y + h + 20) {
                float anim = m.toggleAnim.update(14f);
                int cardBg = ColorHelper.interpolate(0xFF171522, 0xFF1F1B2E, anim);
                Render2D.roundedRect(matrices, cx, cy, colW, ch, 6f, cardBg);

                if (anim > 0.02f) {
                    Render2D.roundedGradient(matrices, cx, cy + 5, 2.5f, 24f, 1.2f,
                            ColorHelper.withAlpha(primary, anim), ColorHelper.withAlpha(secondary, anim),
                            ColorHelper.withAlpha(primary, anim), ColorHelper.withAlpha(secondary, anim));
                }

                int titleCol = ColorHelper.interpolate(0xFFD2DAE8, 0xFFFFFFFF, anim);
                FontManager.bold8().drawShadow(matrices, m.name, cx + 8, cy + 6, titleCol);
                String desc = m.description;
                if (desc.length() > 40) desc = desc.substring(0, 39) + "…";
                FontManager.regular7().draw(matrices, desc, cx + 8, cy + 17.5f, 0xFF7B869E);

                String bindText = (bindingModule == m) ? "[...]" : "[" + Setting.keyLabel(m.getKey()) + "]";
                float bw = FontManager.regular7().getWidth(bindText);
                FontManager.regular7().draw(matrices, bindText, cx + colW - bw - 44, cy + 7.5f, bindingModule == m ? primary : 0xFF6B758A);

                if (!m.getSettings().isEmpty()) {
                    Render2D.texture(matrices, GEAR_ICON, cx + colW - 39, cy + 6.5f, 10, 10, m.expanded ? primary : 0xFF7E89A0);
                }

                float swX = cx + colW - 25;
                float swY = cy + 6.5f;
                int trackCol = ColorHelper.interpolate(0xFF282538, primary, anim);
                Render2D.roundedRect(matrices, swX, swY, 19, 10, 5f, trackCol);
                Render2D.circle(matrices, swX + 5 + anim * 9f, swY + 5, 3.6f, 0xFFFFFFFF);

                if (m.expanded) {
                    Render2D.rect(matrices, cx + 8, cy + 32, colW - 16, 1, 0xFF262238);
                    float sy = cy + 37f;
                    for (Setting<?> s : m.getSettings()) {
                        if (!s.isVisible()) continue;
                        sy += renderSetting(matrices, s, cx + 8, sy, colW - 16, mx, my, primary, secondary);
                    }
                }
            }
            cy += ch + gap;
        }

        float maxContent = (cy + scroll) - y;
        float maxScroll = Math.max(0f, maxContent - h + 8f);
        scrollTarget = Math.max(0f, Math.min(maxScroll, scrollTarget));
        scrollAnim.setTarget(scrollTarget);
    }

    private float renderSetting(MatrixStack matrices, Setting<?> s, float x, float y, float w,
                                int mx, int my, int primary, int secondary) {
        if (s instanceof Setting.Bool) {
            Setting.Bool b = (Setting.Bool) s;
            float a = b.anim.update(14f);
            Render2D.text(matrices, b.name, x, y + 4, 0xFFC5CEE0, 0.74f);
            Render2D.roundedRect(matrices, x + w - 18, y + 3, 18, 9, 4.5f, ColorHelper.interpolate(0xFF2A3142, primary, a));
            Render2D.circle(matrices, x + w - 13.5f + a * 9f, y + 7.5f, 3.2f, 0xFFFFFFFF);
            return 18f;
        }
        if (s instanceof Setting.Number) {
            Setting.Number n = (Setting.Number) s;
            Render2D.text(matrices, n.name, x, y + 2, 0xFFC5CEE0, 0.72f);
            String val = n.formatted();
            Render2D.text(matrices, val, x + w - Render2D.textWidth(val, 0.72f), y + 2, primary, 0.72f);
            float pct = (float) ((n.getDouble() - n.min) / Math.max(0.0001, n.max - n.min));
            Render2D.roundedRect(matrices, x, y + 14, w, 4f, 2f, 0xFF252B3B);
            Render2D.roundedGradient(matrices, x, y + 14, Math.max(4f, w * pct), 4f, 2f, primary, primary, secondary, secondary);
            Render2D.circle(matrices, x + w * pct, y + 16, 3.2f, 0xFFFFFFFF);
            return 24f;
        }
        if (s instanceof Setting.Mode) {
            Setting.Mode m = (Setting.Mode) s;
            Render2D.text(matrices, m.name, x, y + 4, 0xFFC5CEE0, 0.72f);
            String cur = m.get() + (m.expanded ? " ▲" : " ▼");
            float vw = Render2D.textWidth(cur, 0.72f);
            Render2D.roundedRect(matrices, x + w - vw - 8, y + 1, vw + 8, 13, 3.5f, 0xFF23293A);
            Render2D.text(matrices, cur, x + w - vw - 4, y + 4, primary, 0.72f);
            float used = 18f;
            if (m.expanded) {
                for (String opt : m.modes) {
                    boolean active = opt.equals(m.get());
                    Render2D.roundedRect(matrices, x + 6, y + used, w - 12, 12, 3f, active ? ColorHelper.withAlpha(primary, 70) : 0xFF1D2230);
                    Render2D.text(matrices, opt, x + 10, y + used + 2.5f, active ? 0xFFFFFFFF : 0xFFA2ACC0, 0.7f);
                    used += 14f;
                }
            }
            return used;
        }
        if (s instanceof Setting.Multi) {
            Setting.Multi m = (Setting.Multi) s;
            Render2D.text(matrices, m.name, x, y + 4, 0xFFC5CEE0, 0.72f);
            String badge = m.enabledCount() + "/" + m.get().size() + (m.expanded ? " ▲" : " ▼");
            float vw = Render2D.textWidth(badge, 0.72f);
            Render2D.roundedRect(matrices, x + w - vw - 8, y + 1, vw + 8, 13, 3.5f, 0xFF23293A);
            Render2D.text(matrices, badge, x + w - vw - 4, y + 4, primary, 0.72f);
            float used = 18f;
            if (m.expanded) {
                for (Map.Entry<String, Boolean> e : m.get().entrySet()) {
                    boolean on = Boolean.TRUE.equals(e.getValue());
                    Render2D.roundedRect(matrices, x + 6, y + used, w - 12, 12, 3f, on ? ColorHelper.withAlpha(primary, 85) : 0xFF1D2230);
                    Render2D.text(matrices, (on ? "✓ " : "  ") + e.getKey(), x + 10, y + used + 2.5f, on ? 0xFFFFFFFF : 0xFF98A3B8, 0.7f);
                    used += 14f;
                }
            }
            return used;
        }
        if (s instanceof Setting.Color) {
            Setting.Color c = (Setting.Color) s;
            Render2D.text(matrices, c.name, x, y + 5, 0xFFC5CEE0, 0.72f);
            int[] swatches = {0xFF4CA8FF, 0xFF9D5CFF, 0xFF38EF7D, 0xFFFF5F6D, 0xFFFFD200, 0xFFFFFFFF};
            float sx = x + w - swatches.length * 13f;
            for (int col : swatches) {
                Render2D.roundedRect(matrices, sx, y + 4, 10, 10, 3f, col);
                if (c.get() == col) {
                    Render2D.roundedOutline(matrices, sx - 1, y + 3, 12, 12, 3f, 1f, 0xFFFFFFFF);
                }
                sx += 13f;
            }
            return 22f;
        }
        if (s instanceof Setting.Bind) {
            Setting.Bind b = (Setting.Bind) s;
            Render2D.text(matrices, b.name, x, y + 4, 0xFFC5CEE0, 0.72f);
            String label = (bindingSetting == b) ? "..." : b.keyName();
            float vw = Render2D.textWidth(label, 0.72f);
            Render2D.roundedRect(matrices, x + w - vw - 8, y + 1, vw + 8, 13, 3.5f, 0xFF23293A);
            Render2D.text(matrices, label, x + w - vw - 4, y + 4, bindingSetting == b ? primary : 0xFFDDE5F5, 0.72f);
            return 18f;
        }
        if (s instanceof Setting.Text) {
            Setting.Text t = (Setting.Text) s;
            Render2D.text(matrices, t.name, x, y + 4, 0xFFC5CEE0, 0.72f);
            String val = t.get() + (activeTextSetting == t ? "_" : "");
            if (val.length() > 16) val = val.substring(val.length() - 16);
            float vw = Math.max(46f, Render2D.textWidth(val, 0.7f) + 8);
            Render2D.roundedRect(matrices, x + w - vw, y + 1, vw, 13, 3.5f, activeTextSetting == t ? 0xFF2A3248 : 0xFF202636);
            Render2D.text(matrices, val, x + w - vw + 4, y + 4, 0xFFE8EEF8, 0.7f);
            return 18f;
        }
        if (s instanceof Setting.Action) {
            Render2D.roundedGradient(matrices, x, y + 1, w, 14, 4f,
                    ColorHelper.withAlpha(primary, 180), ColorHelper.withAlpha(primary, 160),
                    ColorHelper.withAlpha(secondary, 180), ColorHelper.withAlpha(secondary, 160));
            float tw = Render2D.textWidth(s.name, 0.74f);
            Render2D.text(matrices, s.name, x + (w - tw) * 0.5f, y + 4.5f, 0xFFFFFFFF, 0.74f);
            return 18f;
        }
        return 16f;
    }

    private void renderThemesTab(MatrixStack matrices, float x, float y, float w, float h, float scroll, int mx, int my) {
        List<Theme> themes = CelestialClient.INSTANCE.themeManager.getThemes();
        float gap = 6f;
        float colW = (w - gap) / 2f;
        float cardH = 38f;
        for (int i = 0; i < themes.size(); i++) {
            Theme t = themes.get(i);
            int col = i % 2;
            int row = i / 2;
            float cx = x + col * (colW + gap);
            float cy = y - scroll + row * (cardH + gap);
            boolean active = t == CelestialClient.INSTANCE.themeManager.getCurrent();
            Render2D.roundedRect(matrices, cx, cy, colW, cardH, 6f, active ? 0xFF241F36 : 0xFF171522);
            Render2D.roundedGradient(matrices, cx + 5, cy + 5, colW - 10, 14, 4f, t.primary, t.primary, t.secondary, t.secondary);
            FontManager.bold8().draw(matrices, t.name + (active ? " ✓" : ""), cx + 6, cy + 23, active ? 0xFFFFFFFF : 0xFFB8C2D6);
        }
        float totalH = ((themes.size() + 1) / 2) * (cardH + gap);
        scrollTarget = Math.max(0f, Math.min(Math.max(0f, totalH - h + 8f), scrollTarget));
        scrollAnim.setTarget(scrollTarget);
    }

    private void renderConfigsTab(MatrixStack matrices, float x, float y, float w, float h, float scroll,
                                  int mx, int my, int primary, int secondary) {
        // Create config bar
        Render2D.roundedRect(matrices, x, y, w - 76, 20, 5f, typingConfig ? 0xFF232A3C : 0xFF181C27);
        String label = newConfigName.isEmpty() && !typingConfig ? "Имя нового конфига..." : newConfigName + (typingConfig ? "_" : "");
        Render2D.text(matrices, label, x + 7, y + 6, newConfigName.isEmpty() ? 0xFF6B758A : 0xFFFFFFFF, 0.8f);
        Render2D.roundedGradient(matrices, x + w - 70, y, 70, 20, 5f, primary, primary, secondary, secondary);
        Render2D.text(matrices, "Создать", x + w - 55, y + 6, 0xFFFFFFFF, 0.8f);

        List<String> configs = CelestialClient.INSTANCE.configManager.listConfigs();
        float cy = y + 28f - scroll;
        for (String cfg : configs) {
            Render2D.roundedRect(matrices, x, cy, w, 24, 6f, 0xFF181C27);
            Render2D.text(matrices, cfg, x + 9, cy + 8, 0xFFE8EEF8, 0.85f);
            Render2D.roundedRect(matrices, x + w - 134, cy + 4, 42, 16, 4f, ColorHelper.withAlpha(primary, 170));
            Render2D.text(matrices, "Load", x + w - 123, cy + 8.5f, 0xFFFFFFFF, 0.72f);
            Render2D.roundedRect(matrices, x + w - 88, cy + 4, 42, 16, 4f, 0xFF283247);
            Render2D.text(matrices, "Save", x + w - 77, cy + 8.5f, 0xFFD5DEF0, 0.72f);
            Render2D.roundedRect(matrices, x + w - 42, cy + 4, 36, 16, 4f, 0xFF4C222B);
            Render2D.text(matrices, "Del", x + w - 31, cy + 8.5f, 0xFFFFA5B0, 0.72f);
            cy += 28f;
        }
        scrollTarget = Math.max(0f, Math.min(Math.max(0f, configs.size() * 28f + 36f - h), scrollTarget));
        scrollAnim.setTarget(scrollTarget);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (bindingModule != null) {
            bindingModule.setKey(-(button + 1));
            bindingModule = null;
            return true;
        }
        if (bindingSetting != null) {
            bindingSetting.set(-(button + 1));
            bindingSetting = null;
            return true;
        }

        float px = panelX(), py = panelY(), pw = panelW(), ph = panelH(), sw = sidebarW();

        // Allow dragging HUD widgets when clicking outside the ClickGUI panel
        if (!Render2D.hovered(mouseX, mouseY, px, py, pw, ph)) {
            if (CelestialClient.INSTANCE.hudManager.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        // Drag window by top 30px header (exact rrvS behavior)
        if (button == 0 && Render2D.hovered(mouseX, mouseY, px, py, pw - 125f, 30f)) {
            draggingWindow = true;
            dragWinOffX = (float) mouseX - px;
            dragWinOffY = (float) mouseY - py;
            return true;
        }

        // Search box click
        float searchW = 115f;
        float searchX = px + pw - searchW - 8f;
        float searchY = py + 7f;
        searching = Render2D.hovered(mouseX, mouseY, searchX, searchY, searchW, 16f);
        typingConfig = false;
        activeTextSetting = null;

        // Sidebar category clicks
        float cy = py + 34f;
        String lastSection = "";
        Category[] visibleCats = {
                Category.COMBAT, Category.MOVEMENT, Category.RENDER, Category.PLAYER, Category.UTIL,
                Category.CONFIGS, Category.THEMES
        };
        for (Category cat : visibleCats) {
            if (!cat.section.equals(lastSection)) {
                lastSection = cat.section;
                cy += 11f;
            }
            if (Render2D.hovered(mouseX, mouseY, px + 6, cy, sw - 12, 19)) {
                selectedCategory = cat;
                scrollTarget = 0f;
                return true;
            }
            cy += 21.5f;
        }

        float contentX = px + sw + 8f;
        float contentW = pw - sw - 16f;
        float viewY = py + 29f;
        float viewH = ph - 35f;
        if (!Render2D.hovered(mouseX, mouseY, contentX, viewY, contentW, viewH)) return true;

        float scroll = scrollAnim.get();
        if (selectedCategory.isModuleCategory) {
            return clickModulesGrid(contentX, viewY, contentW, scroll, mouseX, mouseY, button);
        } else if (selectedCategory == Category.THEMES) {
            return clickThemesTab(contentX, viewY, contentW, scroll, mouseX, mouseY);
        } else if (selectedCategory == Category.CONFIGS) {
            return clickConfigsTab(contentX, viewY, contentW, scroll, mouseX, mouseY);
        }
        return true;
    }

    private boolean clickModulesGrid(float x, float y, float w, float scroll, double mx, double my, int button) {
        List<Module> modules = filteredModules();
        float gap = 6f;
        float colW = w;
        float cy = y - scroll;

        for (Module m : modules) {
            float cx = x;
            float ch = moduleCardHeight(m);

            if (Render2D.hovered(mx, my, cx, cy, colW, 33f)) {
                if (button == 2) {
                    bindingModule = m;
                    return true;
                }
                if (button == 1 || (Render2D.hovered(mx, my, cx + colW - 42, cy + 4, 16, 16) && !m.getSettings().isEmpty())) {
                    if (!m.getSettings().isEmpty()) m.expanded = !m.expanded;
                    return true;
                }
                if (button == 0) {
                    m.toggle();
                    return true;
                }
            }

            if (m.expanded) {
                float sy = cy + 37f;
                for (Setting<?> s : m.getSettings()) {
                    if (!s.isVisible()) continue;
                    float sh = clickSetting(s, cx + 8, sy, colW - 16, mx, my, button);
                    if (sh < 0) return true;
                    sy += sh;
                }
            }
            cy += ch + gap;
        }
        return true;
    }

    private float clickSetting(Setting<?> s, float x, float y, float w, double mx, double my, int button) {
        if (s instanceof Setting.Bool) {
            if (Render2D.hovered(mx, my, x, y, w, 18f)) {
                ((Setting.Bool) s).toggle();
                return -1f;
            }
            return 18f;
        }
        if (s instanceof Setting.Number) {
            Setting.Number n = (Setting.Number) s;
            if (Render2D.hovered(mx, my, x, y, w, 24f)) {
                draggingSlider = n;
                sliderX = x;
                sliderW = w;
                double pct = Math.max(0.0, Math.min(1.0, (mx - x) / (double) w));
                n.set(n.min + (n.max - n.min) * pct);
                return -1f;
            }
            return 24f;
        }
        if (s instanceof Setting.Mode) {
            Setting.Mode m = (Setting.Mode) s;
            if (Render2D.hovered(mx, my, x, y, w, 18f)) {
                if (button == 1) m.expanded = !m.expanded;
                else m.cycle();
                return -1f;
            }
            float used = 18f;
            if (m.expanded) {
                for (String opt : m.modes) {
                    if (Render2D.hovered(mx, my, x + 6, y + used, w - 12, 14f)) {
                        m.set(opt);
                        m.expanded = false;
                        return -1f;
                    }
                    used += 14f;
                }
            }
            return used;
        }
        if (s instanceof Setting.Multi) {
            Setting.Multi m = (Setting.Multi) s;
            if (Render2D.hovered(mx, my, x, y, w, 18f)) {
                m.expanded = !m.expanded;
                return -1f;
            }
            float used = 18f;
            if (m.expanded) {
                for (String opt : m.get().keySet()) {
                    if (Render2D.hovered(mx, my, x + 6, y + used, w - 12, 14f)) {
                        m.toggle(opt);
                        return -1f;
                    }
                    used += 14f;
                }
            }
            return used;
        }
        if (s instanceof Setting.Color) {
            Setting.Color c = (Setting.Color) s;
            int[] swatches = {0xFF4CA8FF, 0xFF9D5CFF, 0xFF38EF7D, 0xFFFF5F6D, 0xFFFFD200, 0xFFFFFFFF};
            float sx = x + w - swatches.length * 13f;
            for (int col : swatches) {
                if (Render2D.hovered(mx, my, sx, y + 4, 10, 10)) {
                    c.set(col);
                    return -1f;
                }
                sx += 13f;
            }
            return 22f;
        }
        if (s instanceof Setting.Bind) {
            if (Render2D.hovered(mx, my, x, y, w, 18f)) {
                bindingSetting = (Setting.Bind) s;
                return -1f;
            }
            return 18f;
        }
        if (s instanceof Setting.Text) {
            if (Render2D.hovered(mx, my, x, y, w, 18f)) {
                activeTextSetting = (Setting.Text) s;
                return -1f;
            }
            return 18f;
        }
        if (s instanceof Setting.Action) {
            if (Render2D.hovered(mx, my, x, y, w, 18f)) {
                ((Setting.Action) s).run();
                return -1f;
            }
            return 18f;
        }
        return 16f;
    }

    private boolean clickThemesTab(float x, float y, float w, float scroll, double mx, double my) {
        List<Theme> themes = CelestialClient.INSTANCE.themeManager.getThemes();
        float gap = 6f;
        float colW = (w - gap) / 2f;
        float cardH = 38f;
        for (int i = 0; i < themes.size(); i++) {
            int col = i % 2;
            int row = i / 2;
            float cx = x + col * (colW + gap);
            float cy = y - scroll + row * (cardH + gap);
            if (Render2D.hovered(mx, my, cx, cy, colW, cardH)) {
                CelestialClient.INSTANCE.themeManager.setCurrent(themes.get(i));
                return true;
            }
        }
        return true;
    }

    private boolean clickConfigsTab(float x, float y, float w, float scroll, double mx, double my) {
        if (Render2D.hovered(mx, my, x, y, w - 76, 20)) {
            typingConfig = true;
            searching = false;
            return true;
        }
        if (Render2D.hovered(mx, my, x + w - 70, y, 70, 20)) {
            String name = newConfigName.trim().isEmpty() ? "default" : newConfigName.trim();
            CelestialClient.INSTANCE.configManager.save(name);
            newConfigName = "";
            typingConfig = false;
            return true;
        }
        List<String> configs = CelestialClient.INSTANCE.configManager.listConfigs();
        float cy = y + 28f - scroll;
        for (String cfg : configs) {
            if (Render2D.hovered(mx, my, x + w - 134, cy + 4, 42, 16)) {
                CelestialClient.INSTANCE.configManager.load(cfg);
                return true;
            }
            if (Render2D.hovered(mx, my, x + w - 88, cy + 4, 42, 16)) {
                CelestialClient.INSTANCE.configManager.save(cfg);
                return true;
            }
            if (Render2D.hovered(mx, my, x + w - 42, cy + 4, 36, 16)) {
                CelestialClient.INSTANCE.configManager.delete(cfg);
                return true;
            }
            cy += 28f;
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingSlider = null;
        draggingWindow = false;
        CelestialClient.INSTANCE.hudManager.mouseReleased();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (draggingWindow) {
            winX = (float) mouseX - dragWinOffX;
            winY = (float) mouseY - dragWinOffY;
            return true;
        }
        CelestialClient.INSTANCE.hudManager.mouseDragged(mouseX, mouseY);
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        scrollTarget -= (float) amount * 22f;
        if (scrollTarget < 0f) scrollTarget = 0f;
        scrollAnim.setTarget(scrollTarget);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (bindingModule != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                bindingModule.setKey(GLFW.GLFW_KEY_UNKNOWN);
            } else {
                bindingModule.setKey(keyCode);
            }
            bindingModule = null;
            return true;
        }
        if (bindingSetting != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                bindingSetting.set(GLFW.GLFW_KEY_UNKNOWN);
            } else {
                bindingSetting.set(keyCode);
            }
            bindingSetting = null;
            return true;
        }
        if (searching) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) {
                searching = false;
                return true;
            }
        }
        if (typingConfig) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !newConfigName.isEmpty()) {
                newConfigName = newConfigName.substring(0, newConfigName.length() - 1);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER) {
                String name = newConfigName.trim().isEmpty() ? "default" : newConfigName.trim();
                CelestialClient.INSTANCE.configManager.save(name);
                newConfigName = "";
                typingConfig = false;
                return true;
            }
        }
        if (activeTextSetting != null) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                String cur = activeTextSetting.get();
                if (!cur.isEmpty()) activeTextSetting.set(cur.substring(0, cur.length() - 1));
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                activeTextSetting = null;
                return true;
            }
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT || keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (chr < 32) return false;
        if (searching) {
            searchQuery += chr;
            return true;
        }
        if (typingConfig) {
            if (Character.isLetterOrDigit(chr) || chr == '_' || chr == '-') {
                newConfigName += chr;
            }
            return true;
        }
        if (activeTextSetting != null) {
            activeTextSetting.set(activeTextSetting.get() + chr);
            return true;
        }
        return super.charTyped(chr, modifiers);
    }

    @Override
    public void onClose() {
        CelestialClient.INSTANCE.configManager.save("default", false);
        super.onClose();
    }
}
