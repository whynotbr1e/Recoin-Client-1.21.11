package ru.recoin.implement.features.modules.player;

import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.combat.Aura;

public class AutoJump extends Module {
    private boolean autoPressed;

    private final BooleanSetting auraOnly = new BooleanSetting("Only Attack Aura",
            "Jump only while Attack Aura has a target").setValue(false);

    public AutoJump() {
        super("AutoJump", "Auto Jump", ModuleCategory.MOVEMENT);
        setup(auraOnly);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.currentScreen != null) {
            release();
            return;
        }
        Aura aura = Aura.getInstance();
        if (auraOnly.isValue() && (aura == null || !aura.isState() || aura.getTarget() == null)) {
            release();
            return;
        }
        boolean press = mc.player.isOnGround() && !mc.player.isTouchingWater()
                && !mc.player.isClimbing() && !mc.player.isGliding();
        if (press && !autoPressed) {
            mc.options.jumpKey.setPressed(true);
            autoPressed = true;
        } else if (!press) {
            release();
        }
    }

    private void release() {
        if (autoPressed) mc.options.jumpKey.setPressed(false);
        autoPressed = false;
    }

    @Override
    public void deactivate() {
        release();
    }
}
