package ru.recoin.common.util.entity;

import lombok.experimental.UtilityClass;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.item.BundleItem;
import net.minecraft.network.packet.c2s.play.BundleItemSelectedC2SPacket;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.features.modules.movement.ScreenWalk;
import ru.recoin.common.util.world.ServerUtil;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Queue;

@UtilityClass
public class ScreenWalkInventorySync implements QuickImports {
    private final Queue<Runnable> pendingOperations = new ArrayDeque<>();
    private final Map<Slot, PlayerInventoryUtil.BundleResolution> bundleHandSessions = new IdentityHashMap<>();

    public void run(Runnable action) {
        run(action, null);
    }

    public void whenIdle(Runnable action) {
        ClientPlayerEntity player = mc.player;
        if (PlayerInventoryComponent.isInventoryActionBusy()) {
            pendingOperations.offer(() -> {
                if (mc.player == player) whenIdle(action);
            });
        } else if (player != null) {
            action.run();
        }
    }

    private void run(Runnable action, Runnable completion) {
        if (action == null) return;

        ScreenWalk screenWalk = ScreenWalk.getInstance();
        if (!shouldUseScreenWalkSwap(screenWalk)) {
            PlayerInventoryComponent.runInventoryAction(() -> {
                action.run();
                if (completion != null) completion.run();
            });
            return;
        }

        if (PlayerInventoryComponent.isInventoryActionBusy()) {
            pendingOperations.offer(() -> run(action, completion));
            return;
        }

        PlayerInventoryComponent.script.cleanup();
        scheduleFunTime(screenWalk, action, completion);
    }

    public void swapHand(Slot slot, Hand hand, boolean updateInventory) {
        swapHand(slot, hand, updateInventory, null);
    }

    public void swapHand(Slot slot, Hand hand, boolean updateInventory, Runnable completion) {
        if (slot == null || mc.player == null) {
            if (completion != null) completion.run();
            return;
        }

        int button = hand == Hand.MAIN_HAND ? mc.player.getInventory().getSelectedSlot() : 40;
        swapSlot(slot, button, updateInventory, completion);
    }

    public void swapSlot(Slot slot, int button, boolean updateInventory, Runnable completion) {
        if (slot == null || mc.player == null) {
            if (completion != null) completion.run();
            return;
        }
        if (PlayerInventoryUtil.isBundleBackedSlot(slot)) {
            PlayerInventoryUtil.BundleResolution active = bundleHandSessions.remove(slot);
            if (active != null) {
                run(() -> {
                    PlayerInventoryUtil.swap(active.destination(), button, updateInventory);
                    PlayerInventoryUtil.returnBundleItem(active);
                }, completion);
                return;
            }

            PlayerInventoryUtil.BundleResolution resolution = PlayerInventoryUtil.prepareBundleResolution(slot);
            if (resolution == null) return;
            bundleHandSessions.put(slot, resolution);
            run(() -> {
                Slot extracted = PlayerInventoryUtil.extractBundleItem(resolution);
                if (extracted == null) {
                    bundleHandSessions.remove(slot);
                    return;
                }
                PlayerInventoryUtil.swap(extracted, button, updateInventory);
            }, completion);
            return;
        }

        ClientPlayerEntity player = mc.player;
        runSwapWhenCursorEmpty(player, slot, button, updateInventory, completion);
    }

    private void runSwapWhenCursorEmpty(ClientPlayerEntity player, Slot source, int button,
                                        boolean updateInventory, Runnable completion) {
        run(() -> {
            if (player == null || mc.player != player) return;
            if (!player.currentScreenHandler.getCursorStack().isEmpty()) {
                pendingOperations.offer(() -> runSwapWhenCursorEmpty(player, source, button, updateInventory, completion));
                return;
            }
            Slot current = PlayerInventoryUtil.resolveSlot(source);
            if (current == null) return;
            PlayerInventoryUtil.swap(current, button, updateInventory);
            if (completion != null) completion.run();
        }, null);
    }

