package recoin.proguardtest.mixin;

import io.netty.channel.ChannelFutureListener;
import net.minecraft.class_2596;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import recoin.proguardtest.RecoinAudit;

@Mixin(targets = "net.minecraft.class_2535", priority = 500, remap = false)
public abstract class AirPacketProbe {
    @Inject(method = "method_10764", at = @At("HEAD"), remap = false)
    private void recoinAudit$sent(class_2596<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo ci) {
        RecoinAudit.recordAirPacket(packet);
    }
}
