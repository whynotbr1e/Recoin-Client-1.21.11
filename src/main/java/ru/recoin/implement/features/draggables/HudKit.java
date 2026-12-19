package ru.recoin.implement.features.draggables;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.other.TextFitCache;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;

public final class HudKit implements QuickImports {
    public static final int BACKGROUND = 0xE6121212;
    public static final int PANEL_FILL = 0xC2121212;
    public static final int PANEL_FILL_V2 = 0x99121212;
    public static final int OUTLINE = 0x05FFFFFF;
    public static final int CHIP = 0x05FFFFFF;
    public static final int CHIP_OUTLINE = 0x0DFFFFFF;
    public static final int CELL = 0x0DF0F5FF;
    public static final int CELL_OUTLINE = 0x12F0F5FF;
    public static final int SLOT = 0x08FFFFFF;
    public static final int TRACK = 0x12FFFFFF;
    public static final int TRACK_DIM = 0x0AFFFFFF;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_SOFT = 0xFFF0F5FF;
    public static final int MUTED = 0xFF74777C;
    public static final int MUTED_SOFT = 0xFF757D8A;
    public static final int SECTION = 0x40FFFFFF;
    public static final int DANGER = 0xFFFF9595;
    public static final int SUCCESS = 0xFF9CD9B1;
    public static final int GOLD = 0xFFFFED87;

    public static final float RADIUS = 5.0F;
    public static final float RADIUS_V2 = 6.0F;
    public static final float CELL_W = 39.0F;
    public static final float CELL_H = 15.5F;
    public static final float CELL_GAP = 2.0F;
    public static final float GRID_PAD = 4.0F;
    public static final float GRID_HEADER = 7.0F;
    public static final float HEADER_TOP = 3.5F;
    public static final float HEADER_ICON = 5.0F;
    public static final int HOTBAR_STEP = 20;
    public static final Identifier HOTBAR = Identifier.ofVanilla("hud/hotbar");
    private static final TextFitCache FIT_CACHE = new TextFitCache();
    private static final String[] NUMBERS = new String[1024];
    private static final java.util.Map<net.minecraft.item.Item, ItemStack> DEFAULT_STACKS = new java.util.IdentityHashMap<>();
    private static final java.util.Map<net.minecraft.item.Item, String> ITEM_NAMES = new java.util.IdentityHashMap<>();
    private static final java.util.Map<StatusEffect, String> EFFECT_NAMES = new java.util.IdentityHashMap<>();
    private static String namesLanguage;

    public static final String KEYBOARD = "\uE01D";
    public static final String KEYBOARD_GRID = "\uE01D";
    public static final String BINDS = "\uE0C1";
    public static final String AXE = "\uE052";
    public static final String POTION = "\uE004";
    public static final String USERS = "\uE022";
    public static final String USER = "\uE079";
    public static final String CLOCK = "\uE003";
    public static final String BACKPACK = "\uE08E";
    public static final String VOLUME = "\uE067";
    public static final String REWIND = "\uE104";
    public static final String PAUSE = "\uE107";
    public static final String FORWARD = "\uE105";
    public static final String PLAY = "\uE106";
    public static final String CHECK = "\uE05A";
    public static final String CHECK_CIRCLE = "\uE050";
    public static final String MINUS_CIRCLE = "\uE025";
    public static final String BELL = "\uE0B8";
    public static final String SHIELD_ALERT = "\uE05F";
    public static final String SWORD = "\uE007";
    public static final String SHIELD = "\uE086";
    public static final String FEATHER = "\uE034";
    public static final String GEM = "\uE04E";
    public static final String LOGO = "\uE108";
    public static final String DATABASE = "\uE000";
    public static final String MICROCHIP = "\uE0A3";
    public static final String WIFI = "\uE073";
    public static final String RUNNING = "\uE00E";
    public static final String CLOCK_COMPACT = "\uE003";
    public static final int TEXT_BRAND = 0xFFEDF2FC;

