package ru.recoin.implement.features.modules.combat;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Hand;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

import java.util.Comparator;
import java.util.function.Predicate;

public final class PotionUseHandler implements QuickImports {
    public boolean use(Predicate<ItemStack> matcher) {
        if (mc.player == null || mc.interactionManager == null) {
            return false;
        }

        Slot slot = PlayerInventoryUtil.getSlot(
                candidate -> candidate.inventory instanceof PlayerInventory
                        && matcher.test(candidate.getStack()),
                Comparator.comparingInt(PotionUseHandler::priority)
        );
        if (slot == null) {
            return false;
        }

        ScreenWalkInventorySync.swapUseRestore(slot, PotionUseHandler::throwAtCurrentAim);
        return true;
    }

    public static void throwAtCurrentAim() {
        if (!ServerUtil.isFunTime()) {
            PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND);
            return;
        }
        Angle aim = RotationController.INSTANCE.getRotation();
        Angle previous = RotationController.getForcedInteractAngle();
        RotationController.setForcedInteractAngle(aim);
        try {
            PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND, aim);
        } finally {
            RotationController.setForcedInteractAngle(previous);
        }
    }

    private static int priority(Slot slot) {
        if (PlayerInventoryUtil.isBundleBackedSlot(slot)) return 0;
        return slot.getIndex() >= 0 && slot.getIndex() < 9 ? 2 : 1;
    }
}
