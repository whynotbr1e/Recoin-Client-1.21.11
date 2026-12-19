package ru.recoin.implement.features.modules.combat;

import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.player.ServerRotationEvent;

public class NoServerRotation extends Module {
    public NoServerRotation() {
        super("No Server Rotation", "No Server Rotation", ModuleCategory.COMBAT);
    }

    @EventHandler
    public void onServerRotation(ServerRotationEvent event) {
        event.cancel();
    }
}
