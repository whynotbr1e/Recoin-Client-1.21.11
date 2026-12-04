package ru.recoin.implement.features.modules.player;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.EnchantmentEffectComponentTypes;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.core.Main;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.SnapSmoothMode;

import java.util.Arrays;

public class AutoExp extends Module {
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private final BindSetting throwKey = new BindSetting("Кидать опыт", "Удерживайте кнопку для бросания опыта под ноги")
            .setType(0);
    private final BooleanSetting quickRepair = new BooleanSetting("Быстрая починка",
            "Временно снимает остальные части брони и чинит самую повреждённую по очереди").setValue(false);
    private final RotationConfig rotation = new RotationConfig(new SnapSmoothMode(), true, true);
    private Session session;

    public AutoExp() {
        super("AutoExp", "Auto Exp", ModuleCategory.PLAYER);
        setup(throwKey, quickRepair);
    }

    public static AutoExp getInstance() {
        return Instance.get(AutoExp.class);
    }

    public boolean isManagingArmor() {
        return session != null && (quickRepair.isValue() || session.hasStashedArmor());
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (session != null || mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (!PlayerIntersectionUtil.isKey(throwKey) || !canAccessInventory() || !mc.isWindowFocused()
                || mc.player.isUsingItem() || PlayerInventoryComponent.isInventoryActionBusy()) return;
        session = new Session();
        Main.getInstance().getEventManager().register(session);
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (event.getType() != EventType.PRE || session == null || session.stopping
                || mc.player != session.player || mc.world != session.world || !mc.isWindowFocused()
                || !PlayerIntersectionUtil.isKey(throwKey) || mc.player.isUsingItem()) return;
        RotationController.INSTANCE.rotateTo(AngleUtil.pitch(90.0F), rotation, TaskPriority.HIGH_IMPORTANCE_2, this);
    }

    @Override
    public void deactivate() {
        if (session != null) session.stop();
        RotationController.INSTANCE.release(this);
    }

    private boolean canAccessInventory() {
        return mc.player != null && mc.interactionManager != null
                && mc.player.currentScreenHandler == mc.player.playerScreenHandler
                && mc.player.currentScreenHandler.getCursorStack().isEmpty();
    }

    private boolean needsRepair(ItemStack stack) {
        return !stack.isEmpty() && stack.isDamaged()
                && EnchantmentHelper.hasAnyEnchantmentsWith(stack, EnchantmentEffectComponentTypes.REPAIR_WITH_XP);
    }

    private int durability(ItemStack stack) {
        return stack.getMaxDamage() - stack.getDamage();
    }

    private final class Session {
        private final ClientPlayerEntity player = mc.player;
        private final ClientWorld world = mc.world;
        private final ItemStack[] originalArmor = new ItemStack[ARMOR.length];
        private final int[] stashedSlots = new int[ARMOR.length];
        private int repairTarget = -1;
        private int initialDurability;
        private boolean stopping;
        private boolean movingArmor;
        private boolean notifiedMissing;

        private Session() {
            Arrays.fill(stashedSlots, -1);
            for (int i = 0; i < ARMOR.length; i++) originalArmor[i] = player.getEquippedStack(ARMOR[i]).copy();
        }

        @EventHandler
        public void onTick(TickEvent event) {
            if (mc.player != player || mc.world != world) {
                finish();
                return;
            }
            if (!isState() || !PlayerIntersectionUtil.isKey(throwKey) || !mc.isWindowFocused()) stop();
            if (!canAccessInventory() || movingArmor || PlayerInventoryComponent.isInventoryActionBusy()) return;
            if (stopping) {
                if (!restoreNextArmor()) finish();
                return;
            }
            if (player.isUsingItem()) return;
            if (quickRepair.isValue()) {
                if (prepareArmor()) return;
            } else if (restoreNextArmor()) {
                repairTarget = -1;
                return;
            }
            if (RotationController.INSTANCE.getServerAngle().getPitch() < 85.0F) return;

            Slot bottles = PlayerInventoryUtil.getSlot(Items.EXPERIENCE_BOTTLE);
            if (bottles == null) {
                if (!notifiedMissing) {
                    Notifications.getInstance().addList("AutoExp: нет пузырьков опыта в инвентаре", 2500);
                    notifiedMissing = true;
                }
                return;
            }
            notifiedMissing = false;
            if (PlayerInventoryUtil.isCoolingDown(bottles.getStack())) return;
            ScreenWalkInventorySync.swapUseRestore(bottles, () -> {
                if (session != this || stopping || !isState() || mc.player != player || mc.world != world
                        || !mc.isWindowFocused() || !PlayerIntersectionUtil.isKey(throwKey)
                        || !player.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE)
                        || player.isUsingItem() || PlayerInventoryUtil.isCoolingDown(player.getMainHandStack())) return;
                Angle previousAngle = RotationController.getForcedInteractAngle();
                RotationController.setForcedInteractAngle(AngleUtil.pitch(90.0F));
                try {
                    PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND);
                } finally {
                    RotationController.setForcedInteractAngle(previousAngle);
                }
            });
        }

