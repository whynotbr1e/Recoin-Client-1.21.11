package ru.recoin.mixins.warden;

import net.minecraft.client.input.Input;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.warden.navigation.WardenBaritone;
import ru.recoin.common.util.warden.navigation.WardenSupport.WardenMovement;
import ru.recoin.implement.events.player.InputEvent;

@Mixin(targets = "baritone.utils.PlayerMovementInput", remap = false)
public abstract class WardenBaritoneInputMixin extends Input {
    @Inject(method = "tick", at = @At("RETURN"))
    private void recoin$pause(CallbackInfo callback) {
        if (WardenBaritone.current() == null) return;
        InputEvent event = new InputEvent(playerInput);
        WardenMovement.getInstance().apply(event);
        playerInput = event.getInput();
        float forward = playerInput.forward() == playerInput.backward() ? 0 : playerInput.forward() ? 1 : -1;
        float strafe = playerInput.left() == playerInput.right() ? 0 : playerInput.left() ? 1 : -1;
        movementVector = new Vec2f(strafe, forward).normalize();
    }
}
