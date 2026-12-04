package ru.recoin.implement.features.modules.combat;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.*;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.features.modules.player.AutoExp;

import java.util.*;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AutoArmor extends Module {

    public AutoArmor() {
        super("AutoArmor", "Auto Armor", ModuleCategory.PLAYER);
        setup();
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (ru.recoin.implement.features.modules.player.AutoEC.isManagingInventory()) return;
        AutoExp autoExp = AutoExp.getInstance();
        if (autoExp != null && autoExp.isManagingArmor()) return;
        if (PlayerInventoryUtil.isServerScreen()) return;
        if (!PlayerInventoryComponent.script.isFinished()) return;
        if (PlayerInventoryComponent.isInventoryActionBusy()) return;
        List<Runnable> list = new ArrayList<>();
        for (EquipmentSlot equipment : EquipmentSlot.values()) {
            ItemStack equipStack = mc.player.getEquippedStack(equipment);
            if (equipment.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            if (equipment.equals(EquipmentSlot.CHEST) && equipStack.getItem().equals(Items.ELYTRA)) continue;

            int armorSlot = 8 - equipment.getEntitySlotId();

            Slot slot = PlayerInventoryUtil.getSlot(s -> {
                ItemStack stack = s.getStack();
                EquippableComponent component = stack.get(DataComponentTypes.EQUIPPABLE);
                return s.id != armorSlot && !isBroken(stack) && !hasCurseOfBinding(stack) && component != null && component.slot().equals(equipment);
            }, Comparator.comparingDouble(s -> calculateArmorValue(s.getStack())));

            if (slot != null && isBetter(slot.getStack(), equipStack)) {
                list.add(() -> PlayerInventoryUtil.moveItem(slot, armorSlot));
                continue;
            }

            if (isBroken(equipStack)) {
                Hud hud = Hud.getInstance();
                if (slot != null) {
                    list.add(() -> PlayerInventoryUtil.moveItem(slot, armorSlot));
                    if (hud.state && hud.notificationSettings.isSelected("Auto Armor"))
                        Notifications.getInstance().addList(Text.literal("Заменил - " + Formatting.GREEN + equipName(equipment) + Formatting.RESET + " на ").append(equipStack.getName()), 3000);
                } else if (PlayerInventoryUtil.getSlot(Items.AIR, s -> s.id >= 9) != null) {
                    list.add(() -> PlayerInventoryUtil.clickSlot(armorSlot, 0, SlotActionType.QUICK_MOVE,false));
                    if (hud.state && hud.notificationSettings.isSelected("Auto Armor"))
                        Notifications.getInstance().addList(Text.literal("Засейвил - ").append(equipStack.getName()), 3000);
                }
            }
        }
        if (!list.isEmpty()) ScreenWalkInventorySync.deltaRun(() -> {
            if (ru.recoin.implement.features.modules.player.AutoEC.isManagingInventory()) return;
            list.forEach(Runnable::run);
            PlayerInventoryUtil.updateSlots();
        });
    }

    private float calculateArmorValue(ItemStack stack) {
        Registry<Enchantment> enchantments = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        EquippableComponent component = stack.get(DataComponentTypes.EQUIPPABLE);
        AttributeModifiersComponent modifiers = stack.getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        EquipmentSlot slot = component != null ? component.slot() : EquipmentSlot.MAINHAND;

        float protection = (float) (modifiers.applyOperations(EntityAttributes.ARMOR, 0, slot)
                + modifiers.applyOperations(EntityAttributes.ARMOR_TOUGHNESS, 0, slot)
                + EnchantmentHelper.getLevel(enchantments.getEntry(Enchantments.PROTECTION.getValue()).orElseThrow(), stack));
        float unbreaking = EnchantmentHelper.getLevel(enchantments.getEntry(Enchantments.UNBREAKING.getValue()).orElseThrow(), stack);
        float mending = EnchantmentHelper.getLevel(enchantments.getEntry(Enchantments.MENDING.getValue()).orElseThrow(), stack);

        return protection + unbreaking * 0.1f + mending * 0.2f;
    }

    private boolean hasCurseOfBinding(ItemStack stack) {
        RegistryEntry<Enchantment> curseEntry = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getEntry(Enchantments.BINDING_CURSE.getValue()).orElse(null);
        if (curseEntry == null) return false;
        return EnchantmentHelper.getLevel(curseEntry, stack) > 0;
    }

    private boolean isBroken(ItemStack stack) {
        if (stack.getMaxDamage() <= 0) return false;
        return (double) stack.getDamage() / stack.getMaxDamage() > 0.98;
    }

    private boolean isBetter(ItemStack newArmor, ItemStack currentArmor) {
        if (currentArmor.isEmpty()) return true;
        if (newArmor.get(DataComponentTypes.EQUIPPABLE) == null || currentArmor.get(DataComponentTypes.EQUIPPABLE) == null)
            return false;

        return calculateArmorValue(newArmor) > calculateArmorValue(currentArmor);
    }

    private String equipName(EquipmentSlot equipmentSlot) {
        return switch (equipmentSlot) {
            case FEET -> "Ботинки";
            case LEGS -> "Поножи";
            case CHEST -> "Нагрудник";
            case HEAD -> "Шлем";
            default -> "Броня";
        };
    }
}
