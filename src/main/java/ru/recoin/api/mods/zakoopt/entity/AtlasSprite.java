package ru.recoin.api.mods.zakoopt.entity;

import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.texture.SpriteDimensions;
import net.minecraft.util.Identifier;

public class AtlasSprite extends Sprite {
	public AtlasSprite(Identifier atlas, SpriteContents contents, int atlasSize, int x, int y) {
		super(atlas, contents, atlasSize, atlasSize, x, y, 0);
	}

	public static SpriteContents contents(Identifier id, int size, NativeImage image) {
		return new SpriteContents(id, new SpriteDimensions(size, size), image);
	}
}
