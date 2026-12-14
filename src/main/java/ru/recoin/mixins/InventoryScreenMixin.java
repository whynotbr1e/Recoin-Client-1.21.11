package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.accessor.ContainerButtonHost;
import ru.recoin.implement.features.modules.render.Animations;
import ru.recoin.implement.screens.mainmenu.LogoToy;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
    @Inject(method = "render", at = @At("RETURN"))
    private void recoin$renderThrowAllButton(DrawContext context, int mouseX, int mouseY,
                                             float delta, CallbackInfo ci) {
        ContainerButtonHost buttons = (ContainerButtonHost) (Object) this;
        buttons.recoin$updateContainerButtonStates();

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        for (ButtonWidget button : new ButtonWidget[]{buttons.recoin$getInventoryThrowButton(), buttons.recoin$getSortButton()}) {
            if (button != null && button.visible) {
                button.render(context, mouseX, mouseY, delta);
            }
        }

        LogoToy.drawInventory(context, (HandledScreen<?>) (Object) this, mouseX, mouseY);
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void recoin$releaseInventoryLogo(Click click, CallbackInfoReturnable<Boolean> cir) {
        if (LogoToy.INVENTORY.release()) cir.setReturnValue(true);
    }

    @ModifyVariable(
            method = "drawEntity(Lnet/minecraft/client/gui/DrawContext;IIIIIFFFLnet/minecraft/entity/LivingEntity;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 1
    )
    private static int recoin$offsetEntityY1(int y1) {
        return y1 + recoin$currentInventoryOffset();
    }

    @ModifyVariable(
            method = "drawEntity(Lnet/minecraft/client/gui/DrawContext;IIIIIFFFLnet/minecraft/entity/LivingEntity;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 3
    )
    private static int recoin$offsetEntityY2(int y2) {
        return y2 + recoin$currentInventoryOffset();
    }

    @ModifyVariable(
            method = "drawEntity(Lnet/minecraft/client/gui/DrawContext;IIIIIFFFLnet/minecraft/entity/LivingEntity;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 2
    )
    private static float recoin$offsetEntityMouseY(float mouseY) {
        return mouseY + recoin$currentInventoryOffset();
    }

    @Unique
    private static int recoin$currentInventoryOffset() {
        MinecraftClient client = MinecraftClient.getInstance();
        Animations animations = Animations.getInstance();
        if (client == null || client.currentScreen == null || animations == null) return 0;
        return animations.inventoryOffset(client.currentScreen);
    }
}
