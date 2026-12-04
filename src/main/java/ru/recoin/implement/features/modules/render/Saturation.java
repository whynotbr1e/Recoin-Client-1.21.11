package ru.recoin.implement.features.modules.render;

import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.pipeline.SaturationPipeline;

public final class Saturation extends Module {
    private final ValueSetting saturation = new ValueSetting("Насыщенность", "Насыщенность цветов экрана: 1 — как в ваниле")
            .setValue(1.5F)
            .range(0.0F, 3.0F)
            .step(0.05F);

    public Saturation() {
        super("Saturation", "Saturation", ModuleCategory.RENDER);
        setup(saturation);
    }

    public static Saturation getInstance() {
        return Instance.get(Saturation.class);
    }

    public static void render() {
        Saturation module = getInstance();
        if (module != null && module.isState() && module.mc.getOverlay() == null
                && Math.abs(module.saturation.getValue() - 1.0F) >= 0.01F) {
            SaturationPipeline.render(module.saturation.getValue());
        }
    }
}
