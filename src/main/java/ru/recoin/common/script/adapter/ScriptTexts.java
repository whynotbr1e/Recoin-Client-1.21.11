package ru.recoin.common.script.adapter;

import lombok.experimental.UtilityClass;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;

import java.util.Optional;

@UtilityClass
public class ScriptTexts {
    public Text toMinecraft(Object value) {
        return value instanceof hex.script.api.Text text ? toMinecraft(text) : Text.literal(String.valueOf(value));
    }

    public Text toMinecraft(hex.script.api.Text text) {
        if (!text.animated() && text.cached() instanceof Text cached) return cached;
        MutableText result = Text.empty();
        for (int i = 0; i < text.parts(); i++) result.append(part(text, i));
        if (!text.animated()) text.cached(result);
        return result;
    }

    public hex.script.api.Text toScript(Text component) {
        hex.script.api.Text result = hex.script.api.Text.empty();
        if (component == null) return result;
        component.visit((style, value) -> {
            if (!value.isEmpty()) {
                result.append(value);
                TextColor color = style.getColor();
                if (color != null) result.color(0xFF000000 | color.getRgb());
                flags(result, style);
            }
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    private void flags(hex.script.api.Text text, Style style) {
        if (style.isBold()) text.bold();
        if (style.isItalic()) text.italic();
        if (style.isUnderlined()) text.underline();
        if (style.isStrikethrough()) text.strike();
        if (style.isObfuscated()) text.magic();
    }

    private Style style(int flags, int color) {
        Style style = Style.EMPTY;
        if (color != 0) style = style.withColor(color & 0xFFFFFF);
        if ((flags & hex.script.api.Text.BOLD) != 0) style = style.withBold(true);
        if ((flags & hex.script.api.Text.ITALIC) != 0) style = style.withItalic(true);
        if ((flags & hex.script.api.Text.UNDERLINE) != 0) style = style.withUnderline(true);
        if ((flags & hex.script.api.Text.STRIKE) != 0) style = style.withStrikethrough(true);
        if ((flags & hex.script.api.Text.MAGIC) != 0) style = style.withObfuscated(true);
        return style;
    }

    private Text part(hex.script.api.Text text, int index) {
        String value = text.partText(index);
        int color = text.partColor(index);
        int gradient = text.partGradient(index);
        int flags = text.partFlags(index);
        if (gradient == 0) return Text.literal(value).setStyle(style(flags, color));
        int power = Math.max(1, text.partPower(index));
        int speed = text.partSpeed(index);
        double time = System.currentTimeMillis() * speed * 0.0006;
        MutableText result = Text.empty();
        for (int i = 0; i < value.length(); i++) {
            double wave = 0.5 + 0.5 * Math.sin(i * Math.PI * 2.0 / power - time);
            result.append(Text.literal(String.valueOf(value.charAt(i))).setStyle(style(flags, mix(color, gradient, (float) wave))));
        }
        return result;
    }

    public int mix(int from, int to, float progress) {
        int a = (int) (((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * progress);
        int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * progress);
        int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * progress);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * progress);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
