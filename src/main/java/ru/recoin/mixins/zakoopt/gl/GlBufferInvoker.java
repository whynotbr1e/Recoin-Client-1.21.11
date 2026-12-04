package ru.recoin.mixins.zakoopt.gl;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.nio.ByteBuffer;
import java.util.function.Supplier;
import net.minecraft.client.gl.BufferManager;
import net.minecraft.client.gl.GlGpuBuffer;

@Mixin(GlGpuBuffer.class)
public interface GlBufferInvoker {
	@Invoker("<init>")
	static GlGpuBuffer zakoopt$create(@Nullable Supplier<String> label, BufferManager dsa, int usage, long size, int handle, @Nullable ByteBuffer persistent) {
		throw new AssertionError();
	}
}