    public void deltaSwapHand(Slot slot, Hand hand, boolean updateInventory, Runnable completion) {
        if (slot == null || mc.player == null) {
            if (completion != null) completion.run();
            return;
        }
        if (PlayerInventoryUtil.isBundleBackedSlot(slot)) {
            swapHand(slot, hand, updateInventory, completion);
            return;
        }
        int button = hand == Hand.MAIN_HAND ? mc.player.getInventory().getSelectedSlot() : 40;
        ClientPlayerEntity player = mc.player;
        deltaRun(() -> {
            if (mc.player != player || !player.currentScreenHandler.getCursorStack().isEmpty()) return;
            Slot current = PlayerInventoryUtil.resolveSlot(slot);
            if (current != null) PlayerInventoryUtil.swap(current, button, updateInventory);
        }, completion);
    }

    public void deltaSwapHand(Slot slot, Hand hand, boolean updateInventory) {
        deltaSwapHand(slot, hand, updateInventory, null);
    }

    public void deltaRun(Runnable action) {
        deltaRun(action, null);
    }

    private void deltaRun(Runnable action, Runnable completion) {
        if (action == null) return;
        if (PlayerInventoryComponent.isInventoryActionRunning()) {
            deltaRaw(() -> {
                action.run();
                deltaClose();
            });
            if (completion != null) completion.run();
            return;
        }
        if (PlayerInventoryComponent.isInventoryActionBusy()) {
            pendingOperations.offer(() -> deltaRun(action, completion));
            return;
        }
        ClientPlayerEntity player = mc.player;
        ScreenWalk screenWalk = ScreenWalk.getInstance();
        if (screenWalk != null) screenWalk.setExternalInventorySwapBlocked(true);
        PlayerInventoryComponent.disableMoveKeys();
        if (mc.player.isSprinting()) mc.player.setSprinting(false);
        PlayerInventoryComponent.lockInventoryActions(4);
        PlayerInventoryComponent.script.cleanup()
                .addTickStep(0, () -> {
                    if (mc.player == player) {
                        deltaRaw(() -> {
                            action.run();
                            deltaClose();
                        });
                    }
                    if (screenWalk != null) screenWalk.setExternalInventorySwapBlocked(false);
                    restoreMoveKeys();
                    PlayerInventoryUtil.updateSlots();
                    finishInventoryAction();
                    if (completion != null) completion.run();
                }, settled());
    }

    private void deltaRaw(Runnable action) {
        ScreenWalk screenWalk = ScreenWalk.getInstance();
        if (screenWalk == null) action.run();
        else screenWalk.runRaw(action);
    }

