package ru.recoin.implement.features.modules.misc;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.player.EntityRemovalEvent;

public final class LeaveTracker extends Module {
    public LeaveTracker() {
        super("LeaveTracker", ModuleCategory.MISC);
    }

    @EventHandler
    public void onEntityRemoval(EntityRemovalEvent event) {
        if (mc.player == null || mc.world == null
                || !(event.entity() instanceof AbstractClientPlayerEntity player)
                || player instanceof ClientPlayerEntity || player == mc.player
                || mc.player.distanceTo(player) < 250.0F) return;
        String name = player.getGameProfile().name();
        if (name == null || name.isBlank() || name.contains("CIT-")) return;
        Team team = player.getScoreboardTeam();
        MutableText message = Text.empty();
        if (team != null) message.append(team.getPrefix());
        message.append(Text.literal(name));
        if (team != null) message.append(team.getSuffix());
        message.append(Text.literal(" замечен на координатах ").formatted(Formatting.GRAY));
        message.append(Text.literal((int) player.getX() + " " + (int) player.getY() + " " + (int) player.getZ())
                .formatted(Formatting.WHITE));
        logDirect(message);
    }
}