    public static boolean canGroupChatWidget(AbstractDraggable widget) {
        return canBatchWidget(widget) || widget instanceof Armor || widget instanceof ArmorPiece || widget instanceof Inventory;
    }

    public static boolean canBatchWidget(AbstractDraggable widget) {
        return widget instanceof Watermark || widget instanceof HotKeys || widget instanceof StaffList
                || widget instanceof Potions || widget instanceof CoolDowns || widget instanceof HudReadouts;
    }

    public static void drawWidget(AbstractDraggable widget, DrawContext context) {
        // Only batch widgets whose text never sits behind another layer.
        if (!canBatchWidget(widget)) {
            widget.drawDraggable(context);
            return;
        }
        boolean previous = FontRenderer.isMenuTextBatchActive();
        FontRenderer.setMenuTextBatchActive(true);
        try {
            widget.drawDraggable(context);
        } finally {
            FontRenderer.setMenuTextBatchActive(previous);
        }
    }

    private HudKit() {
    }

    static String number(int value) {
        if (value < 0 || value >= NUMBERS.length) return Integer.toString(value);
        String text = NUMBERS[value];
        if (text == null) NUMBERS[value] = text = Integer.toString(value);
        return text;
    }

    public static int accent() {
        return HudStyle.accent();
    }

    public static boolean isHud2() {
        return true;
    }

    public static FontRenderer font(int size) {
        return Fonts.getSize(size, isHud2() ? Fonts.Type.DIMASIK : Fonts.Type.INTER_SEMI);
    }

    public static ItemStack defaultStack(net.minecraft.item.Item item) {
        ItemStack stack = DEFAULT_STACKS.get(item);
        if (stack == null) {
            stack = item.getDefaultStack();
            DEFAULT_STACKS.put(item, stack);
        }
        return stack;
    }

    public static String itemName(net.minecraft.item.Item item) {
        checkNamesLanguage();
        String name = ITEM_NAMES.get(item);
        if (name == null) {
            name = defaultStack(item).getName().getString();
            ITEM_NAMES.put(item, name);
        }
        return name;
    }

    public static String effectName(StatusEffect effect) {
        checkNamesLanguage();
        String name = EFFECT_NAMES.get(effect);
        if (name == null) {
            name = effect.getName().getString();
            EFFECT_NAMES.put(effect, name);
        }
        return name;
    }

    private static void checkNamesLanguage() {
        String language = mc.getLanguageManager().getLanguage();
        if (!language.equals(namesLanguage)) {
            namesLanguage = language;
            ITEM_NAMES.clear();
            EFFECT_NAMES.clear();
        }
    }

    public static float px(float figma) {
        return figma * 0.5F;
    }

    public static void panel(MatrixStack matrix, float x, float y, float width, float height) {
        panel(matrix, x, y, width, height, 0);
    }

    public static void panel(MatrixStack matrix, float x, float y, float width, float height, int outline) {
        panel(matrix, x, y, width, height, isHud2() ? RADIUS_V2 : RADIUS, outline, 0.5F);
    }

    public static void panel(MatrixStack matrix, float x, float y, float width, float height, float radius,
                             int outline, float thickness) {
        float resolvedRadius = ru.recoin.implement.features.modules.render.Hud.getInstance()
                .resolveHudRadius(radius, width, height);
        HudStyle.panelBlur(matrix, x, y, width, height, resolvedRadius);
        rect(matrix, x, y, width, height, resolvedRadius, HudStyle.background(isHud2() ? PANEL_FILL_V2 : PANEL_FILL));
        if (outline != 0) {
            HudStyle.outlined(matrix, x, y, width, height, resolvedRadius, 0x00000000, outline, thickness);
        }
    }

    public static void chip(MatrixStack matrix, float x, float y, float width, float height, float radius,
                            int fill, int outline, float thickness) {
        HudStyle.outlined(matrix, x, y, width, height, radius, fill, outline, thickness);
    }

