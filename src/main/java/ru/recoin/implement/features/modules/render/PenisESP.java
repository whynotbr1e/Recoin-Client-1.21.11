package ru.recoin.implement.features.modules.render;

import lombok.Getter;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.render.PenisESPFeatureRenderer;
import ru.recoin.implement.events.render.WorldRenderEvent;

@Getter
public final class PenisESP extends Module {
    private final ValueSetting length = new ValueSetting("Length", "Length of the cosmetic model")
            .setValue(0.4F).range(0.15F, 0.8F).step(0.01F);
    private final ValueSetting radius = new ValueSetting("Radius", "Thickness of the cosmetic model")
            .setValue(0.075F).range(0.04F, 0.14F).step(0.005F);
    private final ColorSetting color = new ColorSetting("Color", "Color of the cosmetic model")
            .value(0xFFE0AD94);

    public PenisESP() {
        super("PenisESP", "Penis ESP", ModuleCategory.RENDER);
        setup(length, radius, color);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null || mc.gameRenderer == null
                || mc.player.isSpectator() || mc.getCameraEntity() != mc.player
                || !mc.options.getPerspective().isFirstPerson()) return;
        PenisESPFeatureRenderer.renderFirstPerson(event, this);
    }
}
