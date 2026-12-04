package ru.recoin.common.script.adapter;

import hex.script.api.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;

public final class ScriptRender2D implements QuickImports {
    private static final MinecraftClient client = MinecraftClient.getInstance();
    private final ScriptAssets assets;
    private final Render2D render = new Render2D(this::rect, this::clientText, this::clientWidth, this::clientHeight, this::theme,
            this::gradientRect, this::outline, this::gradientText, ColorUtil::fade, this::context, () -> null, this::screenWidth,
            this::screenHeight, this::fonts, this::fontText, this::fontWidth, this::fadeText, this::textGradient, this::fontHeight,
            this::lineHeight, this::baseline, this::descender, this::shader, this::image, this::mesh, this::item, this::scissor,
            this::resetScissor, this::layer, this::transform, this::texture, this::delta, this::quad, this::blurRect);
    private DrawContext context;
    private int pushes;
    private int scissors;

    public ScriptRender2D(ScriptAssets assets) {
        this.assets = assets;
    }

    public Render2D render() {
        return render;
    }

    public DrawContext current() {
        return context;
    }

    public void begin(DrawContext value) {
        end();
        context = value;
    }

    public void end() {
        if (context != null) {
            while (scissors > 0) {
                scissors--;
                context.disableScissor();
            }
            while (pushes > 0) {
                pushes--;
                context.getMatrices().popMatrix();
            }
        }
        pushes = 0;
        scissors = 0;
        context = null;
    }

    private DrawContext require() {
        if (context == null) throw new IllegalStateException("Render2D is valid only inside onRender2D");
        return context;
    }

    private MatrixStack matrix() {
        return MatrixStackCompat.from(require().getMatrices());
    }

    private boolean visible(int... colors) {
        for (int color : colors) {
            if (((color >>> 24) & 0xFF) != 0) return true;
        }
        return false;
    }

    private void rect(float x, float y, float width, float height, float round, int color) {
        if (width <= 0.0F || height <= 0.0F || !visible(color)) return;
        rectangle.render(ShapeProperties.create(matrix(), x, y, width, height).round(round).color(color).build());
    }

    private void gradientRect(float x, float y, float width, float height, float r1, float r2, float r3, float r4,
                              int c1, int c2, int c3, int c4) {
        if (width <= 0.0F || height <= 0.0F || !visible(c1, c2, c3, c4)) return;
        rectangle.render(ShapeProperties.create(matrix(), x, y, width, height).round(r1, r4, r2, r3).color(c1, c4, c2, c3).build());
    }

    private void outline(float x, float y, float width, float height, float round, float smooth, int c1, int c2, int c3, int c4) {
        if (width <= 0.0F || height <= 0.0F || !visible(c1, c2, c3, c4)) return;
        ShapeProperties shape = ShapeProperties.create(matrix(), x, y, width, height).round(round).thickness(1.0F)
                .softness(Math.max(0.0F, smooth)).outlineColor(c1).color(0x00000000).build();
        if (!ShapeShaderRenderer.renderRound(shape)) rectangle.render(shape);
    }

    private void blurRect(float x, float y, float width, float height, float round, float smooth, float radius, float alpha, int color) {
        require();
        float previous = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(previous * Math.max(0.0F, Math.min(1.0F, alpha)));
        try {
            blur.render(ShapeProperties.create(matrix(), x, y, width, height).round(round).softness(Math.max(0.0F, smooth))
                    .quality(Math.max(1.0F, radius)).color(color | 0xFF000000).build());
        } finally {
            Render2DUtil.setRenderAlpha(previous);
        }
    }

    private void clientText(String text, float x, float y, float size, int color) {
        if (text == null || text.isEmpty() || !visible(color)) return;
        assets.font("main", size).drawString(matrix(), text, x, y, color);
    }

    private float clientWidth(String text, float size) {
        return assets.width("main", text, size);
    }

    private float clientHeight(float size) {
        return assets.height("main", size);
    }

