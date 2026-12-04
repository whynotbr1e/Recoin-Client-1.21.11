package ru.recoin.implement.features.modules.misc;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Hand;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.task.scripts.Script;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.player.TickEvent;

import java.util.*;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ElytraHelper extends Module {
    BindSetting elytraSetting = new BindSetting("Elytra Swap", "Changes place chest-plate with elytra");
    BindSetting fireworkSetting = new BindSetting("Use FireWork", "Swaps and uses fireworks");
    Script script = new Script();
    @lombok.experimental.NonFinal transient int lastFireworkAge = Integer.MIN_VALUE;
    @lombok.experimental.NonFinal transient net.minecraft.client.network.ClientPlayerEntity fireworkPlayer;

    public ElytraHelper() {
        super("ElytraHelper", "Elytra Helper", ModuleCategory.MISC);
        setup(elytraSetting, fireworkSetting);
    }


    @EventHandler
    public void onKey(KeyEvent e) {
        if (!script.isFinished()) return;

        if (e.isKeyDown(elytraSetting.getKey())) {
            Slot slot = chestPlate();
            if (slot != null) {
                ScreenWalkInventorySync.deltaRun(() -> {
                    PlayerInventoryUtil.moveItem(slot, 6, false, true);
                });
            }
        }

        else if (e.isKeyDown(fireworkSetting.getKey())) {
            useFirework();
        }
    }

    private void useFirework() {
        if (mc.player == null || !mc.player.isGliding() || !canUseFireworkByChestSlot()
                || ru.recoin.common.util.entity.PlayerInventoryComponent.isInventoryActionBusy()) {
            return;
        }
        if (fireworkPlayer == mc.player && (long) mc.player.age - lastFireworkAge < 4) return;

        Slot fireworkSlot = getFireworkSlot();
        if (fireworkSlot == null) return;
        fireworkPlayer = mc.player;
        lastFireworkAge = mc.player.age;

        ScreenWalkInventorySync.swapUseRestore(fireworkSlot, () -> {
            if (mc.player == fireworkPlayer && mc.player.isGliding() && canUseFireworkByChestSlot()) {
                var controller = ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController.INSTANCE;
                ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController.setForcedInteractAngle(controller.getRotation());
                try { PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND); }
                finally { ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController.setForcedInteractAngle(null); }
            }
        });
    }

    @EventHandler
    public void onTick(TickEvent e) {
        script.update();
    }

    
    private Slot chestPlate() {
        if (Objects.requireNonNull(mc.player).getEquippedStack(EquipmentSlot.CHEST).getItem().equals(Items.ELYTRA))
            return PlayerInventoryUtil.getSlot(List.of(Items.NETHERITE_CHESTPLATE, Items.DIAMOND_CHESTPLATE, Items.CHAINMAIL_CHESTPLATE, Items.IRON_CHESTPLATE, Items.GOLDEN_CHESTPLATE, Items.LEATHER_CHESTPLATE));
        else return PlayerInventoryUtil.getSlot(Items.ELYTRA);
    }

    private boolean canUseFireworkByChestSlot() {
        return mc.player != null && mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
    }

    private Slot getFireworkSlot() {
        return PlayerInventoryUtil.getSlot(Items.FIREWORK_ROCKET, Comparator.comparingInt(slot -> isHotbarSlot(slot) ? 1 : 0), s -> true);
    }

    private boolean isHotbarSlot(Slot slot) {
        return slot.id >= 36 && slot.id <= 44;
    }
}

