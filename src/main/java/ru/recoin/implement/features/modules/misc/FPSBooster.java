package ru.recoin.implement.features.modules.misc;

import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.particle.ParticlesMode;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.TickEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class FPSBooster extends Module {
    private final SelectSetting preset = new SelectSetting("Boost preset", "Performance profile")
            .value("Balanced", "Ultra (2x)", "Max (Potato)", "Custom").selected("Balanced");
    private final BooleanSetting shadows = new BooleanSetting("Skip entity shadows", "Disable entity shadows").setValue(true)
            .visible(() -> preset.isSelected("Custom"));
    private final BooleanSetting clouds = new BooleanSetting("Hide clouds", "Disable cloud rendering").setValue(false)
            .visible(() -> preset.isSelected("Custom"));
    private final BooleanSetting weather = new BooleanSetting("Hide weather", "Disable weather rendering").setValue(false)
            .visible(() -> preset.isSelected("Custom"));
    private final BooleanSetting particles = new BooleanSetting("Reduce particles", "Use minimal particles").setValue(true)
            .visible(() -> preset.isSelected("Custom"));
    private final ValueSetting blur = new ValueSetting("UI Blur", "Menu background blur").setValue(2).range(0, 10).step(1)
            .visible(() -> preset.isSelected("Custom"));
    private final ValueSetting entities = new ValueSetting("Entity Distance", "Entity render distance multiplier")
            .setValue(75).range(50, 100).step(5).visible(() -> preset.isSelected("Custom"));
    private final transient Map<SimpleOption<?>, Runnable> restore = new LinkedHashMap<>();
    private transient String applied;

    public FPSBooster() {
        super("FPSBooster", "FPS Booster", ModuleCategory.MISC);
        setup(preset, shadows, clouds, weather, particles, blur, entities);
    }

    public static boolean skipsWeather() {
        FPSBooster booster = Instance.get(FPSBooster.class);
        return booster != null && booster.isState()
                && (booster.preset.isSelected("Max (Potato)") || booster.preset.isSelected("Ultra (2x)")
                || (booster.preset.isSelected("Custom") && booster.weather.isValue()));
    }

    @EventHandler
    public void onTick(TickEvent event) {
        String profile = preset.getSelected();
        boolean custom = preset.isSelected("Custom");
        String configuration = custom ? profile + shadows.isValue() + clouds.isValue() + particles.isValue()
                + blur.getInt() + ":" + entities.getInt() : profile;
        if (configuration.equals(applied)) return;
        restoreOptions();
        applied = configuration;

        var options = mc.options;
        boolean max = preset.isSelected("Max (Potato)");
        boolean ultra = preset.isSelected("Ultra (2x)");
        if (!custom || shadows.isValue()) override(options.getEntityShadows(), false);
        if (custom ? clouds.isValue() : ultra || max) override(options.getCloudRenderMode(), CloudRenderMode.OFF);
        if (custom ? particles.isValue() : ultra || max) override(options.getParticles(), ParticlesMode.MINIMAL);
        override(options.getMenuBackgroundBlurriness(), Math.min(options.getMenuBackgroundBlurriness().getValue(),
                custom ? blur.getInt() : ultra || max ? 0 : 2));
        override(options.getEntityDistanceScaling(), Math.min(options.getEntityDistanceScaling().getValue(),
                custom ? entities.getValue() / 100.0D : max ? 0.5D : ultra ? 0.65D : 0.85D));
        if (ultra || max) override(options.getBiomeBlendRadius(), 0);
        if (max) override(options.getViewDistance(), Math.min(options.getViewDistance().getValue(), 6));
    }

    private <T> void override(SimpleOption<T> option, T value) {
        T previous = option.getValue();
        if (Objects.equals(previous, value)) return;
        option.setValue(value);
        T appliedValue = option.getValue();
        restore.put(option, () -> {
            if (Objects.equals(option.getValue(), appliedValue)) option.setValue(previous);
        });
    }

    private void restoreOptions() {
        restore.values().forEach(Runnable::run);
        restore.clear();
    }

    @Override
    public void deactivate() {
        restoreOptions();
        applied = null;
        super.deactivate();
    }
}
