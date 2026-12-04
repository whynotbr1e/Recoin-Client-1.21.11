package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import net.minecraft.world.dimension.DimensionType;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.TickEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FullBright extends Module {
    public SelectSetting mode = new SelectSetting("Mode", "Fullbright mode")
            .value("Gamma", "Night Vision").selected("Gamma");
    public BooleanSetting dynamic = new BooleanSetting("Dynamic", "Adjust gamma to the surrounding light")
            .visible(() -> mode.isSelected("Gamma"));
    public ValueSetting brightness = new ValueSetting("Brightness", "Gamma brightness")
            .setValue(0.5F).range(0F, 10F).step(0.1F)
            .visible(() -> mode.isSelected("Gamma") && !dynamic.isValue());
    public ValueSetting minBrightness = new ValueSetting("Min Brightness", "Minimum dynamic gamma")
            .setValue(0F).range(0F, 5F).step(0.1F)
            .visible(() -> mode.isSelected("Gamma") && dynamic.isValue());
    public ValueSetting maxBrightness = new ValueSetting("Max Brightness", "Maximum dynamic gamma")
            .setValue(10F).range(0F, 10F).step(0.1F)
            .visible(() -> mode.isSelected("Gamma") && dynamic.isValue());

    @NonFinal double previousGamma = Double.NaN;
    @NonFinal float smoothedLight = 1F;
    @NonFinal float animatedGamma;
    @NonFinal long lastAnimationNanos;
    @NonFinal boolean gammaStored;
    @NonFinal StatusEffectInstance appliedNightVision;

    public FullBright() {
        super("FullBright", "Full Bright", ModuleCategory.RENDER);
        setup(mode, dynamic, brightness, minBrightness, maxBrightness);
    }

    public static FullBright getInstance() {
        return Instance.get(FullBright.class);
    }

    public boolean isGammaMode() {
        return mode.isSelected("Gamma");
    }

    public boolean requiresLightmapUpdate() {
        return isState() && isGammaMode() || gammaStored;
    }

    @Override
    public void activate() {
        previousGamma = mc.options.getGamma().getValue();
        animatedGamma = (float) previousGamma;
        smoothedLight = 1F;
        lastAnimationNanos = System.nanoTime();
        gammaStored = true;
        super.activate();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null) return;

        if (mode.isSelected("Night Vision")) {
            applyNightVision();
            return;
        }

        removeNightVision();
        if (mc.world == null) return;

        BlockPos position = BlockPos.ofFloored(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ());
        DimensionType dimension = mc.world.getDimension();
        float block = LightmapTextureManager.getBrightness(dimension, mc.world.getLightLevel(LightType.BLOCK, position));
        float sky = LightmapTextureManager.getBrightness(dimension, mc.world.getLightLevel(LightType.SKY, position));
        smoothedLight = smoothedLight * 0.88F + Math.max(block, sky) * 0.12F;
    }

    public float resolveGamma(float vanillaGamma) {
        boolean enabled = isState() && isGammaMode();
        if (!gammaStored && !enabled) return vanillaGamma;

        if (enabled && !gammaStored) {
            previousGamma = mc.options.getGamma().getValue();
            animatedGamma = vanillaGamma;
            lastAnimationNanos = System.nanoTime();
            gammaStored = true;
        }

        float target = enabled
                ? dynamic.isValue()
                ? minBrightness.getValue() + (maxBrightness.getValue() - minBrightness.getValue()) * (1F - smoothedLight)
                : brightness.getValue()
                : (float) previousGamma;
        long now = System.nanoTime();
        float progress = Math.min(1F, (now - lastAnimationNanos) / 250_000_000F);
        lastAnimationNanos = now;
        animatedGamma += (target - animatedGamma) * progress;

        if (!enabled && Math.abs(animatedGamma - target) < 0.002F) {
            animatedGamma = target;
            gammaStored = false;
        }
        return animatedGamma;
    }

    @Override
    public void deactivate() {
        super.deactivate();
        removeNightVision();
    }

    private void applyNightVision() {
        if (mc.player.getStatusEffect(StatusEffects.NIGHT_VISION) == null) {
            appliedNightVision = new StatusEffectInstance(
                    StatusEffects.NIGHT_VISION, StatusEffectInstance.INFINITE, 0, false, false, false);
            mc.player.addStatusEffect(appliedNightVision);
        }
    }

    private void removeNightVision() {
        StatusEffectInstance applied = appliedNightVision;
        appliedNightVision = null;
        if (mc.player == null || applied == null) return;
        if (mc.player.getStatusEffect(StatusEffects.NIGHT_VISION) == applied) {
            mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
    }
}
