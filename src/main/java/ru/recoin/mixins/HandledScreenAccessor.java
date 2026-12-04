package ru.recoin.mixins;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("x")
    int recoin$getX();

    @Accessor("y")
    int recoin$getY();

    @Accessor("backgroundWidth")
    int recoin$getBackgroundWidth();

    @Accessor("backgroundHeight")
    int recoin$getBackgroundHeight();

    @Invoker("getSlotAt")
    @Nullable
    Slot recoin$getSlotAt(double mouseX, double mouseY);
}
