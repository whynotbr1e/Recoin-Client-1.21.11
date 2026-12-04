package ru.recoin.api.mods.zakoopt.entity;

import lombok.experimental.UtilityClass;
import org.lwjgl.system.MemoryStack;

@UtilityClass
public class CachedStack {
	private record ThreadStack(Thread thread, MemoryStack stack) {
	}

	private ThreadStack cached = new ThreadStack(null, null);

	public MemoryStack push() {
		ThreadStack current = cached;
		Thread thread = Thread.currentThread();
		if (current.thread != thread) {
			current = new ThreadStack(thread, MemoryStack.stackGet());
			cached = current;
		}
		return current.stack.push();
	}
}
