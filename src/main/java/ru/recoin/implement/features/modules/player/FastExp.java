package ru.recoin.implement.features.modules.player;

import net.minecraft.item.Items;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.player.TickEvent;

public class FastExp extends Module {
    private final BooleanSetting disableInPvp = new BooleanSetting("Disable in PvP", "Не использовать во время боя")
            .setValue(true);

    public FastExp() {
        super("FastEXP", "Fast EXP", ModuleCategory.PLAYER);
        setup(disableInPvp);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null) return;
        if (disableInPvp.isValue() && (ServerUtil.isPvp() || isPvpBossBar())) return;
        if (mc.player.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE) || mc.player.getOffHandStack().isOf(Items.EXPERIENCE_BOTTLE)) {
            mc.itemUseCooldown = 0;
        }
    }

    private boolean isPvpBossBar() {
        if (mc.inGameHud == null || mc.inGameHud.getBossBarHud() == null) return false;
        return mc.inGameHud.getBossBarHud().bossBars.values().stream()
                .map(bar -> bar.getName().getString().toLowerCase())
                .anyMatch(text -> text.contains("дуэль") || text.contains("дуель")
                        || (text.contains("вы сейчас играете на сервере") && text.contains("spookytime.net")));
    }
}
