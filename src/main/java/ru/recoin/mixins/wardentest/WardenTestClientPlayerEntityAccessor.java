package ru.recoin.mixins.wardentest;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ClientPlayerEntity.class)
public interface WardenTestClientPlayerEntityAccessor {
   @Accessor("lastYawClient")
   float nightix$lastSentYaw();

   @Accessor("lastPitchClient")
   float nightix$lastSentPitch();

   @Invoker("applyMovementSpeedFactors")
   Vec2f nightix$modifyInput(Vec2f input);
}
