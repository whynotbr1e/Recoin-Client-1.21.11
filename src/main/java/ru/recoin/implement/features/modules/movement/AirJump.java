package ru.recoin.implement.features.modules.movement;

import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.implement.events.player.MotionEvent;
import ru.recoin.implement.events.player.TickEvent;

public class AirJump extends Module {
    private final SelectSetting mode = new SelectSetting("Обход", "Прыжок в воздухе")
            .value("Matrix", "Default").selected("Matrix");

    public AirJump() {
        super("AirJump", ModuleCategory.MOVEMENT);
        setup(mode);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (mode.isSelected("Default")) mc.player.setOnGround(true);
        if (mode.isSelected("Matrix") && canJump()) {
            mc.player.fallDistance = 0.0;
            mc.player.jumpingCooldown = 0;
            mc.player.setOnGround(true);
        }
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        if (mc.player != null && mc.world != null && mode.isSelected("Matrix") && canJump()) {
            event.setOnGround(true);
        }
    }

    private boolean canJump() {
        return mc.world.getBlockCollisions(mc.player,
                mc.player.getBoundingBox().expand(0.5, 0.0, 0.5).offset(0.0, -1.0, 0.0))
                .iterator().hasNext() && mc.player.age % 2 == 0;
    }
}