        private void stop() {
            stopping = true;
            RotationController.INSTANCE.release(AutoExp.this);
        }

        private boolean hasStashedArmor() {
            return movingArmor || Arrays.stream(stashedSlots).anyMatch(slot -> slot != -1);
        }

        private ItemStack repairStack(int index) {
            ItemStack stack = stashedSlots[index] == -1 ? player.getEquippedStack(ARMOR[index])
                    : player.getInventory().getStack(stashedSlots[index]);
            return PlayerInventoryUtil.matchesSwapStack(stack, originalArmor[index]) ? stack : ItemStack.EMPTY;
        }

        private boolean prepareArmor() {
            if (repairTarget != -1) {
                ItemStack stack = repairStack(repairTarget);
                float threshold = Math.max(initialDurability * 1.3F, initialDurability + stack.getMaxDamage() * 0.1F);
                if (!needsRepair(stack) || durability(stack) >= threshold) repairTarget = -1;
            }
            if (repairTarget == -1) {
                float lowestDurability = Float.MAX_VALUE;
                for (int i = 0; i < ARMOR.length; i++) {
                    ItemStack stack = repairStack(i);
                    if (!needsRepair(stack)) continue;
                    float remaining = (float) durability(stack) / stack.getMaxDamage();
                    if (remaining < lowestDurability) {
                        lowestDurability = remaining;
                        repairTarget = i;
                    }
                }
                if (repairTarget == -1) return restoreNextArmor();
                initialDurability = durability(repairStack(repairTarget));
            }
            if (stashedSlots[repairTarget] != -1) {
                moveArmor(repairTarget, stashedSlots[repairTarget], true);
                return true;
            }
            for (int i = 0; i < ARMOR.length; i++) {
                if (i == repairTarget || stashedSlots[i] != -1 || repairStack(i).isEmpty()) continue;
                if (!player.playerScreenHandler.getSlot(5 + i).canTakeItems(player)) continue;
                int emptySlot = emptyInventorySlot();
                if (emptySlot == -1) return false;
                moveArmor(i, emptySlot, false);
                return true;
            }
            return false;
        }

        private int emptyInventorySlot() {
            for (int i = 9; i < 36; i++) {
                if (player.getInventory().getStack(i).isEmpty()) return i;
            }
            return -1;
        }

        private boolean restoreNextArmor() {
            for (int i = 0; i < ARMOR.length; i++) {
                if (stashedSlots[i] == -1) continue;
                if (repairStack(i).isEmpty()) {
                    stashedSlots[i] = -1;
                    continue;
                }
                moveArmor(i, stashedSlots[i], true);
                return true;
            }
            return false;
        }

        private void moveArmor(int index, int inventorySlot, boolean equip) {
            movingArmor = true;
            ScreenWalkInventorySync.deltaRun(() -> {
                try {
                    if (session != this || mc.player != player || mc.world != world || !canAccessInventory()
                            || (!equip && stopping)) return;
                    int source = equip ? inventorySlot : 5 + index;
                    int destination = equip ? 5 + index : inventorySlot;
                    Slot from = player.playerScreenHandler.getSlot(source);
                    Slot to = player.playerScreenHandler.getSlot(destination);
                    if (!from.canTakeItems(player) || from.getStack().isEmpty()
                            || !PlayerInventoryUtil.matchesSwapStack(from.getStack(), originalArmor[index])) return;
                    if (!to.getStack().isEmpty() || !to.canInsert(from.getStack())) {
                        if (equip) stashedSlots[index] = -1;
                        return;
                    }
                    PlayerInventoryUtil.clickSlot(source, 0, SlotActionType.PICKUP, false);
                    PlayerInventoryUtil.clickSlot(destination, 0, SlotActionType.PICKUP, false);
                    if (!player.playerScreenHandler.getCursorStack().isEmpty()) {
                        PlayerInventoryUtil.clickSlot(source, 0, SlotActionType.PICKUP, false);
                    }
                    if (from.getStack().isEmpty()
                            && PlayerInventoryUtil.matchesSwapStack(to.getStack(), originalArmor[index])) {
                        stashedSlots[index] = equip ? -1 : inventorySlot;
                    }
                    PlayerInventoryUtil.updateSlots();
                } finally {
                    movingArmor = false;
                }
            });
        }

        private void finish() {
            Main.getInstance().getEventManager().unregister(this);
            if (session == this) {
                session = null;
                RotationController.INSTANCE.release(AutoExp.this);
            }
        }
    }
}
