package ru.recoin.mixins;

import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.accessor.ICustomPlayerModelState;
import ru.recoin.implement.features.modules.render.custommodels.CustomPlayerModelRenderer;

@Mixin(PlayerEntityModel.class)
public abstract class PlayerEntityModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"))
    private void recoin$noClipHead(PlayerEntityRenderState state, CallbackInfo ci) {
        if (ru.recoin.implement.features.modules.movement.NoClip.shouldFlattenHead(state.id)) {
            PlayerEntityModel model = (PlayerEntityModel) (Object) this;
            model.head.pitch = model.hat.pitch = 0F;
        }
    }

    @Inject(
            method = "setArmAngle(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/util/Arm;Lnet/minecraft/client/util/math/MatrixStack;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void recoin$customModelSetArmAngle(PlayerEntityRenderState state, Arm arm, MatrixStack matrices, CallbackInfo ci) {
        if (state instanceof ICustomPlayerModelState customState && customState.recoin$hasCustomModel()) {
            if (CustomPlayerModelRenderer.setArmAngle(customState.recoin$getCustomModel(), state, arm, matrices)) {
                ci.cancel();
            }
        }
    }
}
