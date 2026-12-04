package ru.recoin.mixins;

import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.script.ScriptChatSource;
import ru.recoin.common.script.ScriptRuntime;

@Mixin(ChatHud.class)
public class ScriptChatHudMixin {
    @Inject(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"), cancellable = true)
    private void recoin$scriptChat(Text message, MessageSignatureData signature, MessageIndicator indicator, CallbackInfo ci) {
        if (ScriptRuntime.INSTANCE.onChatReceive(message, ScriptChatSource.current())) ci.cancel();
    }
}
