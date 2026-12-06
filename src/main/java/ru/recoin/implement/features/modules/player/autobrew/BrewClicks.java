package ru.recoin.implement.features.modules.player.autobrew;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.BrewingStandScreenHandler;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

public class BrewClicks {
    private static final String STUCK = "Предмет застрял в курсоре, освободи слот инвентаря";

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final LongSupplier stallTimeout;
    private Job job;

    public BrewClicks() {
        stallTimeout = () -> 1500L;
    }

    BrewClicks(BrewTimings timings) {
        stallTimeout = () -> Math.max(timings.responseTimeout(), timings.transfer.getInt() * 2L);
    }

    public boolean jobActive() {
        return job != null;
    }

    public void resetJob() {
        job = null;
    }

    public boolean carrying() {
        return mc.player != null && !mc.player.currentScreenHandler.getCursorStack().isEmpty();
    }

    private void click(int syncId, int slot, int button, SlotActionType type) {
        mc.interactionManager.clickSlot(syncId, slot, button, type, mc.player);
    }

    public static boolean canMerge(Slot slot, ItemStack stack) {
        if (!slot.hasStack() || !slot.canInsert(stack)) return false;
        ItemStack current = slot.getStack();
        if (!ItemStack.areItemsAndComponentsEqual(current, stack)) return false;
        return current.getCount() < Math.min(slot.getMaxItemCount(), current.getMaxCount());
    }

    public static int findSlotFor(ScreenHandler handler, PlayerInventory inventory, ItemStack stack) {
        int merge = -1;
        for (Slot slot : handler.slots) {
            if (slot.inventory != inventory) continue;
            if (slot.getStack().isEmpty() && slot.canInsert(stack)) return slot.id;
            if (merge == -1 && canMerge(slot, stack)) merge = slot.id;
        }
        return merge;
    }

    public static boolean hasRoom(ScreenHandler handler, PlayerInventory inventory, ItemStack stack) {
        if (handler == null || inventory == null || stack == null || stack.isEmpty()) return false;
        int left = stack.getCount();
        for (Slot slot : handler.slots) {
            if (slot.inventory != inventory) continue;
            ItemStack current = slot.getStack();
            if (current.isEmpty() || !ItemStack.areItemsAndComponentsEqual(current, stack)) continue;
            int space = Math.max(0, Math.min(slot.getMaxItemCount(), current.getMaxCount()) - current.getCount());
            if (space <= 0) continue;
            left -= space;
            if (left <= 0) return true;
        }
        int max = stack.getMaxCount();
        for (Slot slot : handler.slots) {
            if (slot.inventory != inventory || !slot.getStack().isEmpty() || !slot.canInsert(stack)) continue;
            left -= Math.min(max, slot.getMaxItemCount());
            if (left <= 0) return true;
        }
        return false;
    }

    public static int firstSlot(ScreenHandler handler, PlayerInventory inventory, Predicate<ItemStack> filter) {
        for (Slot slot : handler.slots) {
            if (slot.inventory == inventory && filter.test(slot.getStack())) return slot.id;
        }
        return -1;
    }

    private static int smallestSlot(ScreenHandler handler, PlayerInventory inventory, Predicate<ItemStack> filter) {
        int best = -1;
        int count = Integer.MAX_VALUE;
        for (Slot slot : handler.slots) {
            if (slot.inventory != inventory || !filter.test(slot.getStack())) continue;
            int amount = slot.getStack().getCount();
            if (amount >= count) continue;
            count = amount;
            best = slot.id;
        }
        return best;
    }

    private static int largestSlot(ScreenHandler handler, PlayerInventory inventory, Predicate<ItemStack> filter) {
        int best = -1;
        int count = -1;
        for (Slot slot : handler.slots) {
            if (slot.inventory != inventory || !filter.test(slot.getStack())) continue;
            int amount = slot.getStack().getCount();
            if (amount <= count) continue;
            count = amount;
            best = slot.id;
        }
        return best;
    }

