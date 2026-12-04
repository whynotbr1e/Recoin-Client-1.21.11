package ru.recoin.common.util.auction;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.Locale;

public final class AuctionListingUtil {
    private AuctionListingUtil() {}

    public static boolean isUnavailable(ItemStack stack, List<Text> tooltip) {
        if (stack.isEmpty() || stack.isOf(Items.GRAY_DYE)) return true;
        for (Text line : tooltip) {
            String value = Formatting.strip(line.getString());
            if (value == null) continue;
            value = value.toLowerCase(Locale.ROOT).replace('ё', 'е');
            if (value.contains("товар не актуален") || value.contains("причина: продано")) return true;
        }
        return false;
    }
}
