package ru.recoin.mixins.zakoopt.entity;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Objects;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.util.Identifier;

@Mixin(SpriteIdentifier.class)
public class MaterialHashMixin {
	@Shadow
	@Final
	private Identifier atlas;
	@Shadow
	@Final
	private Identifier texture;
	@Unique
	private int zakoopt$hash;
	@Unique
	private boolean zakoopt$hashed;

	@Overwrite
	public int hashCode() {
		if (!zakoopt$hashed) {
			zakoopt$hash = 31 * (31 + Objects.hashCode(atlas)) + Objects.hashCode(texture);
			zakoopt$hashed = true;
		}
		return zakoopt$hash;
	}
}