    private static int total(ScreenHandler handler, PlayerInventory inventory, Predicate<ItemStack> filter) {
        int sum = 0;
        for (Slot slot : handler.slots) {
            if (slot.inventory == inventory && filter.test(slot.getStack())) sum += slot.getStack().getCount();
        }
        return sum;
    }

    private static int stacks(ScreenHandler handler, PlayerInventory inventory, Predicate<ItemStack> filter) {
        int sum = 0;
        for (Slot slot : handler.slots) {
            if (slot.inventory == inventory && filter.test(slot.getStack())) sum++;
        }
        return sum;
    }

    private static int partialStacks(ScreenHandler handler, PlayerInventory inventory, Predicate<ItemStack> filter, int max) {
        int sum = 0;
        for (Slot slot : handler.slots) {
            if (slot.inventory == inventory && filter.test(slot.getStack()) && slot.getStack().getCount() < max) sum++;
        }
        return sum;
    }

    public static int hotbarSlot(PlayerInventory inventory, Predicate<ItemStack> filter) {
        for (int i = 0; i < 9; i++) {
            if (filter.test(inventory.getStack(i))) return i;
        }
        return -1;
    }

    private static int emptyHotbar(PlayerInventory inventory) {
        for (int i = 0; i < 9; i++) {
            if (inventory.getStack(i).isEmpty()) return i;
        }
        return -1;
    }

    private static int containerSize(ScreenHandler handler) {
        return Math.max(0, handler.slots.size() - 9);
    }

    public boolean dropCarried(BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
        if (mc.player == null || mc.interactionManager == null) return false;
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (handler == null) return false;
        ItemStack carried = handler.getCursorStack();
        if (carried.isEmpty()) return false;
        int slot = findSlotFor(handler, mc.player.getInventory(), carried);
        if (slot == -1) {
            error.accept(STUCK);
            return true;
        }
        if (!gate.getAsBoolean()) return true;
        click(handler.syncId, slot, 0, SlotActionType.PICKUP);
        timer.reset();
        return true;
    }

    public void returnCursor() {
        if (mc.player == null || mc.interactionManager == null) return;
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (handler == null || handler.getCursorStack().isEmpty()) return;
        int slot = findSlotFor(handler, mc.player.getInventory(), handler.getCursorStack());
        if (slot != -1) click(handler.syncId, slot, 0, SlotActionType.PICKUP);
    }

    public boolean runJob(BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
        if (job == null) return false;
        return job.tick(timer, gate, error);
    }

    private boolean quickMoveIf(ScreenHandler handler, int slot, Predicate<ItemStack> filter, BrewTimer timer) {
        ItemStack stack = handler.getSlot(slot).getStack();
        if (stack.isEmpty() || !filter.test(stack)) return false;
        ItemStack before = stack.copy();
        click(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE);
        ItemStack after = handler.getSlot(slot).getStack();
        boolean moved = after.isEmpty() || !ItemStack.areItemsAndComponentsEqual(after, before) || after.getCount() != before.getCount();
        if (moved) timer.reset();
        return moved;
    }

    public boolean quickMoveMatching(BrewingStandScreenHandler handler, BrewTimer timer, Predicate<ItemStack> filter, int... slots) {
        for (int slot : slots) {
            if (quickMoveIf(handler, slot, filter, timer)) return true;
        }
        return false;
    }

    public boolean quickMove(ScreenHandler handler, int slot, BrewTimer timer) {
        return quickMoveIf(handler, slot, stack -> !stack.isEmpty(), timer);
    }

    public boolean takeFinished(BrewingStandScreenHandler handler, BrewRecipe recipe, BrewTimer timer) {
        for (int i = 0; i < 3; i++) {
            if (quickMoveIf(handler, i, stack -> BrewLogic.isFinal(stack, recipe), timer)) return true;
        }
        return false;
    }

