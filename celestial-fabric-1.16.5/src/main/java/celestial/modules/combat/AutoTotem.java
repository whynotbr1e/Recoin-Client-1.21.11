package celestial.modules.combat;

import celestial.core.Category;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.event.EventTarget;
import celestial.event.Events;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

public final class AutoTotem extends Module {
    public final Setting.Mode mode = add(new Setting.Mode("Режим", "Funtime", "Funtime", "Matrix", "Vanilla"));
    public final Setting.Number health = add(new Setting.Number("Здоровье", 6.0, 1.0, 20.0, 0.5));
    public final Setting.Bool checkCrystal = add(new Setting.Bool("Проверка кристаллов", true));
    public final Setting.Number crystalDist = add(new Setting.Number("Дистанция кристалла", 6.0, 2.0, 12.0, 0.5));
    public final Setting.Bool checkFall = add(new Setting.Bool("Проверка падения", true));
    public final Setting.Bool swapBack = add(new Setting.Bool("Возвращать предмет", true));

    private int previousSlot = -1;

    public AutoTotem() {
        super("Auto Totem", "Автоматически берет тотем в руку", Category.COMBAT);
    }

    @Override
    public String getSuffix() {
        return mode.get();
    }

    @EventTarget
    public void onTick(Events.Tick event) {
        if (nullCheck() || mc.interactionManager == null) return;
        if (mc.currentScreen != null) return;

        boolean needTotem = mc.player.getHealth() + mc.player.getAbsorptionAmount() <= health.getFloat();
        if (!needTotem && checkFall.is() && mc.player.fallDistance > 12f) {
            needTotem = true;
        }
        if (!needTotem && checkCrystal.is()) {
            double r = crystalDist.getDouble();
            needTotem = !mc.world.getEntitiesByClass(EndCrystalEntity.class, mc.player.getBoundingBox().expand(r), e -> true).isEmpty();
        }

        boolean holdingTotem = mc.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING;
        if (needTotem && !holdingTotem) {
            int slot = findTotemSlot();
            if (slot != -1) {
                previousSlot = slot;
                swapToOffhand(slot);
            }
        } else if (!needTotem && holdingTotem && swapBack.is() && previousSlot != -1) {
            swapToOffhand(previousSlot);
            previousSlot = -1;
        }
    }

    private int findTotemSlot() {
        for (int i = 9; i < 45; i++) {
            int invIdx = i >= 36 ? i - 36 : i;
            if (mc.player.inventory.getStack(invIdx).getItem() == Items.TOTEM_OF_UNDYING) {
                return i;
            }
        }
        return -1;
    }

    private void swapToOffhand(int containerSlot) {
        int syncId = mc.player.playerScreenHandler.syncId;
        mc.interactionManager.clickSlot(syncId, containerSlot, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, 45, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, containerSlot, 0, SlotActionType.PICKUP, mc.player);
    }
}
