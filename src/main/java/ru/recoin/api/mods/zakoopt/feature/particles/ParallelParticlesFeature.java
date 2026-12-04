package ru.recoin.api.mods.zakoopt.feature.particles;

import ru.recoin.api.mods.zakoopt.ZakoOptConfig;
import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;
import ru.recoin.api.mods.zakoopt.feature.Features;

@FeatureData(
	key = "parallel_particles",
	group = FeatureGroup.PARTICLES,
	mixins = {"particle.QuadParticleGroupMixin", "particle.ParticleEngineParallelMixin"},
	bench = BenchView.HOLOGRAMS
)
public class ParallelParticlesFeature extends Feature {
	public boolean vertices;

	@Override
	public String blocked() {
		return ZakoOptConfig.CORES < 4 ? "zakoopt.blocked.cpu" : null;
	}

	@Override
	public void refresh() {
		String p = System.getProperty(property());
		on = Features.active && (p == null ? value && blocked() == null : p.equals("true") || p.equals("auto") && blocked() == null);
		vertices = on && flag("parallelvertices", true);
	}
}
