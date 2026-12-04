package ru.recoin.implement.features.modules.player;

import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.other.Instance;

public class PortalGui extends Module {
    public PortalGui() {
        super("PortalGui", "Portal Gui", ModuleCategory.PLAYER);
    }

    public static PortalGui getInstance() {
        return Instance.get(PortalGui.class);
    }
}
