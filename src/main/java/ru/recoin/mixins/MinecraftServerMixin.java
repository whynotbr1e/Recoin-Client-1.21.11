package ru.recoin.mixins;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.core.Main;
import ru.recoin.api.file.exception.FileProcessingException;
import ru.recoin.common.util.logger.LoggerUtil;

@Mixin(MinecraftServer.class)
public class MinecraftServerMixin {

    @Inject(method = "shutdown", at = @At("HEAD"))
    public void shutdown(CallbackInfo ci) {
        if (Main.getInstance().isInitialized()) {
            Main.getInstance().getFileController().requestSave();
        }
    }
}
