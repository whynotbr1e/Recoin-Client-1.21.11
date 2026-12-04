package ru.recoin.mixins;

import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.script.ScriptRuntime;

@Mixin(Keyboard.class)
public class ScriptInputMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void recoin$scriptKey(long window, int action, KeyInput input, CallbackInfo ci) {
        if (window != client.getWindow().getHandle() || input.key() == GLFW.GLFW_KEY_UNKNOWN) return;
        if (ScriptRuntime.INSTANCE.onKeyInput(input.key(), input.scancode(), input.modifiers(), action != GLFW.GLFW_RELEASE)) ci.cancel();
    }
}
