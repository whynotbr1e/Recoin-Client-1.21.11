package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.block.BlockState;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.SequencedPacketCreator;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.event.EventManager;
import ru.recoin.api.event.types.EventType;
import ru.recoin.common.util.item.ItemUsage;
import ru.recoin.implement.events.block.BlockBreakingEvent;
import ru.recoin.implement.events.block.BreakBlockEvent;
import ru.recoin.implement.events.item.ClickSlotEvent;
import ru.recoin.implement.events.item.UsingItemEvent;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.features.modules.movement.AirStuck;
import ru.recoin.implement.features.modules.movement.ScreenWalk;

import ru.recoin.implement.features.modules.combat.NoInteract;
import ru.recoin.implement.features.modules.combat.AimBot;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import net.minecraft.client.MinecraftClient;

import java.util.List;

@Mixin(ClientPlayerInteractionManager.class)
public class ClientPlayerInteractionManagerMixin {
    @Shadow @Final private MinecraftClient client;

    @Inject(method = "attackEntity", at = @At("HEAD"),cancellable = true)
    public void attackEntityHook(PlayerEntity player, Entity target, CallbackInfo info) {
        AirStuck airStuck = AirStuck.getInstance();
        if (airStuck != null && airStuck.isTestReleaseAttackBlocked()) {
            info.cancel();
            return;
        }
        if (player == client.player && airStuck != null && airStuck.isRakejTestActive()
                && !airStuck.isRakejTestAttackInProgress()) {
            var angle = ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController.INSTANCE.getRotation();
            if (!airStuck.beginRakejTestAttack(angle)) {
                info.cancel();
                return;
            }
            airStuck.endRakejTestAttack();
        }
        AttackEvent event = new AttackEvent(target, true);
        EventManager.callEvent(event);
        if (event.isCancelled()) info.cancel();
    }

    @Inject(method = "interactBlock", at = @At("HEAD"), cancellable = true)
    private void interactBlockHook(net.minecraft.client.network.ClientPlayerEntity player, Hand hand, net.minecraft.util.hit.BlockHitResult hitResult, CallbackInfoReturnable<ActionResult> cir) {
        if (NoInteract.getInstance().isState() && client.world != null) {
            var block = client.world.getBlockState(hitResult.getBlockPos()).getBlock();
            if (block instanceof net.minecraft.block.ChestBlock
                    || block instanceof net.minecraft.block.EnderChestBlock
                    || block instanceof net.minecraft.block.TrappedChestBlock
                    || block instanceof net.minecraft.block.ShulkerBoxBlock
                    || block instanceof net.minecraft.block.AnvilBlock
                    || block instanceof net.minecraft.block.DoorBlock
                    || block instanceof net.minecraft.block.TrapdoorBlock
                    || block instanceof net.minecraft.block.FenceGateBlock
                    || block instanceof net.minecraft.block.FurnaceBlock
                    || block instanceof net.minecraft.block.HopperBlock) {
                cir.setReturnValue(ActionResult.PASS);
            }
        }
    }

    @Inject(method = "interactEntity", at = @At("HEAD"), cancellable = true)
    private void interactEntityHook(PlayerEntity player, Entity entity, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (NoInteract.getInstance().isState()) {
            if (entity instanceof net.minecraft.entity.decoration.ArmorStandEntity
                    || entity instanceof net.minecraft.entity.decoration.ItemFrameEntity) {
                cir.setReturnValue(ActionResult.PASS);
            }
        }
    }

    @Inject(method = "attackEntity", at = @At("RETURN"))
    public void attackEntityPostHook(PlayerEntity player, Entity target, CallbackInfo info) {
        EventManager.callEvent(new AttackEvent(target, false));
    }

    @Inject(method = "interactItem", at = @At(value = "RETURN"))
    public void interactItemHook(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (cir.getReturnValue() instanceof ActionResult.Success success && !success.swingSource().equals(ActionResult.SwingSource.CLIENT)) {
            UsingItemEvent event = new UsingItemEvent(EventType.PRE);
            EventManager.callEvent(event);
        }
    }

    @Inject(method = "stopUsingItem", at = @At("HEAD"),cancellable = true)
    public void stopUsingItemHook(CallbackInfo ci) {
        UsingItemEvent event = new UsingItemEvent(EventType.POST);
        EventManager.callEvent(event);
        if (ru.recoin.implement.features.modules.player.AutoUse.getInstance().isActivelyUsing()
                || ru.recoin.implement.features.modules.player.ItemHelper.getInstance().isActivelyUsing()) {
            ci.cancel();
            return;
        }
        if (ItemUsage.INSTANCE.isUseItem()) {
            ItemUsage.INSTANCE.setUseItem(false);
            ci.cancel();
        }
    }

