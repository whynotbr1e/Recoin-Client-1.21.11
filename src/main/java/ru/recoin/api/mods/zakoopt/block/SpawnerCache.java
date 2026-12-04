package ru.recoin.api.mods.zakoopt.block;

import ru.recoin.api.mods.zakoopt.feature.Features;

import lombok.experimental.UtilityClass;
import net.minecraft.block.spawner.MobSpawnerLogic;
import net.minecraft.client.render.entity.state.EntityRenderState;

@UtilityClass
public class SpawnerCache {

	public boolean enabled() {
		return Features.SPAWNER_TICK_CACHE.on;
	}

	public EntityRenderState get(MobSpawnerLogic spawner, long tick) {
		TickCached c = (TickCached) spawner;
		return c.zakoopt$cachedTick() == tick ? (EntityRenderState) c.zakoopt$cached() : null;
	}

	public void put(MobSpawnerLogic spawner, long tick, EntityRenderState state) {
		((TickCached) spawner).zakoopt$setCached(state, tick);
	}
}