    private void gradientText(String text, float x, float y, float size, int from, int to) {
        if (text == null || text.isEmpty()) return;
        assets.font("main", size).drawGradientString(matrix(), text, x, y, from, to);
    }

    private int theme(String token) {
        if (token == null) return -1;
        return switch (token) {
            case "basic", "basic2", "main", "logo", "slider", "sliderCircle", "switcher" -> ColorUtil.getClientColor();
            case "text", "hudText", "headerText" -> ColorUtil.getText();
            case "inactiveText" -> ColorUtil.multAlpha(ColorUtil.getText(), 0.5F);
            case "rect", "window", "field", "button", "tooltip", "sliderWindow", "scrollBar" -> ColorUtil.getMainGuiColor();
            case "inactiveField", "inactiveButton", "inactiveSwitch" -> ColorUtil.getRectDarker(1.0F);
            case "outline", "separator" -> ColorUtil.getOutline();
            default -> -1;
        };
    }

    private Object context() {
        return require();
    }

    private int screenWidth() {
        return context == null ? 0 : context.getScaledWindowWidth();
    }

    private int screenHeight() {
        return context == null ? 0 : context.getScaledWindowHeight();
    }

    private String[] fonts() {
        return assets.fontNames();
    }

    private float fontText(String font, Object text, float x, float y, float size, float thickness, int color) {
        if (context == null || text == null) return 0.0F;
        FontRenderer renderer = assets.font(font, size);
        if (text instanceof hex.script.api.Text rich) {
            Text component = ScriptTexts.toMinecraft(rich);
            renderer.drawText(matrix(), component, x, y);
            return renderer.getStringWidth(component);
        }
        String value = String.valueOf(text);
        if (visible(color)) renderer.drawString(matrix(), value, x, y, color);
        return renderer.getStringWidth(value);
    }

    private float fontWidth(String font, Object text, float size, float thickness) {
        if (text == null) return 0.0F;
        FontRenderer renderer = assets.font(font, size);
        if (text instanceof hex.script.api.Text rich) return renderer.getStringWidth(ScriptTexts.toMinecraft(rich));
        return renderer.getStringWidth(String.valueOf(text));
    }

    private void fadeText(String font, String text, float x, float y, float size, float thickness, int color, float maxWidth, float fade) {
        if (context == null || text == null || text.isEmpty() || !visible(color)) return;
        FontRenderer renderer = assets.font(font, size);
        float width = renderer.getStringWidth(text);
        if (width <= maxWidth) {
            renderer.drawString(matrix(), text, x, y, color);
            return;
        }
        float solid = Math.max(0.0F, maxWidth - Math.max(0.0F, fade));
        float cursor = 0.0F;
        MatrixStack matrix = matrix();
        for (int i = 0; i < text.length(); i++) {
            String glyph = String.valueOf(text.charAt(i));
            float advance = renderer.getStringWidth(glyph);
            if (cursor >= maxWidth) break;
            float alpha = cursor <= solid ? 1.0F : Math.max(0.0F, 1.0F - (cursor - solid) / Math.max(1.0F, fade));
            renderer.drawString(matrix, glyph, x + cursor, y, ColorUtil.multAlpha(color, alpha));
            cursor += advance;
        }
    }

    private void textGradient(String font, String key, String text, float x, float y, float size, float thickness, int color,
                              int from, int to, int power, int speed) {
        if (context == null || text == null || text.isEmpty()) return;
        FontRenderer renderer = assets.font(font, size);
        float alpha = ((color >>> 24) & 0xFF) / 255.0F;
        double time = System.currentTimeMillis() / (double) Math.max(1, speed * 100);
        int wave = Math.max(1, power);
        float cursor = 0.0F;
        MatrixStack matrix = matrix();
        for (int i = 0; i < text.length(); i++) {
            String glyph = String.valueOf(text.charAt(i));
            float progress = (float) (0.5 + 0.5 * Math.sin(i * Math.PI * 2.0 / wave - time));
            renderer.drawString(matrix, glyph, x + cursor, y, ColorUtil.multAlpha(ScriptTexts.mix(from, to, progress), alpha));
            cursor += renderer.getStringWidth(glyph);
        }
    }

