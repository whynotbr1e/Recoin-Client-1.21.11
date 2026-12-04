package ru.recoin.common.util.item;

import lombok.experimental.UtilityClass;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.*;
import net.minecraft.registry.tag.ItemTags;
import ru.recoin.common.QuickImports;

@UtilityClass
public class ItemUtil implements QuickImports {

    public boolean isMeleeWeapon(ItemStack stack) {
        return stack.isIn(ItemTags.SWORDS) || stack.isIn(ItemTags.AXES) || stack.isOf(Items.MACE)
                || stack.isOf(Items.TRIDENT) || stack.contains(DataComponentTypes.PIERCING_WEAPON);
    }

    public int maxUseTick(Item item) {
        return maxUseTick(item.getDefaultStack());
    }

    public int maxUseTick(ItemStack stack) {
        return switch (stack.getUseAction()) {
            case EAT, DRINK -> 32;
            case CROSSBOW, SPEAR -> 10;
            case BOW -> 20;
            case BLOCK -> 0;
            default -> stack.getMaxUseTime(mc.player);
        };
    }

    public float getCooldownProgress(Item item) {
        ItemCooldownManager cooldownManager = mc.player.getItemCooldownManager();
        ItemStack stack = item.getDefaultStack();
        ItemCooldownManager.Entry entry = cooldownManager.entries.get(item);
        if (entry == null) {
            Object group = cooldownManager.getGroup(stack);
            entry = cooldownManager.entries.get(group);
        }
        if (entry == null) return 0;
        return Math.max(0, (entry.endTick - cooldownManager.tick) / 20F);
    }
}
