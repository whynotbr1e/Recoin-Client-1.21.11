package ru.recoin.implement.features.modules.movement;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.implement.events.player.MoveEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class DragonFly extends Module {
    ValueSetting speedSetting = new ValueSetting("Speed", "Select fly speed")
            .setValue(2.0F).range(0.5F, 4.0F);

    public DragonFly() {
        super("DragonFly", "Dragon Fly", ModuleCategory.MOVEMENT);
        setup(speedSetting);
    }

    @EventHandler
    public void onMove(MoveEvent e) {
        if (mc.player == null || !mc.player.getAbilities().flying) return;
        float speed = speedSetting.getValue();
        float y = mc.player.isSneaking() ? -speed : mc.player.jumping ? speed : 0.0F;
        double[] motion = MovingUtil.calculateDirection(speed);
        e.setMovement(new Vec3d(motion[0], y, motion[1]));
    }
}