    private float fontHeight(String font, float size) {
        return assets.height(font, size);
    }

    private float lineHeight(String font, float size) {
        return assets.height(font, size) + size * 0.15F;
    }

    private float baseline(String font, float size) {
        return assets.height(font, size) * 0.8F;
    }

    private float descender(String font, float size) {
        return assets.height(font, size) * 0.2F;
    }

    private void shader(String shader, float x, float y, float width, float height, int color, float first, float second, int blend) {
    }

    private void quad(String shader, String texture, int sampler, float x, float y, float width, float height, float u, float v,
                      float uWidth, float vHeight, int c1, int c2, int c3, int c4, float round, int p1, int p2, int p3, int p4, int blend) {
        if (texture != null && !texture.isEmpty()) {
            texture(texture, sampler, x, y, width, height, u, v, uWidth, vHeight, round, c1);
        } else {
            gradientRect(x, y, width, height, round, round, round, round, c1, c2, c3, c4);
        }
    }

    private void mesh(String mesh, String shader, String texture, int sampler, float x, float y, float scale, int tint, int blend) {
    }

    private void image(String path, float x, float y, float width, float height, int color) {
        texture(path, -1, x, y, width, height, 0.0F, 0.0F, 1.0F, 1.0F, 0.0F, color);
    }

    private void texture(String path, int sampler, float x, float y, float width, float height, float u, float v,
                         float uWidth, float vHeight, float round, int color) {
        if (context == null || width <= 0.0F || height <= 0.0F || !visible(color)) return;
        Identifier id = assets.texture(path);
        if (id == null) return;
        ShapeProperties shape = ShapeProperties.create(matrix(), x, y, width, height).round(round).build();
        ShapeShaderRenderer.renderRoundTexture(shape, id, color, u, v, u + uWidth, v + vHeight);
    }

    private boolean item(String id, long handle, float x, float y, float size, int count, int damage, int maxDamage) {
        if (context == null || size <= 0.0F) return false;
        ItemStack stack = ScriptItems.stack(handle);
        boolean fresh = stack.isEmpty();
        if (fresh) stack = ScriptItems.byId(id);
        if (stack.isEmpty()) return false;
        boolean decorate = count > 1 || damage > 0 && maxDamage > 0;
        if (fresh && decorate) {
            stack = stack.copyWithCount(Math.max(1, count));
            if (damage > 0 && maxDamage > 0 && stack.isDamageable()) stack.setDamage(Math.min(damage, maxDamage));
        }
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(size / 16.0F, size / 16.0F);
        context.drawItem(stack, 0, 0);
        if (decorate) context.drawStackOverlay(client.textRenderer, stack, 0, 0);
        matrices.popMatrix();
        return true;
    }

    private int clamp(float value) {
        return (int) Math.max(-1048576.0F, Math.min(1048576.0F, value));
    }

    private void scissor(float x, float y, float width, float height) {
        if (context == null) return;
        int left = clamp(x);
        int top = clamp(y);
        context.enableScissor(left, top, Math.max(left, clamp(x + Math.max(0.0F, width))), Math.max(top, clamp(y + Math.max(0.0F, height))));
        scissors++;
    }

    private void resetScissor() {
        if (context == null || scissors == 0) return;
        scissors--;
        context.disableScissor();
    }

    private void layer() {
        if (context != null) context.createNewRootLayer();
    }

    private void transform(int kind, float a, float b) {
        if (context == null) return;
        Matrix3x2fStack matrices = context.getMatrices();
        switch (kind) {
            case 0 -> {
                matrices.pushMatrix();
                pushes++;
            }
            case 1 -> {
                if (pushes > 0) {
                    matrices.popMatrix();
                    pushes--;
                }
            }
            case 2 -> matrices.translate(a, b);
            case 3 -> matrices.scale(a, b);
            default -> matrices.rotate((float) Math.toRadians(a));
        }
    }

    private float delta() {
        return client.getRenderTickCounter().getTickProgress(true);
    }
}