    @WrapOperation(method = "stopUsingItem", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/network/ClientPlayNetworkHandler;sendPacket(Lnet/minecraft/network/packet/Packet;)V"))
    private void recoin$aimReleasedProjectile(ClientPlayNetworkHandler network, Packet<?> release,
                                               Operation<Void> original, @Local(argsOnly = true) PlayerEntity player) {
        Angle shot = AimBot.packetShotAngle(player, null);
        if (shot == null) {
            original.call(network, release);
            return;
        }

        recoin$sendProjectileLook(network, player, shot);
        original.call(network, release);
    }

    @WrapOperation(method = "interactItem", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/network/ClientPlayerInteractionManager;sendSequencedPacket(Lnet/minecraft/client/world/ClientWorld;Lnet/minecraft/client/network/SequencedPacketCreator;)V"))
    private void recoin$aimCrossbowShot(ClientPlayerInteractionManager manager, ClientWorld world,
                                        SequencedPacketCreator creator, Operation<Void> original,
                                        @Local(argsOnly = true) PlayerEntity player, @Local(argsOnly = true) Hand hand) {
        Angle shot = AimBot.packetShotAngle(player, hand);
        if (shot == null) {
            original.call(manager, world, creator);
            return;
        }

        Angle previous = RotationController.getForcedInteractAngle();
        recoin$sendProjectileLook(client.getNetworkHandler(), player, shot);
        RotationController.setForcedInteractAngle(shot);
        try {
            original.call(manager, world, creator);
        } finally {
            RotationController.setForcedInteractAngle(previous);
        }
    }

    @Unique
    private static void recoin$sendProjectileLook(ClientPlayNetworkHandler network, PlayerEntity player, Angle angle) {
        network.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(angle.getYaw(), angle.getPitch(),
                player.isOnGround(), player.horizontalCollision));
        // Let the next normal movement update return to the current view direction.
        // Its look-change check must compare against the angle sent for this shot.
        var rotation = (ClientPlayerEntityRotationAccessor) player;
        rotation.recoin$setLastYaw(angle.getYaw());
        rotation.recoin$setLastPitch(angle.getPitch());
    }

    @Inject(method = "interactItem", at = @At(value = "HEAD"), cancellable = true)
    private void gameModeHook(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        UsingItemEvent event = new UsingItemEvent(EventType.START, hand);
        EventManager.callEvent(event);
        if (event.isCancelled()) cir.setReturnValue(ActionResult.PASS);
    }

    @Inject(method = "clickSlot", at = @At("HEAD"), cancellable = true)
    public void clickSlotHook(int syncId, int slotId, int button, SlotActionType actionType, PlayerEntity player, CallbackInfo info) {
        ClickSlotEvent event = new ClickSlotEvent(syncId,slotId,button,actionType);
        EventManager.callEvent(event);
        if (event.isCancelled()) info.cancel();
    }

    @ModifyExpressionValue(
            method = "clickSlot",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/screen/ScreenHandler;getCursorStack()Lnet/minecraft/item/ItemStack;")
    )
    private ItemStack recoin$screenWalkCursorStack(ItemStack original,
                                                   @Local(ordinal = 1, argsOnly = true) int slotId,
                                                   @Local List<ItemStack> stacks,
                                                   @Local(argsOnly = true) SlotActionType actionType) {
        ScreenWalk screenWalk = ScreenWalk.getInstance();
        return slotId < 0
                || slotId >= stacks.size()
                || screenWalk == null
                || !screenWalk.isState()
                || ru.recoin.common.util.world.ServerUtil.isVanilla()
                || ru.recoin.common.util.entity.InventoryClickAck.pacing()
                || screenWalk.getBypass().isSelected("Reallyworld")
                || screenWalk.isExternalInventorySwapSyncing()
                || (actionType != SlotActionType.PICKUP && actionType != SlotActionType.PICKUP_ALL)
                ? original
                : stacks.get(slotId);
    }

    @Inject(method = "attackBlock", at = @At(value = "HEAD"), cancellable = true)
    private void injectAttackBlock(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        BlockBreakingEvent event = new BlockBreakingEvent(pos, direction);
        EventManager.callEvent(event);
        if (event.isCancelled()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "updateBlockBreakingProgress", at = @At(value = "HEAD"), cancellable = true)
    private void injectBlockBreaking(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        BlockBreakingEvent event = new BlockBreakingEvent(pos, direction);
        EventManager.callEvent(event);
        if (event.isCancelled()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "breakBlock", at = @At(value = "RETURN"))
    private void injectBreakBlock(BlockPos pos, CallbackInfoReturnable<Boolean> cir,
                                  @Share("recoin$previousBlockState") LocalRef<BlockState> previous) {
        EventManager.callEvent(new BreakBlockEvent(pos, previous.get(), cir.getReturnValueZ()));
    }

    @Inject(method = "breakBlock", at = @At("HEAD"), cancellable = true)
    private void recoin$protectBaseAssistantPickaxe(BlockPos pos, CallbackInfoReturnable<Boolean> cir,
                                                  @Share("recoin$previousBlockState") LocalRef<BlockState> previous) {
        var assistant = ru.recoin.implement.features.modules.misc.BaseAssistant.getInstance();
        if (assistant != null && assistant.shouldProtectPickaxe()) {
            cir.setReturnValue(false);
            return;
        }
        if (client.world != null) previous.set(client.world.getBlockState(pos));
    }
}