    private void deltaClose() {
        if (mc.player == null || !mc.player.playerScreenHandler.getCursorStack().isEmpty()) return;
        mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.currentScreenHandler.syncId));
    }

    public void swapUseRestore(Slot slot, Runnable useAction) {
        if (slot == null || useAction == null || mc.player == null) {
            return;
        }

        if (PlayerInventoryUtil.isBundleBackedSlot(slot)) {
            bundleUseFromHandRestore(slot, useAction);
            return;
        }

        swapUseRestore(new UseRequest(mc.player, slot, slot.getStack().copy()), useAction);
    }

    private void swapUseRestore(UseRequest request, Runnable useAction) {
        if (mc.player != request.player()) return;
        if (PlayerInventoryComponent.isInventoryActionBusy()) {
            pendingOperations.offer(() -> swapUseRestore(request, useAction));
            return;
        }

        final Slot resolvedSlot = request.resolve();
        if (resolvedSlot == null) {
            PlayerInventoryUtil.notifyUseFail(request.stack(), null, "предмет закончился или переместился");
            return;
        }
        InventoryUse operation = new InventoryUse(resolvedSlot, request.stack());

        ScreenWalk screenWalk = ScreenWalk.getInstance();
        if (isHotbarSlot(resolvedSlot)) {
            scheduleHotbarUse(operation, useAction);
            return;
        }

        if (!shouldUseScreenWalkSwap(screenWalk)) {
            scheduleDirectUse(operation, useAction);
            return;
        }

        PlayerInventoryComponent.script.cleanup();
        scheduleUseFunTime(screenWalk, operation, useAction);
    }

    public void bundleUseFromHandRestore(Slot slot, Runnable useAction) {
        if (slot == null || useAction == null || mc.player == null) return;
        if (!PlayerInventoryUtil.isBundleBackedSlot(slot)) {
            swapUseRestore(slot, useAction);
            return;
        }
        if (PlayerInventoryComponent.isInventoryActionBusy()) {
            pendingOperations.offer(() -> bundleUseFromHandRestore(slot, useAction));
            return;
        }
        if (!mc.player.playerScreenHandler.getCursorStack().isEmpty()) {
            PlayerInventoryUtil.notifyUseFail(slot.getStack(), null, "курсор занят предметом");
            return;
        }

        PlayerInventoryUtil.BundleResolution resolution =
                PlayerInventoryUtil.prepareBundleHandResolution(slot);
        if (resolution == null) {
            PlayerInventoryUtil.notifyUseFail(slot.getStack(), null, "не удалось достать из мешка");
            return;
        }
        if (InventoryClickAck.pacing()) {
            bundleUsePaced(resolution, useAction);
            return;
        }

        boolean[] extracted = {false};
        boolean[] cursorBusy = {false};
        int[] clickedAt = {Integer.MAX_VALUE};
        ScreenWalk screenWalk = ScreenWalk.getInstance();
        boolean screenWalkSwap = shouldUseScreenWalkSwap(screenWalk);
        freezeForClick(screenWalk);
        PlayerInventoryComponent.lockInventoryActions(12);
        PlayerInventoryComponent.script.cleanup()
                .addTickStep(0, () -> {
                    runBundleAction(screenWalk, screenWalkSwap, () -> {
                        extracted[0] = PlayerInventoryUtil.extractBundleItemToHand(resolution) != null;
                        closeAfterClick();
                    });
                    clickedAt[0] = mc.player.age;
                    cursorBusy[0] = !mc.player.playerScreenHandler.getCursorStack().isEmpty();
                    if (!cursorBusy[0]) unfreeze(screenWalk);
                }, settled())
                .addTickStep(0, () -> {
                    if (extracted[0]) useBundleTarget(resolution, useAction);
                }, () -> mc.player == null || mc.player.age >= clickedAt[0] + 1)
                .addTickStep(0, () -> {
                    if (!cursorBusy[0]) freezeForClick(screenWalk);
                }, () -> mc.player == null || mc.player.age >= clickedAt[0] + 2)
                .addTickStep(0, () -> {
                    runBundleAction(screenWalk, screenWalkSwap, () -> {
                        if (extracted[0]) {
                            PlayerInventoryUtil.returnBundleItemFromHand(resolution);
                        } else {
                            PlayerInventoryUtil.restoreBundleHandSource(resolution);
                        }
                        closeAfterClick();
                    });
                    unfreeze(screenWalk);
                    PlayerInventoryUtil.updateSlots();
                    finishInventoryAction();
                }, settled());
    }

    private void bundleUsePaced(PlayerInventoryUtil.BundleResolution r, Runnable useAction) {
        ScreenWalk screenWalk = ScreenWalk.getInstance();
        ClientPlayerEntity player = mc.player;
        var handler = player.playerScreenHandler;
        boolean[] aborted = {false};
        boolean[] extracted = {false};
        boolean[] cursorBusy = {false};
        int[] usedAt = {Integer.MAX_VALUE};
        java.util.function.BooleanSupplier ack = InventoryClickAck::settled;
        java.util.function.BooleanSupplier stopped = settled();
        java.util.function.BooleanSupplier stoppedAgain = settled();
        freezeForClick(screenWalk);
        PlayerInventoryComponent.lockInventoryActions(40);
        PlayerInventoryComponent.script.cleanup()
                .addTickStep(0, () -> pickupIf(player, r.needsHandBufferMove(), r.sourceSlot()),
                        () -> stopped.getAsBoolean() && ack.getAsBoolean())
                .addTickStep(0, () -> pickupIf(player, r.needsHandBufferMove(), r.handBuffer()), ack)
                .addTickStep(0, () -> {
                    if (pickupIf(player, r.needsHandBufferMove(), r.sourceSlot())) r.setMovedToHandBuffer(true);
                }, ack)
                .addTickStep(0, () -> {
                    ItemStack bundleStack = r.container().getStack();
                    int index = bundleIndexOf(bundleStack, r.targetStack(), r.bundleIndex());
                    if (mc.player != player || index < 0 || !handler.getCursorStack().isEmpty()) {
                        aborted[0] = true;
                        return;
                    }
                    rawClicks(() -> {
                        BundleItem.setSelectedStackIndex(bundleStack, index);
                        mc.player.networkHandler.sendPacket(new BundleItemSelectedC2SPacket(r.container().id, index));
                        mc.interactionManager.clickSlot(handler.syncId, r.container().id, 1, SlotActionType.PICKUP, mc.player);
                    });
                }, ack)
                .addTickStep(0, () -> {
                    if (aborted[0] || mc.player != player || handler.getCursorStack().isEmpty()) {
                        aborted[0] = true;
                        return;
                    }
                    pickupIf(player, true, r.destination());
                }, ack)
                .addTickStep(0, () -> {
                    if (mc.player != player) return;
                    extracted[0] = !aborted[0]
                            && ItemStack.areItemsAndComponentsEqual(mc.player.getMainHandStack(), r.targetStack());
                    cursorBusy[0] = !handler.getCursorStack().isEmpty();
                    if (!cursorBusy[0]) {
                        rawClicks(ScreenWalkInventorySync::closeAfterClick);
                        unfreeze(screenWalk);
                    }
                    if (extracted[0]) useAction.run();
                    else PlayerInventoryUtil.notifyUseFail(r.targetStack(), null, "не удалось достать из мешка");
                    usedAt[0] = mc.player.age;
                }, ack)
                .addTickStep(0, () -> {
                    if (!cursorBusy[0]) freezeForClick(screenWalk);
                }, () -> mc.player == null || mc.player.age >= usedAt[0] + 1)
                .addTickStep(0, () -> pickupIf(player, extracted[0]
                                && (!handler.getCursorStack().isEmpty() || r.destination().hasStack()), r.destination()),
                        () -> (cursorBusy[0] || stoppedAgain.getAsBoolean()) && ack.getAsBoolean())
                .addTickStep(0, () -> pickupIf(player, !handler.getCursorStack().isEmpty(), r.container()), ack)
                .addTickStep(0, () -> pickupIf(player, r.isMovedToHandBuffer()
                        && handler.getCursorStack().isEmpty(), r.handBuffer()), ack)
                .addTickStep(0, () -> pickupIf(player, r.isMovedToHandBuffer(), r.sourceSlot()), ack)
                .addTickStep(0, () -> {
                    if (pickupIf(player, r.isMovedToHandBuffer(), r.handBuffer())) r.setMovedToHandBuffer(false);
                }, ack)
                .addTickStep(0, () -> {
                    rawClicks(ScreenWalkInventorySync::closeAfterClick);
                    unfreeze(screenWalk);
                    finishInventoryAction();
                }, ack);
    }

    private boolean pickupIf(ClientPlayerEntity player, boolean condition, Slot slot) {
        if (!condition || slot == null || mc.player != player || mc.interactionManager == null) return false;
        rawClicks(() -> mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot.id, 0,
                SlotActionType.PICKUP, mc.player));
        return true;
    }

    private int bundleIndexOf(ItemStack bundleStack, ItemStack target, int preferred) {
        if (!(bundleStack.getItem() instanceof BundleItem)) return -1;
        BundleContentsComponent contents = bundleStack.get(DataComponentTypes.BUNDLE_CONTENTS);
        if (contents == null) return -1;
        if (preferred >= 0 && preferred < contents.size()
                && ItemStack.areItemsAndComponentsEqual(contents.get(preferred), target)) return preferred;
        for (int i = 0; i < contents.size(); i++) {
            if (ItemStack.areItemsAndComponentsEqual(contents.get(i), target)) return i;
        }
        return -1;
    }

    private void useBundleTarget(PlayerInventoryUtil.BundleResolution resolution, Runnable useAction) {
        ItemStack held = mc.player.getMainHandStack();
        if (held.isEmpty()
                || !ItemStack.areItemsAndComponentsEqual(held, resolution.targetStack())) {
            PlayerInventoryUtil.notifyUseFail(resolution.targetStack(), null, "не удалось достать из мешка");
            return;
        }
        useAction.run();
    }

    private void runBundleAction(ScreenWalk screenWalk, boolean syncing, Runnable action) {
        if (!syncing) {
            action.run();
            return;
        }
        try {
            screenWalk.runExternalBundleSwap(action);
        } finally {
            screenWalk.finishExternalInventorySwap();
        }
    }

    private void scheduleDirectUse(InventoryUse operation, Runnable useAction) {
        ScreenWalk screenWalk = ScreenWalk.getInstance();
        int[] swappedAt = {Integer.MAX_VALUE};
        java.util.function.BooleanSupplier restoreSettled = settled();
        java.util.function.BooleanSupplier swapSettled = settled();
        freezeForClick(screenWalk);
        PlayerInventoryComponent.lockInventoryActions(16);
        PlayerInventoryComponent.script.cleanup()
                .addTickStep(0, () -> {
                    rawClicks(() -> {
                        operation.swapIn();
                        closeAfterClick();
                    });
                    swappedAt[0] = mc.player.age;
                    unfreeze(screenWalk);
                }, () -> swapSettled.getAsBoolean() && InventoryClickAck.settled())
                .addTickStep(0, () -> operation.use(useAction),
                        () -> mc.player == null || mc.player.age >= swappedAt[0] + 3)
                .addTickStep(0, () -> {
                    operation.beginRestore();
                    freezeForClick(screenWalk);
                }, () -> mc.player == null || mc.player.age >= swappedAt[0] + 6)
                .addTickStep(0, () -> {}, () -> mc.player == null
                        || restoreSettled.getAsBoolean() && InventoryClickAck.settled() && rawRestore(operation))
                .addTickStep(0, () -> {
                    unfreeze(screenWalk);
                    PlayerInventoryUtil.updateSlots();
                    finishInventoryAction();
                });
    }

    private java.util.function.BooleanSupplier settled() {
        int[] since = {-1};
        return () -> {
            if (mc.player == null) return true;
            if (since[0] < 0) since[0] = mc.player.age;
            return PlayerInventoryComponent.frozenInputTicks >= 1
                    && !ru.recoin.core.listener.impl.EventListener.serverSprint
                    || mc.player.age - since[0] > 10;
        };
    }

    private void freezeForClick(ScreenWalk screenWalk) {
        if (screenWalk != null) screenWalk.setExternalInventorySwapBlocked(true);
        PlayerInventoryComponent.disableMoveKeys();
        if (mc.player != null && mc.player.isSprinting()) mc.player.setSprinting(false);
    }

    private void unfreeze(ScreenWalk screenWalk) {
        if (screenWalk != null) screenWalk.setExternalInventorySwapBlocked(false);
        restoreMoveKeys();
    }

    private void rawClicks(Runnable action) {
        ScreenWalk screenWalk = ScreenWalk.getInstance();
        if (screenWalk == null) action.run();
        else screenWalk.runRaw(action);
    }

    private boolean rawRestore(InventoryUse operation) {
        boolean[] restored = {false};
        rawClicks(() -> {
            restored[0] = operation.restore();
            if (restored[0]) closeAfterClick();
        });
        return restored[0];
    }

    private void closeAfterClick() {
        if (mc.player == null || !mc.player.playerScreenHandler.getCursorStack().isEmpty()) return;
        mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.currentScreenHandler.syncId));
    }

    private boolean isHotbarSlot(Slot slot) {
        return slot.inventory instanceof PlayerInventory
                && slot.getIndex() >= 0
                && slot.getIndex() < 9;
    }

    private void scheduleHotbarUse(InventoryUse operation, Runnable useAction) {
        if (operation.source.getIndex() == operation.selectedSlot) {
            PlayerInventoryComponent.runInventoryAction(() -> operation.use(useAction));
            return;
        }

        PlayerInventoryComponent.lockInventoryActions(4);
        PlayerInventoryComponent.script.cleanup()
                .addTickStep(0, operation::select)
                .addTickStep(1, () -> operation.use(useAction))
                .addTickStep(2, operation::beginRestore)
                .addTickStep(0, () -> {}, operation::restore)
                .addTickStep(3, ScreenWalkInventorySync::finishInventoryAction);
    }

    private void selectHotbarSlot(int slot) {
        mc.player.getInventory().setSelectedSlot(slot);
    }

    private void scheduleUseFunTime(ScreenWalk screenWalk, InventoryUse operation, Runnable useAction) {
        java.util.function.BooleanSupplier swapStopped = settled();
        stop(screenWalk);
        PlayerInventoryComponent.lockInventoryActions(3);
        PlayerInventoryComponent.script
                .addTickStep(1, PlayerInventoryComponent::rotateToCamera)
                .addTickStep(2, () -> {
                    runExternalSwap(screenWalk, operation::swapIn);
                    rawClicks(ScreenWalkInventorySync::closeAfterClick);
                }, () -> swapStopped.getAsBoolean() && InventoryClickAck.settled())
                .addTickStep(2, () -> {
                    try {
                        operation.use(useAction);
                    } finally {
                        operation.beginRestore();
                    }
                })
                .addTickStep(2, () -> {
                    restoreExternalSwap(screenWalk, operation);
                    rawClicks(ScreenWalkInventorySync::closeAfterClick);
                    restoreMoveKeysIfIdle(screenWalk);
                }, () -> operation.canRestore() && InventoryClickAck.settled());
    }

    private void runExternalSwap(ScreenWalk screenWalk, Runnable action) {
        try {
            screenWalk.runExternalInventorySwap(action);
        } finally {
            screenWalk.finishExternalInventorySwap();
        }
    }

    private boolean restoreExternalSwap(ScreenWalk screenWalk, InventoryUse operation) {
        boolean[] restored = {false};
        runExternalSwap(screenWalk, () -> restored[0] = operation.restore());
        return restored[0];
    }

    private boolean shouldUseScreenWalkSwap(ScreenWalk screenWalk) {
        return screenWalk != null
                && screenWalk.getBypass().isSelected("Default")
                && (screenWalk.isState() || ServerUtil.isFunTime())
                && mc.player != null;
    }

    private void scheduleFunTime(ScreenWalk screenWalk, Runnable action, Runnable completion) {
        PlayerInventoryComponent.lockInventoryActions(2);
        PlayerInventoryComponent.script
                .addTickStep(0, () -> {
                    stop(screenWalk);
                    PlayerInventoryComponent.rotateToCamera();
                })
                .addTickStep(1, () -> {
                    try {
                        screenWalk.runExternalInventorySwap(action);
                        screenWalk.finishExternalInventorySwap();
                    } finally {
                        restoreMoveKeysIfIdle(screenWalk);
                    }
                    if (completion != null) completion.run();
                });
    }

    private void stop(ScreenWalk screenWalk) {
        screenWalk.setExternalInventorySwapBlocked(true);
        PlayerInventoryComponent.disableMoveKeys();
    }

    private void restoreMoveKeysIfIdle(ScreenWalk screenWalk) {
        screenWalk.setExternalInventorySwapBlocked(false);
        restoreMoveKeys();
        finishInventoryAction();
    }

    private void finishInventoryAction() {
        PlayerInventoryComponent.unlockInventoryActions();
        runNextPendingAction();
    }

    private void restoreMoveKeys() {
        PlayerInventoryComponent.canMove = true;
        PlayerInventoryComponent.updateMoveKeys();
    }

    public void runNextPendingAction() {
        if (!pendingOperations.isEmpty() && !PlayerInventoryComponent.isInventoryActionBusy()) pendingOperations.poll().run();
    }

    public void clearPendingOperations() {
        pendingOperations.clear();
        bundleHandSessions.clear();
    }

    private record UseRequest(ClientPlayerEntity player, Slot source, ItemStack stack) {
        private Slot resolve() {
            if (mc.player != player || stack.isEmpty()) return null;
            Slot current = PlayerInventoryUtil.resolveSlot(source);
            if (current != null && ItemStack.areItemsAndComponentsEqual(current.getStack(), stack)) return current;
            return PlayerInventoryUtil.slots()
                    .filter(slot -> slot.inventory == source.inventory
                            && ItemStack.areItemsAndComponentsEqual(slot.getStack(), stack))
                    .findFirst().orElse(null);
        }
    }

    private static final class InventoryUse {
        private static final int RESTORE_TIMEOUT_TICKS = 20;

        private final ClientPlayerEntity player = mc.player;
        private final Slot source;
        private final ItemStack requested;
        private final int selectedSlot;
        private final boolean hotbar;
        private ItemStack displaced;
        private boolean swapped;
        private boolean selected;
        private boolean restoreRequested;
        private int restoreRequestedAge;
        private String failReason;

        private InventoryUse(Slot source, ItemStack requested) {
            this.source = source;
            this.requested = requested;
            this.selectedSlot = player.getInventory().getSelectedSlot();
            this.hotbar = isHotbarSlot(source);
        }

        private boolean valid() {
            return mc.player == player && mc.interactionManager != null;
        }

        private void select() {
            if (!valid()) return;
            Slot current = PlayerInventoryUtil.resolveSlot(source);
            if (current == null || !ItemStack.areItemsAndComponentsEqual(current.getStack(), requested)) {
                failReason = "предмет закончился или переместился";
                return;
            }
            selectHotbarSlot(source.getIndex());
            selected = true;
        }

        private void swapIn() {
            if (!valid() || swapped) return;
            if (!player.currentScreenHandler.getCursorStack().isEmpty()) {
                failReason = "курсор занят предметом";
                return;
            }
            Slot current = PlayerInventoryUtil.resolveSlot(source);
            if (current == null || !ItemStack.areItemsAndComponentsEqual(current.getStack(), requested)) {
                failReason = "предмет закончился или переместился";
                return;
            }
            displaced = player.getInventory().getStack(selectedSlot).copy();
            PlayerInventoryUtil.clickSlot(current, selectedSlot, SlotActionType.SWAP, false);
            swapped = ItemStack.areEqual(current.getStack(), displaced)
                    && ItemStack.areItemsAndComponentsEqual(player.getInventory().getStack(selectedSlot), requested);
            if (!swapped) failReason = "свап не прошёл";
        }

        private void use(Runnable action) {
            if (!valid()) return;
            if (!hotbar && !swapped) {
                fail(failReason != null ? failReason : "свап не прошёл");
                return;
            }
            int heldSlot = hotbar ? source.getIndex() : selectedSlot;
            if (!ItemStack.areItemsAndComponentsEqual(player.getInventory().getStack(heldSlot), requested)) {
                fail(failReason != null ? failReason : "предмет не оказался в руке");
                return;
            }
            selectHotbarSlot(heldSlot);
            selected = true;
            action.run();
        }

        private void fail(String reason) {
            PlayerInventoryUtil.notifyUseFail(requested, null, reason);
        }

        private void beginRestore() {
            if (!restoreRequested) restoreRequestedAge = player.age;
            restoreRequested = true;
        }

        private boolean restoreTimedOut() {
            if (player.age - restoreRequestedAge <= RESTORE_TIMEOUT_TICKS) return false;
            if (swapped) fail("не удалось вернуть предмет на место");
            swapped = false;
            selected = false;
            return true;
        }

        private boolean canRestore() {
            if (!restoreRequested) return false;
            if (!valid() || !swapped) return true;
            if (restoreTimedOut()) return true;
            if (!player.currentScreenHandler.getCursorStack().isEmpty()) return false;
            Slot current = PlayerInventoryUtil.resolveSlot(source);
            return current != null
                    && (PlayerInventoryUtil.matchesSwapStack(current.getStack(), displaced)
                    || PlayerInventoryUtil.matchesSwapStack(
                    player.getInventory().getStack(selectedSlot), displaced));
        }

        private boolean restore() {
            if (!restoreRequested) return false;
            if (!valid()) {
                swapped = false;
                selected = false;
                return true;
            }
            if (swapped && restoreTimedOut()) return true;
            if (swapped) {
                if (!player.currentScreenHandler.getCursorStack().isEmpty()) return false;
                Slot current = PlayerInventoryUtil.resolveSlot(source);
                if (current == null) return false;
                if (PlayerInventoryUtil.matchesSwapStack(current.getStack(), displaced)) {
                    PlayerInventoryUtil.clickSlot(current, selectedSlot, SlotActionType.SWAP, false);
                } else if (!PlayerInventoryUtil.matchesSwapStack(
                        player.getInventory().getStack(selectedSlot), displaced)) {
                    return false;
                }
                swapped = false;
            }
            if (hotbar && selected && player.getInventory().getSelectedSlot() == source.getIndex()) {
                selectHotbarSlot(selectedSlot);
            }
            selected = false;
            return true;
        }
    }
}
