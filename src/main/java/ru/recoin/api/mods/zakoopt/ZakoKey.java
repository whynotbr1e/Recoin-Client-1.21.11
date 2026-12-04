package ru.recoin.api.mods.zakoopt;

import lombok.experimental.UtilityClass;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;

@UtilityClass
public class ZakoKey {
	public final KeyBinding MONITOR = new KeyBinding("key.zakoopt.monitor", InputUtil.GLFW_KEY_F6,
			KeyBinding.Category.create(Identifier.of("zakoopt", "zakoopt")));
}
