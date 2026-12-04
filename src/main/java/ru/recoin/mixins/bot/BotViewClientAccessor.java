package ru.recoin.mixins.bot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MinecraftClient.class)
public interface BotViewClientAccessor {
    @Mutable
    @Accessor("worldRenderer")
    void recoin$setWorldRenderer(WorldRenderer renderer);
}
