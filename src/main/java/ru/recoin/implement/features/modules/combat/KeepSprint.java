package ru.recoin.implement.features.modules.combat;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.other.Instance;

/**
 * Port of Celestial Beta 1.16.5 KeepSprint:
 * - Vanilla: cancels both the 0.6x attack velocity slowdown and sprint reset.
 * - SpookyTime: keeps vanilla 0.6x slowdown on hit, but prevents resetting sprint.
 */
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class KeepSprint extends Module {
    public static KeepSprint getInstance() {
        return Instance.get(KeepSprint.class);
    }

    SelectSetting mode = new SelectSetting("Mode", "Selects KeepSprint bypass mode")
            .value("SpookyTime", "Vanilla")
            .selected("SpookyTime");

    public KeepSprint() {
        super("KeepSprint", "Keep Sprint", ModuleCategory.COMBAT);
        setup(mode);
    }

    public boolean isVanillaMode() {
        return isState() && mode.isSelected("Vanilla");
    }

    public boolean isSpookyTimeMode() {
        return isState() && mode.isSelected("SpookyTime");
    }
}
