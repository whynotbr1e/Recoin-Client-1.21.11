package ru.recoin.common.util.entity;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

import java.util.List;

public final class EntityCompat {
    private EntityCompat() {
    }

    public static List<ItemStack> getArmorItems(LivingEntity entity) {
        return List.of(
                entity.getEquippedStack(EquipmentSlot.FEET),
                entity.getEquippedStack(EquipmentSlot.LEGS),
                entity.getEquippedStack(EquipmentSlot.CHEST),
                entity.getEquippedStack(EquipmentSlot.HEAD)
        );
    }

    public static List<ItemStack> getHandItems(LivingEntity entity) {
        return List.of(
                entity.getEquippedStack(EquipmentSlot.MAINHAND),
                entity.getEquippedStack(EquipmentSlot.OFFHAND)
        );
    }

    public static List<ItemStack> getEquippedItems(LivingEntity entity) {
        return List.of(
                entity.getEquippedStack(EquipmentSlot.MAINHAND),
                entity.getEquippedStack(EquipmentSlot.OFFHAND),
                entity.getEquippedStack(EquipmentSlot.FEET),
                entity.getEquippedStack(EquipmentSlot.LEGS),
                entity.getEquippedStack(EquipmentSlot.CHEST),
                entity.getEquippedStack(EquipmentSlot.HEAD)
        );
    }
}
