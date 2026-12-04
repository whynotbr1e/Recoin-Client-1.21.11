package ru.recoin.implement.features.modules.player;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.implement.events.player.TickEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class TapeMouse extends Module {
    SelectSetting button = new SelectSetting("Button", "Mouse button to hold")
            .value("Left", "Right")
            .selected("Left");
    ValueSetting clickInterval = new ValueSetting("Click Interval", "Seconds between individual clicks")
            .setValue(5.0F).range(0.0F, 100.0F).step(5.0F);
    @lombok.experimental.NonFinal long nextClickAt;

    public TapeMouse() {
        super("TapeMouse", "Tape Mouse", ModuleCategory.PLAYER);
        setup(button, clickInterval);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.currentScreen != null) return;
        long now = System.currentTimeMillis();
        if (now < nextClickAt) return;
        if (button.isSelected("Left")) mc.doAttack();
        else mc.doItemUse();
        nextClickAt = now + Math.max(0L, Math.round(clickInterval.getValue() * 1000.0F));
    }

    @Override
    public void deactivate() {
        nextClickAt = 0L;
        super.deactivate();
    }
}
