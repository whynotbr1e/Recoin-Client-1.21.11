package ru.recoin.implement.features.modules.render;

import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.other.Instance;

public class NoEatAnimation extends Module {
    public static NoEatAnimation getInstance() {
        return Instance.get(NoEatAnimation.class);
    }

    public NoEatAnimation() {
        super("NoEatAnimation", "No Eat Animation", ModuleCategory.RENDER);
    }
}
