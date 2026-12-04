package ru.recoin.mixins.bot;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.common.util.bot.BotViewRenderer;

@Mixin(GameOptions.class)
public class BotViewDistanceMixin {
    @ModifyReturnValue(method = "getClampedViewDistance", at = @At("RETURN"))
    private int recoin$previewDistance(int distance) {
        return BotViewRenderer.isRendering() ? Math.min(distance, 3) : distance;
    }
}
