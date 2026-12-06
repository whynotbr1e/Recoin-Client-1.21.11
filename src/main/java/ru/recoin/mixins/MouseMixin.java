package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.event.EventManager;
import ru.recoin.implement.events.keyboard.HotBarScrollEvent;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.keyboard.MouseRotationEvent;
import ru.recoin.implement.events.render.FovEvent;
import ru.recoin.implement.features.modules.misc.SelfDestruct;
import ru.recoin.implement.features.modules.render.Animations;

@Mixin(Mouse.class)
public class MouseMixin {

    @Final
    @Shadow
    private MinecraftClient client;

    @Shadow
    public double cursorDeltaX;

    @Shadow
    public double cursorDeltaY;

    @ModifyArg(method = {"onMouseButton", "tick"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Click;<init>(DDLnet/minecraft/client/input/MouseInput;)V"), index = 1)
    private double recoin$adjustInventoryClickY(double y) {
        return y - recoin$inventoryOffset();
    }

    @ModifyArg(method = "onMouseScroll", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/Screen;mouseScrolled(DDDD)Z"), index = 1)
    private double recoin$adjustInventoryScrollY(double y) {
        return y - recoin$inventoryOffset();
    }

    @Unique
    private int recoin$inventoryOffset() {
        Animations animations = Animations.getInstance();
        return animations == null ? 0 : animations.inventoryOffset(client.currentScreen);
    }

    @Inject(method = "onMouseButton", at = @At("HEAD"))
    public void onMouseButtonHook(long window, MouseInput input, int action, CallbackInfo ci) {
        int button = input.button();

        if (button != GLFW.GLFW_KEY_UNKNOWN && window == client.getWindow().getHandle()) {
            if (SelfDestruct.isLocked()) {
                return;
            }

            EventManager.callEvent(new KeyEvent(
                    client.currentScreen,
                    InputUtil.Type.MOUSE,
                    button,
                    action
            ));
        }
    }

    @Inject(
            method = "onMouseScroll",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;getInventory()Lnet/minecraft/entity/player/PlayerInventory;"
            ),
            cancellable = true,
            require = 0
    )
    public void onMouseScrollHook(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (SelfDestruct.isLocked()) {
            return;
        }

        HotBarScrollEvent event = new HotBarScrollEvent(horizontal, vertical);
        EventManager.callEvent(event);

        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "updateMouse", at = @At("HEAD"), require = 0)
    private void onUpdateMouse(double timeDelta, CallbackInfo ci) {
        ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeSensitivity.beginMouse(cursorDeltaX, cursorDeltaY);
        if (SelfDestruct.isLocked()) {
            return;
        }

        FovEvent event = new FovEvent();
        EventManager.callEvent(event);

        if (event.isCancelled()) {
            double slowdown = (double) event.getFov() / client.options.getFov().getValue();
            this.cursorDeltaX *= slowdown;
            this.cursorDeltaY *= slowdown;
        }
    }

    @WrapWithCondition(
            method = "updateMouse",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"
            ),
            require = 0,
            allow = 1
    )
    private boolean modifyMouseRotationInput(ClientPlayerEntity instance, double cursorDeltaX, double cursorDeltaY) {
        if (SelfDestruct.isLocked()) {
            return true;
        }

        MouseRotationEvent event = new MouseRotationEvent((float) cursorDeltaX, (float) cursorDeltaY);
        EventManager.callEvent(event);

        if (event.isCancelled()) {
            return false;
        }

        instance.changeLookDirection(event.getCursorDeltaX(), event.getCursorDeltaY());
        return false;
    }

    @Inject(method = "updateMouse", at = @At("RETURN"))
    private void recoin$endMouseCounts(double timeDelta, CallbackInfo ci) {
        ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeSensitivity.endMouse();
    }
}
