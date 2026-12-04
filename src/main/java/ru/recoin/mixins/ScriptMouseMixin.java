package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.script.ScriptRuntime;

@Mixin(Mouse.class)
public abstract class ScriptMouseMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Inject(method = "onMouseButton", at = @At("HEAD"), cancellable = true)
    private void recoin$scriptMouse(long window, MouseInput input, int action, CallbackInfo ci) {
        if (window != client.getWindow().getHandle()) return;
        Mouse mouse = (Mouse) (Object) this;
        if (ScriptRuntime.INSTANCE.onMouse(input.button(), action == GLFW.GLFW_PRESS, mouse.getScaledX(client.getWindow()), mouse.getScaledY(client.getWindow()))) {
            ci.cancel();
        }
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void recoin$scriptScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (window != client.getWindow().getHandle()) return;
        if (ScriptRuntime.INSTANCE.onScroll(horizontal, vertical)) ci.cancel();
    }
}
