package ru.recoin.common.util.item;

import lombok.experimental.UtilityClass;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

@UtilityClass
public class EnchantHighlight {
    private final String[] KEYS = {"enchantment.minecraft.thorns", "enchantment.minecraft.knockback"};

    public void register() {
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> highlight(lines));
    }

    private void highlight(List<Text> lines) {
        String[] names = new String[KEYS.length];
        for (int i = 0; i < KEYS.length; i++) names[i] = Text.translatable(KEYS[i]).getString();
        for (int i = 1; i < lines.size(); i++) {
            String plain = lines.get(i).getString().trim();
            for (String name : names) {
                if (plain.equals(name) || plain.startsWith(name + " ")) {
                    lines.set(i, Text.literal(lines.get(i).getString()).formatted(Formatting.YELLOW));
                    break;
                }
            }
        }
    }
}
