package ru.recoin.api.mods.zakoopt.entity;

import net.minecraft.text.Text;

public interface CachedName {
	Text zakoopt$name();

	long zakoopt$nameTick();

	void zakoopt$setName(Text name, long tick);
}
