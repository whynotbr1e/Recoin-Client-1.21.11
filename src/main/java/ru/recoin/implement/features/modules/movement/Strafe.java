package ru.recoin.implement.features.modules.movement;

import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.implement.events.player.TickEvent;

public class Strafe extends Module {
    private final SelectSetting mode = new SelectSetting("Mode", "Strafe mode")
            .value("Matrix").selected("Matrix");
    private final ValueSetting speed = new ValueSetting("Speed", "Matrix strafe speed")
            .setValue(0.42F).range(0F, 1F).visible(() -> mode.isSelected("Matrix"));

    public Strafe() {
        super("Strafe", "Strafe", ModuleCategory.MOVEMENT);
        setup(mode, speed);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        boolean moving = MovingUtil.hasPlayerMovement();
        if (mode.isSelected("Matrix")) {
            MovingUtil.setVelocity(moving ? speed.getValue() * 1.5F : 0D);
            return;
        }
    }
}
