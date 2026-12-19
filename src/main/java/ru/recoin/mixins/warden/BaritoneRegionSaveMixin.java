package ru.recoin.mixins.warden;

import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;
import java.util.stream.Stream;

@Mixin(targets = "baritone.cache.CachedWorld", remap = false)
public abstract class BaritoneRegionSaveMixin {
    // Keep scheduled compression on Baritone's existing background thread.
    // The terminal operation still completes before prune() or shutdown.
    @Redirect(method = "save()V", at = @At(value = "INVOKE",
            target = "Ljava/util/List;parallelStream()Ljava/util/stream/Stream;"))
    private Stream<?> recoin$saveRegions(List<?> regions) {
        return Runtime.getRuntime().availableProcessors() <= 4 && !RenderSystem.isOnRenderThread()
                ? regions.stream() : regions.parallelStream();
    }
}