    public static void rect(MatrixStack matrix, float x, float y, float width, float height, float radius, int color) {
        HudStyle.rect(matrix, x, y, width, height, radius, color);
    }

    public static void bar(MatrixStack matrix, float x, float y, float width, float height, float progress,
                           int track, int color) {
        rect(matrix, x, y, width, height, height * 0.5F, track);
        float filled = width * HudStyle.clamp01(progress);
        if (filled > 0.0F) rect(matrix, x, y, filled, height, height * 0.5F, color);
    }

    public static float lineHeight(int size) {
        return size * 0.605F;
    }

    public static float width(FontRenderer font, String text) {
        return HudStyle.textWidth(font, text);
    }

    public static float text(MatrixStack matrix, FontRenderer font, int size, String text, float x, float top, int color) {
        return HudStyle.text(matrix, font, text, x, top, lineHeight(size), color);
    }

    public static float textRight(MatrixStack matrix, FontRenderer font, int size, String text, float right, float top, int color) {
        return font.drawAligned(text, right, HudStyle.textY(font, text, top, lineHeight(size)), 1.0F, color);
    }

    public static float textCenter(MatrixStack matrix, FontRenderer font, int size, String text, float centerX, float top, int color) {
        return font.drawAligned(text, centerX, HudStyle.textY(font, text, top, lineHeight(size)), 0.5F, color);
    }

    public static String fit(FontRenderer font, String text, float maxWidth) {
        if (width(font, text) <= maxWidth) return text;
        String cached = FIT_CACHE.get(font, text, maxWidth);
        if (cached != null) return cached;
        String ellipsis = "…";
        int end = text.length();
        while (end > 0 && width(font, text.substring(0, end) + ellipsis) > maxWidth) end--;
        return FIT_CACHE.put(font, text, maxWidth, text.substring(0, end) + ellipsis);
    }

