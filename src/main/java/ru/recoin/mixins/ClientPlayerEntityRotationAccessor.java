package ru.recoin.mixins;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.PlayerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPlayerEntity.class)
public interface ClientPlayerEntityRotationAccessor {
    @Accessor("lastYawClient")
    float recoin$getLastYaw();

    @Accessor("lastPitchClient")
    float recoin$getLastPitch();

    @Accessor("lastYawClient")
    void recoin$setLastYaw(float yaw);

    @Accessor("lastPitchClient")
    void recoin$setLastPitch(float pitch);

    @Accessor("lastSprinting")
    boolean recoin$lastSprinting();

    @Accessor("lastSprinting")
    void recoin$setLastSprinting(boolean lastSprinting);

    @Accessor("lastPlayerInput")
    void recoin$setLastPlayerInput(PlayerInput lastPlayerInput);

    @Accessor("ticksSinceLastPositionPacketSent")
    void recoin$setTicksSinceLastPositionPacketSent(int ticks);
}
