package ru.recoin.api.mods.zakoopt.feature.particles;

import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "particle_lod",
	visual = true,
	group = FeatureGroup.PARTICLES,
	mixins = {"particle.QuadParticleGroupMixin", "particle.ParticleEngineLodMixin"}
)
public class ParticleLodFeature extends Feature {
}
