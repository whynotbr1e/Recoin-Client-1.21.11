package ru.recoin.implement.features.modules.combat;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.implement.events.player.TickEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AutoGApple extends Module {
    public static AutoGApple getInstance() {
        return Instance.get(AutoGApple.class);
    }

    ValueSetting health = new ValueSetting("Health", "Есть яблоко при здоровье ниже").setValue(15.0F).range(1.0F, 36.0F).step(1.0F);
    ValueSetting delay = new ValueSetting("Delay", "Задержка перед едой, мс").setValue(0.0F).range(0.0F, 2000.0F).step(50.0F);
    BooleanSetting absorption = new BooleanSetting("Absorption", "Учитывать золотые сердца").setValue(false);
    StopWatch timer = new StopWatch();

    @NonFinal
    boolean eating;

    public AutoGApple() {
        super("AutoGApple", "Auto GApple", ModuleCategory.COMBAT);
        setup(health, delay, absorption);
    }

    @Override
    public void activate() {
        stopEating();
    }

    @Override
    public void deactivate() {
        stopEating();
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            stopEating();
            return;
        }
        if (!hasGoldenApple()) {
            stopEating();
            return;
        }
        float current = mc.player.getHealth() + (absorption.isValue() ? mc.player.getAbsorptionAmount() : 0.0F);
        if (health.getValue() < current) {
            stopEating();
            return;
        }
        if (!timer.finished(delay.getValue())) {
            stopEating();
            return;
        }
        eating = true;
        if (!mc.player.isUsingItem()) mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);
        mc.options.useKey.setPressed(mc.player.isUsingItem());
    }

    private boolean hasGoldenApple() {
        ItemStack offHand = mc.player.getOffHandStack();
        return offHand.isOf(Items.GOLDEN_APPLE) || offHand.isOf(Items.ENCHANTED_GOLDEN_APPLE);
    }

    private void stopEating() {
        if (!eating) return;
        eating = false;
        mc.options.useKey.setPressed(false);
        timer.reset();
    }
}
