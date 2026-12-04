package ru.recoin.implement.features.modules.movement;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.implement.events.player.MoveEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.common.util.entity.MovingUtil;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class WaterSpeed extends Module {

    SelectSetting modeSetting = new SelectSetting("Mode", "Select bypass mode").value("HVH");
    ValueSetting speed = new ValueSetting("Скорость", "Ускорение в воде")
            .setValue(0.5F).range(0.1F, 2.0F).step(0.05F)
            .visible(() -> modeSetting.isSelected("HVH"));

    public WaterSpeed() {
        super("WaterSpeed", "Water Speed", ModuleCategory.MOVEMENT);
        setup(modeSetting, speed);
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player != null && mc.world != null && modeSetting.isSelected("HVH")
                && mc.player.isTouchingWater() && (mc.player.isSprinting() || mc.player.isSwimming())
                && MovingUtil.hasPlayerMovement()) {
            float forward = mc.player.input.getMovementInput().y;
            float sideways = mc.player.input.getMovementInput().x;
            float yaw = mc.player.getYaw();
            if (forward < 0) yaw += 180.0F;
            float scale = forward < 0 ? -0.5F : forward > 0 ? 0.5F : 1.0F;
            if (sideways > 0) yaw -= 90.0F * scale;
            if (sideways < 0) yaw += 90.0F * scale;
            double radians = Math.toRadians(yaw);
            mc.player.setVelocity(-Math.sin(radians) * speed.getValue(), mc.player.getVelocity().y,
                    Math.cos(radians) * speed.getValue());
        }
    }
    @EventHandler
    public void onMove(MoveEvent e) {
        if (mc.player != null && mc.world != null && modeSetting.isSelected("HVH")
                && mc.player.isTouchingWater()) {
            Vec3d velocity = mc.player.getVelocity();
            e.setMovement(new Vec3d(velocity.x, e.getMovement().y, velocity.z));
        }
    }
}
