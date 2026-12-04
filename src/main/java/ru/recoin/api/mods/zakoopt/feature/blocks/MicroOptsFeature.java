package ru.recoin.api.mods.zakoopt.feature.blocks;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "micro_opts",
	group = FeatureGroup.BLOCKS,
	bench = BenchView.OVERVIEW
)
public class MicroOptsFeature extends Feature {
	public boolean stableResults;
	public boolean fewerChecks;
	public boolean texBufferOnce;
	public boolean sharedItemBounds;
	public boolean fastCubes;
	public boolean spawnerMobMesh;

	@Override
	public void refresh() {
		super.refresh();
		stableResults = flag("micro_opts.stable_results", value);
		fewerChecks = flag("micro_opts.fewer_checks", value);
		texBufferOnce = flag("micro_opts.tex_buffer_once", value);
		sharedItemBounds = flag("micro_opts.shared_item_bounds", value);
		fastCubes = flag("micro_opts.fast_cubes", true);
		spawnerMobMesh = flag("micro_opts.spawner_mob_mesh", true);
	}
}
