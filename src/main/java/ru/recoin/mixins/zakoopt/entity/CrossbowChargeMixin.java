package ru.recoin.mixins.zakoopt.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CrossbowItem.class)
public class CrossbowChargeMixin {
	@WrapOperation(method = "getPullTime", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/enchantment/EnchantmentHelper;getCrossbowChargeTime(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/LivingEntity;F)F"))
	private static float zakoopt$chargeTime(ItemStack stack, LivingEntity holder, float time, Operation<Float> original) {
		return stack.getEnchantments().isEmpty() ? Math.max(0.0F, time) : original.call(stack, holder, time);
	}
}