    public boolean takeCraftResult(CraftingScreenHandler handler, Item item, BrewTimer timer) {
        return quickMoveIf(handler, 0, stack -> stack.getItem() == item, timer);
    }

    public void pullToHotbar(Predicate<ItemStack> filter, BrewTimer timer) {
        int slot = smallestSlot(mc.player.playerScreenHandler, mc.player.getInventory(), filter);
        if (slot == -1) return;
        int hotbar = emptyHotbar(mc.player.getInventory());
        if (hotbar == -1) hotbar = mc.player.getInventory().getSelectedSlot();
        click(mc.player.playerScreenHandler.syncId, slot, hotbar, SlotActionType.SWAP);
        timer.reset();
    }

    private boolean swapFromHotbar(int target, Predicate<ItemStack> filter, BrewTimer timer) {
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (handler == null || !handler.getSlot(target).getStack().isEmpty()) return false;
        int source = smallestSlot(handler, mc.player.getInventory(), filter);
        if (source == -1) return false;
        int hotbarStart = containerSize(handler);
        if (source >= hotbarStart) {
            int button = source - hotbarStart;
            ItemStack before = handler.getSlot(target).getStack().copy();
            click(handler.syncId, target, button, SlotActionType.SWAP);
            ItemStack after = handler.getSlot(target).getStack();
            boolean moved = !after.isEmpty() && (before.isEmpty() || !ItemStack.areItemsAndComponentsEqual(after, before) || after.getCount() != before.getCount());
            if (moved) timer.reset();
            return moved;
        }
        int hotbar = emptyHotbar(mc.player.getInventory());
        if (hotbar == -1) return false;
        click(handler.syncId, source, hotbar, SlotActionType.SWAP);
        timer.reset();
        return true;
    }

    private boolean isBrewingBottle(int slot) {
        return mc.player != null && mc.player.currentScreenHandler instanceof BrewingStandScreenHandler && slot >= 0 && slot <= 2;
    }

    private boolean isBrewingExtra(int slot) {
        return mc.player != null && mc.player.currentScreenHandler instanceof BrewingStandScreenHandler && (slot == 3 || slot == 4);
    }

    public boolean place(int slot, Predicate<ItemStack> filter, BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
        if (isBrewingBottle(slot)) {
            if (swapFromHotbar(slot, filter, timer)) return true;
            if (job != null) return runJob(timer, gate, error);
            if (dropCarried(timer, gate, error)) return true;
            if (!mc.player.currentScreenHandler.getSlot(slot).getStack().isEmpty()) return false;
            return startJob(new int[]{slot}, filter, Mode.ONE, timer, gate, error);
        }
        if (isBrewingExtra(slot)) {
            if (job != null) return runJob(timer, gate, error);
            if (dropCarried(timer, gate, error)) return true;
            return placeOne(slot, filter, timer, gate, error);
        }
        if (job != null) return runJob(timer, gate, error);
        if (dropCarried(timer, gate, error)) return true;
        if (!mc.player.currentScreenHandler.getSlot(slot).getStack().isEmpty()) return false;
        return startJob(new int[]{slot}, filter, Mode.ONE, timer, gate, error);
    }

    private boolean placeOne(int slot, Predicate<ItemStack> filter, BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (handler == null) return false;
        Slot target = handler.getSlot(slot);
        if (target.hasStack()) return false;
        int source = smallestSlot(handler, mc.player.getInventory(), filter);
        if (source == -1) return false;
        ItemStack stack = handler.getSlot(source).getStack();
        if (stack.isEmpty() || !target.canInsert(stack)) return false;
        if (!gate.getAsBoolean()) return true;
        job = new Job(handler.syncId, source, new int[]{slot}, stack.copy(), Mode.ONE, 0, 0, 0);
        return runJob(timer, gate, error);
    }

