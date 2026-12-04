package ru.recoin.api.feature.module.setting.implement;

import lombok.Getter;
import lombok.Setter;
import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.common.util.math.MathUtil;

import java.awt.*;
import java.util.function.Supplier;

import static ru.recoin.common.util.math.MathUtil.*;

@Getter
@Setter
public class ColorSetting extends Setting {
    private float hue = 0,
            saturation = 1,
            brightness = 1,
            alpha = 1;

    private int[] presets = new int[0];

    @Getter(lombok.AccessLevel.NONE)
    @Setter(lombok.AccessLevel.NONE)
    private transient RgbCache rgbCache;
    @Getter(lombok.AccessLevel.NONE)
    @Setter(lombok.AccessLevel.NONE)
    private transient HsbCache hsbCache;

    public ColorSetting(String name, String description) {
        super(name, description);
    }

    public ColorSetting value(int value) {
        setColor(value);
        return this;
    }

    public ColorSetting presets(int... presets) {
        this.presets = presets;
        return this;
    }

    public ColorSetting visible(Supplier<Boolean> visible) {
        setVisible(visible);
        return this;
    }

    public int getColor() {
        return (getColorWithAlpha() & 0x00FFFFFF) | (Math.round(alpha * 255) << 24);
    }

    public int getColorWithAlpha() {
        float h = hue;
        float s = saturation;
        float b = brightness;
        int hueBits = Float.floatToRawIntBits(h);
        int saturationBits = Float.floatToRawIntBits(s);
        int brightnessBits = Float.floatToRawIntBits(b);
        RgbCache cache = rgbCache;
        if (cache == null || cache.hue() != hueBits || cache.saturation() != saturationBits
                || cache.brightness() != brightnessBits) {
            cache = new RgbCache(hueBits, saturationBits, brightnessBits, Color.HSBtoRGB(h, s, b));
            rgbCache = cache;
        }
        return cache.rgb();
    }

    public ColorSetting setColor(int color) {
        HsbCache last = hsbCache;
        if (last != null && last.color() == color
                && last.hue() == Float.floatToRawIntBits(hue)
                && last.saturation() == Float.floatToRawIntBits(saturation)
                && last.brightness() == Float.floatToRawIntBits(brightness)
                && last.alpha() == Float.floatToRawIntBits(alpha)) {
            return this;
        }
        float[] hsb = Color.RGBtoHSB(
                getRed(color),
                getGreen(color),
                getBlue(color),
                null
        );

        hue = hsb[0];
        saturation = hsb[1];
        brightness = hsb[2];
        alpha = (MathUtil.getAlpha(color) / 255f);
        hsbCache = new HsbCache(color, Float.floatToRawIntBits(hue), Float.floatToRawIntBits(saturation),
                Float.floatToRawIntBits(brightness), Float.floatToRawIntBits(alpha));

        return this;
    }

    private record RgbCache(int hue, int saturation, int brightness, int rgb) {
    }

    private record HsbCache(int color, int hue, int saturation, int brightness, int alpha) {
    }
}