    public static void icon(DrawContext context, Identifier texture, float x, float y, float width, float height, int color) {
        int tinted = Render2DUtil.applyRenderAlpha(color);
        if ((tinted >>> 24) == 0) return;
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(x, y);
            matrices.scale(width / 16.0F, height / 16.0F);
            context.drawTexture(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0F, 0.0F,
                    16, 16, 16, 16, 16, 16, tinted);
        } finally {
            matrices.popMatrix();
        }
    }

    public static void icon(DrawContext context, Identifier texture, float x, float y, float size, int color) {
        icon(context, texture, x, y, size, size, color);
    }

    public static void icon(DrawContext context, String glyph, float x, float y, float size, int color) {
        icon(context, glyph, x, y, size, size, color);
    }

    public static void icon(DrawContext context, String glyph, float x, float y, float width, float height, int color) {
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        FontRenderer font = Fonts.getSize(Math.max(4, Math.min(32, Math.round(Math.max(width, height) * 2.0F))),
                Fonts.Type.COMBINED_ICONS);
        FontRenderer.TextBounds bounds = font.getStringBounds(glyph);
        float drawX = x + (width - bounds.width()) * 0.5F - bounds.x();
        float drawY = y + (height - bounds.height()) * 0.5F - bounds.y() - Render2DUtil.getTextYOffset();
        font.drawString(matrix, glyph, drawX, drawY, color);
    }

    public static float iconWidth(String glyph, float size) {
        FontRenderer font = Fonts.getSize(Math.max(4, Math.min(32, Math.round(size * 2.0F))), Fonts.Type.COMBINED_ICONS);
        return font.getStringBounds(glyph).width();
    }

    public static void iconCenter(DrawContext context, String glyph, float centerX, float centerY, float size, int color) {
        icon(context, glyph, centerX - size * 0.5F, centerY - size * 0.5F, size, color);
    }

    public static void iconRight(DrawContext context, String glyph, float right, float centerY, float size, int color) {
        iconCenter(context, glyph, right - iconWidth(glyph, size) * 0.5F, centerY, size, color);
    }

    public static float headerCenter(float y) {
        return y + HEADER_TOP + lineHeight(12) * 0.5F;
    }

    public static void hotbar(DrawContext context, float x, float y, int slots, boolean vertical) {
        int color = ColorHelper.getWhite(Render2DUtil.getRenderAlpha());
        if (ShapeShaderRenderer.isCapturingHudShimmer() && slots > 0) {
            ShapeShaderRenderer.captureHudShimmer(MatrixStackCompat.from(context.getMatrices()), x, y,
                    vertical ? 22.0F : hotbarLength(slots), vertical ? hotbarLength(slots) : 22.0F, 2.0F,
                    Render2DUtil.getRenderAlpha());
        }
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(x, y);
            if (vertical) {
                for (int i = slots - 1; i >= 0; i--) hotbarCell(context, 0, i * HOTBAR_STEP, color);
            } else {
                int body = 1 + HOTBAR_STEP * slots;
                context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, HOTBAR, 182, 22, 0, 0, 0, 0, body, 22, color);
                context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, HOTBAR, 182, 22, 181, 0, body, 0, 1, 22, color);
            }
        } finally {
            matrices.popMatrix();
        }
    }

    private static void hotbarCell(DrawContext context, int x, int y, int color) {
        context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, HOTBAR, 182, 22, 0, 0, x, y, 21, 22, color);
        context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, HOTBAR, 182, 22, 181, 0, x + 21, y, 1, 22, color);
    }

    public static float hotbarLength(int slots) {
        return 2.0F + HOTBAR_STEP * slots;
    }

    public static void sprite(DrawContext context, Identifier sprite, float x, float y, float size, int color) {
        int tinted = Render2DUtil.applyRenderAlpha(color);
        if ((tinted >>> 24) == 0) return;
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(x, y);
            matrices.scale(size / 16.0F, size / 16.0F);
            context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, sprite, 0, 0, 16, 16, tinted);
        } finally {
            matrices.popMatrix();
        }
    }

    public static void item(DrawContext context, ItemStack stack, float x, float y, float size) {
        if (stack == null || stack.isEmpty()) return;
        Render2DUtil.defaultDrawStack(context, stack, x - 1.0F, y - 1.0F, false, false, size / 16.0F);
    }

    public static void effect(DrawContext context, RegistryEntry<StatusEffect> effect, float x, float y, float size) {
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(x, y);
            matrices.scale(size / 18.0F, size / 18.0F);
            context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(effect), 0, 0, 18, 18,
                    ColorHelper.getWhite(Render2DUtil.getRenderAlpha()));
        } finally {
            matrices.popMatrix();
        }
    }

    public static void head(DrawContext context, Identifier skin, float x, float y, float size, float radius, int color) {
        if (skin == null && mc.player != null) skin = mc.player.getSkin().body().texturePath();
        if (skin == null) return;
        Render2DUtil.drawRoundedTexture(context, skin, x, y, size, radius, 8, 8, 8, 8, 64, 64, color);
        Render2DUtil.drawRoundedTexture(context, skin, x, y, size, radius, 40, 8, 8, 8, 64, 64, color);
    }

    public static Identifier skin(PlayerListEntry player) {
        if (player == null) return null;
        PlayerListEntry live = mc.getNetworkHandler() == null ? null
                : mc.getNetworkHandler().getPlayerListEntry(player.getProfile().id());
        return (live != null ? live : player).getSkinTextures().body().texturePath();
    }

    public static void flush(DrawContext context) {
        Render2DUtil.onRender(context);
        context.drawDeferredElements();
    }

    public static void squarePath(MatrixStack matrix, float x, float y, float size, float radius, float thickness,
                                  float from, float to, int color) {
        if (to <= from) return;
        if (ShapeShaderRenderer.renderRingPath(ShapeProperties.create(matrix, x, y, size, size).color(color).build(),
                radius, thickness, from, to)) return;
        float r = Math.min(radius, size * 0.5F);
        float straight = size - r * 2.0F;
        float corner = (float) (Math.PI * 0.5D) * Math.max(0.1F, r - thickness * 0.5F);
        float total = straight * 4.0F + corner * 4.0F;
        float start = from * total;
        float end = to * total;
        float right = x + size;
        float bottom = y + size;
        float pos = 0.0F;
        pos = cornerArc(matrix, pos, corner, start, end, right - r * 2.0F, y, r, -90.0F, thickness, color);
        pos = edge(matrix, pos, straight, start, end, y + r, bottom - r, right, 1, thickness, color);
        pos = cornerArc(matrix, pos, corner, start, end, right - r * 2.0F, bottom - r * 2.0F, r, 0.0F, thickness, color);
        pos = edge(matrix, pos, straight, start, end, right - r, x + r, bottom, 2, thickness, color);
        pos = cornerArc(matrix, pos, corner, start, end, x, bottom - r * 2.0F, r, 90.0F, thickness, color);
        pos = edge(matrix, pos, straight, start, end, bottom - r, y + r, x, 3, thickness, color);
        pos = cornerArc(matrix, pos, corner, start, end, x, y, r, 180.0F, thickness, color);
        edge(matrix, pos, straight, start, end, x + r, right - r, y, 0, thickness, color);
    }

    private static float edge(MatrixStack matrix, float pos, float length, float start, float end,
                              float a, float b, float line, int side, float thickness, int color) {
        float from = Math.max(start, pos);
        float to = Math.min(end, pos + length);
        if (to > from && length > 0.0F) {
            float p0 = a + (b - a) * ((from - pos) / length);
            float p1 = a + (b - a) * ((to - pos) / length);
            float min = Math.min(p0, p1);
            float span = Math.abs(p1 - p0);
            switch (side) {
                case 0 -> rect(matrix, min, line, span, thickness, 0.0F, color);
                case 1 -> rect(matrix, line - thickness, min, thickness, span, 0.0F, color);
                case 2 -> rect(matrix, min, line - thickness, span, thickness, 0.0F, color);
                default -> rect(matrix, line, min, thickness, span, 0.0F, color);
            }
        }
        return pos + length;
    }

    private static float cornerArc(MatrixStack matrix, float pos, float length, float start, float end,
                                   float boxX, float boxY, float radius, float angle, float thickness, int color) {
        float from = Math.max(start, pos);
        float to = Math.min(end, pos + length);
        if (to > from) {
            float a0 = (float) Math.toRadians(angle + 90.0F * ((from - pos) / length));
            float a1 = (float) Math.toRadians(angle + 90.0F * ((to - pos) / length));
            float centerX = boxX + radius;
            float centerY = boxY + radius;
            float mid = Math.max(0.0F, radius - thickness * 0.5F);
            int steps = Math.max(2, (int) Math.ceil((a1 - a0) * mid / (thickness * 0.3F)));
            for (int i = 0; i <= steps; i++) {
                float a = a0 + (a1 - a0) * i / steps;
                float px = centerX + (float) Math.cos(a) * mid - thickness * 0.5F;
                float py = centerY + (float) Math.sin(a) * mid - thickness * 0.5F;
                rect(matrix, px, py, thickness, thickness, thickness * 0.5F, color);
            }
        }
        return pos + length;
    }

    public static float gridHeight(int rows) {
        int count = Math.max(1, rows);
        return GRID_PAD * 2.0F + GRID_HEADER + 3.0F + count * CELL_H + (count - 1) * CELL_GAP;
    }

    public static float cellX(float panelX, int index) {
        return panelX + GRID_PAD + (index % 2) * (CELL_W + CELL_GAP);
    }

    public static float cellY(float gridTop, int index) {
        return gridTop + (index / 2) * (CELL_H + CELL_GAP);
    }
}
