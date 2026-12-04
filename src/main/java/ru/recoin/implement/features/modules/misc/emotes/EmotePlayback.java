package ru.recoin.implement.features.modules.misc.emotes;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.network.AbstractClientPlayerEntity;

public final class EmotePlayback extends PlayerAnimationController {
    public EmotePlayback(AbstractClientPlayerEntity player, EmoteRegistry.Emote emote) {
        super(player, (controller, state, animationSetter) -> PlayState.STOP);
        triggerAnimation(emote.animation(), 0);
    }
}
