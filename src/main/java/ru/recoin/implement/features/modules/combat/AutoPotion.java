package ru.recoin.implement.features.modules.combat;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Hand;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.SnapSmoothMode;

import java.util.ArrayList;
import java.util.List;

public class AutoPotion extends Module {
    private final MultiSelectSetting potions = new MultiSelectSetting("Potions", "Зелья для автоматического бафа")
            .value("Сила", "Скорость", "Огнестойкость")
            .selected("Сила", "Скорость", "Огнестойкость");

    private final ValueSetting delay = new ValueSetting("Delay", "Задержка перед броском")
            .setValue(500.0F).range(100.0F, 2000.0F).step(50.0F);

    private final StopWatch throwTimer = new StopWatch();
    private boolean shouldLookDown;

    public AutoPotion() {
        super("AutoPotion", "Auto Potion", ModuleCategory.COMBAT);
        setup(potions, delay);
    }

    @Override
    public void deactivate() {
        shouldLookDown = false;
        super.deactivate();
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            shouldLookDown = false;
            return;
        }

        if (mc.currentScreen != null || mc.player.isUsingItem()) {
            shouldLookDown = false;
            return;
        }

        Slot potionSlot = findEligiblePotionSlot();
        if (potionSlot == null) {
            shouldLookDown = false;
            return;
        }

        shouldLookDown = true;

        if (RotationController.INSTANCE.getServerAngle().getPitch() < 88.0F) {
            return;
        }

        if (!throwTimer.finished(delay.getValue()) || PlayerInventoryComponent.isInventoryActionBusy()) {
            return;
        }

        ScreenWalkInventorySync.swapUseRestore(potionSlot, () -> {
            PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND);
            if (mc.player != null) {
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        });

        throwTimer.reset();
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (e.getType() != EventType.PRE || !shouldLookDown) return;
        RotationController.INSTANCE.rotateTo(AngleUtil.pitch(90.0F),
                new RotationConfig(new SnapSmoothMode(), true, true), TaskPriority.HIGH_IMPORTANCE_1, this);
    }

    private Slot findEligiblePotionSlot() {
        if (mc.player == null) return null;

        return PlayerInventoryUtil.slots().filter(slot -> {
            ItemStack stack = slot.getStack();
            if (!stack.isOf(Items.SPLASH_POTION)) {
                return false;
            }
            List<String> eligible = getEligibleEffects(stack);
            return !eligible.isEmpty();
        }).findFirst().orElse(null);
    }

    private List<String> getEligibleEffects(ItemStack stack) {
        List<String> keys = new ArrayList<>();
        if (mc.player == null) return keys;

        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) {
            return keys;
        }

        for (StatusEffectInstance instance : contents.getEffects()) {
            RegistryEntry<StatusEffect> type = instance.getEffectType();
            String key = effectKey(type);
            if (key == null || !potions.isSelected(key)) {
                continue;
            }
            if (!mc.player.hasStatusEffect(type)) {
                keys.add(key);
            }
        }
        return keys;
    }

    private String effectKey(RegistryEntry<StatusEffect> type) {
        if (type.value() == StatusEffects.STRENGTH.value()) {
            return "Сила";
        }
        if (type.value() == StatusEffects.SPEED.value()) {
            return "Скорость";
        }
        if (type.value() == StatusEffects.FIRE_RESISTANCE.value()) {
            return "Огнестойкость";
        }
        return null;
    }
}
