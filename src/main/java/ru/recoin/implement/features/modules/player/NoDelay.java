package ru.recoin.implement.features.modules.player;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.TickEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class NoDelay extends Module {
    static int DELAY_TICKS = 0;

    public static NoDelay getInstance() {
        return Instance.get(NoDelay.class);
    }

    public MultiSelectSetting ignoreSetting = new MultiSelectSetting("Type", "Allows the actions you choose")
            .value("Jump", "Right Click", "Break CoolDown")
            .selected("Jump");

    SelectSetting jumpMode = new SelectSetting("Jump Mode", "Selects the jump delay implementation")
            .value("Standard", "Instant").selected("Instant")
            .visible(() -> ignoreSetting.isSelected("Jump"));

    BooleanSetting donutBypass = new BooleanSetting("Обход DonutSMP", "Jump timing that passes the DonutSMP anticheat")
            .setValue(false).visible(() -> ignoreSetting.isSelected("Jump") && jumpMode.isSelected("Standard"));

    public NoDelay() {
        super("NoDelay", "No Delay", ModuleCategory.PLAYER);
        setup(ignoreSetting, jumpMode, donutBypass);
    }

    @EventHandler
    public void onInput(InputEvent e) {
        if (mc.player == null || !ignoreSetting.isSelected("Jump") || jumpMode.isSelected("Instant")) return;
        if (isDonut()) {
            if (donutBypass.isValue() && e.getInput().jump() && canBypassJump()) {
                e.setJumping((mc.player.age & 1) == 0);
            }
        } else if (shouldRemoveJumpDelay() && e.getInput().jump() && !mc.player.isOnGround()) {
            e.setJumping(false);
        }
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.interactionManager == null) return;
        if (ignoreSetting.isSelected("Break CoolDown")) {
            mc.interactionManager.blockBreakingCooldown = Math.min(mc.interactionManager.blockBreakingCooldown, DELAY_TICKS);
        }
        if (ignoreSetting.isSelected("Jump")) {
            if (jumpMode.isSelected("Instant")) {
                mc.player.jumpingCooldown = 0;
            } else if (isDonut() || !shouldRemoveJumpDelay()) {
                mc.player.jumpingCooldown = Math.min(mc.player.jumpingCooldown, DELAY_TICKS);
            }
        }
        if (ignoreSetting.isSelected("Right Click")) {
            mc.itemUseCooldown = Math.min(mc.itemUseCooldown, DELAY_TICKS);
        }
    }

    private boolean shouldRemoveJumpDelay() {
        return ignoreSetting.isSelected("Jump") && donutBypass.isValue() && canBypassJump()
                && !mc.player.inPowderSnow && !mc.player.hasVehicle();
    }

    private boolean canBypassJump() {
        return !mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)
                && !mc.player.getAbilities().allowFlying && !mc.player.isTouchingWater()
                && !mc.player.isInLava() && !mc.player.isClimbing();
    }

    private boolean isDonut() {
        return mc.getCurrentServerEntry() != null && mc.getCurrentServerEntry().address != null
                && mc.getCurrentServerEntry().address.toLowerCase().contains("donut");
    }
}
