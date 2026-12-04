package ru.recoin.api.mods.zakoopt.particle;

import ru.recoin.api.mods.zakoopt.feature.Features;

import lombok.experimental.UtilityClass;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.particle.BillboardParticleSubmittable;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.util.crash.CrashException;
import net.minecraft.util.crash.CrashReport;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import ru.recoin.mixins.zakoopt.particle.ParticleAccessor;
import ru.recoin.mixins.zakoopt.particle.QuadParticleRenderStateAccessor;
import ru.recoin.mixins.zakoopt.particle.QuadParticleStorageInvoker;

@UtilityClass
public class ParallelParticles {
	private final int MIN_PARTICLES = 1024;
	private final int BLOCK = 256;
	private final List<BillboardParticleSubmittable> LOCAL = new ArrayList<>();
	private BillboardParticle[] scratch = new BillboardParticle[0];

	private boolean enabled() {
		return Features.PARALLEL_PARTICLES.on;
	}

	public boolean extract(Queue<BillboardParticle> particles, BillboardParticleSubmittable dest, Frustum frustum, Camera camera, float partialTick) {
		int n = particles.size();
		if (n < MIN_PARTICLES || !enabled()) {
			return false;
		}
		BillboardParticle[] arr = particles.toArray(scratch);
		scratch = arr;
		int blocks = (n + BLOCK - 1) / BLOCK;
		while (LOCAL.size() < blocks) {
			LOCAL.add(new BillboardParticleSubmittable());
		}
		Vec3d cam = camera.getCameraPos();
		Throwable error;
		try {
			error = Workers.run(blocks, b -> extractRange(arr, b * BLOCK, Math.min(n, (b + 1) * BLOCK), LOCAL.get(b), frustum, camera, cam, partialTick));
		} finally {
			Arrays.fill(arr, 0, n, null);
		}
		if (error != null) {
			throw new CrashException(CrashReport.create(error, "Rendering Particle (zakoopt parallel)"));
		}
		for (int b = 0; b < blocks; b++) {
			BillboardParticleSubmittable local = LOCAL.get(b);
			merge(local, dest);
			local.onFrameEnd();
		}
		return true;
	}

	private void extractRange(BillboardParticle[] arr, int from, int to, BillboardParticleSubmittable out,
									 Frustum frustum, Camera camera, Vec3d cam, float partialTick) {
		for (int i = from; i < to; i++) {
			BillboardParticle p = arr[i];
			ParticleAccessor pos = (ParticleAccessor) p;
			double x = pos.zakoopt$x(), y = pos.zakoopt$y(), z = pos.zakoopt$z();
			if (frustum.intersectPoint(x, y, z) && ParticleLod.keep(p, x, y, z, cam)) {
				p.render(out, camera, partialTick);
			}
		}
	}

	private void merge(BillboardParticleSubmittable from, BillboardParticleSubmittable to) {
		QuadParticleRenderStateAccessor toAcc = (QuadParticleRenderStateAccessor) to;
		for (Map.Entry<BillboardParticle.RenderType, Object> e : ((QuadParticleRenderStateAccessor) from).zakoopt$particles().entrySet()) {
			QuadParticleStorageInvoker src = (QuadParticleStorageInvoker) e.getValue();
			int n = src.zakoopt$count();
			if (n == 0) {
				continue;
			}
			Object existing = toAcc.zakoopt$particles().get(e.getKey());
			if (existing == null) {
				float[] f = src.zakoopt$floats();
				int[] in = src.zakoopt$ints();
				to.render(e.getKey(), f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8], f[9], f[10], f[11], in[0], in[1]);
				copy(src, 1, n - 1, (QuadParticleStorageInvoker) toAcc.zakoopt$particles().get(e.getKey()));
			} else {
				copy(src, 0, n, (QuadParticleStorageInvoker) existing);
			}
			toAcc.zakoopt$setParticleCount(toAcc.zakoopt$particleCount() + n - (existing == null ? 1 : 0));
		}
	}

	private void copy(QuadParticleStorageInvoker src, int from, int n, QuadParticleStorageInvoker dst) {
		if (n <= 0) {
			return;
		}
		int at = dst.zakoopt$count();
		while (dst.zakoopt$capacity() < at + n) {
			dst.zakoopt$grow();
		}
		System.arraycopy(src.zakoopt$floats(), from * 12, dst.zakoopt$floats(), at * 12, n * 12);
		System.arraycopy(src.zakoopt$ints(), from * 2, dst.zakoopt$ints(), at * 2, n * 2);
		dst.zakoopt$setCount(at + n);
	}
}
