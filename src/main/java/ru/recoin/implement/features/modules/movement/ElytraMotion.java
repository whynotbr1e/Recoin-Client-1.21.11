package ru.recoin.implement.features.modules.movement;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.implement.events.player.GlidingVelocityEvent;
import ru.recoin.implement.features.modules.combat.Aura;

public class ElytraMotion extends Module {
    private final ValueSetting distance = new ValueSetting("Дистанция", "Останавливает полёт рядом с целью")
            .setValue(3.0F).range(1.0F, 5.0F).step(0.1F);
    private final BooleanSetting restoreSpeed = new BooleanSetting("Возвращать скорость", "").setValue(true);
    private transient Vec3d savedVelocity;

    public ElytraMotion() {
        super("ElytraMotion", ModuleCategory.MOVEMENT);
        setup(distance, restoreSpeed);
    }

    @EventHandler
    public void onGlidingVelocity(GlidingVelocityEvent event) {
        if (mc.player == null || mc.world == null) {
            savedVelocity = null;
            return;
        }
        Aura aura = Aura.getInstance();
        LivingEntity target = aura == null ? null : aura.getTarget();
        ElytraTarget elytraTarget = ElytraTarget.getInstance();
        boolean overtake = elytraTarget != null && elytraTarget.get("Элитра перегон") instanceof BooleanSetting setting && setting.isValue();
        float threshold = elytraTarget != null && elytraTarget.get("Предиктить от бпс") instanceof ValueSetting setting ? setting.getValue() : 15.0F;
        if (target != null && mc.player.isGliding()
                && mc.player.getEyePos().distanceTo(target.getBoundingBox().getCenter().add(0.0, (target.getY() - target.lastY) * 2.0, 0.0)) < distance.getValue()
                && (MovingUtil.getSpeedSqrt(target) * 20.0 < threshold || !overtake)) {
            if (restoreSpeed.isValue() && savedVelocity == null) savedVelocity = event.getVelocity();
            event.setVelocity(Vec3d.ZERO);
        } else if (restoreSpeed.isValue() && savedVelocity != null) {
            event.setVelocity(savedVelocity);
            savedVelocity = null;
        }
    }

    @Override
    public void deactivate() {
        savedVelocity = null;
        super.deactivate();
    }
}
