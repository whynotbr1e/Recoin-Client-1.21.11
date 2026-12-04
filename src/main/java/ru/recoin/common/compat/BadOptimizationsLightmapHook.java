package ru.recoin.common.compat;

import ru.recoin.implement.features.modules.render.FullBright;

import java.util.function.BooleanSupplier;

public final class BadOptimizationsLightmapHook implements BooleanSupplier {
    public BadOptimizationsLightmapHook() {
    }

    @Override
    public boolean getAsBoolean() {
        FullBright fullBright = FullBright.getInstance();
        return fullBright != null && fullBright.requiresLightmapUpdate();
    }
}
