package ru.recoin.mixins.zakoopt.entity;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import ru.recoin.api.mods.zakoopt.entity.AnimFreeze;
import ru.recoin.api.mods.zakoopt.entity.AnimHolder;

@Getter
@Setter
@Accessors(fluent = true, chain = false)
@Mixin(Entity.class)
public class EntityAnimHolderMixin implements AnimHolder {
	@Unique
	private AnimFreeze.Holder zakoopt$anim;
}
