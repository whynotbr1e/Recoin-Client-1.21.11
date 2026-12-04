package ru.recoin.common.util.entity;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.IntPredicate;
import lombok.experimental.UtilityClass;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.EnderChestInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.BundleItem;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PickItemFromBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PickItemFromEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.BundleItemSelectedC2SPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.item.ItemUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.StablePriorityOrder;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@UtilityClass
public class PlayerInventoryUtil implements QuickImports {
    private final Map<Slot, BundleResolution> directBundleHandSessions = new IdentityHashMap<>();
    private final StablePriorityOrder<Slot> searchableOrder = new StablePriorityOrder<>(PlayerInventoryUtil::getSlotPriority);

    public void clearSearchCache() {
        searchableOrder.clear();
    }

    public void moveItem(Slot from, int to) {
        from = resolveSlot(from);
        if (from != null) moveItem(from.id, to, false, false);
    }

    public void moveItem(Slot from, int to, boolean task) {
        moveItem(from, to, task, false);
    }

    public void moveItem(Slot from, int to, boolean task, boolean updateInventory) {
        from = resolveSlot(from);
        if (from != null) moveItem(from.id, to, task, updateInventory);
    }

    public void moveItem(int from, int to, boolean task, boolean updateInventory) {
        if (from == to || from == -1) return;

        int count = mc.player.currentScreenHandler.slots.size() - 10;
        if (from >= count && count == 36) {
            if (task) PlayerInventoryComponent.addTask(() -> clickSlot(to, from - count, SlotActionType.SWAP, false));
            else clickSlot(to, from - count, SlotActionType.SWAP, false);
            return;
        }

        if (task) PlayerInventoryComponent.addTask(() -> moveItem(from, to, updateInventory));
        else moveItem(from, to, updateInventory);
    }

    public void moveItem(int from, int to, boolean updateInventory) {
        clickSlot(from, 0, SlotActionType.SWAP, false);
        clickSlot(to, 0, SlotActionType.SWAP, false);
        clickSlot(from, 0, SlotActionType.SWAP, false);
        if (updateInventory) updateSlots();
    }

    public void swapHand(Slot slot, Hand hand, boolean task) {
        swapHand(slot, hand, task,false);
    }

    public void swapHand(Slot slot, Hand hand, boolean task, boolean updateInventory) {
        if (isBundleBackedSlot(slot)) {
            Runnable bundleSwap = () -> swapBundleHandDirect(slot, hand, updateInventory);
            if (task) PlayerInventoryComponent.addTask(bundleSwap);
            else bundleSwap.run();
            return;
        }
        Slot resolved = resolveSlot(slot);
        if (resolved == null || resolved.id == -1 || (hand.equals(Hand.OFF_HAND) && !(resolved.inventory instanceof PlayerInventory || resolved.inventory instanceof EnderChestInventory))) return;
        int button = hand.equals(Hand.MAIN_HAND) ? mc.player.getInventory().getSelectedSlot() : 40;
        if (task) PlayerInventoryComponent.addTask(() -> swap(resolved, button, updateInventory));
        else swap(resolved, button, updateInventory);
    }

    private void swapBundleHandDirect(Slot slot, Hand hand, boolean updateInventory) {
        BundleResolution active = directBundleHandSessions.remove(slot);
        if (active != null) {
            returnBundleItem(active);
            return;
        }

        BundleResolution resolution = prepareBundleHandResolution(slot);
        if (resolution == null) return;
        Slot extracted = extractBundleItem(resolution);
        if (extracted == null) return;
        directBundleHandSessions.put(slot, resolution);
    }

    public void swap(Slot slot, int button, boolean updateInventory) {
        slot = resolveSlot(slot);
        if (slot == null) return;
        clickSlot(slot, button, SlotActionType.SWAP, false);
        if (updateInventory) PlayerInventoryUtil.updateSlots();
    }

    public boolean matchesSwapStack(ItemStack current, ItemStack expected) {
        if (current.isEmpty() || expected.isEmpty()) return current.isEmpty() && expected.isEmpty();
        if (ItemStack.areItemsAndComponentsEqual(current, expected)) return true;
        if (!current.isOf(expected.getItem())) return false;
        ItemStack currentCopy = current.copy();
        ItemStack expectedCopy = expected.copy();
        currentCopy.remove(DataComponentTypes.DAMAGE);
        expectedCopy.remove(DataComponentTypes.DAMAGE);
        return ItemStack.areItemsAndComponentsEqual(currentCopy, expectedCopy);
    }

