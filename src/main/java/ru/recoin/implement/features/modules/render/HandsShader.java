package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.shader.HandEffectRenderer;
import ru.recoin.compat.handglass.shader.GlassHandsRenderer;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class HandsShader extends Module {
    private static final String FIRE = "Огонь";
    private static final String HAND_GLOW = "Свечение рук";

    public static HandsShader getInstance() {
        return Instance.get(HandsShader.class);
    }

    SelectSetting shader = new SelectSetting("Шейдер", "Эффект заливки рук")
            .value("Аура", FIRE, "Стекло", "Туманность", "Плазма", "Черная дыра",
                    "Галактика", "Лава", "Электро", "Матрица", "Свечение 2", HAND_GLOW)
            .selected("Стекло");

    ColorSetting auraColor = new ColorSetting("Цвет ауры", "Цвет ауры вокруг руки")
            .setColor(0xFF3498DB)
            .visible(() -> shader.isSelected("Аура"));

    ColorSetting fireColor = new ColorSetting("Цвет огня", "Основной цвет пламени")
            .setColor(0xFFFFD23F)
            .visible(this::isFire);

    ColorSetting fireTipColor = new ColorSetting("Цвет языков", "Цвет внешней части огненного шлейфа")
            .setColor(0xFFFF2A00)
            .visible(this::isFire);

    ValueSetting fireStrength = new ValueSetting("Сила огня", "Интенсивность пламени и огненного шлейфа")
            .setValue(1.0F).range(0.0F, 3.0F).step(0.05F)
            .visible(this::isFire);

    BooleanSetting auraFill = new BooleanSetting("Заливка ауры", "Заливать руку цветом ауры")
            .setValue(true)
            .visible(() -> isGlowShader() && !isItemGlow());

    ValueSetting auraRadius = new ValueSetting("Радиус ауры", "Радиус свечения вокруг руки")
            .setValue(0.04F).range(0.01F, 0.2F)
            .visible(this::isGlowShader);

    ValueSetting auraDispersion = new ValueSetting("Рассеивание ауры", "Рассеивание свечения вокруг руки")
            .setValue(5.0F).range(1.0F, 10.0F)
            .visible(this::isGlowShader);

    ValueSetting itemGlowIntensity = new ValueSetting("Яркость свечения", "Яркость свечения от цвета предмета")
            .setValue(1.4F).range(0.1F, 3.0F)
            .visible(this::isItemGlow);

    BooleanSetting itemFill = new BooleanSetting("Заливка предмета", "Накладывать цвет поверх рук и предметов")
            .setValue(false).visible(this::isHandGlow);
    ValueSetting fillStrength = new ValueSetting("Сила заливки", "Непрозрачность заливки")
            .setValue(0.2F).range(0.02F, 1.0F).step(0.01F)
            .visible(() -> isHandGlow() && itemFill.isValue());
    SelectSetting handFillColor = new SelectSetting("Цвет заливки предмета", "Цвет темы или свой цвет")
            .value("Тема", "Свой").selected("Тема")
            .visible(() -> isHandGlow() && itemFill.isValue());
    ColorSetting customHandFillColor = new ColorSetting("Свой цвет заливки", "Цвет заливки предмета")
            .setColor(0xFF00FFFF)
            .visible(() -> isHandGlow() && itemFill.isValue() && handFillColor.isSelected("Свой"));

    BooleanSetting edgeGlow = new BooleanSetting("Свечение краёв", "Добавить свечение вокруг силуэта")
            .setValue(true).visible(this::isHandGlow);
    BooleanSetting microOutline = new BooleanSetting("Микрообводка", "Добавить тонкий контур по краю")
            .setValue(true).visible(() -> isHandGlow() && edgeGlow.isValue());
    ValueSetting glowStrength = new ValueSetting("Сила свечения", "Радиус свечения краёв")
            .setValue(0.2F).range(0.0F, 1.0F).step(0.01F)
            .visible(() -> isHandGlow() && edgeGlow.isValue());
    SelectSetting glowColor = new SelectSetting("Цвет свечения", "Цвет темы или свой цвет")
            .value("Тема", "Свой").selected("Тема")
            .visible(() -> isHandGlow() && edgeGlow.isValue());
    ColorSetting customGlowColor = new ColorSetting("Свой цвет свечения", "Цвет свечения краёв")
            .setColor(0xFF00FFFF)
            .visible(() -> isHandGlow() && edgeGlow.isValue() && glowColor.isSelected("Свой"));

    ValueSetting glassBlurSize = new ValueSetting("Размер блюра", "Размер размытия стекла")
            .setValue(50.0F).range(5.0F, 200.0F)
            .visible(this::isGlass);

    ValueSetting glassQuality = new ValueSetting("Качество", "Качество размытия")
            .setValue(10.0F).range(3.0F, 20.0F).step(1.0F)
            .visible(this::isGlass);

    ValueSetting glassRefraction = new ValueSetting("Преломление", "Сила преломления стекла")
            .setValue(1.0F).range(0.0F, 3.0F)
            .visible(this::isGlass);

    BooleanSetting glassChromatic = new BooleanSetting("Хроматическая аберрация", "Включить хроматическую аберрацию")
            .setValue(true)
            .visible(this::isGlass);

    BooleanSetting glassDistortion = new BooleanSetting("Мерцание стекла", "Эффект мерцания стекла")
            .setValue(true)
            .visible(this::isGlass);

    ColorSetting glassTintColor = new ColorSetting("Стеклянный оттенок", "Цвет стекла и свечения по краю")
            .setColor(0xFFD39CFF)
            .visible(this::isGlass);

    ValueSetting glassTintIntensity = new ValueSetting("Сила оттенка", "Интенсивность оттенка")
            .setValue(0.2F).range(0.0F, 0.8F)
            .visible(this::isGlass);

    ValueSetting glassEdgeGlow = new ValueSetting("Свечение края", "Яркость свечения по краю стекла")
            .setValue(1.6F).range(0.0F, 3.0F)
            .visible(this::isGlass);

    ValueSetting glassEdgeSoftness = new ValueSetting("Мягкость края", "Сглаживание контура стекла")
            .setValue(6.0F).range(0.0F, 28.0F)
            .visible(this::isGlass);

    SelectSetting fillColorMode = new SelectSetting("Цвет заливки", "Цвет пресета или собственный цвет")
            .value("Preset", "Custom").selected("Preset")
            .visible(this::usesSkyFill);

    ColorSetting customFillColor = new ColorSetting("Свой цвет", "Цвет заливки руки")
            .setColor(0xFFD39CFF)
            .visible(() -> usesSkyFill() && fillColorMode.isSelected("Custom"));

    ValueSetting transparency = new ValueSetting("Прозрачность", "Прозрачность заливки руки")
            .setValue(35.0F).range(0.0F, 100.0F).step(1.0F)
            .visible(() -> !isHandGlow() && !isFire());

    public HandsShader() {
        super("HandsShader", "Hands Shader", ModuleCategory.RENDER);
        setup(shader, auraColor, fireColor, fireTipColor, fireStrength, auraFill, auraRadius, auraDispersion, itemGlowIntensity,
                glassBlurSize, glassQuality, glassRefraction, glassChromatic, glassDistortion,
                glassTintColor, glassTintIntensity, glassEdgeGlow, glassEdgeSoftness,
                fillColorMode, customFillColor, transparency, itemFill, fillStrength, handFillColor,
                customHandFillColor, edgeGlow, microOutline, glowStrength, glowColor, customGlowColor);
    }

    public boolean isGlass() {
        return shader.isSelected("Стекло");
    }

    private boolean isGlowShader() {
        return shader.isSelected("Аура") || isItemGlow();
    }

    private boolean isFire() {
        return shader.isSelected(FIRE);
    }

    private boolean isItemGlow() {
        return shader.isSelected("Свечение 2");
    }

    private boolean isHandGlow() {
        return shader.isSelected(HAND_GLOW);
    }

    @Override
    public void activate() {
        resetRemovedShader();
        GlassHandsRenderer glassRenderer = GlassHandsRenderer.getInstance();
        glassRenderer.invalidate();
        glassRenderer.setEnabled(isGlass());

        HandEffectRenderer handRenderer = HandEffectRenderer.getInstance();
        handRenderer.invalidate();
        handRenderer.setEnabled(!isGlass());
    }

    @Override
    public void deactivate() {
        GlassHandsRenderer.getInstance().setEnabled(false);
        HandEffectRenderer.getInstance().setEnabled(false);
        GlassHandsRenderer.getInstance().invalidate();
        HandEffectRenderer.getInstance().invalidate();
    }

    private void resetRemovedShader() {
        if (!shader.getList().contains(shader.getSelected())) shader.setSelected("Стекло");
    }

    @lombok.experimental.NonFinal
    private transient int inactiveGlassFrames;

    public void renderGlassHandsPre() {
        if (isGlass()) inactiveGlassFrames = 0;
        else if (inactiveGlassFrames < 120 && ++inactiveGlassFrames == 120) {
            GlassHandsRenderer.getInstance().setEnabled(false);
            GlassHandsRenderer.getInstance().invalidate();
        }
        resetRemovedShader();
        if (isGlass()) {
            HandEffectRenderer.getInstance().setEnabled(false);
            GlassHandsRenderer renderer = GlassHandsRenderer.getInstance();
            renderer.setEnabled(true);
            renderer.captureSceneBeforeHands();
        } else if (isFire()) {
            HandEffectRenderer renderer = HandEffectRenderer.getInstance();
            float strength = fireStrength.getValue();
            renderer.setEnabled(strength > 0.0F);
            if (strength > 0.0F) {
                renderer.setFire(fireColor.getColor(), fireTipColor.getColor(), strength);
                renderer.captureBeforeHands();
            }
        } else if (isGlowShader()) {
            HandEffectRenderer renderer = HandEffectRenderer.getInstance();
            renderer.setEnabled(true);
            updateAuraRenderer(renderer);
            renderer.captureBeforeHands();
        } else if (isHandGlow()) {
            HandEffectRenderer renderer = HandEffectRenderer.getInstance();
            renderer.setEnabled(itemFill.isValue() || edgeGlow.isValue());
            updateHandGlowRenderer(renderer);
            renderer.captureBeforeHands();
        } else if (usesSkyFill()) {
            HandEffectRenderer renderer = HandEffectRenderer.getInstance();
            renderer.setEnabled(true);
            updateSkyFillRenderer(renderer);
            renderer.captureBeforeHands();
        }
    }

    public void renderGlassHandsPost() {
        if (isGlass()) {
            GlassHandsRenderer renderer = GlassHandsRenderer.getInstance();
            updateGlassRenderer(renderer);
            renderer.renderGlassEffect();
        } else if (isHandGlow() || isFire()) {
            HandEffectRenderer renderer = HandEffectRenderer.getInstance();
            renderer.captureAfterHands();
            renderer.renderEffect();
        } else if (isGlowShader()) {
            HandEffectRenderer renderer = HandEffectRenderer.getInstance();
            updateAuraRenderer(renderer);
            renderer.captureAfterHands();
            renderer.renderEffect();
        } else if (usesSkyFill()) {
            HandEffectRenderer renderer = HandEffectRenderer.getInstance();
            updateSkyFillRenderer(renderer);
            renderer.captureAfterHands();
            renderer.renderEffect();
        }
    }

    private boolean usesSkyFill() {
        return shader.isSelected("Черная дыра") || shader.isSelected("Black Hole")
                || shader.isSelected("Туманность") || shader.isSelected("Nebula")
                || shader.isSelected("Плазма") || shader.isSelected("Plasma")
                || shader.isSelected("Галактика") || shader.isSelected("Лава")
                || shader.isSelected("Электро") || shader.isSelected("Матрица");
    }

    private void updateHandGlowRenderer(HandEffectRenderer renderer) {
        int themeColor = ColorUtil.getClientColor();
        int fill = handFillColor.isSelected("Свой") ? customHandFillColor.getColor() : themeColor;
        int glow = glowColor.isSelected("Свой") ? customGlowColor.getColor() : themeColor;
        renderer.setHandGlow(fill | 0xFF000000, glow | 0xFF000000,
                itemFill.isValue() ? fillStrength.getValue() : 0.0F,
                edgeGlow.isValue(), glowStrength.getValue(), microOutline.isValue());
    }

    private void updateAuraRenderer(HandEffectRenderer renderer) {
        if (isItemGlow()) {
            int color = applyFillOpacity(0xFFFFFFFF);
            renderer.setEffect(26, color, color, itemGlowIntensity.getValue(), 1.0F,
                    auraRadius.getValue(), auraDispersion.getValue(), false);
            return;
        }
        int color = applyFillOpacity(auraColor.getColor());
        renderer.setEffect(16, color, color, 1.0F, 1.0F,
                auraRadius.getValue(), auraDispersion.getValue(), auraFill.isValue());
    }

    private void updateSkyFillRenderer(HandEffectRenderer renderer) {
        int color = skyFillColor();
        int secondaryColor = skyFillSecondaryColor(color);
        int mode = switch (shader.getSelected()) {
            case "Черная дыра", "Black Hole" -> 15;
            case "Плазма", "Plasma" -> 18;
            case "Галактика" -> 20;
            case "Лава" -> 21;
            case "Электро" -> 23;
            case "Матрица" -> 25;
            default -> 12;
        };
        renderer.setEffect(mode, color, secondaryColor, 1.3F, 1.0F,
                0.0F, 0.0F, false);
    }

    private int skyFillSecondaryColor(int color) {
        if (fillColorMode.isSelected("Custom")) return applyFillOpacity(color);
        return applyFillOpacity(switch (shader.getSelected()) {
            case "Черная дыра", "Black Hole" -> 0xFF24134D;
            case "Плазма", "Plasma" -> 0xFF7A42FF;
            case "Галактика" -> 0xFF1B1F6B;
            case "Лава" -> 0xFFB3200A;
            case "Электро" -> 0xFF1A2A7A;
            case "Матрица" -> 0xFF05300F;
            default -> 0xFF5C2C9B;
        });
    }

    private int skyFillColor() {
        int color = fillColorMode.isSelected("Custom") ? customFillColor.getColor() : switch (shader.getSelected()) {
            case "Черная дыра", "Black Hole" -> 0xFF6B42CB;
            case "Плазма", "Plasma" -> 0xFFB04CFF;
            case "Галактика" -> 0xFFC48CFF;
            case "Лава" -> 0xFFFF7A1A;
            case "Электро" -> 0xFF7FD8FF;
            case "Матрица" -> 0xFF3DFF6E;
            default -> 0xFFC257D8;
        };
        return applyFillOpacity(color);
    }

    private int applyFillOpacity(int color) {
        float opacity = Math.max(0.0F, Math.min(1.0F, 1.0F - transparency.getValue() / 100.0F));
        int alpha = Math.round(opacity * ((color >>> 24) & 0xFF));
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private void updateGlassRenderer(GlassHandsRenderer renderer) {
        float opacity = Math.max(0.0F, Math.min(1.0F, 1.0F - transparency.getValue() / 100.0F));
        renderer.setOpacity(opacity);
        renderer.setBlurRadius(Math.max(1.0F, glassBlurSize.getValue() / 15.0F));
        renderer.setBlurIterations(Math.max(1, Math.min(5, glassQuality.getInt() / 4)));
        renderer.setSaturation(1.15F);
        renderer.setReflect(true);
        renderer.setTintColor(glassTintColor.getColor());
        renderer.setTintIntensity(glassTintIntensity.getValue());
        renderer.setEdgeGlowIntensity(glassEdgeGlow.getValue());
        renderer.setEdgeSoftness(glassEdgeSoftness.getValue());
        renderer.setRefraction(glassRefraction.getValue(), glassRefraction.getValue() > 0.001F ? 20.0F : 0.0F);
        renderer.setChromaticStrength(glassChromatic.isValue() ? 0.9F : 0.0F);
        renderer.setShimmerStrength(glassDistortion.isValue() ? 0.85F : 0.0F);
        renderer.setHaloReach(0.0F);
    }
}
