package ru.recoin.implement.screens.hud;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3x2f;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.TextFitCache;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.core.Main;
import ru.recoin.implement.features.draggables.Armor;
import ru.recoin.implement.features.draggables.ArmorPiece;
import ru.recoin.implement.features.draggables.HudKit;
import ru.recoin.implement.features.draggables.HudStyle;
import ru.recoin.implement.features.draggables.MediaPlayer;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.draggables.Potions;
import ru.recoin.implement.features.draggables.ServerHelperBinds;
import ru.recoin.implement.features.draggables.TargetHud;
import ru.recoin.implement.features.draggables.Watermark;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.mixins.DrawContextAccessor;
import ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HudEditorOverlay implements QuickImports {
    private static final int GRID_STEP = 12;
    private static final int GRID_SEGMENT = GRID_STEP / 3;
    private static final float SHIMMER_PERIOD = 2.8F;
    private static long openedAt;
    private static long lastGridFrame;
    private static float gridStrength;
    private static float editorAlpha;
    private static float hintAlpha;
    private static AbstractDraggable lastHovered;
    private static final float PAD = 5.0F;
    private static final float GAP = 4.5F;
    private static final float SLIDER_H = HudStyle.LINE + 3.5F + 5.0F;
    private static final float BUTTON_H = 14.5F;
    private static final float MIN_SCALE = 0.5F;
    private static final float MAX_SCALE = 2.0F;
    private static final float PANEL_W = 108.0F;
    private static final Map<AbstractDraggable, PanelState> panels = new LinkedHashMap<>();
    private static final Map<String, ru.recoin.api.system.animation.Animation> optionAnimations = new HashMap<>();

    private HudEditorOverlay() {}

    public static void renderBackdrop(DrawContext context, Hud hud, float tickDelta) {
        long now = System.nanoTime();
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        if (openedAt == 0L) {
            openedAt = now;
            lastGridFrame = now;
            gridStrength = 0.0F;
        }
        float opening = Math.min(1.0F, (now - openedAt) / 180_000_000.0F);
        editorAlpha = opening * (2.0F - opening);

        AbstractDraggable dragged = null;
        List<AbstractDraggable> draggables = Main.getInstance().getDraggableRepository().renderOrder();
        for (int i = draggables.size() - 1; i >= 0; i--) {
            AbstractDraggable draggable = draggables.get(i);
            if (draggable.isDragging() && draggable.canDraw(hud, draggable)) {
                dragged = draggable;
                break;
            }
        }

        context.fill(0, 0, width, height, ColorUtil.multAlpha(0x100B0815, editorAlpha));
        if (dragged != null) {
            int mouseX = (int) mc.mouse.getScaledX(mc.getWindow());
            int mouseY = (int) mc.mouse.getScaledY(mc.getWindow());
            dragged.render(context, mouseX, mouseY, tickDelta);
            dragged.validPosition();
            float scale = dragged.getRenderedScale();
            GridDent dent = new GridDent(dragged.getX() + dragged.getWidth() * 0.5F,
                    dragged.getY() + dragged.getHeight() * 0.5F,
                    dragged.getWidth() * scale * 0.5F + 36.0F,
                    dragged.getHeight() * scale * 0.5F + 36.0F);
            float delta = Math.min(0.05F, (now - lastGridFrame) / 1_000_000_000.0F);
            float blend = 1.0F - (float) Math.exp(-delta * 18.0F);
            gridStrength += (1.0F - gridStrength) * blend;
            drawGrid(context, width, height, dent);
        } else {
            gridStrength = 0.0F;
        }
        lastGridFrame = now;
        renderHintBehind(context);
        GuiRenderFlusher.flush();
    }

    private static void drawGrid(DrawContext context, int width, int height, GridDent dent) {
        int minor = ColorUtil.multAlpha(0x0DE5DBF6, editorAlpha);
        int major = ColorUtil.multAlpha(0x1DE5DBF6, editorAlpha);
        Matrix3x2f matrix = new Matrix3x2f(context.getMatrices());
        ScreenRect bounds = new ScreenRect(0, 0, width, height).transformEachVertex(matrix);
        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(
                new GridElement(matrix, bounds, width, height, minor, major, dent, gridStrength));
    }

    private record GridDent(float x, float y, float radiusX, float radiusY) {
    }

    private record GridElement(Matrix3x2f matrix, ScreenRect bounds, int width, int height,
                               int minor, int major, GridDent dent, float strength) implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertices) {
            lines(vertices, true, width, height);
            lines(vertices, false, height, width);
        }

        private void lines(VertexConsumer vertices, boolean vertical, int extent, int length) {
            int center = (extent + 1) / 2;
            int focus = dent == null ? 0 : (int) (vertical ? dent.y() : dent.x());
            int radius = dent == null ? 0 : (int) Math.ceil(vertical ? dent.radiusY() : dent.radiusX()) + GRID_SEGMENT;
            int start = Math.clamp(Math.floorDiv(focus - radius, GRID_SEGMENT) * GRID_SEGMENT, 0, length);
            int end = Math.clamp(focus + radius, start, length);
            for (int i = -center / GRID_STEP, axis = center + i * GRID_STEP; axis < extent; i++, axis += GRID_STEP) {
                int color = i % 4 == 0 ? major : minor;
                if (!nearDent(vertical, axis)) {
                    segment(vertices, vertical, axis, 0, length, color, false);
                    continue;
                }
                segment(vertices, vertical, axis, 0, start, color, false);
                for (int from = start; from < end; from += GRID_SEGMENT) {
                    segment(vertices, vertical, axis, from, Math.min(end, from + GRID_SEGMENT), color, true);
                }
                segment(vertices, vertical, axis, end, length, color, false);
            }
        }

        private boolean nearDent(boolean vertical, int axis) {
            if (dent == null) return false;
            float center = vertical ? dent.x() : dent.y();
            float radius = vertical ? dent.radiusX() : dent.radiusY();
            return Math.abs(axis + 0.5F - center) < radius + 0.5F;
        }

        private void segment(VertexConsumer vertices, boolean vertical, int axis, int from, int to, int color, boolean bend) {
            if (from == to) return;
            int x1 = vertical ? axis : from;
            int y1 = vertical ? from : axis;
            int x2 = vertical ? axis + 1 : to;
            int y2 = vertical ? to : axis + 1;
            vertex(vertices, x1, y1, color, bend);
            vertex(vertices, x1, y2, color, bend);
            vertex(vertices, x2, y2, color, bend);
            vertex(vertices, x2, y1, color, bend);
        }

        private void vertex(VertexConsumer vertices, float x, float y, int color, boolean bend) {
            if (bend) {
                float dx = (x - dent.x()) / dent.radiusX();
                float dy = (y - dent.y()) / dent.radiusY();
                float falloff = Math.max(0.0F, 1.0F - dx * dx - dy * dy);
                float displacement = 32.0F * strength * falloff * falloff;
                x += dx * displacement;
                y += dy * displacement;
            }
            vertices.vertex(matrix, x, y).color(color);
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Override
        public ScreenRect scissorArea() {
            return bounds;
        }
    }

    public static void renderShimmer(DrawContext context, AbstractDraggable draggable, boolean editing) {
        float visibility = editing ? editorAlpha : 1.0F;
        if (visibility <= 0.0F) return;

        long periodNanos = (long) (SHIMMER_PERIOD * 1_000_000_000.0D);
        long elapsed = editing ? System.nanoTime() - openedAt : System.nanoTime();
        float time = Math.floorMod(elapsed, periodNanos) / 1_000_000_000.0F;
        float delay = Math.floorMod(draggable.getName().hashCode(), 17) * 0.031F;
        float progress = ((time + delay) % SHIMMER_PERIOD) / (SHIMMER_PERIOD * 0.9F);
        if (progress >= 1.0F) return;
        float strength = editing ? (draggable.isDragging() ? 0.40F : 0.28F) : 0.22F;
        int tint = ColorUtil.overCol(0xFFFFFFFF, HudStyle.accent(), 0.24F);
        ShapeShaderRenderer.renderHudShimmer(context, progress, ColorUtil.multAlpha(tint, visibility * strength));
    }

    public static void render(DrawContext context, int mouseX, int mouseY) {
        renderInternal(context, mouseX, mouseY, true);
    }

    public static void renderClosing(DrawContext context) {
        openedAt = 0L;
        lastHovered = null;
        renderInternal(context, -10000, -10000, false);
    }

    private static void renderInternal(DrawContext context, int mouseX, int mouseY, boolean editorOpen) {
        AbstractDraggable hovered = null;
        if (editorOpen) {
            Hud hud = Hud.getInstance();
            AbstractDraggable dragged = null;
            List<AbstractDraggable> draggables = Main.getInstance().getDraggableRepository().renderOrder();
            for (int i = draggables.size() - 1; i >= 0; i--) {
                AbstractDraggable draggable = draggables.get(i);
                if (!draggable.canDraw(hud, draggable)) continue;
                if (draggable.isDragging()) {
                    dragged = draggable;
                    break;
                }
                if (hovered == null && draggable.isHovered(mouseX, mouseY)) {
                    hovered = draggable;
                }
            }
            if (dragged != null) {
                drawSelection(context, dragged);
                hovered = null;
                lastHovered = null;
            } else if (hovered != null) {
                drawSelection(context, hovered);
            }
        }
        if (hovered != null) lastHovered = hovered;
        hintAlpha = (float) MathUtil.interpolateSmooth(1.55D, hintAlpha, hovered != null ? 1.0F : 0.0F);

        if (panels.isEmpty()) return;
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        FontRenderer font = HudStyle.label();
        var iterator = panels.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<AbstractDraggable, PanelState> entry = iterator.next();
            AbstractDraggable draggable = entry.getKey();
            PanelState panel = entry.getValue();

            if (!editorOpen || panel.open && !draggable.canDraw(Hud.getInstance(), draggable)) {
                panel.open = false;
            }
            updatePanelAlpha(panel);
            if (!panel.open && panel.alpha <= 0.005F) {
                iterator.remove();
                continue;
            }

            List<Option> options = panel.options(draggable);
            positionPanel(draggable, panel, options, font);
            drawPanel(context, matrix, font, draggable, panel, options, mouseX, mouseY);
        }
    }

    private static void drawSelection(DrawContext context, AbstractDraggable draggable) {
        float scale = draggable.getRenderedScale();
        float width = draggable.getWidth() * scale;
        float height = draggable.getHeight() * scale;
        if (width <= 0.0F || height <= 0.0F) return;

        float unit = Math.min(context.getScaledWindowWidth() / 1920.0F, context.getScaledWindowHeight() / 1080.0F);
        float left = draggable.getX() + (draggable.getWidth() - width) * 0.5F - 2.0F * unit;
        float top = draggable.getY() + (draggable.getHeight() - height) * 0.5F - 2.0F * unit;
        float frameWidth = width + 4.0F * unit;
        float frameHeight = height + 4.0F * unit;
        float right = left + frameWidth;
        float bottom = top + frameHeight;
        int accent = HudStyle.accent() | 0xFF000000;

        context.createNewRootLayer();
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        HudStyle.rect(matrix, left, top, frameWidth, frameHeight, 11.0F * unit, ColorUtil.multAlpha(accent, 0.04F));
        float thickness = 1.5F * unit;
        float dash = 6.0F * unit;
        float step = 10.0F * unit;
        if (step > 0 && !ShapeShaderRenderer.renderDashedFrame(matrix, left, top, right, bottom, dash, step, thickness, accent)) {
            for (float x = left; x < right; x += step) {
                float length = Math.min(dash, right - x);
                HudStyle.rect(matrix, x, top, length, thickness, 0.0F, accent);
                HudStyle.rect(matrix, x, bottom - thickness, length, thickness, 0.0F, accent);
            }
            for (float y = top; y < bottom; y += step) {
                float length = Math.min(dash, bottom - y);
                HudStyle.rect(matrix, left, y, thickness, length, 0.0F, accent);
                HudStyle.rect(matrix, right - thickness, y, thickness, length, 0.0F, accent);
            }
        }
        for (int corner = 0; corner < 4; corner++) {
            float x = (corner % 2 == 0 ? left : right) - 4.25F * unit;
            float y = (corner < 2 ? top : bottom) - 4.25F * unit;
            HudStyle.rect(matrix, x, y, 8.5F * unit, 8.5F * unit, 2.0F * unit, accent);
            HudStyle.rect(matrix, x + thickness, y + thickness, 5.5F * unit, 5.5F * unit, 1.5F * unit, 0xFFFFFFFF);
        }

        FontRenderer font = HudStyle.small(Math.max(1, Math.round(23.75F * unit)));
        String name = draggable instanceof TargetHud ? "Target HUD" : draggable.getName();
        String dimensions = Math.round(width) + "×" + Math.round(height);
        var nameBounds = font.getStringBounds(name);
        var dimensionBounds = font.getStringBounds(dimensions);
        float padding = 7.5F * unit;
        float labelWidth = nameBounds.width() + dimensionBounds.width() + 3.0F * padding;
        float labelHeight = 22.5F * unit;
        float labelX = Math.clamp(left, 0.0F, Math.max(0.0F, context.getScaledWindowWidth() - labelWidth));
        float labelY = bottom + 5.0F * unit;
        if (labelY + labelHeight > context.getScaledWindowHeight() - 17.0F) {
            labelY = Math.max(0.0F, top - labelHeight - 5.0F * unit);
        }
        HudStyle.rect(matrix, labelX, labelY, labelWidth, labelHeight, 5.0F * unit, accent);
        float textCenter = labelY + labelHeight * 0.5F - Render2DUtil.getTextYOffset();
        font.drawString(matrix, name, labelX + padding - nameBounds.x(),
                textCenter - nameBounds.height() * 0.5F - nameBounds.y(), 0xFF0B0D14);
        font.drawString(matrix, dimensions, labelX + 2.0F * padding + nameBounds.width() - dimensionBounds.x(),
                textCenter - dimensionBounds.height() * 0.5F - dimensionBounds.y(), 0xB30B0D14);
    }

    private static void updatePanelAlpha(PanelState panel) {
        panel.alpha = (float) MathUtil.interpolateSmooth(
                2.0D,
                panel.alpha,
                panel.open ? 1.0F : 0.0F
        );
        if (panel.open && panel.alpha > 0.995F) panel.alpha = 1.0F;
        if (!panel.open && panel.alpha < 0.005F) panel.alpha = 0.0F;
    }

    private static void renderHintBehind(DrawContext context) {
        if (lastHovered == null || hintAlpha <= 0.02F) return;
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        drawHint(matrix, Fonts.getSize(12, Fonts.Type.INTER_SEMI), lastHovered, hintAlpha);
        FontRenderer.flushQueuedText(context);
    }

    private static void measurePanel(PanelState panel, List<Option> options, FontRenderer font) {
        float widest = 0.0F;
        for (Option option : options) {
            if (!option.scale) widest = Math.max(widest, font.getStringWidth(option.name));
        }
        panel.w = Math.max(PANEL_W, Math.min(170.0F, PAD * 2.0F + 1.0F + widest + HudStyle.ITEM_GAP * 2.0F + 13.0F));
        float y = PAD + 0.5F + HudStyle.LINE + GAP + 0.5F + GAP;
        if (panel.rowTops == null || panel.rowTops.length != options.size()) {
            panel.rowTops = new float[options.size()];
        }
        for (int i = 0; i < options.size(); i++) {
            panel.rowTops[i] = y;
            y += (options.get(i).scale ? SLIDER_H : HudStyle.LINE) + GAP;
        }
        panel.actionsTop = y + 0.5F + GAP;
        panel.h = panel.actionsTop + BUTTON_H + PAD + 0.5F;
    }

    private static void positionPanel(AbstractDraggable draggable, PanelState panel, List<Option> options, FontRenderer font) {
        boolean stable = FontRenderer.isTextStable();
        if (!stable || panel.measuredFont != font) {
            measurePanel(panel, options, font);
            panel.measuredFont = stable ? font : null;
        }
        float selectedScale = draggable.getRenderedScale();
        float extraWidth = draggable.getWidth() * (selectedScale - 1.0F) / 2.0F;
        float extraHeight = draggable.getHeight() * (selectedScale - 1.0F) / 2.0F;
        float selectedTop = draggable.getY() - extraHeight;
        float rightX = draggable.getX() + draggable.getWidth() + extraWidth + 5.0F;
        float leftX = draggable.getX() - extraWidth - panel.w - 5.0F;
        if (rightX + panel.w <= window.getScaledWidth() - 3.0F) {
            panel.x = rightX;
            panel.y = Math.max(3.0F, Math.min(selectedTop, window.getScaledHeight() - panel.h - 3.0F));
        } else if (leftX >= 3.0F) {
            panel.x = leftX;
            panel.y = Math.max(3.0F, Math.min(selectedTop, window.getScaledHeight() - panel.h - 3.0F));
        } else {
            panel.x = Math.max(3.0F, Math.min(
                    draggable.getX() + (draggable.getWidth() - panel.w) / 2.0F,
                    window.getScaledWidth() - panel.w - 3.0F));
            float below = draggable.getY() + draggable.getHeight() + extraHeight + 5.0F;
            panel.y = below + panel.h <= window.getScaledHeight() - 3.0F
                    ? below
                    : Math.max(3.0F, selectedTop - panel.h - 5.0F);
        }
    }

    private static void drawPanel(DrawContext context, MatrixStack matrix, FontRenderer font, AbstractDraggable draggable,
                                  PanelState panel, List<Option> options, int mouseX, int mouseY) {
        float previousAlpha = Render2DUtil.getRenderAlpha();
        float previousTextYOffset = Render2DUtil.getTextYOffset();
        boolean previousHudDecoration = Render2DUtil.isHudDecorationActive();
        Render2DUtil.setHudDecorationActive(true);
        Render2DUtil.setRenderAlpha(previousAlpha * panel.alpha);
        Render2DUtil.setTextYOffset(0.0F);
        try {
            HudKit.panel(matrix, panel.x, panel.y, panel.w, panel.h);
            float left = panel.x + PAD + 0.5F;
            float right = panel.x + panel.w - PAD - 0.5F;

            float headerTop = panel.y + PAD + 0.5F;
            boolean russian = Hud.getInstance().isRussianLanguage();
            HudStyle.icon(matrix, HudStyle.GLYPH_KEYS, left, headerTop, HudStyle.LINE, HudStyle.accent());
            String hint = russian ? "ПКМ" : "RMB";
            float hintWidth = HudStyle.textWidth(font, hint);
            HudStyle.text(matrix, font, hint, right - hintWidth, headerTop, HudStyle.LINE, HudStyle.MUTED);
            FontRenderer titleFont = HudStyle.title();
            float titleX = left + HudStyle.ICON + 3.5F;
            String title = russian ? DropdownMenuComponent.optionName(draggable.getName()) : draggable.getName();
            HudStyle.text(matrix, titleFont, fitText(title, right - hintWidth - 4.0F - titleX, titleFont),
                    titleX, headerTop, HudStyle.LINE, HudStyle.TEXT);
            float dividerY = headerTop + HudStyle.LINE + GAP;
            HudStyle.rect(matrix, left, dividerY, right - left, 0.5F, 0.0F, HudStyle.BORDER);

            for (int i = 0; i < options.size(); i++) {
                Option option = options.get(i);
                float top = panel.y + panel.rowTops[i];
                if (option.scale) {
                    drawScaleSlider(matrix, font, draggable, left, right, top);
                    continue;
                }
                HudStyle.text(matrix, font, fitText(option.name, right - left - 13.0F - HudStyle.ITEM_GAP, font),
                        left, top, HudStyle.LINE, HudStyle.TEXT);
                HudStyle.toggle(matrix, right - 13.0F, top + HudStyle.LINE / 2.0F,
                        toggleProgress(panel.animationKeys[i], option.enabled()));
            }

            float actionsTop = panel.y + panel.actionsTop;
            HudStyle.rect(matrix, left, actionsTop - GAP - 0.5F, right - left, 0.5F, 0.0F, HudStyle.BORDER);
            float buttonWidth = (right - left - 3.0F) / 2.0F;
            drawButton(matrix, font, russian ? "Сброс" : "Reset", left, actionsTop, buttonWidth,
                    HudStyle.RAISED, HudStyle.TEXT, isInside(mouseX, mouseY, left, actionsTop, buttonWidth, BUTTON_H));
            float hideX = left + buttonWidth + 3.0F;
            drawButton(matrix, font, russian ? "Скрыть" : "Hide", hideX, actionsTop, buttonWidth,
                    ColorUtil.multAlpha(HudStyle.DANGER, 0.14F), HudStyle.DANGER,
                    isInside(mouseX, mouseY, hideX, actionsTop, buttonWidth, BUTTON_H));

            Render2DUtil.onRender(context);
            context.drawDeferredElements();
            FontRenderer.flushQueuedText(context);
            GuiRenderFlusher.flush();
        } finally {
            Render2DUtil.setRenderAlpha(previousAlpha);
            Render2DUtil.setTextYOffset(previousTextYOffset);
            Render2DUtil.setHudDecorationActive(previousHudDecoration);
        }
    }

    private static void drawButton(MatrixStack matrix, FontRenderer font, String text, float x, float y, float width,
                                   int fill, int textColor, boolean hovered) {
        HudStyle.outlined(matrix, x, y, width, BUTTON_H, 3.5F,
                hovered ? ColorUtil.overCol(fill, 0x22FFFFFF, 0.5F) : fill, 0, 0.0F);
        float textWidth = HudStyle.textWidth(font, text);
        HudStyle.text(matrix, font, text, x + (width - textWidth) / 2.0F, y + 3.0F, HudStyle.LINE, textColor);
    }

    private static boolean isInside(double mouseX, double mouseY, float x, float y, float width, float height) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    private static final TextFitCache fitted = new TextFitCache();

    private static String fitText(String text, float width, FontRenderer font) {
        if (font.getStringWidth(text) <= width) return text;
        String cached = fitted.get(font, text, width);
        if (cached != null) return cached;
        String suffix = "…";
        int end = text.length();
        while (end > 0 && font.getStringWidth(text.substring(0, end) + suffix) > width) end--;
        return fitted.put(font, text, width, end == 0 ? suffix : text.substring(0, end) + suffix);
    }

    private static void drawScaleSlider(MatrixStack matrix, FontRenderer font, AbstractDraggable draggable,
                                        float left, float right, float top) {
        HudStyle.text(matrix, font, Hud.getInstance().isRussianLanguage() ? "Масштаб" : "Scale", left, top, HudStyle.LINE, HudStyle.TEXT);
        String value = Math.round(draggable.getElementScale() * 100.0F) + "%";
        HudStyle.text(matrix, font, value, right - HudStyle.textWidth(font, value), top, HudStyle.LINE, HudStyle.MUTED);
        float trackY = top + HudStyle.LINE + 3.5F;
        float width = right - left;
        float fill = width * (draggable.getElementScale() - MIN_SCALE) / (MAX_SCALE - MIN_SCALE);
        HudStyle.rect(matrix, left, trackY + 1.75F, width, 1.5F, 1.0F, HudStyle.RAISED);
        if (fill > 0.0F) HudStyle.rect(matrix, left, trackY + 1.75F, fill, 1.5F, 1.0F, HudStyle.accent());
        float knobX = left + fill - 2.5F;
        HudStyle.rect(matrix, knobX, trackY, 5.0F, 5.0F, 2.5F, HudStyle.TEXT);
    }

    private static float toggleProgress(String key, boolean enabled) {
        ru.recoin.api.system.animation.Direction direction = enabled
                ? ru.recoin.api.system.animation.Direction.FORWARDS
                : ru.recoin.api.system.animation.Direction.BACKWARDS;
        ru.recoin.api.system.animation.Animation animation = optionAnimations.get(key);
        if (animation == null) {
            animation = new ru.recoin.api.system.animation.implement.DecelerateAnimation().setMs(180).setValue(1.0F);
            animation.setDirection(direction);
            animation.complete();
            optionAnimations.put(key, animation);
        }
        animation.setDirection(direction);
        return (float) animation.getOutputValue();
    }

    private static void drawHint(MatrixStack matrix, FontRenderer font, AbstractDraggable d, float alpha) {
        boolean ru = Hud.getInstance().isRussianLanguage();
        String first = ru ? "ЛКМ перемещать" : "LMB to move";
        String second = ru ? "ПКМ действия" : "RMB for options";
        boolean movable = d.canDragX() || d.canDragY();
        // Every widget has the scale slider, even without module-specific options.
        float width = Math.max(movable ? font.getStringWidth(first) : 0.0F, font.getStringWidth(second));
        float x = d.getX() + (d.getWidth() - width) / 2.0F;
        float y = d.getY() - (movable ? 17.0F : 9.0F) + (1.0F - alpha) * 6.0F;
        if (movable) font.drawString(matrix, first, x, y, ColorUtil.getText(alpha));
        font.drawString(matrix, second, x, y + (movable ? 8.0F : 0.0F), ColorUtil.getText(alpha * 0.75F));
    }

    public static boolean click(double mouseX, double mouseY, int button) {
        if (button == 1) {
            List<AbstractDraggable> draggables = Main.getInstance().getDraggableRepository().draggable();
            AbstractDraggable clicked = null;
            synchronized (draggables) {
                for (int i = draggables.size() - 1; i >= 0; i--) {
                    AbstractDraggable d = draggables.get(i);
                    if (d.canDraw(Hud.getInstance(), d) && d.isHovered(mouseX, mouseY)) {
                        clicked = d;
                        break;
                    }
                }
            }
            if (clicked == null) return false;
            Main.getInstance().getDraggableRepository().bringToFront(clicked);
            boolean willOpen = panels.get(clicked) == null || !panels.get(clicked).open;
            PanelState panel = panels.computeIfAbsent(clicked, ignored -> new PanelState());
            panel.open = willOpen;
            bringToFront(clicked, panel);
            return true;
        }
        if (button != 0 || panels.isEmpty()) return false;

        List<Map.Entry<AbstractDraggable, PanelState>> entries = new ArrayList<>(panels.entrySet());
        Collections.reverse(entries);
        for (Map.Entry<AbstractDraggable, PanelState> entry : entries) {
            AbstractDraggable draggable = entry.getKey();
            PanelState panel = entry.getValue();
            if (!panel.open || panel.alpha <= 0.02F || panel.rowTops == null
                    || mouseX < panel.x || mouseX > panel.x + panel.w
                    || mouseY < panel.y || mouseY > panel.y + panel.h) {
                continue;
            }

            bringToFront(draggable, panel);
            float left = panel.x + PAD + 0.5F;
            float right = panel.x + panel.w - PAD - 0.5F;
            List<Option> options = panel.options(draggable);
            for (int i = 0; i < options.size() && i < panel.rowTops.length; i++) {
                Option option = options.get(i);
                float top = panel.y + panel.rowTops[i];
                float height = option.scale ? SLIDER_H : HudStyle.LINE;
                if (mouseY >= top - GAP / 2.0F && mouseY <= top + height + GAP / 2.0F) {
                    if (option.scale) {
                        float progress = (float) Math.max(0.0D, Math.min(1.0D, (mouseX - left) / (right - left)));
                        draggable.setElementScale(MIN_SCALE + progress * (MAX_SCALE - MIN_SCALE));
                    } else {
                        option.toggle.run();
                    }
                    return true;
                }
            }
            float actionsTop = panel.y + panel.actionsTop;
            float buttonWidth = (right - left - 3.0F) / 2.0F;
            if (isInside(mouseX, mouseY, left, actionsTop, buttonWidth, BUTTON_H)) {
                draggable.resetLayout();
                return true;
            }
            if (isInside(mouseX, mouseY, left + buttonWidth + 3.0F, actionsTop, buttonWidth, BUTTON_H)) {
                Hud.getInstance().interfaceSettings.getSelected().remove(draggable.getName());
                panel.open = false;
                return true;
            }
            return true;
        }
        return false;
    }

    private static void bringToFront(AbstractDraggable draggable, PanelState panel) {
        if (draggable != null && panel != null) {
            panels.remove(draggable);
            panels.put(draggable, panel);
        }
    }

    private static List<Option> buildOptions(AbstractDraggable draggable, Hud hud, boolean ru) {
        List<Option> result = new ArrayList<>();
        result.add(Option.scaleAction());
        if (draggable instanceof TargetHud) {
            result.add(bool(ru ? "Краснеть при ударе" : "Red Tint on Hit", hud.targetRedOnHit));
            result.add(bool(ru ? "Партиклы при ударе" : "Hit Particles", hud.targetHitParticles));
            result.add(bool(ru ? "Отображать при наводке" : "Show on Hover", hud.targetShowOnHover));
            result.add(bool(ru ? "Прочность брони FunTime" : "FunTime Armor Durability", hud.targetFunTimeDurability));
            result.add(bool(ru ? "Кулдауны противника" : "Enemy Cooldowns", hud.targetEnemyCooldowns));
            result.add(bool(ru ? "Система Win/Lose" : "Win/Lose Indicator", hud.targetWinLose));
            result.add(bool(ru ? "Еда и таймер на голове" : "Head Food & Timer", hud.targetEating));
            result.add(mode(ru ? "Здоровье вокруг головы" : "Ring Health", hud.targetHealthStyle, "Ring"));
            result.add(mode(ru ? "Здоровье тонкой полоской" : "Thin Bar Health", hud.targetHealthStyle, "Bar"));
            result.add(mode(ru ? "Здоровье толстой полоской" : "Thick Bar Health", hud.targetHealthStyle, "Thick Bar"));
            result.add(mode(ru ? "Здоровье кругом" : "Circle Health", hud.targetHealthStyle, "Circle"));
        } else if (draggable instanceof Notifications) {
            result.add(bool(ru ? "Окончание КД в чат" : "Cooldown Ready in Chat", hud.cooldownReadyChat));
            result.add(multi(ru ? "Подбор донат предметов" : "Donor Item Pickup", "Item Pick Up"));
            result.add(multi(ru ? "Окончание эффектов" : "Potion Expire", "Potion Expire"));
            result.add(multi(ru ? "Ломание щита" : "Shield Break", "Break Shield"));
            result.add(multi(ru ? "Использование предметов (КД, ошибки)" : "Item Cooldowns & Warnings", "Item Cooldown"));
            result.add(multi(ru ? "Снесение тотемов" : "Totem Pop", "Totem Pop"));
            result.add(multi(ru ? "Заход модератора" : "Staff Join", "Staff Join"));
            result.add(multi(ru ? "Низкая прочность" : "Low Durability", "Low Durability"));
        } else if (draggable instanceof MediaPlayer) {
            result.add(bool(ru ? "Текст песни" : "Synced Lyrics", hud.mediaPlayerLyrics));
            result.add(mode(ru ? "Без задержки текста" : "No Lyrics Delay", hud.mediaPlayerLyricsDelay, "0"));
            result.add(mode(ru ? "Задержка 0.3 с" : "Delay 0.3 s", hud.mediaPlayerLyricsDelay, "300"));
            result.add(mode(ru ? "Задержка 0.6 с" : "Delay 0.6 s", hud.mediaPlayerLyricsDelay, "600"));
            result.add(mode(ru ? "Задержка 1 с" : "Delay 1.0 s", hud.mediaPlayerLyricsDelay, "1000"));
            result.add(mode(ru ? "Задержка 1.5 с" : "Delay 1.5 s", hud.mediaPlayerLyricsDelay, "1500"));
        } else if (draggable instanceof ServerHelperBinds) {
            var style = hud.serverHelperBindsStyle;
            result.add(mode(ru ? "Общей панелью" : "Combined Panel", style, "Combined"));
            result.add(mode(ru ? "Раздельно" : "Separate Chips", style, "Separate"));
        } else if (draggable instanceof Potions) {
            result.add(bool(ru ? "Боковое отображение" : "Side Layout", hud.potionsSide));
        } else if (draggable instanceof Armor || draggable instanceof ArmorPiece) {
            result.add(mode(ru ? "Прочность в процентах" : "Durability Percent", hud.armorDurabilityMode, "Percent"));
            result.add(mode(ru ? "Прочность в единицах" : "Durability Units", hud.armorDurabilityMode, "Units"));
            result.add(mode(ru ? "Только полоска" : "Bar Only", hud.armorDurabilityMode, "None"));
            result.add(mode(ru ? "Вид 1" : "Style 1", hud.armorHudStyle, "Вид 1"));
            result.add(mode(ru ? "Вид 2" : "Style 2", hud.armorHudStyle, "Вид 2"));
            result.add(mode(ru ? "Слоты в ряд" : "Horizontal Slots", hud.armorHudOrientation, "Horizontal"));
            result.add(mode(ru ? "Слоты столбцом" : "Vertical Slots", hud.armorHudOrientation, "Vertical"));
            result.add(bool(ru ? "Разъединить слоты" : "Separate Slots", hud.armorHudSeparateSlots));
        } else if (draggable instanceof Watermark) {
            result.add(bool(ru ? "По центру сверху" : "Top Center", hud.watermarkCentered));
            result.add(bool(ru ? "Надпись Recoin" : "Recoin Text", hud.watermarkRecoinText));
            result.add(bool(ru ? "Шапка Санты" : "Santa Hat", hud.watermarkSantaHat));
            if (hud.isHud2()) {
                result.add(part(ru ? "Логотип" : "Logo", hud.compactWatermarkParts, "Logo"));
                result.add(part(ru ? "Имя" : "Name", hud.compactWatermarkParts, "Name"));
                result.add(part(ru ? "Сервер" : "Server", hud.compactWatermarkParts, "Server"));
            }
            result.add(part("FPS", hud.watermarkMetrics, "FPS"));
            result.add(part(ru ? "Пинг" : "Ping", hud.watermarkMetrics, "PING"));
            result.add(part(ru ? "Время" : "Time", hud.watermarkMetrics, "TIME"));
            result.add(part("TPS", hud.watermarkMetrics, "TPS"));
            result.add(part("BPS", hud.watermarkMetrics, "BPS"));
            result.add(part(ru ? "Координаты" : "Coordinates", hud.watermarkMetrics, "COORDS"));
        }
        return result;
    }

    private static Option bool(String name, ru.recoin.api.feature.module.setting.implement.BooleanSetting setting) {
        return new Option(name, setting::isValue, () -> setting.setValue(!setting.isValue()), false);
    }

    private static Option mode(String name, ru.recoin.api.feature.module.setting.implement.SelectSetting setting, String value) {
        return new Option(name, () -> setting.isSelected(value), () -> setting.setSelected(value), false);
    }

    private static Option multi(String name, String key) {
        return new Option(name, () -> Hud.getInstance().notificationSettings.isSelected(key),
                () -> toggle(Hud.getInstance().notificationSettings.getSelected(), key), false);
    }

    private static Option part(String label, MultiSelectSetting setting, String key) {
        return new Option(label, () -> setting.isSelected(key), () -> toggle(setting.getSelected(), key), false);
    }

    private static void toggle(List<String> selected, String key) {
        if (!selected.remove(key)) selected.add(key);
    }

    private record Option(String name, java.util.function.BooleanSupplier state, Runnable toggle, boolean scale) {
        static Option scaleAction() {
            return new Option(Hud.getInstance().isRussianLanguage() ? "Масштаб" : "Scale", () -> true, () -> {}, true);
        }

        boolean enabled() { return state.getAsBoolean(); }
    }

    private static final class PanelState {
        Hud owner;
        boolean russian, hud2;
        List<Option> options;
        String[] animationKeys;
        FontRenderer measuredFont;

        List<Option> options(AbstractDraggable widget) {
            Hud hud = Hud.getInstance();
            boolean ru = hud.isRussianLanguage(), secondStyle = hud.isHud2();
            if (owner != hud || russian != ru || hud2 != secondStyle) {
                options = buildOptions(widget, hud, ru);
                animationKeys = new String[options.size()];
                for (int i = 0; i < options.size(); i++) {
                    animationKeys[i] = widget.getName() + "\u0000" + options.get(i).name;
                }
                owner = hud;
                russian = ru;
                hud2 = secondStyle;
                measuredFont = null;
            }
            return options;
        }

        float x;
        float y;
        float w = PANEL_W;
        float h;
        float[] rowTops;
        float actionsTop;
        float alpha;
        boolean open;
    }
}
