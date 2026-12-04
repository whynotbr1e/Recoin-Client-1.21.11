package recoin.proguardtest.mixin;

import recoin.proguardtest.RecoinSmoke;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.class_757", remap = false)
public abstract class FrameProbe {
    @Inject(method = "method_3192", at = @At("TAIL"), remap = false)
    private void recoinSmoke$renderedFrame(CallbackInfo callback) {
        RecoinSmoke.frames++;
        recoin.proguardtest.RecoinAudit.renderedFrame();
    }
}
