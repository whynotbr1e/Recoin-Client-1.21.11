package ru.recoin.mixins.zakoopt.gl;

import com.mojang.jtracy.MemoryPool;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.BufferAllocator;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.gl.ImmediateRing;
import ru.recoin.api.mods.zakoopt.gl.RingBuilders;

@Mixin(BufferAllocator.class)
public class ByteBufferBuilderMixin implements RingBuilders.Backed {
	@Shadow
	@Final
	private static MemoryPool MEMORY_POOL;
	@Shadow
	long pointer;
	@Shadow
	private long size;
	@Shadow
	private long offset;
	@Shadow
	private int clearCount;
	@Shadow
	private long lastOffset;
	@Shadow
	private int refCount;
	@Unique
	private static int zakoopt$generation = 1 << 24;
	@Unique
	private RenderLayer zakoopt$type;
	@Unique
	private int zakoopt$state;

	@Override
	public void zakoopt$attach(RenderLayer type, long address, int size) {
		if (pointer != 0) {
			MEMORY_POOL.free(pointer);
			MemoryUtil.getAllocator(false).free(pointer);
		}
		pointer = address;
		this.size = size;
		offset = 0;
		lastOffset = 0;
		refCount = 0;
		clearCount = zakoopt$generation = zakoopt$generation + 1 & Integer.MAX_VALUE;
		zakoopt$type = type;
		zakoopt$state = 1;
	}

	@Override
	public boolean zakoopt$ringBacked() {
		return zakoopt$state != 0;
	}

	@Inject(method = "grow", at = @At("HEAD"), cancellable = true)
	private void zakoopt$grow(long size, CallbackInfo ci) {
		if (zakoopt$state != 1) {
			return;
		}
		long address = ImmediateRing.reserveBuilder(zakoopt$type.getVertexFormat(), (int) size);
		ImmediateRing.builderReleased();
		if (address == 0) {
			address = MemoryUtil.nmemAlloc(size);
			zakoopt$state = 2;
		}
		MemoryUtil.memCopy(pointer, address, offset);
		pointer = address;
		this.size = size;
		ci.cancel();
	}

	@Inject(method = "close", at = @At("HEAD"), cancellable = true)
	private void zakoopt$close(CallbackInfo ci) {
		if (zakoopt$state == 0 || pointer == 0) {
			return;
		}
		RingBuilders.remember(zakoopt$type, size);
		zakoopt$type = null;
		if (zakoopt$state == 1) {
			ImmediateRing.builderReleased();
			pointer = 0;
			clearCount = -1;
			ci.cancel();
		} else {
			MemoryUtil.nmemFree(pointer);
			pointer = 0;
			clearCount = -1;
			ci.cancel();
		}
	}
}
