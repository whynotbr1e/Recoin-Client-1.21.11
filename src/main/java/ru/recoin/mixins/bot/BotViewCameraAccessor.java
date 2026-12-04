package ru.recoin.mixins.bot;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface BotViewCameraAccessor {
    @Mutable
    @Accessor("camera")
    void recoin$setCamera(Camera camera);
}
