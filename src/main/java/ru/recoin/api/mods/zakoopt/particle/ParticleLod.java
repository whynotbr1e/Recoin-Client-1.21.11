package ru.recoin.api.mods.zakoopt.particle;

import ru.recoin.api.mods.zakoopt.feature.Features;

import lombok.experimental.UtilityClass;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.util.math.Vec3d;

@UtilityClass
public class ParticleLod {
	public long tick = -1;

	public boolean keep(BillboardParticle particle, double x, double y, double z, Vec3d cam) {
		if (!Features.PARTICLE_LOD.on) {
			return true;
		}
		double dx = x - cam.x, dy = y - cam.y, dz = z - cam.z;
		double d2 = dx * dx + dy * dy + dz * dz;
		if (d2 < 16 * 16) {
			return true;
		}
		int h = System.identityHashCode(particle) >>> 4;
		return d2 < 32 * 32 ? (h & 1) == 0 : (h & 3) == 0;
	}
}
