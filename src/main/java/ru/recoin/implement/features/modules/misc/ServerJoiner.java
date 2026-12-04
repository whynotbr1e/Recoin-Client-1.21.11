package ru.recoin.implement.features.modules.misc;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.features.draggables.Notifications;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ServerJoiner extends Module implements QuickImports {

    SelectSetting mode = new SelectSetting("Mode", "Select server join mode")
            .value("SpookyTime", "FunTime")
            .selected("SpookyTime");

    TextSetting anarchy = new TextSetting("Anarchy", "Anarchy number to join (e.g. 214 -> /an214)")
            .visible(() -> mode.isSelected("FunTime"))
            .setText("214")
            .setMax(6);

    StopWatch actionTimer = new StopWatch();

    static int HOTBAR_SLOT = 4;

    static int NETHERITE_SWORD_SLOT = 13;

    public ServerJoiner() {
        super("Server Joiner", ModuleCategory.MISC);
        setup(mode, anarchy);
    }

    @Override
    public void activate() {
        super.activate();
        actionTimer.reset();
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (e.getType() != EventType.PRE) {
            return;
        }

        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            return;
        }

        if (mode.isSelected("SpookyTime")) {
            handleSpookyTime();
        } else if (mode.isSelected("FunTime")) {
            handleFunTime();
        }
    }

    private void handleSpookyTime() {
        if (hasScoreboard()) {
            setState(false);
            Notifications.getInstance().addList(Text.literal("Вы присоединись на Spooky Duels"), 3000);
            return;
        }

        if (!actionTimer.finished(250)) {
            return;
        }

        actionTimer.reset();

        selectHotbarSlot(HOTBAR_SLOT);

        if (mc.currentScreen instanceof HandledScreen<?>) {
            clickNetheriteSword();
        } else {
            rightClickItem();
        }
    }

    private void handleFunTime() {
        if (mc.player.networkHandler == null) {
            return;
        }

        if (hasScoreboard()) {
            setState(false);
            Notifications.getInstance().addList(Text.literal("Вы присоединились на FunTime"), 3000);
            return;
        }

        String an = anarchy.getText().replaceAll("[^0-9]", "");
        if (an.isEmpty()) {
            return;
        }

        mc.player.networkHandler.sendChatCommand("an" + an);
    }

    private void selectHotbarSlot(int slot) {
        if (mc.player.getInventory().getSelectedSlot() == slot) {
            return;
        }

        mc.player.getInventory().setSelectedSlot(slot);
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
    }

    private void rightClickItem() {
        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private void clickNetheriteSword() {
        if (mc.player.currentScreenHandler == null) {
            return;
        }

        if (NETHERITE_SWORD_SLOT >= mc.player.currentScreenHandler.slots.size()) {
            return;
        }

        if (!mc.player.currentScreenHandler.getSlot(NETHERITE_SWORD_SLOT).getStack().isOf(Items.NETHERITE_SWORD)) {
            return;
        }

        mc.interactionManager.clickSlot(
                mc.player.currentScreenHandler.syncId,
                NETHERITE_SWORD_SLOT,
                0,
                SlotActionType.PICKUP,
                mc.player
        );
    }

    private boolean hasScoreboard() {
        return mc.world.getScoreboard().getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR) != null;
    }
}
