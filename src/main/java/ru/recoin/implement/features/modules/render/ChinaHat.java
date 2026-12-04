package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.common.util.other.Instance;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Getter
public class ChinaHat extends Module {
    BooleanSetting friends = new BooleanSetting("Friends", "Render the hat on friends too");

    private static ChinaHat instance;

    public ChinaHat() {
        super("ChinaHat", "China Hat", ModuleCategory.RENDER);
        setup(friends);
        instance = this;
    }

    public static ChinaHat getInstance() {
        try {
            ChinaHat mod = Instance.get(ChinaHat.class);
            if (mod != null) return mod;
        } catch (Throwable ignored) {}
        if (instance == null) instance = new ChinaHat();
        return instance;
    }
}


