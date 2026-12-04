package ru.recoin.implement.features.modules.misc;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.player.TickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ActionTracker extends Module {
    private final Map<UUID, String> activeUse = new HashMap<>();

    public ActionTracker() {
        super("ActionTracker", "Action Tracker", ModuleCategory.MISC);
    }

    @Override
    public void deactivate() {
        activeUse.clear();
        super.deactivate();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.inGameHud == null) {
            activeUse.clear();
            return;
        }
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) continue;
            UUID uuid = player.getUuid();
            if (!player.isUsingItem()) {
                activeUse.remove(uuid);
                continue;
            }
            ItemStack stack = player.getActiveItem();
            if (stack.isEmpty() || !isTrackedAction(stack)) {
                activeUse.remove(uuid);
                continue;
            }
            String signature = stack.getItem() + "|" + stack.getName().getString();
            if (signature.equals(activeUse.get(uuid))) continue;
            activeUse.put(uuid, signature);
            sendUseMessage(player, stack);
        }
        activeUse.keySet().removeIf(uuid -> mc.world.getPlayerByUuid(uuid) == null);
    }

    private boolean isTrackedAction(ItemStack stack) {
        UseAction action = stack.getUseAction();
        return action == UseAction.EAT || action == UseAction.DRINK;
    }

    private void sendUseMessage(PlayerEntity player, ItemStack stack) {
        MutableText itemName = stack.getName().copy();
        if (itemName.getStyle().getColor() == null) {
            itemName.formatted(stack.getRarity().getFormatting());
        }
        MutableText message = Text.empty()
                .append(Text.literal(player.getName().getString()).formatted(Formatting.WHITE))
                .append(Text.literal(" использовал ").formatted(Formatting.GRAY))
                .append(itemName);
        mc.inGameHud.getChatHud().addMessage(ru.recoin.common.QuickLogger.clientMessage(message));
    }
}
