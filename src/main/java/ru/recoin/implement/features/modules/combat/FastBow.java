package ru.recoin.implement.features.modules.combat;

import net.minecraft.item.BowItem;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.implement.events.player.TickEvent;

public class FastBow extends Module {
    private final ValueSetting releaseDelay = new ValueSetting("Задержка", "Убирает задержку при стрельбе из лука")
            .setValue(3.0F).range(3.0F, 10.0F).step(1.0F);

    public FastBow() {
        super("FastBow", ModuleCategory.COMBAT);
        setup(releaseDelay);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player != null && mc.interactionManager != null
                && mc.player.getMainHandStack().getItem() instanceof BowItem
                && mc.player.isUsingItem() && mc.player.getItemUseTime() >= Math.max(3.0F, releaseDelay.getValue())) {
            mc.interactionManager.stopUsingItem(mc.player);
        }
    }
}
