package ru.recoin.implement.features.modules.movement;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.effect.StatusEffects;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.core.Main;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.features.modules.combat.Aura;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class AutoSprint extends Module {
    public static AutoSprint getInstance() {
        return Instance.get(AutoSprint.class);
    }

    public int tickStop = 0;

    public final SelectSetting mode = new SelectSetting("Mode", "Selects AutoSprint mode")
            .value("Default", "SpookyTime", "FunTime")
            .selected("Default");

    public final BooleanSetting ignoreHungerSetting = new BooleanSetting("Ignore Hunger", "Keep sprint before impact, thus not slowing you down")
            .setValue(false)
            .visible(() -> mode.isSelected("Default"));

    private final BooleanSetting ignoreBlindness = new BooleanSetting("Ignore Blindness", "Keep sprinting while affected by blindness")
            .setValue(false)
            .visible(() -> mode.isSelected("Default"));

    private final BooleanSetting donutBypass = new BooleanSetting("Обход DonutSMP", "Hold the sprint key like a real player")
            .setValue(false);

    private boolean needsKeyRestore;

    public AutoSprint() {
        super("AutoSprint", "Auto Sprint", ModuleCategory.MOVEMENT);
        setup(mode, ignoreHungerSetting, ignoreBlindness, donutBypass);
    }

    public boolean isSpookyTimeMode() {
        return isState() && mode.isSelected("SpookyTime");
    }

    public boolean isFunTimeMode() {
        return isState() && mode.isSelected("FunTime");
    }

    public boolean ignoresHunger() {
        return isState() && mode.isSelected("Default") && ignoreHungerSetting.isValue();
    }

    public boolean ignoresBlindness() {
        return isState() && (isSpookyTimeMode() || (mode.isSelected("Default") && ignoreBlindness.isValue()));
    }

    public boolean ignoresSneakAndCrawl() {
        return isSpookyTimeMode();
    }

    public boolean ignoresItemUse() {
        return isSpookyTimeMode();
    }

    public boolean ignoresHorizontalCollision() {
        return isSpookyTimeMode();
    }

    private void restoreSprintKey() {
        var key = net.minecraft.client.util.InputUtil.fromTranslationKey(mc.options.sprintKey.getBoundKeyTranslationKey());
        boolean pressed = switch (key.getCategory()) {
            case KEYSYM -> net.minecraft.client.util.InputUtil.isKeyPressed(mc.getWindow(), key.getCode());
            case MOUSE -> org.lwjgl.glfw.GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), key.getCode()) == 1;
            default -> false;
        };
        mc.options.sprintKey.setPressed(pressed);
        needsKeyRestore = false;
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null) {
            return;
        }
        ru.recoin.implement.features.modules.misc.ClickAction clickAction = ru.recoin.implement.features.modules.misc.ClickAction.getInstance();
        if (clickAction != null && clickAction.isSpookyWindChargeMovementSuppressed()) {
            mc.player.setSprinting(false);
            return;
        }

        if (mc.player.hasStatusEffect(StatusEffects.BLINDNESS) && !ignoresBlindness()) {
            mc.player.setSprinting(false);
            mc.options.sprintKey.setPressed(false);
            return;
        }

        boolean horizontal = mc.player.horizontalCollision && !mc.player.collidedSoftly;
        if (Main.getInstance().getAttackPerpetrator().getAttackHandler().isSprintHoldActive()) {
            mc.player.setSprinting(false);
            return;
        }
        if (tickStop != 0) {
            mc.player.setSprinting(false);
            mc.options.sprintKey.setPressed(false);
            tickStop--;
            return;
        }

        Aura aura = Aura.getInstance();
        if (aura.isState() && !aura.getAimMode().isSelected("FunTime") && aura.getTarget() != null && aura.getConfig().isSprintReset()) {
            var attackHandler = Main.getInstance().getAttackPerpetrator().getAttackHandler();
            if (attackHandler.isWithinAttackRange(aura.getConfig())
                    && (attackHandler.shouldPauseSprint(aura.getConfig()) || attackHandler.isAdaptiveAttackPending()
                    || attackHandler.isPacketSprintResetActive() || attackHandler.isUltraSprintResetActive())) {
                mc.player.setSprinting(false);
                mc.options.sprintKey.setPressed(false);
                return;
            }
        }

        if (donutBypass.isValue()) {
            mc.options.sprintKey.setPressed(true);
            needsKeyRestore = true;
            return;
        }
        if (needsKeyRestore) restoreSprintKey();

        if (isSpookyTimeMode()) {
            if (mc.options.forwardKey.isPressed()) {
                mc.options.sprintKey.setPressed(true);
            }
        } else if (isFunTimeMode()) {
            if (!mc.player.isSneaking()
                    && !mc.player.isCrawling()
                    && !mc.player.isUsingItem()
                    && !horizontal
                    && mc.player.getHungerManager().getFoodLevel() > 6
                    && mc.options.forwardKey.isPressed()) {
                mc.options.sprintKey.setPressed(true);
            }
        } else if (!mc.player.isSneaking() && !horizontal && mc.options.forwardKey.isPressed()) {
            mc.options.sprintKey.setPressed(true);
        }
    }

    @Override
    public void deactivate() {
        if (mc.player != null) {
            mc.player.setSprinting(false);
            if (needsKeyRestore) restoreSprintKey();
        }
        super.deactivate();
    }
}
