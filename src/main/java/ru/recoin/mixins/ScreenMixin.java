package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.screens.menu.MenuScreen;
import ru.recoin.implement.screens.autobuy.AutoBuyScreen;
import ru.recoin.implement.screens.autoinventory.AutoInventoryScreen;
import ru.recoin.implement.screens.inventorymanager.InventoryManagerScreen;
import ru.recoin.implement.features.modules.render.Animations;

@Mixin(Screen.class)
public class ScreenMixin {

    @WrapOperation(method = "renderWithTooltip", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/Screen;render(Lnet/minecraft/client/gui/DrawContext;IIF)V"))
    private void recoin$animateInventory(Screen screen, DrawContext context, int mouseX, int mouseY,
                                         float delta, Operation<Void> original) {
        Animations animations = Animations.getInstance();
        int offset = animations == null ? 0 : screen instanceof ChatScreen
                ? animations.updateInventoryOffset(screen) : animations.inventoryOffset(screen);
        if (offset == 0) {
            original.call(screen, context, mouseX, mouseY, delta);
            return;
        }
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(0.0F, offset);
            original.call(screen, context, mouseX, mouseY - offset, delta);
        } finally {
            matrices.popMatrix();
        }
    }

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void disableBackgroundBlurAndDimmingForMenu(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if ((Object) this instanceof MenuScreen
                || (Object) this instanceof AutoBuyScreen
                || (Object) this instanceof AutoInventoryScreen
                || (Object) this instanceof InventoryManagerScreen) {
            ci.cancel();
        }
    }
}
