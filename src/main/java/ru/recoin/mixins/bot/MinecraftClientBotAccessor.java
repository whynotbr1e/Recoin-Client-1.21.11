package ru.recoin.mixins.bot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MinecraftClient.class)
public interface MinecraftClientBotAccessor {
    @Accessor("cameraEntity")
    void recoin$setCameraEntityField(Entity entity);

    @Accessor("itemUseCooldown")
    int recoin$getItemUseCooldown();

    @Invoker("setWorld")
    void recoin$setWorld(ClientWorld world, boolean stopSounds);
}
