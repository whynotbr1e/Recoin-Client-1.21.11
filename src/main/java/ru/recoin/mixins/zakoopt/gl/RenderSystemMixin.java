package ru.recoin.mixins.zakoopt.gl;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.tracy.TracyFrameCapturer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.ZakoOptConfig;
import ru.recoin.api.mods.zakoopt.entity.AnimFreeze;
import ru.recoin.api.mods.zakoopt.entity.SkinAtlas;
import ru.recoin.api.mods.zakoopt.block.FarLeaves;
import ru.recoin.api.mods.zakoopt.gl.FrameFence;
import ru.recoin.api.mods.zakoopt.gl.GpuTimers;
import ru.recoin.api.mods.zakoopt.gl.ImmediateRing;

@Mixin(RenderSystem.class)
public class RenderSystemMixin {
	@Inject(method = "flipFrame", at = @At("HEAD"))
	private static void zakoopt$endFrame(Window window, TracyFrameCapturer tracy, CallbackInfo ci) {
		GpuTimers.endFrame();
		FarLeaves.frame();
		ImmediateRing.endFrame();
		FrameFence.endFrame();
		SkinAtlas.endFrame();
		AnimFreeze.frame++;
		ru.recoin.api.mods.zakoopt.feature.Features.frameTick();
	}
}
