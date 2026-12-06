package ru.recoin.mixins;

import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPlayerEntity.class)
public interface ClientPlayerEntityRotationAccessor {
    @Accessor("lastYawClient")
    float recoin$getLastYaw();

    @Accessor("lastPitchClient")
    float recoin$getLastPitch();

    @Accessor("lastSprinting")
    boolean recoin$lastSprinting();
}