    public void swapAndUse(Slot slot, String text, boolean task) {
        if (slot == null) {
            Notifications.getInstance().addList(Formatting.RED + text + Formatting.RESET + " - РЅРµ РЅР°Р№РґРµРЅ!", 3000);
            return;
        }
        if (task) PlayerInventoryComponent.addTask(() -> swapAndUse(slot, AngleUtil.cameraAngle()));
        else swapAndUse(slot, AngleUtil.cameraAngle());
    }

    public void swapAndUse(Item item) {
        swapAndUse(item, AngleUtil.cameraAngle(), true);
    }

    public void swapAndUse(Item item, Angle angle, boolean task) {
        float cooldownProgress = ItemUtil.getCooldownProgress(item);

        if (cooldownProgress > 0) {
            String time = formatCooldownTime(cooldownProgress);
            Notifications.getInstance().addList(Formatting.RED + item.getName().getString() + Formatting.RESET + " - РІ РєРґ РµС‰Рµ " + time, 2000);
            return;
        }

        Slot slot = getSlot(item);
        if (slot == null) {
            Notifications.getInstance().addList(Formatting.RED + item.getName().getString() + Formatting.RESET + " - РЅРµ РЅР°Р№РґРµРЅ!", 2000);
            return;
        }

        if (task) PlayerInventoryComponent.addTask(() -> swapAndUse(slot, angle));
        else swapAndUse(slot, angle);
    }

