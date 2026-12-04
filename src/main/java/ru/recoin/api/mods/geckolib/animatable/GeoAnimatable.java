package ru.recoin.api.mods.geckolib.animatable;
import ru.recoin.api.mods.geckolib.animatable.instance.AnimatableInstanceCache;
import ru.recoin.api.mods.geckolib.animatable.manager.AnimatableManager;
import ru.recoin.api.mods.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar;

public interface GeoAnimatable {
    public AnimatableInstanceCache getAnimatableInstanceCache();

    default public AnimatableInstanceCache animatableCacheOverride() {
        return null;
    }

    public void registerControllers(AnimatableManager.ControllerRegistrar var1);
}