    private boolean placeStack(int slot, Predicate<ItemStack> filter, BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
        if (job != null) return runJob(timer, gate, error);
        if (dropCarried(timer, gate, error)) return true;
        return startJob(new int[]{slot}, filter, Mode.STACK, timer, gate, error);
    }

    private boolean placeSplit(int[] slots, Predicate<ItemStack> filter, BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
        if (job != null) return runJob(timer, gate, error);
        if (slots == null || slots.length == 0) return false;
        if (dropCarried(timer, gate, error)) return true;
        return startJob(slots, filter, Mode.SPLIT, timer, gate, error);
    }

    private boolean startJob(int[] targets, Predicate<ItemStack> filter, Mode mode, BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (handler == null) return false;
        int source = largestSlot(handler, mc.player.getInventory(), filter);
        if (source == -1) return false;
        job = new Job(handler.syncId, source, targets, handler.getSlot(source).getStack().copy(), mode, 0, 0, 0);
        return runJob(timer, gate, error);
    }

    public boolean consolidate(Predicate<ItemStack> filter, int max, BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
        if (job != null) return runJob(timer, gate, error);
        if (dropCarried(timer, gate, error)) return true;
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (handler == null) return false;
        PlayerInventory inventory = mc.player.getInventory();
        int source = -1;
        int best = -1;
        for (Slot slot : handler.slots) {
            if (slot.inventory != inventory || !filter.test(slot.getStack())) continue;
            ItemStack stack = slot.getStack();
            int limit = Math.min(max, stack.getMaxCount());
            if (limit <= 1 || stack.getCount() >= limit) continue;
            if (partialStacks(handler, inventory, other -> ItemStack.areItemsAndComponentsEqual(other, stack), limit) < 2) continue;
            if (stack.getCount() <= best) continue;
            best = stack.getCount();
            source = slot.id;
        }
        if (source == -1) return false;
        ItemStack sample = handler.getSlot(source).getStack().copy();
        Predicate<ItemStack> same = other -> ItemStack.areItemsAndComponentsEqual(other, sample);
        int count = stacks(handler, inventory, same);
        int limit = Math.min(max, sample.getMaxCount());
        if (count < 2 || partialStacks(handler, inventory, same, limit) < 2) return false;
        job = new Job(handler.syncId, source, new int[0], sample, Mode.ALL_SETUP, total(handler, inventory, same), count, limit);
        return runJob(timer, gate, error);
    }

    private static boolean contains(int value, int... values) {
        for (int candidate : values) {
            if (candidate == value) return true;
        }
        return false;
    }

    private boolean clearGrid(CraftingScreenHandler handler, Item item, BrewTimer timer, int... slots) {
        for (int i = 1; i <= 9; i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (stack.isEmpty() || contains(i, slots) && stack.getItem() == item) continue;
            return quickMoveIf(handler, i, other -> !other.isEmpty(), timer);
        }
        return false;
    }

    private static boolean gridBlocked(CraftingScreenHandler handler, Item item, int... slots) {
        for (int i = 1; i <= 9; i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (stack.isEmpty() || contains(i, slots) && stack.getItem() == item) continue;
            return true;
        }
        return false;
    }

    private static boolean gridFilled(CraftingScreenHandler handler, Item item, int... slots) {
        for (int slot : slots) {
            ItemStack stack = handler.getSlot(slot).getStack();
            if (!stack.isEmpty() && stack.getItem() == item) continue;
            return false;
        }
        return slots.length > 0;
    }

    private static int gridCount(CraftingScreenHandler handler, Item item, int... slots) {
        int sum = 0;
        for (int slot : slots) {
            ItemStack stack = handler.getSlot(slot).getStack();
            if (!stack.isEmpty() && stack.getItem() == item) sum += stack.getCount();
        }
        return sum;
    }

    private static int[] emptyOf(CraftingScreenHandler handler, int... slots) {
        return Arrays.stream(slots).filter(slot -> handler.getSlot(slot).getStack().isEmpty()).toArray();
    }

