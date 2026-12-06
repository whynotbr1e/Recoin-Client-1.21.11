package ru.recoin.mixins.wardentest;

import net.minecraft.client.input.Input;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Input.class)
public interface WardenTestInputAccessor {
   @Accessor("movementVector")
   void nightix$setMoveVector(Vec2f vector);
}
