package ru.recoin.api.mods.zakoopt;

import lombok.extern.slf4j.Slf4j;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import ru.recoin.api.mods.zakoopt.update.UpdateUi;

@Slf4j(topic = "zakoopt")
public class SodiumOptions implements ConfigEntryPoint {
	@Override
	public void registerConfigLate(ConfigBuilder builder) {
		try {
			register(builder);
		} catch (LinkageError e) {
			log.warn("This Sodium version has no room for the ZakoOpt page; settings stay in Mod Menu", e);
		}
	}

	private void register(ConfigBuilder builder) {
		var open = builder.createExternalButtonOption(Identifier.of("zakoopt", "open"))
				.setName(Text.translatable("zakoopt.screen.open"))
				.setTooltip(Text.translatable("zakoopt.screen.open.tooltip"))
				.setScreenConsumer(screen -> UpdateUi.setScreen(new ZakoOptScreen(screen)));
		var mod = builder.registerOwnModOptions();
		Identifier icon = Identifier.of("minecraft", "zakoopt_icon.png");
		try {
			mod.setNonTintedIcon(icon);
		} catch (NoSuchMethodError e) {
			mod.setIcon(icon);
		}
		mod.addPage(builder.createOptionPage().setName(Text.literal("ZakoOpt"))
						.addOptionGroup(builder.createOptionGroup().addOption(open)));
	}
}
