package ru.recoin.implement.screens.wheel;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.joml.Matrix3x2f;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.render.ItemGuiAlpha;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.common.util.render.pipeline.StyledBlurPipeline;
import ru.recoin.implement.screens.menu.MenuKit;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.mixins.DrawContextAccessor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class WheelKit {
    public static final float HUB_RADIUS = 47.0F;
    public static final int ACCENT = 0xFF6C9AFD;
    public static final int MISSING = 0xFFFF5964;
    public static final int TEXT = 0xFFF0F3FA;
    public static final int MUTED = 0xFF9096A2;
    public static final int PANEL = 0xEB0A0C12;
    public static final int PANEL_OUTLINE = 0x1AFFFFFF;
    private static final int RECT = 0xFF0A0C12;
    private static final int INK = 0xFF010208;
    private static final float HOVER_GROW = 5.0F;
    private static final StyledBlurPipeline BLUR = new StyledBlurPipeline();
    private static final long OPEN_MS = 190L;
    private static final long CLOSE_MS = 165L;
    private static final Map<Object, float[]> HOVERS = new HashMap<>();
    private static final Map<FitKey, String> FIT_CACHE = new HashMap<>();
    private static float previousAlpha = 1.0F;
    private static Consumer<DrawContext> overlay;
    private static long overlayClosedAt;
    private static long lastHoverNanos = System.nanoTime();
    private static float hoverDelta = 0.016F;

    private WheelKit() {
    }

    public static void closePipeline() {
        BLUR.close();
    }

    public record Pill(char button, String label, float alpha) {
    }

    public static void begin(DrawContext context, float cx, float cy, long openedAt) {
        BLUR.beginFrame();
        previousAlpha = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(previousAlpha * fadeIn(openedAt));
    }

    public static void end(DrawContext context) {
        Render2DUtil.setRenderAlpha(previousAlpha);
    }

    public static float fadeIn(long openedAt) {
        float t = Math.min(1.0F, (System.currentTimeMillis() - openedAt) / (float) OPEN_MS);
        return t * t * (3.0F - 2.0F * t);
    }

    public static float fadeOut(long closedAt) {
        float t = Math.min(1.0F, (System.currentTimeMillis() - closedAt) / (float) CLOSE_MS);
        return 1.0F - t * t * (3.0F - 2.0F * t);
    }

    public static void show(Consumer<DrawContext> painter) {
        overlay = painter;
        overlayClosedAt = 0L;
    }

    public static void hide() {
        if (overlay != null && overlayClosedAt == 0L) overlayClosedAt = System.currentTimeMillis();
    }

    public static void fade(Consumer<DrawContext> painter) {
        overlay = painter;
        overlayClosedAt = System.currentTimeMillis();
    }

    public static boolean hasOverlay() {
        return overlay != null;
    }

    public static void renderOverlay(DrawContext context) {
        Consumer<DrawContext> painter = overlay;
        if (painter == null) return;
        float alpha = overlayClosedAt == 0L ? 1.0F : fadeOut(overlayClosedAt);
        if (alpha <= 0.0F) {
            overlay = null;
            return;
        }
        float previous = Render2DUtil.getRenderAlpha();
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        Render2DUtil.setRenderAlpha(alpha);
        try {
            painter.accept(context);
            Render2DUtil.onRender(context);
            context.drawDeferredElements();
            FontRenderer.flushQueuedText(context);
        } finally {
            Render2DUtil.setRenderAlpha(previous);
            Render2DUtil.setQueuedShapeActive(false);
            Render2DUtil.setActiveContext(null);
        }
    }

    public static float hover(Object key, boolean hovered) {
        float[] state = HOVERS.computeIfAbsent(key, ignored -> new float[1]);
        state[0] += ((hovered ? 1.0F : 0.0F) - state[0]) * blend(0.04F);
        return state[0];
    }

    public static float anim(Object key, float target) {
        float[] state = HOVERS.computeIfAbsent(key, ignored -> new float[]{target});
        state[0] += (target - state[0]) * blend(0.045F);
        if (Math.abs(target - state[0]) < 0.002F) state[0] = target;
        return state[0];
    }

    private static float blend(float time) {
        long now = System.nanoTime();
        if (now - lastHoverNanos > 500_000L) {
            hoverDelta = Math.min(0.1F, (now - lastHoverNanos) / 1.0E9F);
            lastHoverNanos = now;
        }
        return 1.0F - (float) Math.exp(-hoverDelta / time);
    }

    private static float blurRadius() {
        return 11.2F * (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
    }

    private static int blurTint() {
        return Render2DUtil.applyRenderAlpha(ColorUtil.getColor(250, 255, 255, 0.58F));
    }

    public static void hoverFill(MatrixStack matrix, float x, float y, float w, float h, float round, float amount) {
        if (amount > 0.002F) MenuStyle.fill(matrix, x, y, w, h, round, ColorUtil.multAlpha(0xFF9096A2, amount * 0.07F));
    }

    public static void ringBlur(float cx, float cy, float inner, float outer, float gap, int count) {
        BLUR.drawBlur(cx - outer, cy - outer, outer * 2.0F, outer * 2.0F, blurRadius(),
                new float[]{-inner, outer, gap * 2.0F, count}, blurTint());
    }

    public static void panelBlur(float x, float y, float w, float h, float round) {
        BLUR.drawBlur(x, y, w, h, blurRadius(), new float[]{round, round, round, round}, blurTint());
    }

    public static void dim(DrawContext context, int width, int height, int color) {
        context.fill(0, 0, width, height, Render2DUtil.applyRenderAlpha(color));
    }

    public static void top(FontRenderer font, int size, MatrixStack matrix, String text, float x, float y, int color) {
        MenuKit.leftCentered(matrix, font, text, x, y + size * 0.3025F, color);
    }

    public static void topCentered(FontRenderer font, int size, MatrixStack matrix, String text, float x, float y, int color) {
        MenuKit.centered(matrix, font, text, x, y + size * 0.3025F, color);
    }

    public static void line(DrawContext context, float x1, float y1, float x2, float y2, float width, int color) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 0.01F) return;
        float nx = -dy / length;
        float ny = dx / length;
        float half = width * 0.5F;
        float f = fringe();
        Mesh mesh = new Mesh(3);
        mesh.quad(x1 + nx * half, y1 + ny * half, color, x1 - nx * half, y1 - ny * half, color, x2 - nx * half, y2 - ny * half, color, x2 + nx * half, y2 + ny * half, color);
        int clear = color & 0xFFFFFF;
        mesh.quad(x1 + nx * half, y1 + ny * half, color, x1 + nx * (half + f), y1 + ny * (half + f), clear, x2 + nx * (half + f), y2 + ny * (half + f), clear, x2 + nx * half, y2 + ny * half, color);
        mesh.quad(x1 - nx * half, y1 - ny * half, color, x1 - nx * (half + f), y1 - ny * (half + f), clear, x2 - nx * (half + f), y2 - ny * (half + f), clear, x2 - nx * half, y2 - ny * half, color);
        mesh.submit(context, (x1 + x2) / 2.0F, (y1 + y2) / 2.0F, length / 2.0F + width + 3.0F);
    }

    public static void animate(float[] progress, int hovered, long[] lastFrame) {
        long now = System.nanoTime();
        float dt = lastFrame[0] == 0L ? 0.016F : Math.min(0.1F, (now - lastFrame[0]) / 1.0E9F);
        lastFrame[0] = now;
        float k = 1.0F - (float) Math.exp(-dt * 18.0F);
        for (int i = 0; i < progress.length; i++) {
            progress[i] += ((i == hovered ? 1.0F : 0.0F) - progress[i]) * k;
        }
    }

    public static float outer(float outer, float hover) {
        return outer + HOVER_GROW * hover;
    }

    public static float slotRadius(float inner, float outer, float hover) {
        return (inner + outer(outer, hover)) / 2.0F;
    }

    public static float slotAngle(int index, int count) {
        return (float) (-Math.PI / 2.0D + index * Math.PI * 2.0D / count);
    }

    public static void sector(DrawContext context, float cx, float cy, float inner, float outer, int index, int count,
                              float gap, float hover, boolean empty, boolean missing, int accent) {
        float grown = outer(outer, hover);
        float middle = (float) Math.toDegrees(slotAngle(index, count));
        float half = 180.0F / count - gap;
        float corner = count >= 6 ? 3.5F : 5.0F;
        int fill;
        int stroke;
        if (missing) {
            fill = ColorUtil.multAlpha(MISSING, 0.14F + 0.12F * hover);
            stroke = ColorUtil.multAlpha(MISSING, 0.7F + 0.25F * hover);
        } else {
            fill = ColorUtil.overCol(ColorUtil.multAlpha(INK, empty ? 0.42F : 0.62F), ColorUtil.multAlpha(RECT, 0.86F), hover);
            stroke = ColorUtil.overCol(0x1FFFFFFF, ColorUtil.multAlpha(accent, 0.9F), hover);
        }
        ring(context, cx, cy, inner, grown, middle - half, middle + half, corner, fill, stroke, 0.6F + 0.4F * hover);
    }

    private static float fringe() {
        return 1.0F / Math.max(1.0F, (float) MinecraftClient.getInstance().getWindow().getScaleFactor());
    }

    private static void ring(DrawContext context, float cx, float cy, float inner, float outer, float start, float end,
                             float corner, int fill, int stroke, float width) {
        int steps = Math.max(32, Math.round((end - start) / 1.2F));
        int count = (steps + 1) * 2;
        float[] px = new float[count];
        float[] py = new float[count];
        for (int i = 0; i <= steps; i++) {
            float a = sample(start, end, i, steps);
            double rad = Math.toRadians(a);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            float out = outerProfile(outer, corner, start, end, a);
            float in = innerProfile(inner, corner, start, end, a);
            px[i] = cx + cos * out;
            py[i] = cy + sin * out;
            px[count - 1 - i] = cx + cos * in;
            py[count - 1 - i] = cy + sin * in;
        }
        float[] nx = new float[count];
        float[] ny = new float[count];
        float area = 0.0F;
        for (int i = 0; i < count; i++) {
            int next = (i + 1) % count;
            area += px[i] * py[next] - px[next] * py[i];
        }
        float sign = area > 0.0F ? 1.0F : -1.0F;
        for (int i = 0; i < count; i++) {
            int prev = (i + count - 1) % count;
            int next = (i + 1) % count;
            float dx = px[next] - px[prev];
            float dy = py[next] - py[prev];
            float len = Math.max(1.0E-4F, (float) Math.sqrt(dx * dx + dy * dy));
            nx[i] = dy / len * sign;
            ny[i] = -dx / len * sign;
        }
        float f = fringe();
        boolean stroked = width > 0.0F && (stroke >>> 24) > 0;
        int edge = stroked ? stroke : fill;
        int clear = edge & 0xFFFFFF;
        Mesh mesh = new Mesh(steps + count * 3);
        for (int i = 0; i < steps; i++) {
            int a = i;
            int b = i + 1;
            int c = count - 2 - i;
            int d = count - 1 - i;
            mesh.quad(px[a], py[a], fill, px[d], py[d], fill, px[c], py[c], fill, px[b], py[b], fill);
        }
        for (int i = 0; i < count; i++) {
            int n = (i + 1) % count;
            mesh.quad(px[i], py[i], edge, px[i] + nx[i] * f, py[i] + ny[i] * f, clear, px[n] + nx[n] * f, py[n] + ny[n] * f, clear, px[n], py[n], edge);
            if (stroked) {
                float ax = px[i] - nx[i] * width;
                float ay = py[i] - ny[i] * width;
                float bx = px[n] - nx[n] * width;
                float by = py[n] - ny[n] * width;
                mesh.quad(px[i], py[i], stroke, ax, ay, stroke, bx, by, stroke, px[n], py[n], stroke);
                mesh.quad(ax, ay, stroke, ax - nx[i] * f, ay - ny[i] * f, clear, bx - nx[n] * f, by - ny[n] * f, clear, bx, by, stroke);
            }
        }
        mesh.submit(context, cx, cy, outer + 3.0F);
    }

    private static float sample(float start, float end, int index, int steps) {
        float t = index / (float) steps;
        float eased = t < 0.5F ? 0.5F * (float) Math.pow(t * 2.0F, 1.6D) : 1.0F - 0.5F * (float) Math.pow((1.0F - t) * 2.0F, 1.6D);
        return start + (end - start) * eased;
    }

    private static float outerProfile(float outer, float corner, float start, float end, float angle) {
        return outer - corner + rounded(corner, edgeDistance(outer, start, end, angle));
    }

    private static float innerProfile(float inner, float corner, float start, float end, float angle) {
        return inner + corner - rounded(corner, edgeDistance(inner, start, end, angle));
    }

    private static float edgeDistance(float radius, float start, float end, float angle) {
        return (float) Math.toRadians(Math.min(angle - start, end - angle)) * radius;
    }

    private static float rounded(float corner, float distance) {
        if (distance >= corner) return corner;
        float offset = corner - Math.max(0.0F, distance);
        return (float) Math.sqrt(Math.max(0.0F, corner * corner - offset * offset));
    }

    public static void pointer(DrawContext context, float cx, float cy, float angle, int color) {
        float spread = (float) Math.toRadians(5.0D);
        float tipX = cx + (float) Math.cos(angle) * 51.0F;
        float tipY = cy + (float) Math.sin(angle) * 51.0F;
        float ax = cx + (float) Math.cos(angle - spread) * 45.5F;
        float ay = cy + (float) Math.sin(angle - spread) * 45.5F;
        float bx = cx + (float) Math.cos(angle + spread) * 45.5F;
        float by = cy + (float) Math.sin(angle + spread) * 45.5F;
        float f = fringe();
        int clear = color & 0xFFFFFF;
        Mesh mesh = new Mesh(3);
        mesh.quad(tipX, tipY, color, ax, ay, color, bx, by, color, tipX, tipY, color);
        float ox = (float) Math.cos(angle);
        float oy = (float) Math.sin(angle);
        mesh.quad(tipX, tipY, color, ax, ay, color, ax - oy * f + ox * f, ay + ox * f + oy * f, clear, tipX + ox * f, tipY + oy * f, clear);
        mesh.quad(tipX, tipY, color, bx, by, color, bx + oy * f + ox * f, by - ox * f + oy * f, clear, tipX + ox * f, tipY + oy * f, clear);
        mesh.submit(context, cx, cy, 54.0F);
    }

    public static void hub(MatrixStack matrix, float cx, float cy) {
        float x = cx - HUB_RADIUS;
        float y = cy - HUB_RADIUS;
        float d = HUB_RADIUS * 2.0F;
        MenuStyle.shadow(matrix, x, y, d, d, HUB_RADIUS);
        panelBlur(x, y, d, d, HUB_RADIUS);
        MenuStyle.fill(matrix, x, y, d, d, HUB_RADIUS, ColorUtil.multAlpha(RECT, 0.82F));
        MenuStyle.outline(matrix, x, y, d, d, HUB_RADIUS, 0.6F, 0x14FFFFFF);
    }

    public static void hubText(MatrixStack matrix, float cx, float cy, boolean withIcon, String title, int titleColor, String sub, int subColor) {
        FontRenderer titleFont = Fonts.getSize(17, Fonts.Type.INTER_BOLD);
        FontRenderer subFont = Fonts.getSize(14, Fonts.Type.INTER_SEMI);
        float maxWidth = 82.0F;
        MenuKit.centered(matrix, titleFont, fit(titleFont, title, maxWidth), cx, withIcon ? cy + 8.75F : cy - 4.75F, titleColor);
        MenuKit.centered(matrix, subFont, fit(subFont, sub, maxWidth), cx, withIcon ? cy + 19.25F : cy + 6.75F, subColor);
    }

    public static void hubBadge(MatrixStack matrix, float cx, float cy, int color) {
        MenuStyle.fill(matrix, cx - 12.0F, cy - 23.5F, 24.0F, 24.0F, 7.0F, ColorUtil.multAlpha(color, 0.1F));
    }

    public static float hubIconY(float cy) {
        return cy - 11.5F;
    }

    public static void plus(MatrixStack matrix, float cx, float cy, float size, int color) {
        float half = size / 2.0F;
        MenuStyle.fill(matrix, cx - half, cy - 0.5F, size, 1.0F, 0.0F, color);
        MenuStyle.fill(matrix, cx - 0.5F, cy - half, 1.0F, size, 0.0F, color);
    }

    public static void warning(MatrixStack matrix, float cx, float cy, float size, int color) {
        MenuKit.icon(matrix, "", cx, cy, size, color);
    }

    public static void drawStack(DrawContext context, ItemStack stack, float cx, float cy, float size) {
        var transform = context.getMatrices();
        transform.pushMatrix();
        transform.translate(cx, cy);
        transform.scale(size / 16.0F, size / 16.0F);
        ItemGuiAlpha.render(Render2DUtil.getRenderAlpha(), () -> context.drawItem(stack, -8, -8, 200));
        transform.popMatrix();
    }

    public static void count(MatrixStack matrix, int value, float cx, float cy, float size) {
        MenuKit.rightCentered(matrix, Fonts.getSize(14, Fonts.Type.INTER_BOLD), String.valueOf(value), cx + size / 2.0F + 1.5F, cy + size / 2.0F - 2.75F, 0xFFFFFFFF);
    }

    public static void pills(MatrixStack matrix, float cx, float y, List<Pill> pills) {
        FontRenderer font = Fonts.getSize(16, Fonts.Type.INTER_SEMI);
        float total = (pills.size() - 1) * 5.0F;
        float[] widths = new float[pills.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = 7.0F + 8.0F + 5.0F + font.getStringWidth(pills.get(i).label()) + 9.0F;
            total += widths[i];
        }
        float x = cx - total / 2.0F;
        for (int i = 0; i < widths.length; i++) {
            Pill pill = pills.get(i);
            float a = pill.alpha();
            MenuStyle.shadow(matrix, x, y, widths[i], 20.0F, 10.0F);
            panelBlur(x, y, widths[i], 20.0F, 10.0F);
            MenuStyle.fill(matrix, x, y, widths[i], 20.0F, 10.0F, ColorUtil.multAlpha(RECT, 0.82F * a));
            MenuStyle.outline(matrix, x, y, widths[i], 20.0F, 10.0F, 0.6F, ColorUtil.multAlpha(0x14FFFFFF, a));
            mouse(matrix, x + 7.0F, y + 4.5F, pill.button(), a);
            MenuKit.leftCentered(matrix, font, pill.label(), x + 20.0F, y + 10.0F, ColorUtil.multAlpha(TEXT, a));
            x += widths[i] + 5.0F;
        }
    }

    private static void mouse(MatrixStack matrix, float x, float y, char button, float alpha) {
        int accent = ColorUtil.multAlpha(ACCENT, alpha);
        if (button == 'L') {
            ShapeShaderRenderer.renderRound(ShapeProperties.create(matrix, x, y, 4.0F, 5.0F).round(0.0F, 0.0F, 3.5F, 0.0F).color(accent).build());
        } else if (button == 'R') {
            ShapeShaderRenderer.renderRound(ShapeProperties.create(matrix, x + 4.0F, y, 4.0F, 5.0F).round(3.5F, 0.0F, 0.0F, 0.0F).color(accent).build());
        } else {
            MenuStyle.fill(matrix, x + 3.25F, y + 2.0F, 1.5F, 3.0F, 0.75F, accent);
        }
        if (button != 'M') MenuStyle.fill(matrix, x + 3.7F, y, 0.6F, 5.0F, 0.0F, ColorUtil.multAlpha(0x8CFFFFFF, alpha));
        MenuStyle.outline(matrix, x, y, 8.0F, 11.0F, 3.5F, 0.7F, ColorUtil.multAlpha(0xBFFFFFFF, alpha));
        MenuStyle.fill(matrix, x, y + 4.7F, 8.0F, 0.6F, 0.0F, ColorUtil.multAlpha(0x8CFFFFFF, alpha));
    }

    public static void slotIndicator(DrawContext context, float x, float y, int slot, int count) {
        float cx = x + 9.0F;
        float cy = y + 9.0F;
        for (int i = 0; i < count; i++) {
            float middle = (float) Math.toDegrees(slotAngle(i, count));
            float half = 180.0F / count - (count >= 8 ? 4.5F : 8.0F);
            int color = i == slot ? ACCENT : 0x29FFFFFF;
            ring(context, cx, cy, 5.0F, 8.5F, middle - half, middle + half, 0.5F, color, color, 0.0F);
        }
    }

    public static String fit(FontRenderer font, String text, float width) {
        if (font.getStringWidth(text) <= width) return text;
        FitKey key = new FitKey(font, text, width);
        String cached = FIT_CACHE.get(key);
        if (cached != null) return cached;
        int end = text.length();
        while (end > 0 && font.getStringWidth(text.substring(0, end) + "…") > width) end--;
        String result = text.substring(0, end) + "…";
        if (FIT_CACHE.size() >= 512) FIT_CACHE.clear();
        FIT_CACHE.put(key, result);
        return result;
    }

    private record FitKey(FontRenderer font, String text, float width) {
    }

    private static final class Mesh {
        private final float[] points;
        private final int[] colors;
        private int quads;

        private Mesh(int capacity) {
            points = new float[capacity * 8];
            colors = new int[capacity * 4];
        }

        private void quad(float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3, float x4, float y4, int c4) {
            int p = quads * 8;
            int c = quads * 4;
            points[p] = x1;
            points[p + 1] = y1;
            points[p + 2] = x2;
            points[p + 3] = y2;
            points[p + 4] = x3;
            points[p + 5] = y3;
            points[p + 6] = x4;
            points[p + 7] = y4;
            colors[c] = Render2DUtil.applyRenderAlpha(c1);
            colors[c + 1] = Render2DUtil.applyRenderAlpha(c2);
            colors[c + 2] = Render2DUtil.applyRenderAlpha(c3);
            colors[c + 3] = Render2DUtil.applyRenderAlpha(c4);
            quads++;
        }

        private void submit(DrawContext context, float cx, float cy, float reach) {
            Matrix3x2f matrix = new Matrix3x2f(context.getMatrices());
            int size = (int) Math.ceil(reach * 2.0F);
            ScreenRect bounds = new ScreenRect((int) Math.floor(cx - reach), (int) Math.floor(cy - reach), size, size)
                    .transformEachVertex(matrix);
            ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new MeshElement(matrix, points, colors, quads, bounds));
        }
    }

    private record MeshElement(Matrix3x2f matrix, float[] points, int[] colors, int quads,
                               ScreenRect bounds) implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer consumer) {
            for (int quad = 0; quad < quads; quad++) {
                int p = quad * 8;
                int c = quad * 4;
                consumer.vertex(matrix, points[p], points[p + 1]).color(colors[c]);
                consumer.vertex(matrix, points[p + 2], points[p + 3]).color(colors[c + 1]);
                consumer.vertex(matrix, points[p + 4], points[p + 5]).color(colors[c + 2]);
                consumer.vertex(matrix, points[p + 6], points[p + 7]).color(colors[c + 3]);
            }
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
            return null;
        }
    }
}
