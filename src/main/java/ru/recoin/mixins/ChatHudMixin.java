package ru.recoin.mixins;

import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Constant;
import ru.recoin.implement.features.modules.misc.ChatHelper;
import ru.recoin.implement.features.modules.player.KTLeave;

import java.util.List;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    @Shadow
    private List<ChatHudLine> messages;

    @Shadow
    private void refresh() {
    }

    @Unique
    private boolean recoin$replacingSpamMessage;
    @Unique
    private String recoin$lastMessageKey;
    @Unique
    private Text recoin$lastOriginalMessage;
    @Unique
    private int recoin$spamCount;

    @Inject(
            method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void recoin$combineSpam(Text message, MessageSignatureData signature, MessageIndicator indicator, CallbackInfo ci) {
        if (recoin$replacingSpamMessage) {
            return;
        }

        String key = message.getString();
        if (KTLeave.hideChat(key)) {
            ci.cancel();
            return;
        }

        ChatHelper helper = ChatHelper.getInstance();
        if (helper == null || !helper.isAntiSpamEnabled()) {
            recoin$resetSpamState();
            return;
        }

        if (key.equals(recoin$lastMessageKey) && recoin$lastOriginalMessage != null && !messages.isEmpty()) {
            recoin$spamCount++;
            messages.removeFirst();
            refresh();

            Text combined = recoin$lastOriginalMessage.copy()
                    .append(Text.literal(" [x" + recoin$spamCount + "]").formatted(Formatting.GRAY));

            recoin$replacingSpamMessage = true;
            try {
                ((ChatHud) (Object) this).addMessage(combined, null, indicator);
            } finally {
                recoin$replacingSpamMessage = false;
            }
            ci.cancel();
            return;
        }

        recoin$lastMessageKey = key;
        recoin$lastOriginalMessage = message.copy();
        recoin$spamCount = 1;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void recoin$resetSpamOnClear(boolean clearHistory, CallbackInfo ci) {
        recoin$resetSpamState();
    }

    @Unique
    private void recoin$resetSpamState() {
        recoin$lastMessageKey = null;
        recoin$lastOriginalMessage = null;
        recoin$spamCount = 0;
    }

    @ModifyConstant(
            method = "addVisibleMessage",
            constant = @Constant(intValue = 100),
            require = 0
    )
    private int recoin$visibleMessageLimit(int original) {
        ChatHelper helper = ChatHelper.getInstance();
        return helper != null && helper.isInfiniteChatEnabled() ? Integer.MAX_VALUE : original;
    }

    @ModifyConstant(
            method = "addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V",
            constant = @Constant(intValue = 100),
            require = 0
    )
    private int recoin$messageLimit(int original) {
        ChatHelper helper = ChatHelper.getInstance();
        return helper != null && helper.isInfiniteChatEnabled() ? Integer.MAX_VALUE : original;
    }
}
