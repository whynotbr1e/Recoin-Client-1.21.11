package ru.recoin.mixins.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.state.WorldRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public class LevelRendererOutlineMixin {
	@Shadow
	@Final
	private WorldRenderState worldRenderState;
	@Unique
	private boolean zakoopt$outlineDirty = true;
	@Unique
	private boolean zakoopt$frameHadOutline;

	@WrapOperation(method = "method_62214", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearColorAndDepthTextures(Lcom/mojang/blaze3d/textures/GpuTexture;ILcom/mojang/blaze3d/textures/GpuTexture;D)V"))
	private void zakoopt$clearOutline(CommandEncoder encoder, GpuTexture color, int clearColor, GpuTexture depth, double clearDepth, Operation<Void> original) {
		boolean glowing = worldRenderState.hasOutline;
		if (glowing || zakoopt$outlineDirty || !Features.OUTLINE_SKIP.on) {
			original.call(encoder, color, clearColor, depth, clearDepth);
		}
		zakoopt$outlineDirty = glowing;
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/state/WorldRenderState;clear()V"))
	private void zakoopt$rememberOutline(CallbackInfo ci) {
		zakoopt$frameHadOutline = worldRenderState.hasOutline;
	}

	@Inject(method = "drawEntityOutlinesFramebuffer", at = @At("HEAD"), cancellable = true)
	private void zakoopt$skipEmptyOutline(CallbackInfo ci) {
		if (!zakoopt$frameHadOutline && Features.OUTLINE_SKIP.on) {
			ci.cancel();
		}
	}
}
