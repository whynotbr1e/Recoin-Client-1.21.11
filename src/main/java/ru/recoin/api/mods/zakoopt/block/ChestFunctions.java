package ru.recoin.api.mods.zakoopt.block;

public interface ChestFunctions {
	Object zakoopt$openFn(long tick);

	Object zakoopt$lightFn(long tick);

	void zakoopt$setOpenFn(Object fn, long tick);

	void zakoopt$setLightFn(Object fn, long tick);
}
