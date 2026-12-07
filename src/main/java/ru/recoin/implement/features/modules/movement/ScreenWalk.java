package ru.recoin.implement.features.modules.movement;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.ShulkerBoxScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BundleItem;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.BundleItemSelectedC2SPacket;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.s2c.play.CloseScreenS2CPacket;
import net.minecraft.screen.slot.SlotActionType;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.entity.InventoryClickAck;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.container.CloseScreenEvent;
import ru.recoin.implement.events.item.ClickSlotEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.screens.menu.MenuScreen;
import ru.recoin.implement.screens.menu.components.implement.other.SearchComponent;

import java.util.ArrayList;
import java.util.List;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ScreenWalk extends Module {
    final SelectSetting bypass = new SelectSetting("Bypass", "ScreenWalk movement mode")
            .value("Default", "Vanilla").selected("Default");
    private final List<Packet<?>> packets = new ArrayList<>();
    boolean externalInventorySwap;
    boolean externalInventorySwapBlocked;
    boolean externalInventorySwapSyncing;
    boolean externalBundleSwap;
    boolean capturingWardenInventory;
    int funTimeClosePhase;
    int funTimeCloseInputTicks;
    boolean funTimeClosePacketPending;
    boolean softClosePending;
    volatile boolean serverClosedInventory;
    final List<Packet<?>> funTimeClosingPackets = new ArrayList<>();

    public static ScreenWalk getInstance() {
        return Instance.get(ScreenWalk.class);
    }

    public ScreenWalk() {
        super("ScreenWalk", "Screen Walk", ModuleCategory.MOVEMENT);
        setup(bypass);
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (bypass.isSelected("Vanilla") || externalInventorySwap && !externalInventorySwapSyncing) return;

        if (e.isSend()) {
            if (e.getPacket() instanceof ClickSlotC2SPacket click && click.syncId() != 0) return;
            if (e.getPacket() instanceof CloseHandledScreenC2SPacket close && close.getSyncId() != 0) return;
        }

        if (externalBundleSwap
                && e.isSend()
                && (e.getPacket() instanceof ClickSlotC2SPacket
                || e.getPacket() instanceof CloseHandledScreenC2SPacket)) {
            return;
        }

        if (!bypass.isSelected("Default") && !externalInventorySwapSyncing) return;
        if (capturingWardenInventory && e.isSend() && e.getPacket() instanceof BundleItemSelectedC2SPacket) {
            packets.add(e.getPacket());
            e.cancel();
            return;
        }
        switch (e.getPacket()) {
            case ClickSlotC2SPacket slot when usesPlayerInventory() && (externalInventorySwapSyncing
                    || (!packets.isEmpty() || !isServerInputIdle()
                    || InventoryClickAck.pacing() && !InventoryClickAck.settled())
                    && PlayerInventoryComponent.shouldSkipExecution()) -> {
                packets.add(slot);
                e.cancel();
            }
            case CloseHandledScreenC2SPacket close when !externalInventorySwapSyncing
                    && (isMovingNow() || !isServerInputIdle() || !packets.isEmpty() || funTimeClosePhase > 0) -> {
                boolean needed = funTimeClosePhase > 0 || !packets.isEmpty() || softClosePending;
                if (needed) {
                    funTimeClosePacketPending = true;
                    if (funTimeClosePhase == 0) {
                        beginInventoryClose();
                    }
                }
                e.cancel();
            }
            case CloseScreenS2CPacket screen when screen.getSyncId() == 0 -> serverClosedInventory = true;
            case ClickSlotC2SPacket slot when e.isSend() && slot.syncId() == 0 -> softClosePending = true;
            case CloseHandledScreenC2SPacket close when e.isSend() -> softClosePending = false;
            default -> { }
        }
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (serverClosedInventory) {
            serverClosedInventory = false;
            packets.clear();
            funTimeClosingPackets.clear();
            funTimeClosePhase = funTimeCloseInputTicks = 0;
            funTimeClosePacketPending = false;
            softClosePending = false;
        }

        if (mc.currentScreen instanceof MenuScreen) updateScreenMoveKeys();

        if (bypass.isSelected("Vanilla")) {
            if (PlayerInventoryComponent.shouldSkipExecution() || mc.currentScreen instanceof MenuScreen) {
                updateScreenMoveKeys();
            }
            return;
        }

        if (!usesPlayerInventory()) return;

        if (bypass.isSelected("Default") && funTimeClosePhase > 0) {
            if (funTimeCloseInputTicks > 0
                    && (!ru.recoin.core.listener.impl.EventListener.serverSprint || funTimeCloseInputTicks > 5)) {
                if (InventoryClickAck.pacing() && funTimeCloseInputTicks < 80
                        && (!funTimeClosingPackets.isEmpty() || !InventoryClickAck.settled())) {
                    if (!funTimeClosingPackets.isEmpty() && InventoryClickAck.settled()) {
                        sendQueued(funTimeClosingPackets.remove(0));
                    }
                    return;
                }
                flushPackets(funTimeClosingPackets);
                if (funTimeClosePacketPending) {
                    if (mc.currentScreen == null && canSoftClose()) {
                        PlayerIntersectionUtil.sendPacketWithOutEvent(new CloseHandledScreenC2SPacket(0));
                        softClosePending = false;
                    } else {
                        softClosePending = true;
                    }
                    funTimeClosePacketPending = false;
                }
                PlayerInventoryUtil.updateSlots();
                funTimeClosePhase = 0;
                funTimeCloseInputTicks = 0;
            }
            return;
        }

        if (bypass.isSelected("Default")
                && PlayerInventoryComponent.shouldSkipExecution()
                && (!packets.isEmpty() || mc.player.currentScreenHandler.getCursorStack().isEmpty())
                && !externalInventorySwapBlocked) {
            PlayerInventoryComponent.updateMoveKeys();
        }

        if (!packets.isEmpty() && isServerInputIdle()) {
            if (!InventoryClickAck.pacing()) {
                flushPackets(packets);
            } else if (InventoryClickAck.settled()) {
                sendQueued(packets.remove(0));
            }
            softClosePending = true;
        }

        if (softClosePending && packets.isEmpty() && InventoryClickAck.settled()
                && isServerInputIdle() && canSoftClose()) {
            PlayerIntersectionUtil.sendPacketWithOutEvent(new CloseHandledScreenC2SPacket(0));
            softClosePending = false;
        }
    }

    private boolean isServerInputIdle() {
        if (mc.player == null || mc.player.input == null) return true;
        net.minecraft.util.PlayerInput last = mc.player.input.playerInput;
        return !last.forward() && !last.backward() && !last.left() && !last.right()
                && !last.jump() && !last.sneak()
                && !ru.recoin.core.listener.impl.EventListener.serverSprint;
    }

    private boolean usesPlayerInventory() {
        return mc.player != null && mc.player.currentScreenHandler == mc.player.playerScreenHandler;
    }

    private boolean canSoftClose() {
        if (!usesPlayerInventory()) return false;
        var handler = mc.player.playerScreenHandler;
        if (!handler.getCursorStack().isEmpty()) return false;
        for (int slot = 1; slot <= 4; slot++) {
            if (handler.getSlot(slot).hasStack()) return false;
        }
        return true;
    }

    @EventHandler
    public void onInput(InputEvent e) {
        if (mc.currentScreen instanceof MenuScreen && SearchComponent.typing) {
            e.inputNone();
            return;
        }
        if (bypass.isSelected("Default") && funTimeClosePhase > 0 && usesPlayerInventory()) {
            e.inputNone();
            funTimeCloseInputTicks++;
            return;
        }

        if (externalInventorySwapBlocked) e.inputNonePreservingSneak();
    }

    @EventHandler
    public void onClickSlot(ClickSlotEvent e) {
        if (e.getWindowId() != 0 || !usesPlayerInventory()
                || bypass.isSelected("Vanilla") || externalInventorySwap || isAllowedInventoryClick(e)) return;

        SlotActionType actionType = e.getActionType();

        if (!isShulkerClick(e) && (!packets.isEmpty() || MovingUtil.hasPlayerMovement())
                && actionType.equals(SlotActionType.PICKUP_ALL)) {
            e.cancel();
        }
    }

    private boolean isShulkerClick(ClickSlotEvent event) {
        if (event.getButton() != 1 || mc.player == null) return false;
        int slotId = event.getSlotId();
        ItemStack cursor = mc.player.currentScreenHandler.getCursorStack();
        ItemStack clicked = slotId >= 0 && slotId < mc.player.currentScreenHandler.slots.size()
                ? mc.player.currentScreenHandler.getSlot(slotId).getStack() : ItemStack.EMPTY;
        ItemStack target = cursor.isEmpty() ? clicked : cursor;
        return target.getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock;
    }

    private boolean isAllowedInventoryClick(ClickSlotEvent event) {
        if (mc.player == null || event.getWindowId() != mc.player.currentScreenHandler.syncId) return false;
        if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) return true;
        int slotId = event.getSlotId();
        return slotId >= 0 && slotId < mc.player.currentScreenHandler.slots.size()
                && mc.player.currentScreenHandler.getSlot(slotId).getStack().getItem() instanceof BundleItem;
    }

    public boolean isShulkerScreen(net.minecraft.client.gui.screen.Screen screen) {
        if (screen instanceof ShulkerBoxScreen) return true;
        if (screen instanceof GenericContainerScreen containerScreen) {
            String title = containerScreen.getTitle().getString().toLowerCase();
            return title.contains("шалкер") || title.contains("shulker") || title.contains("ящик");
        }
        return false;
    }

    @EventHandler
    public void onCloseScreen(CloseScreenEvent e) {
        if (bypass.isSelected("Vanilla")) return;
        if (!usesPlayerInventory()) return;

        if (bypass.isSelected("Default") && !packets.isEmpty()) {
            beginInventoryClose();
            return;
        }

        if (bypass.isSelected("Default")) funTimeClosePacketPending = false;

        restoreMoveKeys();
    }

    private void restoreMoveKeys() {
        if (mc.currentScreen == null || PlayerInventoryComponent.shouldSkipExecution() || mc.currentScreen instanceof MenuScreen) {
            PlayerInventoryComponent.canMove = true;
            PlayerInventoryComponent.updateMoveKeys();
        } else {
            PlayerInventoryComponent.unPressMoveKeys();
        }
    }

    private void updateScreenMoveKeys() {
        if (mc.currentScreen instanceof MenuScreen && (SearchComponent.typing || ru.recoin.implement.screens.menu.ScriptsPanel.typing)) {
            PlayerInventoryComponent.unPressMoveKeys();
        } else {
            PlayerInventoryComponent.updateMoveKeys();
        }
    }

    private void flushPackets(List<Packet<?>> queued) {
        List<Packet<?>> copy = new java.util.ArrayList<>(queued);
        queued.clear();
        copy.forEach(PlayerIntersectionUtil::sendPacketWithOutEvent);
    }

    private void sendQueued(Packet<?> packet) {
        if (packet instanceof ClickSlotC2SPacket click && mc.player != null
                && mc.player.currentScreenHandler.syncId == click.syncId()) {
            packet = new ClickSlotC2SPacket(click.syncId(), mc.player.currentScreenHandler.getRevision(),
                    click.slot(), click.button(), click.actionType(), click.modifiedStacks(), click.cursor());
        }
        PlayerIntersectionUtil.sendPacketWithOutEvent(packet);
    }

    private boolean isMovingNow() {
        return MovingUtil.hasPlayerMovement() || isPhysicalMovePressed();
    }

    public boolean isMovingForInventorySwap() {
        return isMovingNow();
    }

    public boolean isExternalInventorySwapSyncing() {
        return externalInventorySwapSyncing;
    }

    public void runExternalInventorySwap(Runnable action) {
        if (action == null) return;

        externalInventorySwap = true;
        externalInventorySwapSyncing = true;
        try {
            action.run();
        } finally {
            externalInventorySwap = false;
        }
    }

    public boolean runWardenInventoryAction(Runnable action) {
        if (isInventorySyncBusy() || externalInventorySwap || externalInventorySwapSyncing || serverClosedInventory) {
            return false;
        }
        capturingWardenInventory = externalInventorySwap = externalInventorySwapSyncing = true;
        try {
            action.run();
        } finally {
            capturingWardenInventory = externalInventorySwap = externalInventorySwapSyncing = false;
            if (!packets.isEmpty()) {
                funTimeClosePacketPending = true;
                beginInventoryClose();
            }
        }
        return true;
    }

    private void beginInventoryClose() {
        funTimeClosingPackets.clear();
        funTimeClosingPackets.addAll(packets);
        packets.clear();
        funTimeClosePhase = 1;
        funTimeCloseInputTicks = 0;
    }

    public void runRaw(Runnable action) {
        boolean bundle = externalBundleSwap;
        boolean syncing = externalInventorySwapSyncing;
        boolean swap = externalInventorySwap;
        externalBundleSwap = externalInventorySwapSyncing = externalInventorySwap = true;
        try {
            action.run();
        } finally {
            externalBundleSwap = bundle;
            externalInventorySwapSyncing = syncing;
            externalInventorySwap = swap;
        }
    }

    public void runExternalBundleSwap(Runnable action) {
        externalBundleSwap = true;
        runExternalInventorySwap(action);
    }

    public void setExternalInventorySwap(boolean val) {
        this.externalInventorySwap = val;
    }

    public void setExternalInventorySwapBlocked(boolean blocked) {
        externalInventorySwapBlocked = blocked;
        if (blocked) {
            PlayerInventoryComponent.canMove = false;
            PlayerInventoryComponent.unPressMoveKeys();
        }
    }

    private boolean isPhysicalMovePressed() {
        return isKeyPressed(mc.options.forwardKey)
                || isKeyPressed(mc.options.backKey)
                || isKeyPressed(mc.options.leftKey)
                || isKeyPressed(mc.options.rightKey)
                || isKeyPressed(mc.options.jumpKey)
                || isKeyPressed(mc.options.sprintKey);
    }

    private boolean isKeyPressed(KeyBinding keyBinding) {
        return keyBinding != null
                && InputUtil.isKeyPressed(mc.getWindow(), keyBinding.getDefaultKey().getCode());
    }
    @Override
    public void deactivate() {
        externalInventorySwap = externalInventorySwapBlocked = externalInventorySwapSyncing = externalBundleSwap = false;
        funTimeClosePhase = funTimeCloseInputTicks = 0;
        funTimeClosePacketPending = false;
        softClosePending = false;
        funTimeClosingPackets.clear();
        packets.clear();
        restoreMoveKeys();
        super.deactivate();
    }

    public void finishExternalInventorySwap() {
        try {
            if (!packets.isEmpty()) {
                flushPackets(packets);
                PlayerInventoryUtil.updateSlots();
            }
        } finally {
            externalBundleSwap = externalInventorySwapSyncing = externalInventorySwap = false;
        }
    }

    public boolean isInventorySyncBusy() {
        return isState() && (!packets.isEmpty() || funTimeClosePhase > 0 || externalInventorySwapBlocked);
    }
}