    public boolean fillCraft(CraftingScreenHandler handler, Item item, BrewTimer timer, BooleanSupplier gate, Consumer<String> error, int... slots) {
        if (clearGrid(handler, item, timer, slots)) return true;
        if (gridBlocked(handler, item, slots)) return false;
        if (gridFilled(handler, item, slots)) return true;
        Predicate<ItemStack> filter = stack -> stack.getItem() == item;
        int needed = Math.max(0, slots.length - gridCount(handler, item, slots));
        if (total(handler, mc.player.getInventory(), filter) < needed) return false;
        if (!gate.getAsBoolean()) return true;
        int[] empty = emptyOf(handler, slots);
        if (empty.length == 0) return false;
        if (slots.length > 1 && consolidate(filter, item.getDefaultStack().getMaxCount(), timer, gate, error)) return true;
        int source = largestSlot(handler, mc.player.getInventory(), filter);
        if (source == -1) return false;
        int count = handler.getSlot(source).getStack().getCount();
        if (slots.length == 1) return placeStack(slots[0], filter, timer, gate, error);
        if (count >= slots.length) return placeSplit(slots, filter, timer, gate, error);
        int usable = Math.min(count, empty.length);
        if (usable > 1) return placeSplit(Arrays.copyOf(empty, usable), filter, timer, gate, error);
        return placeStack(empty[0], filter, timer, gate, error);
    }

    private enum Mode {
        ONE, STACK, SPLIT, ALL_SETUP
    }

    private final class Job {
        private final int syncId;
        private final int source;
        private final int[] targets;
        private final ItemStack sample;
        private final Mode mode;
        private final int expectedTotal;
        private final int expectedStacks;
        private final int limit;
        private int stage;
        private int remainder;
        private int returnSlot = -1;
        private long stageAt;

        private Job(int syncId, int source, int[] targets, ItemStack sample, Mode mode, int expectedTotal, int expectedStacks, int limit) {
            this.syncId = syncId;
            this.source = source;
            this.targets = targets;
            this.sample = sample;
            this.mode = mode;
            this.expectedTotal = expectedTotal;
            this.expectedStacks = expectedStacks;
            this.limit = limit;
            this.stageAt = System.currentTimeMillis();
        }

        private boolean same(ItemStack stack) {
            return !stack.isEmpty() && ItemStack.areItemsAndComponentsEqual(stack, sample);
        }

        private boolean stalled() {
            return System.currentTimeMillis() - stageAt > stallTimeout.getAsLong();
        }

        private void stage(int next) {
            stage = next;
            stageAt = System.currentTimeMillis();
        }

        private boolean finish(boolean result) {
            job = null;
            return result;
        }

        private boolean invalidSlot(ScreenHandler handler, int slot) {
            return slot < 0 || slot >= handler.slots.size();
        }

        private boolean fuelAccepted(ScreenHandler handler, int slot) {
            return slot == 4 && handler instanceof BrewingStandScreenHandler brewing && sample.isIn(ItemTags.BREWING_FUEL) && brewing.getFuel() > 0;
        }

        private boolean targetsDone(ScreenHandler handler) {
            for (int slot : targets) {
                Slot target = handler.getSlot(slot);
                if ((!target.hasStack() || !same(target.getStack())) && !fuelAccepted(handler, slot)) return false;
            }
            return true;
        }

        private boolean targetsUsable(ScreenHandler handler) {
            for (int slot : targets) {
                Slot target = handler.getSlot(slot);
                if (mode == Mode.ONE || mode == Mode.STACK) {
                    if (target.hasStack()) return false;
                } else if (target.hasStack() && !same(target.getStack())) {
                    return false;
                }
            }
            return true;
        }

