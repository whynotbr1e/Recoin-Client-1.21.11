package ru.recoin.api.mods.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;
import lombok.experimental.UtilityClass;
import net.minecraft.client.util.math.MatrixStack;
import java.util.ArrayList;
import java.util.List;

@UtilityClass
public class PosePool {
	private final List<MatrixStack.Entry> POOL = new ArrayList<>();
	private int used;
	private Thread renderThread;

	public void reset() {
		used = 0;
		renderThread = Thread.currentThread();
	}

	public boolean pooling() {
		return Features.FEWER_ALLOCATIONS.on && Thread.currentThread() == renderThread;
	}

	public MatrixStack.Entry copy(MatrixStack.Entry pose) {
		if (used == POOL.size()) {
			POOL.add(pose.copy());
			return POOL.get(used++);
		}
		MatrixStack.Entry pooled = POOL.get(used++);
		pooled.copy(pose);
		return pooled;
	}
}
