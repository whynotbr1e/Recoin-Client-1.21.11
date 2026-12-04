package ru.recoin.api.mods.zakoopt.block;

import lombok.experimental.UtilityClass;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.PlantBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.mods.zakoopt.feature.Features;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@UtilityClass
public class FarLeaves {
	private final int SLACK = 8;
	private final double RECHECK = 4;

	private final Map<Long, Boolean> sections = new ConcurrentHashMap<>();
	private volatile double camX, camY, camZ;
	private double checkedX = Double.NaN, checkedY, checkedZ;
	private int checkedDistance;
	private volatile int epoch;

	public final class Section {
		private long key = Long.MIN_VALUE;
		private int epoch = -1;
		private boolean far;
	}

	private boolean far(Section last, BlockPos pos) {
		int sx = pos.getX() >> 4, sy = pos.getY() >> 4, sz = pos.getZ() >> 4;
		long key = ChunkSectionPos.asLong(sx, sy, sz);
		int e = epoch;
		if (key != last.key || e != last.epoch) {
			int limit = Features.FAR_LEAVES.distance;
			last.far = distanceSqr(sx, sy, sz) > (double) limit * limit;
			last.key = key;
			last.epoch = e;
			sections.put(key, last.far);
		}
		return last.far;
	}

	public BlockRenderLayer type(Section last, BlockState state, BlockPos pos, BlockRenderLayer original) {
		if (!Features.FAR_LEAVES.on || state == null || !(state.getBlock() instanceof LeavesBlock)) {
			return original;
		}
		return far(last, pos) ? BlockRenderLayer.SOLID : original;
	}

	private final boolean PLANTS = Boolean.getBoolean("zakoopt.far_plants");

	public boolean hidePlant(Section last, BlockState state, BlockPos pos) {
		if (!PLANTS || !Features.FAR_LEAVES.on || state == null || !(state.getBlock() instanceof PlantBlock)) {
			return false;
		}
		return far(last, pos);
	}

	public void frame() {
		if (!Features.FAR_LEAVES.on) {
			if (!sections.isEmpty()) {
				sections.clear();
				epoch++;
			}
			return;
		}
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null) {
			return;
		}
		Vec3d cam = ru.recoin.api.mods.zakoopt.gl.MainView.camera();
		camX = cam.x;
		camY = cam.y;
		camZ = cam.z;
		double dx = camX - checkedX, dy = camY - checkedY, dz = camZ - checkedZ;
		int limit = Features.FAR_LEAVES.distance;
		if (!(dx * dx + dy * dy + dz * dz >= RECHECK * RECHECK) && limit == checkedDistance) {
			return;
		}
		checkedX = camX;
		checkedY = camY;
		checkedZ = camZ;
		checkedDistance = limit;
		epoch++;
		SodiumWorldRenderer renderer = SodiumWorldRenderer.instanceNullable();
		double keep = (mc.options.getClampedViewDistance() + 2) * 16;
		for (Iterator<Map.Entry<Long, Boolean>> it = sections.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<Long, Boolean> e = it.next();
			long key = e.getKey();
			int sx = ChunkSectionPos.unpackX(key), sy = ChunkSectionPos.unpackY(key), sz = ChunkSectionPos.unpackZ(key);
			double d = distance(sx, sy, sz);
			if (d > keep) {
				it.remove();
			} else if (renderer != null && (e.getValue() ? d < limit - SLACK : d > limit + SLACK)) {
				e.setValue(!e.getValue());
				renderer.scheduleRebuildForChunk(sx, sy, sz, false);
			}
		}
	}

	private double distance(int sx, int sy, int sz) {
		return Math.sqrt(distanceSqr(sx, sy, sz));
	}

	private double distanceSqr(int sx, int sy, int sz) {
		double dx = (sx << 4) + 8 - camX, dy = (sy << 4) + 8 - camY, dz = (sz << 4) + 8 - camZ;
		return dx * dx + dy * dy + dz * dz;
	}
}
