package ru.recoin.implement.features.modules.player;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.BlockState;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.implement.events.block.BlockBreakingEvent;
import ru.recoin.implement.events.keyboard.HotBarScrollEvent;
import ru.recoin.implement.events.player.HotBarUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.ItemRendererEvent;
import ru.recoin.implement.features.modules.misc.ClickAction;
import ru.recoin.implement.features.modules.misc.AppleFarmer;

import java.util.Objects;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class AutoTool extends Module {
    final StopWatch swap = new StopWatch(), breaking = new StopWatch();
    ItemStack renderStack;
    BlockPos lastBreakPos;
    int previousHotbarSlot = -1;
    boolean hotbarSwap;

    Slot previousInventorySlot;
    int previousInventoryHotbarSlot = -1;
    boolean inventorySwap;
    boolean inventoryRestorePending;
    transient ClientPlayerEntity swapPlayer;
    transient ItemStack inventoryDisplaced;

    public AutoTool() {
        super("AutoTool", "Auto Tool", ModuleCategory.PLAYER);
    }

    @Override
    public void deactivate() {
        ScreenWalkInventorySync.whenIdle(() -> {
            if (!restoreInventorySlot()) restoreHotbarSlot();
        });
        renderStack = null;
        super.deactivate();
    }

    @EventHandler
    public void onItemRenderer(ItemRendererEvent e) {
        if (renderStack != null && e.getHand().equals(Hand.MAIN_HAND) && Objects.equals(mc.player, e.getPlayer())) {
            e.setStack(renderStack);
        }
    }

    @EventHandler
    public void onHotBarUpdate(HotBarUpdateEvent e) {
        if (hotbarSwap || inventorySwap) e.cancel();
    }

    @EventHandler
    public void onHotBarScroll(HotBarScrollEvent e) {
        if (hotbarSwap || inventorySwap) e.cancel();
    }

    @EventHandler
    public void onBlockBreaking(BlockBreakingEvent e) {
        if (ru.recoin.implement.features.modules.misc.AncientBot.applyingBotBreak()) return;
        if (isAppleFarmerActive()) return;
        breaking.reset();
        lastBreakPos = e.blockPos();
        if (mc.player == null || mc.player.isCreative() || !swap.finished(220)
                || inventoryRestorePending || PlayerInventoryComponent.isInventoryActionBusy()
                || isExperienceSwapActive()) {
            return;
        }

        Slot currentBestSlot = findBestTool(lastBreakPos);
        if (currentBestSlot == null || currentBestSlot == PlayerInventoryUtil.mainHandSlot()) {
            return;
        }

        int hotbarSlot = getHotbarSlot(currentBestSlot);
        if (hotbarSlot != -1) {
            startHotbarSwap(hotbarSlot);
            swap.reset();
        } else if (!inventorySwap && !PlayerInventoryComponent.isInventoryActionBusy()) {
            previousInventorySlot = currentBestSlot;
            previousInventoryHotbarSlot = mc.player.getInventory().getSelectedSlot();
            swapPlayer = mc.player;
            inventoryDisplaced = mc.player.getMainHandStack().copy();
            inventorySwap = true;
            renderStack = mc.player.getMainHandStack();
            ScreenWalkInventorySync.swapSlot(currentBestSlot, previousInventoryHotbarSlot, false, null);
            swap.reset();
            e.cancel();
        }
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null) return;
        if (swapPlayer != null && mc.player != swapPlayer) {
            clearSwapState();
        }
        if (PlayerInventoryComponent.isInventoryActionBusy()) return;
        if (isAppleFarmerActive()) {
            if (!restoreInventorySlot()) restoreHotbarSlot();
            return;
        }
        boolean isMining = mc.options.attackKey.isPressed()
                && mc.crosshairTarget != null
                && mc.crosshairTarget.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK;

        if (isMining) {
            breaking.reset();
            return;
        }

        if (breaking.finished(280) && swap.finished(220)) {
            if (inventorySwap) {
                if (!restoreInventorySlot()) restoreHotbarSlot();
                swap.reset();
            } else if (hotbarSwap) {
                restoreHotbarSlot();
                swap.reset();
            }
        }
    }

    private boolean restoreInventorySlot() {
        if (mc.player == null || (swapPlayer != null && mc.player != swapPlayer)) {
            clearSwapState();
            return false;
        }
        if (!inventorySwap || previousInventorySlot == null || previousInventoryHotbarSlot < 0) {
            return false;
        }
        if (inventoryRestorePending) return true;
        if (PlayerInventoryComponent.isInventoryActionBusy()) return true;
        Slot source = PlayerInventoryUtil.resolveSlot(previousInventorySlot);
        if (source == null || inventoryDisplaced == null || !PlayerInventoryUtil.matchesSwapStack(source.getStack(), inventoryDisplaced)) {
            clearSwapState();
            return false;
        }
        inventoryRestorePending = true;
        ScreenWalkInventorySync.swapSlot(source, previousInventoryHotbarSlot, false, () -> {
            previousInventorySlot = null;
            previousInventoryHotbarSlot = -1;
            inventorySwap = false;
            inventoryRestorePending = false;
            inventoryDisplaced = null;
            renderStack = null;
            restoreHotbarSlot();
        });
        return true;
    }

    private Slot findBestTool(BlockPos blockPos) {
        if (blockPos == null || mc.world == null) return PlayerInventoryUtil.mainHandSlot();
        BlockState state = mc.world.getBlockState(blockPos);
        if (PlayerIntersectionUtil.isAir(state)) return PlayerInventoryUtil.mainHandSlot();

        Slot mainHand = PlayerInventoryUtil.mainHandSlot();
        float currentSpeed = mainHand != null ? mainHand.getStack().getMiningSpeedMultiplier(state) : 1.0F;

        Slot best = null;
        float bestSpeed = currentSpeed;

        for (Slot slot : PlayerInventoryUtil.slots().toList()) {
            if (slot.inventory != mc.player.getInventory() || slot.getIndex() < 0 || slot.getIndex() >= 36) continue;
            float speed = slot.getStack().getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                best = slot;
            }
        }

        return best != null ? best : mainHand;
    }

    private void startHotbarSwap(int hotbarSlot) {
        swapPlayer = mc.player;
        if (!hotbarSwap) {
            previousHotbarSlot = mc.player.getInventory().getSelectedSlot();
            hotbarSwap = true;
        }
        renderStack = null;
        mc.player.getInventory().setSelectedSlot(hotbarSlot);
        if (mc.player.networkHandler != null) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(hotbarSlot));
        }
    }

    private void restoreHotbarSlot() {
        if (mc.player == null || (swapPlayer != null && mc.player != swapPlayer)) {
            clearSwapState();
            return;
        }
        if (!hotbarSwap || previousHotbarSlot < 0) {
            return;
        }

        mc.player.getInventory().setSelectedSlot(previousHotbarSlot);
        if (mc.player.networkHandler != null) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(previousHotbarSlot));
        }
        previousHotbarSlot = -1;
        hotbarSwap = false;
    }

    private int getHotbarSlot(Slot slot) {
        return slot.inventory == mc.player.getInventory() && slot.getIndex() >= 0 && slot.getIndex() < 9
                ? slot.getIndex() : -1;
    }

    private void clearSwapState() {
        previousHotbarSlot = -1;
        hotbarSwap = false;
        previousInventorySlot = null;
        previousInventoryHotbarSlot = -1;
        inventorySwap = false;
        inventoryRestorePending = false;
        inventoryDisplaced = null;
        renderStack = null;
        swapPlayer = null;
    }

    public boolean isHoldingTool() {
        return mc.player == swapPlayer && (hotbarSwap || inventorySwap);
    }

    private boolean isExperienceSwapActive() {
        ClickAction clickAction = ClickAction.getInstance();
        return clickAction != null && clickAction.isExperienceSwapActive();
    }

    private boolean isAppleFarmerActive() {
        AppleFarmer farm = AppleFarmer.getInstance();
        return farm != null && farm.isState();
    }
}