    public void swapAndUse(Slot slot, Angle angle) {
        swapHand(slot, Hand.MAIN_HAND, false);
        PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND, angle);
        swapHand(slot, Hand.MAIN_HAND, false,true);
    }

    private final Map<Item, Long> lastCooldownNotify = new HashMap<>();
    private final Map<String, Long> lastUseFailNotify = new HashMap<>();

    public boolean notifyCooldown(Item item, String displayName) {
        return notifyCooldown(item, displayName, false);
    }

    public boolean notifyCooldown(Item item, String displayName, boolean throttle) {
        if (item == null) return false;
        return notifyCooldown(item.getDefaultStack(), displayName, throttle);
    }

    public boolean notifyCooldown(ItemStack stack, String displayName) {
        return notifyCooldown(stack, displayName, false);
    }

    public boolean isCoolingDown(ItemStack stack) {
        if (mc.player == null || stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        return ItemUtil.getCooldownProgress(item) > 0
                || mc.player.getItemCooldownManager().isCoolingDown(stack)
                || mc.player.getItemCooldownManager().isCoolingDown(item.getDefaultStack());
    }

    public boolean notifyCooldown(ItemStack stack, String displayName, boolean throttle) {
        if (!isCoolingDown(stack)) {
            return false;
        }
        Item item = stack.getItem();
        float cooldownProgress = ItemUtil.getCooldownProgress(item);

        Hud hud = Hud.getInstance();
        if (hud != null && hud.state && hud.notificationSettings.isSelected("Item Cooldown")) {
            long now = System.currentTimeMillis();
            if (!throttle || now - lastCooldownNotify.getOrDefault(item, 0L) >= 1000L) {
                lastCooldownNotify.put(item, now);
                String time = formatCooldownTime(cooldownProgress > 0 ? cooldownProgress : 1.0F);
                Notifications.getInstance().addList(Text.literal(formatCooldownName(displayName) + " находится в кулдауне " + time), 2000, stack);
            }
        }
        return true;
    }

    public void notifyUseFail(Item item, String displayName, String reason) {
        notifyUseFail(item, displayName, reason, false);
    }

    public void notifyUseFail(Item item, String displayName, String reason, boolean throttle) {
        notifyUseFail(item == null ? ItemStack.EMPTY : item.getDefaultStack(), displayName, reason, throttle);
    }

    public void notifyUseFail(ItemStack stack, String displayName, String reason) {
        notifyUseFail(stack, displayName, reason, false);
    }

    public void notifyUseFail(ItemStack stack, String displayName, String reason, boolean throttle) {
        if (mc.player == null || reason == null) return;
        Hud hud = Hud.getInstance();
        if (hud == null || !hud.state || !hud.notificationSettings.isSelected("Item Cooldown")) return;
        String name = displayName != null ? formatCooldownName(displayName)
                : stack != null && !stack.isEmpty() ? stack.getName().getString() : "Предмет";
        String key = name + "|" + reason;
        long now = System.currentTimeMillis();
        if (throttle && now - lastUseFailNotify.getOrDefault(key, 0L) < 1000L) return;
        lastUseFailNotify.put(key, now);
        Text text = Text.literal(name + Formatting.RED + " — " + reason);
        if (stack != null && !stack.isEmpty()) Notifications.getInstance().addList(text, 2000, stack);
        else Notifications.getInstance().addList(text, 2000);
    }

    private String formatCooldownTime(float seconds) {
        float rounded = Math.round(seconds * 10.0F) / 10.0F;
        if (Math.abs(rounded - Math.round(rounded)) < 0.001F) {
            return Math.round(rounded) + "с";
        }
        return String.format(java.util.Locale.ROOT, "%.1f", rounded) + "с";
    }

    private String formatCooldownName(String displayName) {
        return switch (displayName) {
            case "Trap" -> "Трапка";
            case "Default Trap" -> "Обычная трапка";
            case "Explosive Trap" -> "Взрывная трапка";
            case "Plast" -> "Пласт";
            case "Trap+Plast" -> "Трапка + пласт";
            case "Disorientation" -> "Дезориентация";
            case "Clear Dust" -> "Явная пыль";
            case "Fire Charge" -> "Огненный шар";
            case "SnowBall" -> "Снежок";
            case "Stun" -> "Стан";
            case "Explosive Thing" -> "Взрывчатка";
            case "Gods Aura" -> "Божья аура";
            case "Anti Fly" -> "Анти флай";
            case "Experience Scroll" -> "Свиток опыта";
            case "AutoDebuff" -> "Авто дебафф";
            case "Ender Pearl" -> "Эндер-жемчуг";
            case "EXP Bottle" -> "Пузырёк опыта";
            case "Wind Charge" -> "Ветровой заряд";
            default -> displayName;
        };
    }

    public void updateSlots() {
    }

    public void closeScreen(boolean packet) {
        if (packet) mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.currentScreenHandler.syncId));
        else mc.player.closeHandledScreen();
    }

    public void clickSlot(Slot slot, int button, SlotActionType clickType, boolean silent) {
        Slot resolved = resolveSlot(slot);
        if (resolved != null) clickSlot(resolved.id, button, clickType, silent);
    }

    public void clickSlot(int slotId, int buttonId, SlotActionType clickType, boolean silent) {
        if (mc.player == null) return;
        clickSlot(mc.player.currentScreenHandler.syncId, slotId, buttonId, clickType, silent);
    }

    public void clickSlot(int windowId, int slotId, int buttonId, SlotActionType clickType, boolean silent) {
        if (mc.player == null || mc.interactionManager == null
                || mc.player.currentScreenHandler.syncId != windowId
                || slotId >= mc.player.currentScreenHandler.slots.size()) return;
        mc.interactionManager.clickSlot(windowId, slotId, buttonId, clickType, mc.player);
        if (silent) mc.player.currentScreenHandler.onSlotClick(slotId, buttonId, clickType, mc.player);
    }

    public Slot getSlot(Item item) {
        return item == null ? null : findSearchableSlot(item, null, null);
    }

    public Slot getSlot(Item item, Predicate<Slot> filter) {
        Objects.requireNonNull(filter);
        return item == null ? null : findSearchableSlot(item, filter, null);
    }

    public Slot getSlot(Predicate<Slot> filter) {
        return findSearchableSlot(null, Objects.requireNonNull(filter), null);
    }

    public Slot getSlot(Predicate<Slot> filter, Comparator<Slot> comparator) {
        return findSearchableSlot(null, Objects.requireNonNull(filter), Objects.requireNonNull(comparator));
    }

    public Slot getSlot(Item item, Comparator<Slot> comparator, Predicate<Slot> filter) {
        Objects.requireNonNull(filter);
        Objects.requireNonNull(comparator);
        return item == null ? null : findSearchableSlot(item, filter, comparator);
    }

    public Slot getFoodMaxSaturationSlot() {
        return getSlot(s -> s.getStack().get(DataComponentTypes.FOOD) != null && !s.getStack().get(DataComponentTypes.FOOD).canAlwaysEat(),
                Comparator.comparingDouble(s -> s.getStack().get(DataComponentTypes.FOOD).saturation()));
    }

    public Slot getSlot(List<Item> item) {
        return getSlot(s -> item.contains(s.getStack().getItem()));
    }

    public Slot getPotion(RegistryEntry<StatusEffect> effect) {
        return getSlot(s -> {
            PotionContentsComponent component = s.getStack().get(DataComponentTypes.POTION_CONTENTS);
            if (component == null) return false;
            for (var entry : component.getEffects()) if (entry.getEffectType().equals(effect)) return true;
            return false;
        });
    }

    public Slot getPotionFromCategory(StatusEffectCategory category) {
        return getSlot(s -> {
            ItemStack stack = s.getStack();
            PotionContentsComponent component = stack.get(DataComponentTypes.POTION_CONTENTS);
            if (!stack.getItem().equals(Items.SPLASH_POTION) || component == null) return false;
            StatusEffectCategory category2 = category.equals(StatusEffectCategory.BENEFICIAL) ? StatusEffectCategory.HARMFUL : StatusEffectCategory.BENEFICIAL;
            long effects = 0;
            long effects2 = 0;
            for (var entry : component.getEffects()) {
                StatusEffectCategory effectCategory = entry.getEffectType().value().getCategory();
                if (effectCategory.equals(category)) effects++;
                if (effectCategory.equals(category2)) effects2++;
            }
            return effects >= effects2;
        });
    }

    public int getInventoryCount(Item item) {
        PlayerInventory inventory = Objects.requireNonNull(mc.player).getInventory();
        int count = 0;
        for (int i = 0; i < 45; i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.getItem().equals(item)) count += stack.getCount();
        }
        return count;
    }

    public int getHotbarItems(List<Item> items) {
        return IntStream.range(0, 9).filter(i -> items.contains(mc.player.getInventory().getStack(i).getItem())).findFirst().orElse(-1);
    }

    public int getHotbarSlotId(IntPredicate filter) {
        return IntStream.range(0, 9).filter(filter).findFirst().orElse(-1);
    }

    public int getCount(Predicate<Slot> filter) {
        Objects.requireNonNull(filter);
        ScreenHandler handler = mc.player.currentScreenHandler;
        List<Slot> direct = searchableOrder.get(handler, handler.slots);
        int count = 0;
        for (int i = 0; i < direct.size(); i++) {
            Slot slot = direct.get(i);
            if (filter.test(slot)) count += slot.getStack().getCount();
        }
        for (int i = 0; i < handler.slots.size(); i++) {
            Slot container = handler.slots.get(i);
            BundleContentsComponent contents = container.getStack().get(DataComponentTypes.BUNDLE_CONTENTS);
            if (contents == null || contents.isEmpty()) continue;
            for (int index = 0; index < contents.size(); index++) {
                Slot slot = new BundleBackedSlot(container, index, contents.get(index).copy());
                if (filter.test(slot)) count += slot.getStack().getCount();
            }
        }
        return count;
    }

    public Slot mainHandSlot() {
        if (mc.player == null) return null;
        return slots().filter(slot -> slot.inventory == mc.player.getInventory()
                && slot.getIndex() == mc.player.getInventory().getSelectedSlot()).findFirst().orElse(null);
    }

    public boolean isServerScreen() {
        return mc.player.currentScreenHandler.slots.size() != 46;
    }

    public Stream<Slot> slots(){
        return mc.player.currentScreenHandler.slots.stream();
    }

    private int getSlotPriority(Slot slot) {
        if (slot instanceof BundleBackedSlot) return 100;
        if (slot.inventory instanceof PlayerInventory) {
            int index = slot.getIndex();
            if (index >= 0 && index < 9) return 0;
            if (index == 40) return 1;
            if (index >= 9 && index < 36) return 2;
            return 3;
        }
        return 50;
    }

    private Slot findSearchableSlot(Item item, Predicate<Slot> filter, Comparator<Slot> comparator) {
        ScreenHandler handler = mc.player.currentScreenHandler;
        List<Slot> direct = searchableOrder.get(handler, handler.slots);
        Slot best = null;
        for (int i = 0; i < direct.size(); i++) {
            Slot slot = direct.get(i);
            if (item != null && !slot.getStack().getItem().equals(item) || filter != null && !filter.test(slot)) continue;
            if (comparator == null) return slot;
            if (best == null || comparator.compare(best, slot) < 0) best = slot;
        }
        for (int i = 0; i < handler.slots.size(); i++) {
            Slot container = handler.slots.get(i);
            BundleContentsComponent contents = container.getStack().get(DataComponentTypes.BUNDLE_CONTENTS);
            if (contents == null || contents.isEmpty()) continue;
            for (int index = 0; index < contents.size(); index++) {
                ItemStack stack = contents.get(index);
                if (item != null && !stack.getItem().equals(item)) continue;
                Slot slot = new BundleBackedSlot(container, index, stack.copy());
                if (filter != null && !filter.test(slot)) continue;
                if (comparator == null) return slot;
                if (best == null || comparator.compare(best, slot) < 0) best = slot;
            }
        }
        return best;
    }

    public Slot resolveSlot(Slot slot) {
        if (slot == null || mc.player == null || mc.interactionManager == null) return null;
        if (!(slot instanceof BundleBackedSlot bundled)) {
            return slots().filter(current -> current.inventory == slot.inventory
                    && current.getIndex() == slot.getIndex()).findFirst().orElse(null);
        }
        if (bundled.resolvedSlot != null) return bundled.resolvedSlot;
        BundleResolution resolution = prepareBundleResolution(slot);
        if (resolution == null) return null;
        Slot destination = extractBundleItem(resolution);
        if (destination == null) return null;
        bundled.resolvedSlot = destination;
        return destination;
    }

    public boolean isBundleBackedSlot(Slot slot) {
        return slot instanceof BundleBackedSlot;
    }

    public Slot bundleContainer(Slot slot) {
        return slot instanceof BundleBackedSlot bundled ? bundled.container : null;
    }

    public int bundleIndex(Slot slot) {
        return slot instanceof BundleBackedSlot bundled ? bundled.bundleIndex : -1;
    }

    public BundleResolution prepareBundleResolution(Slot slot) {
        if (!(slot instanceof BundleBackedSlot bundled) || mc.player == null || mc.interactionManager == null) {
            return null;
        }

        List<Slot> allCandidates = slots()
                .filter(candidate -> candidate.inventory instanceof PlayerInventory)
                .filter(candidate -> candidate.id != bundled.container.id)
                .filter(candidate -> candidate.getIndex() >= 0 && candidate.getIndex() < 36)
                .toList();

        Slot destination = allCandidates.stream()
                .filter(candidate -> !candidate.hasStack() || candidate.getStack().isEmpty())
                .sorted(Comparator.comparingInt(candidate ->
                        candidate.getIndex() >= 9 && candidate.getIndex() < 36 ? 0 : 1))
                .findFirst().orElse(null);

        if (destination == null) {
            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            destination = allCandidates.stream()
                    .filter(candidate -> candidate.getIndex() == selectedSlot)
                    .filter(candidate -> canBufferInBundle(bundled, candidate.getStack()))
                    .findFirst().orElse(null);
        }

        if (destination == null) {
            destination = allCandidates.stream()
                    .filter(candidate -> candidate.getStack().get(DataComponentTypes.BUNDLE_CONTENTS) == null)
                    .filter(candidate -> canBufferInBundle(bundled, candidate.getStack()))
                    .findFirst().orElse(null);
        }

        if (destination == null) return null;

        return new BundleResolution(bundled.container, destination, bundled.bundleIndex,
                bundled.bundledStack.copy(),
                destination.hasStack() ? destination.getStack().copy() : ItemStack.EMPTY);
    }

    private boolean canBufferInBundle(BundleBackedSlot bundled, ItemStack displacedStack) {
        if (displacedStack.isEmpty()) return true;
        BundleContentsComponent contents = bundled.container.getStack().get(DataComponentTypes.BUNDLE_CONTENTS);
        if (contents == null || bundled.bundleIndex < 0 || bundled.bundleIndex >= contents.size()) return false;

        BundleContentsComponent.Builder builder = new BundleContentsComponent.Builder(contents);
        builder.setSelectedStackIndex(bundled.bundleIndex);
        if (builder.removeSelected() == null) return false;

        ItemStack copy = displacedStack.copy();
        return builder.add(copy) == displacedStack.getCount();
    }

    public BundleResolution prepareBundleHandResolution(Slot slot) {
        if (!(slot instanceof BundleBackedSlot bundled)
                || mc.player == null
                || mc.interactionManager == null) {
            return null;
        }

        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        if (bundled.container.inventory == mc.player.getInventory()
                && bundled.container.getIndex() == selectedSlot) {
            Slot buffer = slots()
                    .filter(candidate -> candidate.inventory instanceof PlayerInventory)
                    .filter(candidate -> candidate.getIndex() >= 0 && candidate.getIndex() < 36)
                    .filter(candidate -> candidate.getIndex() != selectedSlot)
                    .filter(candidate -> candidate.getStack().get(DataComponentTypes.BUNDLE_CONTENTS) == null)
                    .sorted(Comparator.comparingInt(candidate -> candidate.hasStack() ? 1 : 0))
                    .findFirst().orElse(null);
            if (buffer == null) return null;

            return new BundleResolution(
                    bundled.container,
                    bundled.container,
                    bundled.bundleIndex,
                    bundled.bundledStack.copy(),
                    buffer.getStack().copy(),
                    buffer
            );
        }

        Slot destination = slots()
                .filter(candidate -> candidate.inventory instanceof PlayerInventory)
                .filter(candidate -> candidate.id != bundled.container.id)
                .filter(candidate -> candidate.getIndex() == selectedSlot)
                .findFirst()
                .orElse(null);

        if (destination == null) {
            return prepareBundleResolution(slot);
        }

        return new BundleResolution(
                bundled.container,
                destination,
                bundled.bundleIndex,
                bundled.bundledStack.copy(),
                destination.hasStack() ? destination.getStack().copy() : ItemStack.EMPTY,
                null
        );
    }

    public Slot extractBundleItem(BundleResolution resolution) {
        if (resolution == null || mc.player == null || mc.interactionManager == null) return null;
        ItemStack bundleStack = resolution.container().getStack();
        if (!(bundleStack.getItem() instanceof BundleItem)) return null;

        int syncId = mc.player.playerScreenHandler.syncId;
        int bundleSlotId = resolution.container().id;
        int destSlotId = resolution.destination().id;

        BundleItem.setSelectedStackIndex(bundleStack, resolution.bundleIndex());
        mc.player.networkHandler.sendPacket(new BundleItemSelectedC2SPacket(bundleSlotId, resolution.bundleIndex()));

        mc.interactionManager.clickSlot(syncId, bundleSlotId, 1, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, destSlotId, 0, SlotActionType.PICKUP, mc.player);
        if (!mc.player.playerScreenHandler.getCursorStack().isEmpty()) {
            mc.interactionManager.clickSlot(syncId, bundleSlotId, 0, SlotActionType.PICKUP, mc.player);
        }
        return resolution.destinationHasTarget()
                && mc.player.playerScreenHandler.getCursorStack().isEmpty()
                ? resolution.destination()
                : null;
    }

    public void returnBundleItem(BundleResolution resolution) {
        if (resolution == null || mc.player == null || mc.interactionManager == null) return;
        ItemStack bundleStack = resolution.container().getStack();
        if (!(bundleStack.getItem() instanceof BundleItem)) return;

        int syncId = mc.player.playerScreenHandler.syncId;
        int bundleSlotId = resolution.container().id;
        int destSlotId = resolution.destination().id;
        Slot destination = resolution.destination();

        if (destination.hasStack() && !destination.getStack().isEmpty()) {
            mc.interactionManager.clickSlot(syncId, destSlotId, 0, SlotActionType.PICKUP, mc.player);
            mc.interactionManager.clickSlot(syncId, bundleSlotId, 0, SlotActionType.PICKUP, mc.player);
        }

        if (resolution.occupiedBuffer()) {
            BundleContentsComponent contents = bundleStack.get(DataComponentTypes.BUNDLE_CONTENTS);
            if (contents != null) {
                for (int index = 0; index < contents.size(); index++) {
                    ItemStack bundled = contents.get(index);
                    if (ItemStack.areItemsAndComponentsEqual(bundled, resolution.displacedStack)
                            && bundled.getCount() == resolution.displacedStack.getCount()) {
                        BundleItem.setSelectedStackIndex(bundleStack, index);
                        mc.player.networkHandler.sendPacket(new BundleItemSelectedC2SPacket(bundleSlotId, index));
                        break;
                    }
                }
            }
            mc.interactionManager.clickSlot(syncId, bundleSlotId, 1, SlotActionType.PICKUP, mc.player);
            mc.interactionManager.clickSlot(syncId, destSlotId, 0, SlotActionType.PICKUP, mc.player);
        }

        if (!mc.player.playerScreenHandler.getCursorStack().isEmpty()) {
            mc.interactionManager.clickSlot(syncId, bundleSlotId, 0, SlotActionType.PICKUP, mc.player);
        }
    }

    public Slot extractBundleItemToHand(BundleResolution resolution) {
        if (resolution == null || mc.player == null || mc.interactionManager == null) return null;
        if (!mc.player.playerScreenHandler.getCursorStack().isEmpty()) return null;

        if (resolution.handBuffer != null && !resolution.movedToHandBuffer) {
            Slot source = resolution.container;
            Slot buffer = resolution.handBuffer;
            if (!(source.getStack().getItem() instanceof BundleItem)
                    || !bundleEntryMatches(source.getStack(), resolution)) return null;

            int syncId = mc.player.playerScreenHandler.syncId;
            mc.interactionManager.clickSlot(syncId, source.id, 0, SlotActionType.PICKUP, mc.player);
            mc.interactionManager.clickSlot(syncId, buffer.id, 0, SlotActionType.PICKUP, mc.player);
            mc.interactionManager.clickSlot(syncId, source.id, 0, SlotActionType.PICKUP, mc.player);
            if (!mc.player.playerScreenHandler.getCursorStack().isEmpty()
                    || !(buffer.getStack().getItem() instanceof BundleItem)) {
                return null;
            }
            resolution.movedToHandBuffer = true;
        }

        ItemStack bundleStack = resolution.container().getStack();
        if (!(bundleStack.getItem() instanceof BundleItem)
                || !bundleEntryMatches(bundleStack, resolution)) return null;

        int syncId = mc.player.playerScreenHandler.syncId;
        int bundleSlotId = resolution.container().id;
        int destSlotId = resolution.destination().id;

        BundleItem.setSelectedStackIndex(bundleStack, resolution.bundleIndex());
        mc.player.networkHandler.sendPacket(new BundleItemSelectedC2SPacket(bundleSlotId, resolution.bundleIndex()));
        mc.interactionManager.clickSlot(syncId, bundleSlotId, 1, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, destSlotId, 0, SlotActionType.PICKUP, mc.player);

        return resolution.destinationHasTarget() ? resolution.destination() : null;
    }

    private boolean bundleEntryMatches(ItemStack bundleStack, BundleResolution resolution) {
        BundleContentsComponent contents = bundleStack.get(DataComponentTypes.BUNDLE_CONTENTS);
        if (contents == null || resolution.bundleIndex() < 0 || resolution.bundleIndex() >= contents.size()) {
            return false;
        }
        ItemStack current = contents.get(resolution.bundleIndex());
        return current.getCount() == resolution.targetStack().getCount()
                && ItemStack.areItemsAndComponentsEqual(current, resolution.targetStack());
    }

    public void returnBundleItemFromHand(BundleResolution resolution) {
        if (resolution == null || mc.player == null || mc.interactionManager == null) return;
        ItemStack bundleStack = resolution.container().getStack();
        if (!(bundleStack.getItem() instanceof BundleItem)) return;

        int syncId = mc.player.playerScreenHandler.syncId;
        int bundleSlotId = resolution.container().id;
        int destSlotId = resolution.destination().id;

        if (!mc.player.playerScreenHandler.getCursorStack().isEmpty()) {
            mc.interactionManager.clickSlot(syncId, destSlotId, 0, SlotActionType.PICKUP, mc.player);
        } else if (resolution.destination().hasStack()) {
            mc.interactionManager.clickSlot(syncId, destSlotId, 0, SlotActionType.PICKUP, mc.player);
        }

        if (!mc.player.playerScreenHandler.getCursorStack().isEmpty()) {
            mc.interactionManager.clickSlot(syncId, bundleSlotId, 0, SlotActionType.PICKUP, mc.player);
        }

        restoreBundleHandSource(resolution);
    }

    public void restoreBundleHandSource(BundleResolution resolution) {
        if (resolution == null || !resolution.movedToHandBuffer || mc.player == null
                || mc.interactionManager == null
                || !mc.player.playerScreenHandler.getCursorStack().isEmpty()) return;

        Slot buffer = resolution.container();
        Slot source = resolution.container;
        if (!(buffer.getStack().getItem() instanceof BundleItem)) return;

        int syncId = mc.player.playerScreenHandler.syncId;
        mc.interactionManager.clickSlot(syncId, buffer.id, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, source.id, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, buffer.id, 0, SlotActionType.PICKUP, mc.player);
        if (mc.player.playerScreenHandler.getCursorStack().isEmpty()
                && source.getStack().getItem() instanceof BundleItem) {
            resolution.movedToHandBuffer = false;
        }
    }

    public static final class BundleResolution {
        private final Slot container;
        private final Slot destination;
        private final int bundleIndex;
        private final ItemStack targetStack;
        private final ItemStack displacedStack;
        private final Slot handBuffer;
        private boolean movedToHandBuffer;

        private BundleResolution(Slot container, Slot destination, int bundleIndex,
                                 ItemStack targetStack, ItemStack displacedStack) {
            this(container, destination, bundleIndex, targetStack, displacedStack, null);
        }

        private BundleResolution(Slot container, Slot destination, int bundleIndex,
                                 ItemStack targetStack, ItemStack displacedStack, Slot handBuffer) {
            this.container = container;
            this.destination = destination;
            this.bundleIndex = bundleIndex;
            this.targetStack = targetStack;
            this.displacedStack = displacedStack;
            this.handBuffer = handBuffer;
        }

        public Slot container() { return movedToHandBuffer ? handBuffer : container; }
        public Slot destination() { return destination; }
        public int bundleIndex() { return bundleIndex; }
        public ItemStack targetStack() { return targetStack; }
        public boolean occupiedBuffer() { return !displacedStack.isEmpty(); }
        public Slot sourceSlot() { return container; }
        public Slot handBuffer() { return handBuffer; }
        public boolean needsHandBufferMove() { return handBuffer != null && !movedToHandBuffer; }
        public boolean isMovedToHandBuffer() { return movedToHandBuffer; }
        public void setMovedToHandBuffer(boolean moved) { movedToHandBuffer = moved; }

        private boolean containerHasBundle() {
            return container.getStack().getItem() instanceof BundleItem;
        }

        private boolean destinationHasTarget() {
            ItemStack current = destination.getStack();
            return !current.isEmpty() && ItemStack.areItemsAndComponentsEqual(current, targetStack);
        }

        public boolean isReturnComplete() {
            if (!occupiedBuffer()) return !destination.hasStack();
            ItemStack current = destination.getStack();
            return !current.isEmpty()
                    && ItemStack.areItemsAndComponentsEqual(current, displacedStack)
                    && current.getCount() == displacedStack.getCount();
        }
    }

    private static final class BundleBackedSlot extends Slot {
        private final Slot container;
        private final int bundleIndex;
        private final ItemStack bundledStack;
        private Slot resolvedSlot;

        private BundleBackedSlot(Slot container, int bundleIndex, ItemStack bundledStack) {
            super(container.inventory, container.getIndex(), container.x, container.y);
            this.container = container;
            this.bundleIndex = bundleIndex;
            this.bundledStack = bundledStack;
            this.id = container.id;
        }

        @Override
        public ItemStack getStack() {
            return bundledStack;
        }

        @Override
        public boolean hasStack() {
            return !bundledStack.isEmpty();
        }
    }
}
