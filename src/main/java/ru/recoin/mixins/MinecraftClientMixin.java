package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.RunArgs;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.Icons;
import net.minecraft.client.util.Window;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.resource.ResourcePack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.event.EventManager;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.WindowResizeCallback;
import ru.recoin.core.Main;
import ru.recoin.api.file.exception.FileProcessingException;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.implement.events.container.SetScreenEvent;
import ru.recoin.implement.events.player.GlobalTickEvent;
import ru.recoin.implement.events.player.HotBarUpdateEvent;
import ru.recoin.implement.features.modules.combat.AutoChorus;
import ru.recoin.implement.features.modules.combat.NoInteract;
import ru.recoin.implement.features.modules.misc.LockSlot;
import ru.recoin.implement.features.modules.misc.PvPSafe;
import ru.recoin.implement.features.modules.player.OpenWalls;
import ru.recoin.implement.features.modules.player.NoDelay;
import ru.recoin.implement.screens.menu.MenuScreen;

import java.io.IOException;
import java.util.function.Supplier;

@Environment(EnvType.CLIENT)
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin implements QuickImports {
    @Shadow private long uptimeInTicks;
    @Unique private long recoin$lastNativeUseTick = Long.MIN_VALUE;
    @Unique private boolean recoin$heldItemUse;
    @Unique private boolean recoin$nativeUseAccepted;
    @Unique private int recoin$previousUseCooldown;
    @Unique private NoDelay recoin$useDelay;

    @ModifyExpressionValue(method = "handleInputEvents", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/MinecraftClient;itemUseCooldown:I", opcode = org.objectweb.asm.Opcodes.GETFIELD))
    private int recoin$heldItemUseCooldown(int cooldown) {
        NoDelay module = NoDelay.getInstance();
        if (module == null || !module.controlsAnyUse() || !module.inGame()) return cooldown;
        return recoin$lastNativeUseTick == uptimeInTicks ? Math.max(1, cooldown) : 0;
    }

    @WrapOperation(method = "handleInputEvents", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/MinecraftClient;doItemUse()V", ordinal = 1))
    private void recoin$heldItemUse(MinecraftClient client, Operation<Void> original) {
        recoin$heldItemUse = true;
        try {
            original.call(client);
        } finally {
            recoin$heldItemUse = false;
        }
    }

    @WrapMethod(method = "doItemUse")
    private void recoin$timeNativeUse(Operation<Void> original) {
        NoDelay module = NoDelay.getInstance();
        if (module == null || !module.controlsAnyUse() || !module.inGame()) {
            original.call();
            return;
        }
        recoin$useDelay = module;
        recoin$lastNativeUseTick = uptimeInTicks;
        recoin$nativeUseAccepted = false;
        recoin$previousUseCooldown = mc.itemUseCooldown;
        try {
            original.call();
        } finally {
            if (recoin$heldItemUse && !recoin$nativeUseAccepted) mc.itemUseCooldown = recoin$previousUseCooldown;
            recoin$useDelay = null;
        }
    }

    @WrapOperation(method = "doItemUse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;interactItem(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;"))
    private ActionResult recoin$timeItemUse(ClientPlayerInteractionManager manager, PlayerEntity player, Hand hand,
                                            Operation<ActionResult> original) {
        return recoin$timedInteraction(player, hand, () -> original.call(manager, player, hand));
    }

    @WrapOperation(method = "doItemUse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;interactBlock(Lnet/minecraft/client/network/ClientPlayerEntity;Lnet/minecraft/util/Hand;Lnet/minecraft/util/hit/BlockHitResult;)Lnet/minecraft/util/ActionResult;"))
    private ActionResult recoin$timeBlockUse(ClientPlayerInteractionManager manager, ClientPlayerEntity player, Hand hand,
                                             BlockHitResult hit, Operation<ActionResult> original) {
        return recoin$timedInteraction(player, hand, () -> original.call(manager, player, hand, hit));
    }

    @WrapOperation(method = "doItemUse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;interactEntityAtLocation(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/hit/EntityHitResult;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;"))
    private ActionResult recoin$timeEntityHitUse(ClientPlayerInteractionManager manager, PlayerEntity player, Entity entity,
                                                 EntityHitResult hit, Hand hand, Operation<ActionResult> original) {
        return recoin$timedInteraction(player, hand, () -> original.call(manager, player, entity, hit, hand));
    }

    @WrapOperation(method = "doItemUse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;interactEntity(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;"))
    private ActionResult recoin$timeEntityUse(ClientPlayerInteractionManager manager, PlayerEntity player, Entity entity,
                                              Hand hand, Operation<ActionResult> original) {
        return recoin$timedInteraction(player, hand, () -> original.call(manager, player, entity, hand));
    }

    @Unique
    private ActionResult recoin$timedInteraction(PlayerEntity player, Hand hand, Supplier<ActionResult> interact) {
        NoDelay module = recoin$useDelay;
        if (module == null) return interact.get();
        boolean bottle = player.getStackInHand(hand).isOf(Items.EXPERIENCE_BOTTLE);
        boolean controlled = module.controlsUse(bottle);
        if (controlled ? !module.useReady(bottle) : recoin$heldItemUse && recoin$previousUseCooldown != 0) {
            return ActionResult.FAIL;
        }
        ActionResult result = interact.get();
        if (result.isAccepted()) {
            recoin$nativeUseAccepted = true;
            if (controlled) module.recordUse(bottle);
        }
        return result;
    }

    @Inject(method = "doAttack", at = @At("HEAD"))
    private void recoin$airStuckAttackInput(CallbackInfoReturnable<Boolean> cir) {
        var airStuck = ru.recoin.implement.features.modules.movement.AirStuck.getInstance();
        if (airStuck != null) airStuck.onRakejTestInteraction();
    }

    @Inject(method = "doItemUse", at = @At("HEAD"))
    private void recoin$airStuckUseInput(CallbackInfo ci) {
        var airStuck = ru.recoin.implement.features.modules.movement.AirStuck.getInstance();
        if (airStuck != null) airStuck.onRakejTestInteraction();
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void recoin$protectAutomatedItemTransaction(CallbackInfo ci) {
        if (ru.recoin.common.util.entity.PlayerInventoryComponent.isInventoryActionBusy()) ci.cancel();
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void recoin$prepareFunTimeUse(CallbackInfo ci) {
        var noSlow = ru.recoin.implement.features.modules.movement.NoSlow.getInstance();
        if (noSlow != null && noSlow.prepareFunTimeUse()) ci.cancel();
    }
    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void recoin$tvScreenClick(CallbackInfoReturnable<Boolean> cir) {
        if (ru.recoin.implement.features.modules.render.TVScreens.handleAttack()) cir.setReturnValue(false);
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void recoin$tvScreenControl(CallbackInfo ci) {
        if (ru.recoin.implement.features.modules.render.TVScreens.handleUse()) ci.cancel();
    }
    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void recoin$tvScreenBreaking(boolean breaking, CallbackInfo ci) {
        if (breaking && ru.recoin.implement.features.modules.render.TVScreens.isLookingAtScreen()) ci.cancel();
    }

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void recoin$medkaPotBreaking(boolean breaking, CallbackInfo ci) {
        var medka = ru.recoin.implement.features.modules.misc.AutoMedka.getInstance();
        if (medka != null && medka.controlsPotBreaking()) ci.cancel();
        var appleFarmer = ru.recoin.implement.features.modules.misc.AppleFarmer.getInstance();
        if (appleFarmer != null && appleFarmer.controlsBlockBreaking()) ci.cancel();
        var autoMine = ru.recoin.implement.features.modules.misc.AutoMine.getInstance();
        if (autoMine != null && autoMine.controlsBlockBreaking()) ci.cancel();
        var ancient = ru.recoin.implement.features.modules.misc.AncientBot.getInstance();
        if (ancient != null && ancient.controlsBlockBreaking()) ci.cancel();
    }
    private int recoin$lastScaledWidth;
    private int recoin$lastScaledHeight;

    @Shadow @Nullable public abstract ClientPlayNetworkHandler getNetworkHandler();

    @Shadow @Nullable public ClientPlayerInteractionManager interactionManager;

    @Shadow @Nullable public ClientPlayerEntity player;

    @Shadow @Final public GameRenderer gameRenderer;

    @Shadow @Nullable public Screen currentScreen;

    @Shadow @Final private Window window;

    @Inject(at = @At("TAIL"), method = "<init>")
    private void onInit(RunArgs args, CallbackInfo ci) {
        Fonts.init();
        recoin$lastScaledWidth = window.getScaledWidth();
        recoin$lastScaledHeight = window.getScaledHeight();
        ru.recoin.common.util.render.WindowsTitleBar.applyDarkTitleBar(window.getHandle());
    }


    @Inject(method = "render", at = @At("HEAD"))
    private void recoin$ensureDarkTitleBar(boolean tick, CallbackInfo ci) {
        if (currentScreen != null && mc.world == null && mc.isFinishedLoading() && mc.getOverlay() == null) {
            ru.recoin.common.util.render.pipeline.HudPipelineWarmup.step();
        }
        if (!ru.recoin.common.util.render.WindowsTitleBar.isApplied()) {
            ru.recoin.common.util.render.WindowsTitleBar.applyDarkTitleBar(window.getHandle());
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void recoin$globalTick(CallbackInfo ci) {
        ru.recoin.common.util.session.SharedSession.tick();
        ru.recoin.implement.features.modules.render.TVScreens.globalTick();
        if (ru.recoin.core.Main.getInstance() != null) ru.recoin.core.Main.getInstance().getAttackPerpetrator().getAttackHandler().onClientTickStart();
        if (player != null && mc.world != null) {
            EventManager.callEvent(new GlobalTickEvent());
        }
    }

    @Inject(method = "onResolutionChanged", at = @At("TAIL"))
    private void onResolutionChangedHook(CallbackInfo ci) {
        ru.recoin.common.util.render.WindowsTitleBar.applyDarkTitleBar(window.getHandle());
        if (!Main.getInstance().isInitialized()) {
            return;
        }

        for (AbstractDraggable draggable : Main.getInstance().getDraggableRepository().draggable()) {
            draggable.validPosition();
        }

        recoin$lastScaledWidth = window.getScaledWidth();
        recoin$lastScaledHeight = window.getScaledHeight();
        WindowResizeCallback.EVENT.invoker().onResized((MinecraftClient) (Object) this, window);
    }

    @Inject(at = @At("HEAD"), method = "stop")
    private void stop(CallbackInfo ci) {
        LoggerUtil.info("Stopping for MinecraftClient");
        if (Main.getInstance().isInitialized()) {
            Main.getInstance().getFileController().stopAutoSave();
            try {
                Main.getInstance().getFileController().saveFiles();
            } catch (FileProcessingException e) {
                LoggerUtil.error("Error occurred while saving files: " + e.getMessage() + " " + e.getCause());
            }
        }
    }

    @Inject(method = "setWorld(Lnet/minecraft/client/world/ClientWorld;Z)V", at = @At("HEAD"))
    private void recoin$releaseWorldState(CallbackInfo ci) {
        Main main = Main.getInstance();
        if (main != null) main.clearWorldRenderState();
    }

    @Inject(at = @At("TAIL"), method = "stop")
    private void stopTail(CallbackInfo ci) {
        System.exit(0);
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void recoin$crossbowCooldownCheck(CallbackInfo ci) {
        if (player != null && ru.recoin.common.util.world.ServerUtil.isSpookyTime()) {
            ItemStack mainStack = player.getStackInHand(Hand.MAIN_HAND);
            if (mainStack.getItem() instanceof CrossbowItem && player.getItemCooldownManager().isCoolingDown(mainStack)) {
                ci.cancel();
                return;
            }
            if (mainStack.getItem() instanceof net.minecraft.item.TridentItem && player.getItemCooldownManager().isCoolingDown(mainStack)) {
                ci.cancel();
                return;
            }
            ItemStack offStack = player.getStackInHand(Hand.OFF_HAND);
            if (offStack.getItem() instanceof CrossbowItem && player.getItemCooldownManager().isCoolingDown(offStack)) {
                ci.cancel();
                return;
            }
        }
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void recoin$openContainerThroughWalls(CallbackInfo ci) {
        OpenWalls openWalls = OpenWalls.getInstance();
        if (openWalls != null && openWalls.tryOpen()) ci.cancel();
    }

    @Inject(method = "setScreen", at = @At(value = "HEAD"), cancellable = true)
    public void setScreenHook(Screen screen, CallbackInfo ci) {
        if (currentScreen instanceof MenuScreen menuScreen && screen == null && !menuScreen.isClosing()) {
            ci.cancel();
            return;
        }

        if (screen instanceof MenuScreen) {
            return;
        }

        SetScreenEvent event = new SetScreenEvent(screen);
        EventManager.callEvent(event);
        Main.getInstance().getDraggableRepository().draggable().forEach(drag -> drag.setScreen(event));
        Screen eventScreen = event.getScreen();
        if (screen != eventScreen) {
            mc.setScreen(eventScreen);
            ci.cancel();
        }
    }

    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/Window;setIcon(Lnet/minecraft/resource/ResourcePack;Lnet/minecraft/client/util/Icons;)V"))
    private void onChangeIcon(Window instance, ResourcePack resourcePack, Icons icons) throws IOException {
        instance.setIcon(resourcePack, icons);
    }

    @Inject(method = "getWindowTitle", at = @At("HEAD"), cancellable = true)
    private void onWindowTitle(CallbackInfoReturnable<String> cir) {
        cir.setReturnValue("Minecraft " + SharedConstants.getGameVersion().name());
    }


    @Inject(method = "handleInputEvents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getInventory()Lnet/minecraft/entity/player/PlayerInventory;"), cancellable = true)
    public void handleInputEventsHook(CallbackInfo ci) {
        HotBarUpdateEvent event = new HotBarUpdateEvent();
        EventManager.callEvent(event);
        if (event.isCancelled()) ci.cancel();
    }

    @Redirect(method = "handleInputEvents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;dropSelectedItem(Z)Z"))
    private boolean handleDropSelectedItem(ClientPlayerEntity player, boolean entireStack) {
        if (LockSlot.getInstance().shouldCancelSelectedSlotDrop(player.getInventory().getSelectedSlot())) {
            return false;
        }
        return player.dropSelectedItem(entireStack);
    }

    @Redirect(method = "handleInputEvents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;stopUsingItem(Lnet/minecraft/entity/player/PlayerEntity;)V"))
    private void redirectStopUsingItem(ClientPlayerInteractionManager manager, PlayerEntity player) {
        if (AutoChorus.getInstance().isEating(player)
                || ru.recoin.implement.features.modules.player.AutoUse.getInstance().isActivelyUsing()
                || ru.recoin.implement.features.modules.player.ItemHelper.getInstance().isActivelyUsing()) {
            return;
        }
        if (player.isUsingItem()) {
            ItemStack stack = player.getActiveItem();
            if (stack.getItem() instanceof CrossbowItem && stack.getMaxUseTime(player) - player.getItemUseTimeLeft() <= CrossbowItem.getPullTime(stack, player)) {
                return;
            }
        }
        manager.stopUsingItem(player);
    }
}
