package ru.recoin.api.mods.geckolib.loading.object;
import java.util.Map;
import ru.recoin.api.mods.geckolib.cache.animation.Animation;

public record BakedAnimations(Map<String, Animation> animations) {
    public Animation getAnimation(String string) {
        return this.animations.get(string);
    }
}

