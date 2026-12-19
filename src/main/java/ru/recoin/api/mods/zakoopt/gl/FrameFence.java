package ru.recoin.api.mods.zakoopt.gl;

import ru.recoin.api.mods.zakoopt.feature.Features;

import org.lwjgl.opengl.GL11C;
import com.mojang.blaze3d.buffers.GpuFence;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class FrameFence implements GpuFence {
	private static Shared pending;

	Shared shared;
	@NonFinal
	boolean closed;

	public static boolean enabled() {
		return Features.FRAME_FENCE.on;
	}

	public static GpuFence create() {
		if (pending == null) {
			pending = new Shared();
		}
		pending.refs++;
		return new FrameFence(pending);
	}

	@SuppressWarnings("resource")
	public static void endFrame() {
		if (pending != null) {
			if (pending.refs > 0) {
				pending.real = RealFence.create();
			}
			pending = null;
		}
	}

	@Override
	@SuppressWarnings("resource")
	public boolean awaitCompletion(long timeout) {
		// All buffer owners wait for the same immutable GL sync point.
		if (shared.completed) return true;
		if (shared.real == null) {
			shared.real = RealFence.create();
			GL11C.glFlush();
			if (pending == shared) {
				pending = null;
			}
		}
		if (!shared.real.awaitCompletion(timeout)) return false;
		shared.completed = true;
		return true;
	}

	@Override
	public void close() {
		if (closed) {
			return;
		}
		closed = true;
		if (--shared.refs == 0 && shared.real != null) {
			shared.real.close();
		}
	}

	@FieldDefaults(level = AccessLevel.PRIVATE)
	private static final class Shared {
		GpuFence real;
		boolean completed;
		int refs;
	}
}
