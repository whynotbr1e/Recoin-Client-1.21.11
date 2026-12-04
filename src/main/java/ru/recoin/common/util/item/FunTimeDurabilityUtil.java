package ru.recoin.common.util.item;

import lombok.experimental.UtilityClass;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@UtilityClass
public class FunTimeDurabilityUtil {
    private final Pattern ASSET_PERCENT = Pattern.compile("(?:diamond|netherite)_(\\d{1,3})$");

    public int percent(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return -1;

        EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        if (equippable != null && equippable.assetId().isPresent()) {
            String path = equippable.assetId().get().getValue().getPath();
            Matcher matcher = ASSET_PERCENT.matcher(path);
            if (matcher.find()) return MathHelper.clamp(Integer.parseInt(matcher.group(1)), 0, 100);
        }

        if (!stack.isDamageable() || stack.getMaxDamage() <= 0) return -1;
        int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamage());
        return MathHelper.clamp(Math.round(remaining * 100.0F / stack.getMaxDamage()), 0, 100);
    }

    public int color(int percent) {
        return percent > 50 ? 0xFF55FF77 : percent > 20 ? 0xFFFFB347 : 0xFFFF5555;
    }

    public ItemStack forVanillaBar(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return ItemStack.EMPTY;

        int percent = percent(stack);
        if (percent < 0 || !stack.isDamageable() || stack.getMaxDamage() <= 0) return stack;

        ItemStack copy = stack.copy();
        int remaining = Math.round(copy.getMaxDamage() * (percent / 100.0F));
        copy.setDamage(MathHelper.clamp(copy.getMaxDamage() - remaining, 0, copy.getMaxDamage()));
        return copy;
    }
}
