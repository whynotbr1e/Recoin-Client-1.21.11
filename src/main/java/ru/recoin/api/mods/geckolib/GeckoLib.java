package ru.recoin.api.mods.geckolib;
import net.fabricmc.api.ModInitializer;
import ru.recoin.api.mods.geckolib.GeckoLibConstants;
import ru.recoin.api.mods.geckolib.service.GeckoLibNetworking;

public final class GeckoLib
implements ModInitializer {
    public void onInitialize() {
        GeckoLibConstants.init();
        GeckoLibNetworking.init();
    }
}

