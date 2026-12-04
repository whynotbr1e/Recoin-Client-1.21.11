package ru.recoin.mixins;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.network.message.MessageHandler;
import net.minecraft.network.message.MessageType;
import net.minecraft.network.message.SignedMessage;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.script.ScriptChatSource;

@Mixin(MessageHandler.class)
public class ScriptMessageHandlerMixin {
    @Inject(method = "onChatMessage", at = @At("HEAD"))
    private void recoin$playerStart(SignedMessage message, GameProfile sender, MessageType.Parameters params, CallbackInfo ci) {
        ScriptChatSource.begin(ScriptChatSource.PLAYER);
    }

    @Inject(method = "onChatMessage", at = @At("RETURN"))
    private void recoin$playerEnd(SignedMessage message, GameProfile sender, MessageType.Parameters params, CallbackInfo ci) {
        ScriptChatSource.end();
    }

    @Inject(method = "onProfilelessMessage", at = @At("HEAD"))
    private void recoin$profilelessStart(Text content, MessageType.Parameters params, CallbackInfo ci) {
        ScriptChatSource.begin(ScriptChatSource.PLAYER);
    }

    @Inject(method = "onProfilelessMessage", at = @At("RETURN"))
    private void recoin$profilelessEnd(Text content, MessageType.Parameters params, CallbackInfo ci) {
        ScriptChatSource.end();
    }

    @Inject(method = "onGameMessage", at = @At("HEAD"))
    private void recoin$serverStart(Text message, boolean overlay, CallbackInfo ci) {
        ScriptChatSource.begin(ScriptChatSource.SERVER);
    }

    @Inject(method = "onGameMessage", at = @At("RETURN"))
    private void recoin$serverEnd(Text message, boolean overlay, CallbackInfo ci) {
        ScriptChatSource.end();
    }
}
