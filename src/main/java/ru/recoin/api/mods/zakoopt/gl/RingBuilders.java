package ru.recoin.api.mods.zakoopt.gl;

import com.mojang.blaze3d.systems.RenderSystem;
import lombok.experimental.UtilityClass;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.BufferAllocator;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;

import java.util.ArrayDeque;

@UtilityClass
public class RingBuilders {
	private final int DEFAULT_SIZE = 64 << 10;
	private final Reference2IntOpenHashMap<RenderLayer> SIZES = new Reference2IntOpenHashMap<>();
	private final ArrayDeque<BufferAllocator> FREE = new ArrayDeque<>();
	public RenderLayer current;

	public interface Backed {
		void zakoopt$attach(RenderLayer type, long address, int size);

		boolean zakoopt$ringBacked();
	}

	public BufferAllocator create() {
		RenderLayer type = current;
		if (type == null || type.isTranslucent()) {
			return null;
		}
		int size = SIZES.getOrDefault(type, DEFAULT_SIZE);
		long address = ImmediateRing.reserveBuilder(type.getVertexFormat(), size);
		if (address == 0) {
			return null;
		}
		BufferAllocator builder = FREE.isEmpty() ? new BufferAllocator(16) : FREE.pop();
		((Backed) builder).zakoopt$attach(type, address, size);
		return builder;
	}

	public boolean release(BufferAllocator builder) {
		if (!((Backed) builder).zakoopt$ringBacked()) {
			return false;
		}
		builder.close();
		if (RenderSystem.isOnRenderThread() && FREE.size() < 256 && !FREE.contains(builder)) {
			FREE.push(builder);
		}
		return true;
	}

	public void remember(RenderLayer type, long size) {
		SIZES.put(type, (int) Math.min(size, 16 << 20));
	}
}
