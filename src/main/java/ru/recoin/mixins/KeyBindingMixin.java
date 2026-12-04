package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.implement.features.modules.player.ItemHelper;

@Mixin(KeyBinding.class)
public class KeyBindingMixin {
    @Inject(method = "isPressed", at = @At("HEAD"), cancellable = true)
    private void hookIsPressed(CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.options == null) {
            return;
        }

        ItemHelper helper = ItemHelper.getInstance();
        if ((Object) this == mc.options.useKey) {
            boolean helperUse = helper != null && helper.isUsingHelperItem();
            if (helperUse) {
                cir.setReturnValue(true);
            }
        }
    }
}