        private boolean remainderSettled(ScreenHandler handler) {
            if (remainder <= 0) return true;
            if (returnSlot >= 0 && returnSlot < handler.slots.size()) {
                ItemStack stack = handler.getSlot(returnSlot).getStack();
                if (same(stack) && stack.getCount() >= remainder) return true;
            }
            for (Slot slot : handler.slots) {
                if (same(slot.getStack()) && slot.getStack().getCount() >= remainder) return true;
            }
            return false;
        }

        private boolean complete(ScreenHandler handler) {
            if (handler != null && targetsDone(handler) && remainderSettled(handler)) {
                job = null;
                return true;
            }
            return false;
        }

        private boolean recover(BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
            if (carrying()) {
                boolean result = dropCarried(timer, gate, error);
                if (!carrying()) {
                    job = null;
                    return true;
                }
                return result;
            }
            job = null;
            return false;
        }

        private int maxCount(ScreenHandler handler) {
            int max = 0;
            for (Slot slot : handler.slots) {
                if (same(slot.getStack())) max = Math.max(max, slot.getStack().getCount());
            }
            return max;
        }

        private int sum(ScreenHandler handler) {
            int sum = 0;
            for (Slot slot : handler.slots) {
                if (same(slot.getStack())) sum += slot.getStack().getCount();
            }
            return sum;
        }

        private int count(ScreenHandler handler) {
            int sum = 0;
            for (Slot slot : handler.slots) {
                if (same(slot.getStack())) sum++;
            }
            return sum;
        }

        private boolean merged(ScreenHandler handler) {
            if (handler == null || expectedStacks < 2) return false;
            if (sum(handler) != expectedTotal) return false;
            int stacksNow = count(handler);
            if (stacksNow <= 0 || stacksNow > expectedStacks) return false;
            int biggest = maxCount(handler);
            int wanted = limit > 0 ? Math.min(expectedTotal, limit) : sample.getCount() + 1;
            return stacksNow < expectedStacks || biggest >= wanted || biggest > sample.getCount();
        }

        private int returnTarget(ScreenHandler handler, ItemStack carried) {
            if (source >= 0 && source < handler.slots.size()) {
                Slot slot = handler.getSlot(source);
                if (slot.inventory == mc.player.getInventory() && (slot.getStack().isEmpty() && slot.canInsert(carried) || canMerge(slot, carried))) {
                    return source;
                }
            }
            return findSlotFor(handler, mc.player.getInventory(), carried);
        }

        private boolean pickUp(ScreenHandler handler, BrewTimer timer, BooleanSupplier gate) {
            if (!handler.getCursorStack().isEmpty()) return finish(true);
            if (!targetsUsable(handler) || !same(handler.getSlot(source).getStack())) return finish(false);
            if (!gate.getAsBoolean()) return true;
            click(syncId, source, 0, SlotActionType.PICKUP);
            timer.reset();
            stage(1);
            return true;
        }

        private boolean distribute(ScreenHandler handler, BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
            ItemStack carried = handler.getCursorStack();
            if (targetsDone(handler)) {
                stage(2);
                return true;
            }
            if (carried.isEmpty()) return waitPickup(handler);
            if (!same(carried)) return recover(timer, gate, error);
            if (!gate.getAsBoolean()) return true;
            switch (mode) {
                case ONE -> {
                    remainder = Math.max(0, sample.getCount() - 1);
                    click(syncId, targets[0], 1, SlotActionType.PICKUP);
                }
                case STACK -> {
                    remainder = 0;
                    click(syncId, targets[0], 0, SlotActionType.PICKUP);
                }
                case SPLIT -> {
                    remainder = 0;
                    drag(handler);
                }
                case ALL_SETUP -> {
                    return recover(timer, gate, error);
                }
            }
            timer.reset();
            stage(2);
            return true;
        }

        private boolean waitPickup(ScreenHandler handler) {
            if (!stalled()) return true;
            if (!targetsDone(handler) && same(handler.getSlot(source).getStack())) {
                stage(0);
                return true;
            }
            return finish(false);
        }

