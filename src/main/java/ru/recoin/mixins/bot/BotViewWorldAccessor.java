package ru.recoin.mixins.bot;

import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientWorld.class)
public interface BotViewWorldAccessor {
    @Mutable
    @Accessor("worldRenderer")
    void recoin$setWorldRenderer(WorldRenderer renderer);
}
