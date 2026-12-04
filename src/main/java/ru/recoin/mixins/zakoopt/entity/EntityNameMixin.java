package ru.recoin.mixins.zakoopt.entity;

import lombok.Getter;
import lombok.experimental.Accessors;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import ru.recoin.api.mods.zakoopt.entity.CachedName;
import ru.recoin.api.mods.zakoopt.entity.CachedRenderer;
import ru.recoin.api.mods.zakoopt.entity.PooledState;

@Getter
@Accessors(fluent = true, chain = false)
@Mixin(Entity.class)
public class EntityNameMixin implements CachedName, CachedRenderer, PooledState {
	@Unique
	private Text zakoopt$name;
	@Unique
	private long zakoopt$nameTick = Long.MIN_VALUE;
	@Unique
	private Object zakoopt$renderer;
	@Unique
	private Object zakoopt$rendererMap;
	@Unique
	private Object zakoopt$state;
	@Unique
	private Object zakoopt$stateOwner;

	@Override
	public void zakoopt$setName(Text name, long tick) {
		zakoopt$name = name;
		zakoopt$nameTick = tick;
	}

	@Override
	public void zakoopt$setRenderer(Object renderer, Object map) {
		zakoopt$renderer = renderer;
		zakoopt$rendererMap = map;
	}

	@Override
	public void zakoopt$setState(Object state, Object owner) {
		zakoopt$state = state;
		zakoopt$stateOwner = owner;
	}
}
