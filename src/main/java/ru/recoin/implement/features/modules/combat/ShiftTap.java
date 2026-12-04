package ru.recoin.implement.features.modules.combat;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.events.player.TickEvent;

public final class ShiftTap extends Module {
    private boolean tapping;
    private int tapTicks;
    private boolean attackKeyDown;

    public ShiftTap() {
        super("ShiftTap", "Shift Tap", ModuleCategory.COMBAT);
    }

    public static ShiftTap getInstance() {
        return Instance.get(ShiftTap.class);
    }

    public boolean isTapping() {
        return isState() && tapping;
    }

    public void triggerTap() {
        if (!isState() || mc.player == null) return;
        tapping = true;
        tapTicks = 2;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (!event.isPre() || mc.player == null) return;
        triggerTap();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null) {
            tapping = false;
            attackKeyDown = false;
            return;
        }

        boolean attackPressed = mc.options.attackKey.isPressed();
        if (attackPressed && !attackKeyDown) {
            if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity) {
                triggerTap();
            }
        }
        attackKeyDown = attackPressed;

        if (tapping) {
            if (--tapTicks <= 0) {
                tapping = false;
            }
        }
    }

    @Override
    public void deactivate() {
        tapping = false;
        tapTicks = 0;
        attackKeyDown = false;
        super.deactivate();
    }
}
