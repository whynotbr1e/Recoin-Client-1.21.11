package ru.recoin.mixins;

import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.recording.GameRecording;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.features.modules.misc.SelfDestruct;
import ru.recoin.implement.screens.menu.MenuScreen;

@Mixin(Keyboard.class)
public class KeyboardMixin {

    @Final
    @Shadow
    private MinecraftClient client;

    @Inject(method = "onKey", at = @At("HEAD"))
    private void onKey(long window, int action, KeyInput input, CallbackInfo ci) {
        int key = input.key();

        if (key != GLFW.GLFW_KEY_UNKNOWN && window == client.getWindow().getHandle()) {
            if (ru.recoin.implement.features.modules.misc.Unhook.handleRestoreKey(key, action)) return;
            if (SelfDestruct.isLocked()) {
                return;
            }

            if (action == GLFW.GLFW_PRESS && !(client.currentScreen instanceof MenuScreen)) {
                if (key == GLFW.GLFW_KEY_F9 && client.world != null) GameRecording.INSTANCE.start(client);
                if (key == GLFW.GLFW_KEY_F10) GameRecording.INSTANCE.stop(client);
            }

            if (action == GLFW.GLFW_RELEASE
                    && key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
                if (client.currentScreen == null) {
                    MenuScreen.INSTANCE.openGui();
                } else if (client.currentScreen instanceof MenuScreen menu) {
                    menu.closeSearchOrGui();
                }
            }

            EventManager.callEvent(new KeyEvent(
                    client.currentScreen,
                    InputUtil.Type.KEYSYM,
                    key,
                    action
            ));
        }
    }
}
