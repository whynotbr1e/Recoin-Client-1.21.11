package ru.recoin.mixins;

import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(HeldItemRenderer.class)
public interface HeldItemRendererAccessor {
    @Accessor("equipProgressMainHand")
    float recoin$getEquipProgressMainHand();

    @Accessor("equipProgressMainHand")
    void recoin$setEquipProgressMainHand(float value);

    @Invoker("applySwingOffset")
    void recoin$applySwingOffset(MatrixStack matrices, Arm arm, float swingProgress);

    @Invoker("swingArm")
    void recoin$swingArm(float swingProgress, MatrixStack matrices, int armSign, Arm arm);
}