        private void drag(ScreenHandler handler) {
            click(syncId, -999, ScreenHandler.packQuickCraftData(0, 0), SlotActionType.QUICK_CRAFT);
            for (int slot : targets) {
                if (handler.getSlot(slot).canInsert(handler.getCursorStack())) {
                    click(syncId, slot, ScreenHandler.packQuickCraftData(1, 0), SlotActionType.QUICK_CRAFT);
                }
            }
            click(syncId, -999, ScreenHandler.packQuickCraftData(2, 0), SlotActionType.QUICK_CRAFT);
        }

        private boolean putBack(ScreenHandler handler, BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
            ItemStack carried = handler.getCursorStack();
            if (!targetsDone(handler)) {
                if (stalled()) stage(1);
                return true;
            }
            if (carried.isEmpty()) {
                if (complete(handler)) return true;
                stage(3);
                return true;
            }
            if (!gate.getAsBoolean()) return true;
            int slot = returnTarget(handler, carried);
            if (slot == -1) {
                error.accept(STUCK);
                return true;
            }
            returnSlot = slot;
            click(syncId, slot, 0, SlotActionType.PICKUP);
            timer.reset();
            stage(3);
            return true;
        }

        private boolean settle(BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
            ScreenHandler handler = mc.player.currentScreenHandler;
            if (handler.getCursorStack().isEmpty() && complete(handler)) return true;
            return stalled() ? recover(timer, gate, error) : true;
        }

        private boolean gatherPickUp(ScreenHandler handler, BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
            ItemStack carried = handler.getCursorStack();
            if (carried.isEmpty()) return waitPickup(handler);
            if (!same(carried)) return recover(timer, gate, error);
            if (!gate.getAsBoolean()) return true;
            click(syncId, source, 0, SlotActionType.PICKUP_ALL);
            timer.reset();
            stage(2);
            return true;
        }

        private boolean gatherPutBack(ScreenHandler handler, BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
            ItemStack carried = handler.getCursorStack();
            if (carried.isEmpty()) {
                if (merged(handler)) return finish(true);
                return stalled() ? recover(timer, gate, error) : true;
            }
            if (!same(carried)) return recover(timer, gate, error);
            if (!gate.getAsBoolean()) return true;
            int slot = returnTarget(handler, carried);
            if (slot == -1) {
                error.accept(STUCK);
                return true;
            }
            returnSlot = slot;
            click(syncId, slot, 0, SlotActionType.PICKUP);
            timer.reset();
            stage(3);
            return true;
        }

        private boolean gatherSettle(BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
            ScreenHandler handler = mc.player.currentScreenHandler;
            if (handler.getCursorStack().isEmpty() && merged(handler)) return finish(true);
            return stalled() ? recover(timer, gate, error) : true;
        }

        private boolean tick(BrewTimer timer, BooleanSupplier gate, Consumer<String> error) {
            if (mc.player == null || mc.interactionManager == null) return finish(false);
            ScreenHandler handler = mc.player.currentScreenHandler;
            if (handler == null) return finish(false);
            if (handler.syncId != syncId || invalidSlot(handler, source) || Arrays.stream(targets).anyMatch(slot -> invalidSlot(handler, slot))) {
                return recover(timer, gate, error);
            }
            if (mode == Mode.ALL_SETUP) {
                return switch (stage) {
                    case 0 -> pickUp(handler, timer, gate);
                    case 1 -> gatherPickUp(handler, timer, gate, error);
                    case 2 -> gatherPutBack(handler, timer, gate, error);
                    case 3 -> gatherSettle(timer, gate, error);
                    default -> finish(false);
                };
            }
            return switch (stage) {
                case 0 -> pickUp(handler, timer, gate);
                case 1 -> distribute(handler, timer, gate, error);
                case 2 -> putBack(handler, timer, gate, error);
                case 3 -> settle(timer, gate, error);
                default -> finish(false);
            };
        }
    }
}
