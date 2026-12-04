package ru.recoin.mixins.zakoopt.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.command.CustomCommandRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.entity.PosePool;

@Mixin(CustomCommandRenderer.Commands.class)
public class CustomSubmitPosePoolMixin {
	@WrapOperation(method = "add", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack$Entry;copy()Lnet/minecraft/client/util/math/MatrixStack$Entry;"))
	private MatrixStack.Entry zakoopt$pooledPose(MatrixStack.Entry pose, Operation<MatrixStack.Entry> original) {
		return PosePool.pooling() ? PosePool.copy(pose) : original.call(pose);
	}
}
