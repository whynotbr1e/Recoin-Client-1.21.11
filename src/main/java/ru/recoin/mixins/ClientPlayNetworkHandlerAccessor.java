package ru.recoin.mixins;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPlayNetworkHandler.class)
public interface ClientPlayNetworkHandlerAccessor {
    @Accessor("world")
    void recoin$setWorld(ClientWorld world);

    @Accessor("worldProperties")
    void recoin$setWorldProperties(ClientWorld.Properties worldProperties);
}
