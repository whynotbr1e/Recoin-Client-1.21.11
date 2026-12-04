package ru.recoin.common.util.item;

import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.implement.features.modules.render.Hud;

public final class UseTrackerText {
    private UseTrackerText() {
    }

    public static MutableText prefix() {
        return Text.empty()
                .append(Text.literal("UseTracker").styled(style -> style
                        .withColor(Hud.getInstance().themeGradientStart() & 0xFFFFFF).withBold(true)))
                .append(Text.literal(" » ").formatted(Formatting.DARK_GRAY));
    }

    public static MutableText player(LivingEntity player) {
        MutableText text = Text.empty();
        var team = player.getScoreboardTeam();
        if (team != null && !team.getPrefix().getString().isBlank()) {
            text.append(team.getPrefix().copy());
            String prefix = team.getPrefix().getString();
            if (!Character.isWhitespace(prefix.charAt(prefix.length() - 1))) text.append(" ");
        }
        return text.append(player.getName().copy().formatted(Formatting.WHITE));
    }

    public static MutableText item(ItemStack stack) {
        return Text.empty().append(stack.getName().copy());
    }

    public static MutableText cooldownReady(ItemStack stack) {
        return prefix().append(item(stack))
                .append(Text.literal(" вышел из кд").formatted(Formatting.GREEN));
    }
}
