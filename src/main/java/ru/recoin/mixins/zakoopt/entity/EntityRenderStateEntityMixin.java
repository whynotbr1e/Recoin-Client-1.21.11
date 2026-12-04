package ru.recoin.mixins.zakoopt.entity;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import ru.recoin.api.mods.zakoopt.entity.StateEntity;

@Getter
@Setter
@Accessors(fluent = true, chain = false)
@Mixin(EntityRenderState.class)
public class EntityRenderStateEntityMixin implements StateEntity {
	@Unique
	private Entity zakoopt$entity;
}
