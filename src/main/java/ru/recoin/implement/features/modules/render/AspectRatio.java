package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.implement.events.render.AspectRatioEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AspectRatio extends Module {
    SelectSetting ratio = new SelectSetting("Ratio", "Screen aspect ratio")
            .value("16:9", "4:3", "1:1", "16:10", "21:9", "32:9", "5:4", "2:1", "Custom")
            .selected("16:9");

    ValueSetting customRatio = new ValueSetting("Custom Ratio", "Custom screen aspect ratio")
            .setValue(2.0F)
            .range(1.0F, 4.0F)
            .step(0.05F)
            .visible(() -> ratio.isSelected("Custom"));

    public AspectRatio() {
        super("AspectRatio", "AspectRatio", ModuleCategory.RENDER);
        setup(ratio, customRatio);
    }

    public float getRatio() {
        return switch (ratio.getSelected()) {
            case "4:3" -> 4.0F / 3.0F;
            case "1:1" -> 1.0F;
            case "16:10" -> 1.6F;
            case "21:9" -> 21.0F / 9.0F;
            case "32:9" -> 32.0F / 9.0F;
            case "5:4" -> 1.25F;
            case "2:1" -> 2.0F;
            case "Custom" -> customRatio.getValue();
            default -> 16.0F / 9.0F;
        };
    }

    @EventHandler
    public void onAspectRatio(AspectRatioEvent event) {
        event.setRatio(getRatio());
        event.cancel();
    }
}
